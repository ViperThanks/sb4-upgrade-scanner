package io.quietstack.sb4.rules.transactions;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.source.FileKind;

/**
 * Transactional boundary rules. SB4-036 detects only 1-hop direct remote/synchronous messaging calls:
 * it does not follow multi-layer service calls or dynamic proxies, keeping false positives low.
 */
public final class TransactionRules {
    private TransactionRules() {
    }

    /** SB4-036: 1-hop direct remote and synchronous messaging calls inside method- or class-level @Transactional methods. */
    public static final class TransactionalRemoteCall extends AbstractRule {
        static final String TRANSACTION_REFERENCE =
                "https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html";
        static final RuleInfo INFO = new RuleInfo("SB4-036", "transactional-remote-call",
                "@Transactional method (method- or class-level) makes a direct 1-hop remote HTTP / synchronous messaging call inside the transaction",
                Category.PERSISTENCE, Severity.P1, 0.5,
                "Move the remote call outside the transaction boundary: perform the HTTP/Feign/messaging call before opening the transaction or after commit "
                        + "(e.g. @TransactionalEventListener(phase = AFTER_COMMIT)), keep only database work inside @Transactional, and configure a transaction timeout. "
                        + "Holding a JDBC connection and row locks across network I/O causes pool exhaustion, long-held locks and rollback/write skew after the remote side has acted.",
                null, TRANSACTION_REFERENCE);

        /** @Transactional annotations using NOT_SUPPORTED / NEVER do not run in a transaction and are excluded. */
        private static final Pattern DISABLED_PROPAGATION = Pattern.compile(
                "\\bpropagation\\s*=\\s*(?:[A-Za-z_$][\\w$]*\\s*\\.\\s*)*(NOT_SUPPORTED|NEVER)\\b");
        /** Type declarations: injected/declared remote client fields, parameters or local variables. */
        private static final Pattern REMOTE_TYPE_DECLARATION = Pattern.compile(
                "(?<![\\w$])(RestTemplate|RestClient|WebClient|HttpClient|OkHttpClient|CloseableHttpClient|KafkaTemplate|RabbitTemplate)"
                        + "(?![\\w$])\\s*(?:<[^;{}()]*>)?\\s+([A-Za-z_$][\\w$]*)\\s*(?=[=;,)\\n])");
        /** var inference: var client = new RestTemplate() / WebClient.create() and similar declarations. */
        private static final Pattern VAR_DECLARATION = Pattern.compile(
                "\\bvar\\s+([A-Za-z_$][\\w$]*)\\s*=\\s*(?:new\\s+)?"
                        + "(RestTemplate|RestClient|WebClient|HttpClient|OkHttpClient|CloseableHttpClient|KafkaTemplate|RabbitTemplate)\\b");
        private static final Pattern TYPE_DECLARATION = Pattern.compile(
                "\\b(?:class|interface|enum|record)\\s+([A-Za-z_$][\\w$]*)");
        private static final Pattern REST_TEMPLATE_CALL = Pattern.compile(
                "^(getForObject|getForEntity|getForLocation|postForObject|postForEntity|postForLocation|put|delete|patchForObject|exchange|execute|headForHeaders|optionsForAllow)\\s*\\(");
        private static final Pattern REST_CLIENT_CALL = Pattern.compile(
                "^(get|post|put|delete|patch|head|options|method|exchange)\\s*\\(");
        private static final Pattern HTTP_CLIENT_CALL = Pattern.compile("^send\\s*\\(");
        private static final Pattern OK_HTTP_CALL = Pattern.compile("^(newCall|execute)\\s*\\(");
        private static final Pattern CLOSEABLE_HTTP_CALL = Pattern.compile("^execute\\s*\\(");
        private static final Pattern RABBIT_CALL = Pattern.compile("^(convertSendAndReceive(?:AsType)?)\\s*\\(");
        private static final Pattern REMOTE_INTERFACE_CALL = Pattern.compile("^([A-Za-z_$][\\w$]*)\\s*\\(");
        private static final Pattern WEB_CLIENT_BLOCK = Pattern.compile("\\.block\\s*\\(");
        private static final Set<String> OBJECT_METHODS = Set.of(
                "equals", "hashCode", "toString", "getClass", "wait", "notify", "notifyAll");

        public TransactionalRemoteCall() {
            super(INFO, FileKind.JAVA);
        }

        /** Scans one Java file: resolves active @Transactional methods first, then checks 1-hop direct remote/messaging calls in their bodies. */
        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<String> lines = ctx.file().codeLines();
            if (lines.isEmpty()) {
                return List.of();
            }
            String code = String.join("\n", lines);
            int[] lineStarts = lineStarts(lines);
            List<MethodInfo> methods = new ArrayList<>();
            // 解析注解与类/方法边界；只检查注释和字符串字面量已被清空后的代码视图。
            collectMethods(code, 0, code.length(), false, false, methods, lineStarts);
            if (methods.isEmpty()) {
                return List.of();
            }
            Map<String, Set<String>> receiverTypes = collectReceiverTypes(code, ctx);
            List<Finding> out = new ArrayList<>();
            for (MethodInfo method : methods) {
                Set<String> seen = new HashSet<>();
                String body = code.substring(method.bodyStart, method.bodyEnd);
                for (Map.Entry<String, Set<String>> entry : receiverTypes.entrySet()) {
                    String receiver = entry.getKey();
                    Pattern reference = Pattern.compile("(?<![\\w$])" + Pattern.quote(receiver) + "\\s*\\.\\s*");
                    Matcher matcher = reference.matcher(body);
                    while (matcher.find()) {
                        int absoluteStart = method.bodyStart + matcher.start();
                        int line = lineOf(lineStarts, absoluteStart);
                        String tail = statementTail(code, method.bodyStart + matcher.end(), method.bodyEnd);
                        for (String type : entry.getValue()) {
                            String call = classifyCall(type, tail, receiver);
                            if (call == null) {
                                continue;
                            }
                            String key = line + "|" + type + "|" + call;
                            if (!seen.add(key)) {
                                continue;
                            }
                            String scope = method.classLevel
                                    ? "class-level @Transactional method"
                                    : "@Transactional method";
                            out.add(finding(ctx, line,
                                    scope + " '" + method.name + "' calls " + call + " inside the transaction: the JDBC connection, row locks and pending "
                                            + "writes stay open across the network round trip (connection-pool exhaustion, transaction timeout, rollback/write skew after "
                                            + "the remote side already acted) — move the remote call outside the transaction boundary or run it after commit",
                                    Severity.P1));
                        }
                    }
                }
            }
            // 统一按行号/消息排序，保证同一文件内结果顺序稳定（不依赖接口集合遍历顺序）
            out.sort(Comparator.comparingInt(Finding::line).thenComparing(Finding::message));
            return out;
        }

        /** Maps receiver variable names to their declared types (fields, parameters, locals) for 1-hop call matching. */
        private static Map<String, Set<String>> collectReceiverTypes(String code, Rule.ScanContext ctx) {
            Map<String, Set<String>> types = new LinkedHashMap<>();
            Matcher declaration = REMOTE_TYPE_DECLARATION.matcher(code);
            while (declaration.find()) {
                types.computeIfAbsent(declaration.group(2), k -> new LinkedHashSet<>()).add(declaration.group(1));
            }
            Matcher variable = VAR_DECLARATION.matcher(code);
            while (variable.find()) {
                types.computeIfAbsent(variable.group(1), k -> new LinkedHashSet<>()).add(variable.group(2));
            }
            for (String interfaceName : ctx.facts().remoteClientInterfaces()) {
                Pattern interfaceDeclaration = Pattern.compile(
                        "(?<![\\w$])" + Pattern.quote(interfaceName) + "(?![\\w$])\\s+([A-Za-z_$][\\w$]*)\\s*(?=[=;,)\\n])");
                Matcher matcher = interfaceDeclaration.matcher(code);
                while (matcher.find()) {
                    types.computeIfAbsent(matcher.group(1), k -> new LinkedHashSet<>()).add("interface:" + interfaceName);
                }
            }
            return types;
        }

        /** Classifies a direct call in the method body by client type and returns a readable call name, or null. */
        private static String classifyCall(String type, String tail, String receiver) {
            if ("RestTemplate".equals(type)) {
                Matcher matcher = REST_TEMPLATE_CALL.matcher(tail);
                return matcher.find() ? receiver + "." + matcher.group(1) + "() (RestTemplate)" : null;
            }
            if ("RestClient".equals(type)) {
                Matcher matcher = REST_CLIENT_CALL.matcher(tail);
                return matcher.find() ? receiver + "." + matcher.group(1) + "() (RestClient)" : null;
            }
            if ("WebClient".equals(type)) {
                return WEB_CLIENT_BLOCK.matcher(tail).find() ? receiver + " ...block() (WebClient)" : null;
            }
            if ("HttpClient".equals(type)) {
                Matcher matcher = HTTP_CLIENT_CALL.matcher(tail);
                return matcher.find() ? receiver + ".send() (java.net.http.HttpClient)" : null;
            }
            if ("OkHttpClient".equals(type)) {
                Matcher matcher = OK_HTTP_CALL.matcher(tail);
                return matcher.find() ? receiver + "." + matcher.group(1) + "() (OkHttpClient)" : null;
            }
            if ("CloseableHttpClient".equals(type)) {
                Matcher matcher = CLOSEABLE_HTTP_CALL.matcher(tail);
                return matcher.find() ? receiver + ".execute() (CloseableHttpClient)" : null;
            }
            if ("KafkaTemplate".equals(type)) {
                if (tail.startsWith("send") && hasChainedGetAfterCall(tail, "send")) {
                    return receiver + ".send(...).get() (KafkaTemplate synchronous send)";
                }
                return null;
            }
            if ("RabbitTemplate".equals(type)) {
                Matcher matcher = RABBIT_CALL.matcher(tail);
                return matcher.find() ? receiver + "." + matcher.group(1) + "() (RabbitTemplate)" : null;
            }
            if (type.startsWith("interface:")) {
                String interfaceName = type.substring("interface:".length());
                Matcher matcher = REMOTE_INTERFACE_CALL.matcher(tail);
                if (matcher.find() && !OBJECT_METHODS.contains(matcher.group(1))) {
                    return receiver + "." + matcher.group(1) + "() (@" + interfaceName + " client)";
                }
            }
            return null;
        }

        /**
         * Returns true when tail starts with the method call and its matching closing parenthesis is followed by {@code .get(}
         * (KafkaTemplate.send(...).get(...)).
         */
        private static boolean hasChainedGetAfterCall(String tail, String method) {
            Pattern head = Pattern.compile("^" + Pattern.quote(method) + "\\s*\\(");
            Matcher matcher = head.matcher(tail);
            if (!matcher.find()) {
                return false;
            }
            int open = matcher.end() - 1;
            int depth = 0;
            int close = -1;
            for (int i = open; i < tail.length(); i++) {
                char c = tail.charAt(i);
                if (c == '(') {
                    depth++;
                } else if (c == ')') {
                    depth--;
                    if (depth == 0) {
                        close = i;
                        break;
                    }
                }
            }
            if (close < 0) {
                return false;
            }
            String after = tail.substring(close + 1).trim();
            return after.startsWith(".get(") || after.startsWith(".get (");
        }

        /** Extracts the statement tail from after the receiver up to the semicolon or the end of the method body. */
        private static String statementTail(String code, int start, int end) {
            int limit = Math.min(end, start + 4000);
            for (int i = start; i < limit; i++) {
                if (code.charAt(i) == ';') {
                    return code.substring(start, i);
                }
            }
            return code.substring(start, limit);
        }

        /**
         * Recursively parses type and method bodies: collects methods with effective method-level or class-level @Transactional,
         * excluding Propagation.NOT_SUPPORTED / NEVER. Comments and string literals are blanked before parsing, so brace
         * and parenthesis pairing is reliable.
         */
        private static void collectMethods(String code, int start, int end, boolean inType, boolean classActive,
                                           List<MethodInfo> out, int[] lineStarts) {
            int pos = start;
            while (pos < end) {
                List<AnnotationInfo> annotations = new ArrayList<>();
                pos = skipTriviaAndAnnotations(code, pos, end, annotations, lineStarts);
                if (pos >= end) {
                    break;
                }
                char c = code.charAt(pos);
                if (c == '}') {
                    break;
                }
                int parenDepth = 0;
                int headerEnd = -1;
                int openBrace = -1;
                boolean semicolon = false;
                for (int i = pos; i < end; i++) {
                    char ch = code.charAt(i);
                    if (ch == '(') {
                        parenDepth++;
                    } else if (ch == ')') {
                        parenDepth = Math.max(0, parenDepth - 1);
                    } else if (parenDepth == 0 && ch == '{') {
                        headerEnd = i;
                        openBrace = i;
                        break;
                    } else if (parenDepth == 0 && ch == ';') {
                        headerEnd = i;
                        semicolon = true;
                        break;
                    }
                }
                if (headerEnd < 0) {
                    break;
                }
                String header = code.substring(pos, headerEnd);
                Matcher typeMatcher = TYPE_DECLARATION.matcher(header);
                if (typeMatcher.find() && openBrace >= 0) {
                    int close = matchingBrace(code, openBrace, end);
                    TransactionalState own = transactionState(annotations);
                    // 嵌套类型只继承自身的类级注解，不能把外层类的 @Transactional 套到内部类方法上
                    collectMethods(code, openBrace + 1, close, true, own.active(), out, lineStarts);
                    pos = close + 1;
                    continue;
                }
                int firstParen = header.indexOf('(');
                int firstEquals = header.indexOf('=');
                boolean methodHeader = inType && firstParen >= 0 && openBrace >= 0
                        && (firstEquals < 0 || firstEquals > firstParen);
                if (methodHeader) {
                    String name = methodName(header, firstParen);
                    int close = matchingBrace(code, openBrace, end);
                    if (!name.isEmpty()) {
                        TransactionalState own = transactionState(annotations);
                        boolean active = own.present() ? own.active() : classActive;
                        if (active) {
                            out.add(new MethodInfo(name, openBrace + 1, close, !own.present()));
                        }
                    }
                    pos = close + 1;
                    continue;
                }
                if (openBrace >= 0) {
                    // 字段匿名类/数组初始化器或 static 块：跳过其花括号内容，不把内部文本误当方法声明
                    pos = matchingBrace(code, openBrace, end) + 1;
                } else {
                    pos = semicolon ? headerEnd + 1 : headerEnd;
                }
            }
        }

        /** Resolves @Transactional annotations: present=true when annotated; active=false when NOT_SUPPORTED/NEVER excludes it. */
        private static TransactionalState transactionState(List<AnnotationInfo> annotations) {
            boolean present = false;
            boolean active = false;
            for (AnnotationInfo annotation : annotations) {
                if (!"Transactional".equals(annotation.simpleName)) {
                    continue;
                }
                present = true;
                boolean disabled = DISABLED_PROPAGATION.matcher(annotation.args).find();
                active = active || !disabled;
            }
            return new TransactionalState(present, active);
        }

        /** Extracts the method name backwards from the first header parenthesis (skipping whitespace, generics and return types). */
        private static String methodName(String header, int firstParen) {
            int i = firstParen - 1;
            while (i >= 0 && Character.isWhitespace(header.charAt(i))) {
                i--;
            }
            int end = i + 1;
            while (i >= 0 && Character.isJavaIdentifierPart(header.charAt(i))) {
                i--;
            }
            return header.substring(i + 1, end);
        }

        /** Skips whitespace and annotations while collecting every annotation (used to find @Transactional right before a declaration). */
        private static int skipTriviaAndAnnotations(String code, int pos, int end, List<AnnotationInfo> annotations, int[] lineStarts) {
            while (pos < end) {
                char c = code.charAt(pos);
                if (Character.isWhitespace(c)) {
                    pos++;
                    continue;
                }
                if (c != '@') {
                    break;
                }
                int atStart = pos;
                pos++;
                int nameStart = pos;
                while (pos < end && (Character.isJavaIdentifierPart(code.charAt(pos)) || code.charAt(pos) == '.')) {
                    pos++;
                }
                String rawName = code.substring(nameStart, pos).replaceAll("\\s+", "");
                String simple = rawName.substring(rawName.lastIndexOf('.') + 1);
                int afterName = pos;
                while (afterName < end && Character.isWhitespace(code.charAt(afterName))) {
                    afterName++;
                }
                String args = "";
                if (afterName < end && code.charAt(afterName) == '(') {
                    int depth = 0;
                    int i = afterName;
                    for (; i < end; i++) {
                        char ch = code.charAt(i);
                        if (ch == '(') {
                            depth++;
                        } else if (ch == ')') {
                            depth--;
                            if (depth == 0) {
                                break;
                            }
                        }
                    }
                    args = code.substring(afterName + 1, Math.min(i, end));
                    pos = Math.min(i + 1, end);
                }
                annotations.add(new AnnotationInfo(simple, args, atStart));
            }
            return pos;
        }

        /** Finds the matching closing brace from an opening brace; returns end-1 when unbalanced so scanning continues. */
        private static int matchingBrace(String code, int open, int end) {
            int depth = 0;
            for (int i = open; i < end; i++) {
                char c = code.charAt(i);
                if (c == '{') {
                    depth++;
                } else if (c == '}') {
                    depth--;
                    if (depth == 0) {
                        return i;
                    }
                }
            }
            return end - 1;
        }

        /** Computes the starting offset of each line in the joined code string, mapping matches back to 1-based line numbers. */
        private static int[] lineStarts(List<String> lines) {
            int[] starts = new int[lines.size()];
            int offset = 0;
            for (int i = 0; i < lines.size(); i++) {
                starts[i] = offset;
                offset += lines.get(i).length() + 1;
            }
            return starts;
        }

        /** Binary-searches the 1-based line number for a character offset. */
        private static int lineOf(int[] lineStarts, int index) {
            int low = 0;
            int high = lineStarts.length - 1;
            while (low <= high) {
                int mid = (low + high) >>> 1;
                if (lineStarts[mid] <= index) {
                    low = mid + 1;
                } else {
                    high = mid - 1;
                }
            }
            return high + 1;
        }

        /** One parsed annotation: simple name, raw argument text inside parentheses, and start offset. */
        private record AnnotationInfo(String simpleName, String args, int start) {
        }

        /** @Transactional state: present means the annotation exists; active means it is not excluded by NOT_SUPPORTED/NEVER. */
        private record TransactionalState(boolean present, boolean active) {
        }

        /** One transactional method to inspect: name, method-body character range (half-open), and whether it comes from a class-level annotation. */
        private record MethodInfo(String name, int bodyStart, int bodyEnd, boolean classLevel) {
        }
    }

    public static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new TransactionalRemoteCall());
        return rules;
    }
}
