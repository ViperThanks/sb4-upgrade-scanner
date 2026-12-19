package io.quietstack.sb4.rules.jdk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractJavaLineRule;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.Rule;

/**
 * Behaviour that changes without a compile error: reflection into JDK internals, CLDR locale data, the UTF-8
 * default charset, deprecated URL constructors, the removed Nashorn engine and legacy date formatting.
 */
public final class RuntimeShiftRules {
    private RuntimeShiftRules() {
    }

    /** JDK-006. */
    public static final class ReflectionIntoJdkInternals extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile(
                "\\.setAccessible\\s*\\(\\s*true\\s*\\)|\\.trySetAccessible\\s*\\(|\\bClass\\.forName\\s*\\(");
        static final Pattern INTERNAL_CLASS_LITERAL = Pattern.compile("Class\\.forName\\s*\\(\\s*\"\\s*(sun\\.|com\\.sun\\.|jdk\\.internal\\.)");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-006", "reflection-jdk-internals",
                "setAccessible(true) without --add-opens (InaccessibleObjectException since JDK 17, JEP 403) or Class.forName on sun.*/com.sun.* classes",
                Severity.P1, 0.5,
                "Open the exact package in every launch file: --add-opens java.base/java.lang=ALL-UNNAMED (and --add-exports for internal classes), or "
                        + "replace the reflection with a supported API. Class.forName(\"sun.*\") is not fixed by flags — move to the public API.",
                null, JdkRuleSupport.JEP_403);

        public ReflectionIntoJdkInternals() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String raw = ctx.rawLine(lineNumber);
            if (matcher.group().trim().startsWith("Class.forName")) {
                Matcher internal = INTERNAL_CLASS_LITERAL.matcher(raw);
                if (!internal.find()) {
                    return null;
                }
                return "Class.forName(\"" + internal.group(1) + "…\") loads a JDK-internal class that strong encapsulation hides (JEP 261/403): "
                        + "ClassNotFoundException or IllegalAccessError on JDK 17+ — use the supported API the library documents";
            }
            if (JdkRuleSupport.projectHasAddOpens(ctx.project())) {
                return null;
            }
            return matcher.group().replaceAll("\\s+", "") + " on a JDK-internal member throws InaccessibleObjectException since JDK 17 (JEP 403: --illegal-access=permit is gone) — "
                    + "add --add-opens <module>/<package>=ALL-UNNAMED to every launch file; none of the Dockerfiles, scripts or manifests carries --add-opens";
        }
    }

    /** JDK-007. */
    public static final class DefaultLocaleFormatting extends AbstractRule {
        static final Pattern SIMPLE_DATE_FORMAT = Pattern.compile("\\bnew\\s+(?:java\\.text\\.)?SimpleDateFormat\\s*\\(");
        static final Pattern DATE_FACTORY = Pattern.compile("\\bDateFormat\\.(getDateTimeInstance|getDateInstance|getTimeInstance|getInstance)\\s*\\(");
        static final Pattern CHINA_LOCALE = Pattern.compile("\\bLocale\\.(CHINA|CHINESE|PRC|SIMPLIFIED_CHINESE|TAIWAN|getDefault)\\b");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-007", "cldr-locale-shift",
                "SimpleDateFormat / DateFormat.get*Instance with the implicit default or a zh_CN locale (CLDR is the default locale data since JDK 9, JEP 252)",
                Severity.P1, 0.3,
                "For machine-readable output pass Locale.ROOT (SimpleDateFormat(pattern, Locale.ROOT), DateTimeFormatter.ofPattern(pattern, Locale.ROOT)); "
                        + "for zh_CN UI text pin the symbols explicitly (DateTimeFormatterBuilder.withLocale + DecimalFormatSymbols) and re-golden the expected strings, "
                        + "because JDK 8's JRE locale data and JDK 9+'s CLDR render AM/PM, weekday and month names differently.",
                null, JdkRuleSupport.JEP_252);

        public DefaultLocaleFormatting() {
            super(INFO, io.quietstack.sb4.source.FileKind.JAVA);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = ctx.file().codeLines();
            for (int i = 0; i < lines.size(); i++) {
                String code = lines.get(i);
                Matcher format = SIMPLE_DATE_FORMAT.matcher(code);
                while (format.find()) {
                    List<String> args = JdkRuleSupport.splitArguments(JdkRuleSupport.insideParentheses(code, format.end() - 1));
                    if (args.size() <= 1) {
                        out.add(finding(ctx, i + 1,
                                "new SimpleDateFormat with the implicit default locale: since JDK 9 the default locale data is CLDR (JEP 252), so AM/PM markers, "
                                        + "weekday and month names for the default (zh_CN) locale differ from the JDK 8 JRE data — pass Locale.ROOT for machine formats or use "
                                        + "DateTimeFormatter.ofPattern(pattern, Locale.ROOT)", Severity.P1));
                    } else if (isChinaLocale(args.get(args.size() - 1))) {
                        out.add(finding(ctx, i + 1,
                                "new SimpleDateFormat with " + args.get(args.size() - 1).trim() + ": CLDR (default since JDK 9, JEP 252) renders zh_CN differently "
                                        + "from the JDK 8 JRE data (上午/下午 vs AM/PM, 星期一 vs 周一, week starting Monday) — pin the symbols with an explicit DateTimeFormatter",
                                Severity.P1));
                    }
                }
                Matcher factory = DATE_FACTORY.matcher(code);
                while (factory.find()) {
                    List<String> args = JdkRuleSupport.splitArguments(JdkRuleSupport.insideParentheses(code, factory.end() - 1));
                    if (args.size() >= 2 && !isChinaLocale(args.get(args.size() - 1))) {
                        continue;
                    }
                    String how = args.isEmpty() ? "no locale argument" : args.size() == 1 ? "a style but no locale" : args.get(args.size() - 1).trim();
                    out.add(finding(ctx, i + 1,
                            "DateFormat." + factory.group(1) + "() with " + how + ": the result follows the default locale data, which is CLDR since JDK 9 (JEP 252) — "
                                    + "zh_CN date/time strings change between JDK 8 and 21/25; pass Locale.ROOT (or the target locale) and verify the output", Severity.P1));
                }
            }
            return out;
        }

        static boolean isChinaLocale(String argument) {
            return CHINA_LOCALE.matcher(argument).find();
        }
    }

    /** JDK-008. */
    public static final class DefaultCharsetIo extends AbstractRule {
        static final Pattern GET_BYTES = Pattern.compile("\\.getBytes\\s*\\(\\s*\\)");
        static final Pattern NEW_STRING = Pattern.compile("\\bnew\\s+String\\s*\\(");
        static final Pattern FILE_READER = Pattern.compile("\\bnew\\s+FileReader\\s*\\(");
        static final Pattern FILE_WRITER = Pattern.compile("\\bnew\\s+FileWriter\\s*\\(");
        static final Pattern STREAM_READER_WRITER = Pattern.compile("\\bnew\\s+(InputStreamReader|OutputStreamWriter)\\s*\\(");
        static final Pattern DEFAULT_CHARSET = Pattern.compile("\\bCharset\\.defaultCharset\\s*\\(\\s*\\)");
        /** Argument names that are char[]/CharSequence/String rather than byte[] in practice. */
        static final Pattern TEXT_LIKE = Pattern.compile("(?i)(\\bchar|chars|builder|\\bsb\\b|\\bstring\\b|\\bstr\\b|\\btext\\b|\\bseq\\b|tostring|tochararray|substring|\\btrim\\b|format|join|concat|"
                + "valueof|newline|separator|message|\\bmsg\\b|label|title|\\bname\\b|\\bpath\\b|\\burl\\b|\\buri\\b|\\bid\\b|\\bkey\\b|sql|html|xml|json)");
        static final Pattern BOOLEAN_LIKE = Pattern.compile("(?i)\\b(true|false|append\\w*|\\w*append)\\b");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-008", "default-charset-utf8",
                "Charset-dependent I/O without an explicit charset (JEP 400: the default charset is UTF-8 since JDK 18, the platform encoding before)",
                Severity.P1, 0.2,
                "Pass the charset the protocol or file format requires: new String(bytes, StandardCharsets.UTF_8), String.getBytes(StandardCharsets.UTF_8), "
                        + "new FileReader(file, charset), new FileWriter(file, charset), new InputStreamReader(in, charset). On JDK 8–17 the default followed LANG/LC_ALL "
                        + "(GBK, ANSI, ...), so files written before the upgrade decode differently afterwards.",
                null, JdkRuleSupport.JEP_400);

        public DefaultCharsetIo() {
            super(INFO, io.quietstack.sb4.source.FileKind.JAVA);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = ctx.file().codeLines();
            for (int i = 0; i < lines.size(); i++) {
                String code = lines.get(i);
                Matcher bytes = GET_BYTES.matcher(code);
                while (bytes.find()) {
                    // string literals are blanked on code lines: only a raw-line empty argument list is the no-charset overload
                    String rawArguments = JdkRuleSupport.insideParentheses(ctx.rawLine(i + 1), code.indexOf('(', bytes.start()));
                    if (rawArguments != null && rawArguments.isBlank()) {
                        out.add(finding(ctx, i + 1,
                                "getBytes() without a charset used the platform encoding on JDK 8–17 and UTF-8 since JDK 18 (JEP 400): on a GBK/ISO-8859-1 host the bytes change — "
                                        + "pass StandardCharsets.UTF_8 or the charset the protocol requires", Severity.P1));
                    }
                }
                Matcher string = NEW_STRING.matcher(code);
                while (string.find()) {
                    List<String> args = JdkRuleSupport.splitArguments(JdkRuleSupport.insideParentheses(code, string.end() - 1));
                    if (args.size() != 1) {
                        continue;
                    }
                    String argument = args.get(0).trim();
                    if (argument.isEmpty() || TEXT_LIKE.matcher(argument).find()) {
                        continue;
                    }
                    out.add(finding(ctx, i + 1,
                            "new String(" + argument + ") decodes with the default charset: UTF-8 since JDK 18 (JEP 400) but the platform encoding before, so byte[] produced "
                                    + "elsewhere (GBK, ISO-8859-1) turn into mojibake after the upgrade — use new String(bytes, StandardCharsets.UTF_8)", Severity.P1));
                }
                Matcher reader = FILE_READER.matcher(code);
                while (reader.find()) {
                    if (JdkRuleSupport.splitArguments(JdkRuleSupport.insideParentheses(code, reader.end() - 1)).size() <= 1) {
                        out.add(finding(ctx, i + 1,
                                "new FileReader(file) decodes with the default charset (UTF-8 since JDK 18, JEP 400; platform encoding before) — use new FileReader(file, charset)",
                                Severity.P1));
                    }
                }
                Matcher writer = FILE_WRITER.matcher(code);
                while (writer.find()) {
                    List<String> args = JdkRuleSupport.splitArguments(JdkRuleSupport.insideParentheses(code, writer.end() - 1));
                    boolean charsetGiven = args.size() >= 2 && !BOOLEAN_LIKE.matcher(args.get(1).trim()).matches();
                    if (!charsetGiven) {
                        out.add(finding(ctx, i + 1,
                                "new FileWriter(...) encodes with the default charset (UTF-8 since JDK 18, JEP 400; platform encoding before) — use new FileWriter(file, charset) "
                                        + "(the (file, append) overload still uses the default charset)", Severity.P1));
                    }
                }
                Matcher stream = STREAM_READER_WRITER.matcher(code);
                while (stream.find()) {
                    if (JdkRuleSupport.splitArguments(JdkRuleSupport.insideParentheses(code, stream.end() - 1)).size() <= 1) {
                        out.add(finding(ctx, i + 1,
                                "new " + stream.group(1) + "(in/out) uses the default charset (UTF-8 since JDK 18, JEP 400; platform encoding before) — pass the charset the "
                                        + "peer expects, e.g. new InputStreamReader(in, StandardCharsets.UTF_8)", Severity.P1));
                    }
                }
                Matcher defaultCharset = DEFAULT_CHARSET.matcher(code);
                while (defaultCharset.find()) {
                    out.add(finding(ctx, i + 1,
                            "Charset.defaultCharset() is always UTF-8 since JDK 18 (JEP 400) regardless of LANG/LC_ALL, while JDK 8–17 returned the platform encoding — "
                                    + "code that branches on it takes a different path after the upgrade; compare against the explicit charset instead", Severity.P1));
                }
            }
            return out;
        }
    }

    /** JDK-014. */
    public static final class UrlConstructor extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\bnew\\s+(?:java\\.net\\.)?URL\\s*\\(");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-014", "url-constructor-deprecated",
                "new URL(String) constructors are deprecated since JDK 20 (checked MalformedURLException, DNS in equals/hashCode)",
                Severity.P1, 0.1,
                "Use URI.create(spec).toURL() (IllegalArgumentException on a bad spec instead of a checked exception) or new URI(...).toURL() when the spec is user input; "
                        + "compare URLs via URI, not URL.equals.",
                null, JdkRuleSupport.URL_JAVADOC);

        public UrlConstructor() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "new URL(...) is deprecated since JDK 20: the String constructors throw the checked MalformedURLException and URL equality performs DNS lookups — "
                    + "use URI.create(spec).toURL()";
        }
    }

    /** JDK-015. */
    public static final class NashornEngine extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\bjdk\\.nashorn\\.[\\w.]+|\\b(?:getEngineByName|getEngineByExtension|getEngineByMimeType)\\s*\\(");
        static final Pattern JS_ENGINE_LITERAL = Pattern.compile("\"\\s*(nashorn|javascript|ecmascript|js|nashorn\\.js)\\s*\"", Pattern.CASE_INSENSITIVE);
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-015", "nashorn-removed",
                "Nashorn usage: jdk.nashorn.* imports or ScriptEngineManager.getEngineByName(\"nashorn\"/\"javascript\") (removed in JDK 15, JEP 372)",
                Severity.P1, 1.0,
                "Add GraalJS (org.graalvm.js:js, polyglot) and the org.graalvm.js:js-scriptengine adapter if the scripts stay, or port the logic to Java. "
                        + "On JDK 15+ getEngineByName returns null and the NPE surfaces at the first script call in production.",
                null, JdkRuleSupport.JEP_372);

        public NashornEngine() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String token = matcher.group();
            if (token.startsWith("jdk.nashorn.")) {
                return token + " — Nashorn left the JDK in 15 (JEP 372): the jdk.nashorn.* packages are gone and the class fails to load (NoClassDefFoundError) — "
                        + "run scripts on GraalJS (org.graalvm.js:js) or port them to Java";
            }
            Matcher literal = JS_ENGINE_LITERAL.matcher(ctx.rawLine(lineNumber));
            if (!literal.find()) {
                return null;
            }
            return "ScriptEngineManager." + token.replaceAll("\\s+", "") + " with \"" + literal.group(1) + "\" returns null on JDK 15+ (JEP 372 removed Nashorn): "
                    + "the NullPointerException surfaces at the first eval in production — add GraalJS (org.graalvm.js:js + js-scriptengine) or port the script to Java";
        }
    }

    /** JDK-018. */
    public static final class LegacyDateFormatting extends AbstractRule {
        static final Pattern NEW_DATE = Pattern.compile("\\bnew\\s+(?:java\\.util\\.)?Date\\s*\\(");
        static final Pattern STATIC_FORMATTER = Pattern.compile("\\bstatic\\s+(?:final\\s+)?(?:java\\.text\\.)?(SimpleDateFormat|DateFormat)\\b");
        static final Pattern BEAN_FIELD_FORMATTER = Pattern.compile("^\\s*(?:private|protected|public)\\s+(?:final\\s+)?(?:java\\.text\\.)?(SimpleDateFormat|DateFormat)\\s+\\w+\\s*[=;]");
        static final Pattern SPRING_TYPE = Pattern.compile("@(Service|Component|RestController|Controller|Repository|Configuration|ControllerAdvice|RestControllerAdvice)\\b");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-018", "legacy-date-formatting",
                "java.util.Date and shared SimpleDateFormat fields (mutable, not thread-safe, default time zone; tzdb/CLDR data differ from JDK 8)",
                Severity.P2, 0.3,
                "Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); "
                        + "keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.",
                null, "https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html");

        public LegacyDateFormatting() {
            super(INFO, io.quietstack.sb4.source.FileKind.JAVA);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = ctx.file().codeLines();
            boolean springManaged = false;
            for (String code : lines) {
                if (SPRING_TYPE.matcher(code).find()) {
                    springManaged = true;
                    break;
                }
            }
            Set<Integer> reportedDates = new HashSet<>();
            for (int i = 0; i < lines.size(); i++) {
                String code = lines.get(i);
                if (NEW_DATE.matcher(code).find() && reportedDates.add(i + 1)) {
                    out.add(finding(ctx, i + 1,
                            "java.util.Date is mutable and bound to the default time zone: its accessors and toString() depend on the platform zone, and JDK 9+ ships newer "
                                    + "tzdb/CLDR data than JDK 8 — use Instant (machine timestamps) or LocalDateTime/ZonedDateTime (java.time)", Severity.P2));
                }
                Matcher staticFormatter = STATIC_FORMATTER.matcher(code);
                if (staticFormatter.find()) {
                    out.add(finding(ctx, i + 1,
                            "static " + staticFormatter.group(1) + " is shared by every thread; the class is not synchronized, so concurrent format() calls corrupt the output — "
                                    + "DateTimeFormatter is immutable, or keep a ThreadLocal<SimpleDateFormat>", Severity.P2));
                }
                Matcher field = BEAN_FIELD_FORMATTER.matcher(code);
                if (springManaged && field.find() && !staticFormatter.find()) {
                    out.add(finding(ctx, i + 1,
                            field.group(1) + " held in a singleton bean field: Spring creates one instance, so concurrent requests format through the same "
                                    + "non-thread-safe object — use DateTimeFormatter or a ThreadLocal", Severity.P2));
                }
            }
            return out;
        }
    }

    static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new ReflectionIntoJdkInternals());
        rules.add(new DefaultLocaleFormatting());
        rules.add(new DefaultCharsetIo());
        rules.add(new UrlConstructor());
        rules.add(new NashornEngine());
        rules.add(new LegacyDateFormatting());
        return rules;
    }
}
