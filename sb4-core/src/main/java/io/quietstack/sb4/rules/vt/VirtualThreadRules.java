package io.quietstack.sb4.rules.vt;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.inventory.ConfigEntry;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractConfigRule;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.Facts;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.source.FileKind;

/**
 * Virtual-thread rules, written for the post-JEP 491 reality: on JDK 24+ {@code synchronized} no longer pins
 * the carrier thread, so the remaining risks are resource bottlenecks (the connection pool), ThreadLocal
 * footprint multiplied by unbounded threads, and platform-thread pools kept for I/O work.
 */
public final class VirtualThreadRules {
    private VirtualThreadRules() {
    }

    static final String VT_KEY = "spring.threads.virtual.enabled";
    static final String MAX_POOL_KEY = "spring.datasource.hikari.maximum-pool-size";
    static final String SUSPENSION_KEY = "spring.datasource.hikari.allow-pool-suspension";
    static final String JEP_491 = "https://openjdk.org/jeps/491";
    static final String JEP_506 = "https://openjdk.org/jeps/506";

    static RuleInfo meta(String id, String name, String title, Severity severity, double hours, String remediation, String reference) {
        return new RuleInfo(id, name, title, Category.VIRTUAL_THREADS, severity, hours, remediation, null, reference);
    }

    static Severity whenVirtualThreads(Rule.ScanContext ctx) {
        return ctx.facts().virtualThreadsEnabled() ? Severity.P1 : Severity.P2;
    }

    /** SB4-028. */
    public static final class HikariPoolSize extends AbstractConfigRule {
        static final int LOW_POOL_THRESHOLD = 10;
        static final RuleInfo INFO = meta("SB4-028", "vt-hikari-pool-size",
                "spring.threads.virtual.enabled=true with a default or tiny HikariCP maximum-pool-size (connection pool exhaustion)",
                Severity.P1, 0.5,
                "Size the pool deliberately: spring.datasource.hikari.maximum-pool-size to the database capacity, tune connection-timeout, and bulkhead database-bound work (spring.task.execution.simple.concurrency-limit or a Semaphore). JDK 24+ removed carrier pinning, so the pool is now the first bottleneck.",
                JEP_491);

        public HikariPoolSize() {
            super(INFO);
        }

        @Override
        protected void onEntry(ConfigEntry entry, Rule.ScanContext ctx, List<Finding> out) {
            boolean virtual = ctx.facts().virtualThreadsEnabled();
            if (entry.key().equals(VT_KEY) && entry.isTrue() && ctx.facts().usesJdbc() && ctx.facts().hikariMaximumPoolSize() == null) {
                out.add(finding(ctx, entry.line(),
                        "Virtual threads enabled but no " + MAX_POOL_KEY + ": HikariCP defaults to 10 connections, so unbounded virtual threads queue on the pool and hit connection-timeout under load",
                        Severity.P1));
            } else if (entry.key().equals(MAX_POOL_KEY) && virtual) {
                Integer size = entry.asInt();
                if (size != null && size <= LOW_POOL_THRESHOLD) {
                    out.add(finding(ctx, entry.line(),
                            "maximum-pool-size=" + size + " with virtual threads enabled: the pool is the bottleneck; size it to database capacity and bulkhead database-bound work",
                            Severity.P1));
                }
            }
        }
    }

    /** SB4-029. */
    public static final class SynchronizedBlocking extends AbstractRule {
        static final Pattern SYNC_BLOCK = Pattern.compile("\\bsynchronized\\s*\\(");
        static final Pattern SYNC_MODIFIER = Pattern.compile("\\bsynchronized\\b(?=\\s+[\\w<>\\[\\]])");
        static final Pattern BLOCKING = Pattern.compile(
                "\\b(getConnection|prepareStatement|prepareCall|createStatement|executeQuery|executeUpdate|executeBatch|executeLargeBatch|executeLargeUpdate"
                        + "|send|exchange|postForEntity|postForObject|getForObject|getForEntity|retrieve|put|take|poll|await|awaitTermination|sleep|wait|join"
                        + "|read|readLine|readAllBytes|accept|connect|lock|lockInterruptibly|tryLock|acquire|subscribe|block|blockingGet)\\s*\\(");
        static final RuleInfo INFO = meta("SB4-029", "vt-synchronized-blocking",
                "synchronized block or method containing blocking calls (carrier pinning on JDK 21–23; serialized virtual threads everywhere)",
                Severity.P2, 0.5,
                "Replace the monitor with ReentrantLock/tryLock or shrink the critical section to the in-memory part. On JDK 24+ (JEP 491) synchronized no longer pins, but the lock still serializes virtual threads; run tests with -Djdk.tracePinnedThreads=full on JDK 21–23.",
                JEP_491);

        public SynchronizedBlocking() {
            super(INFO, FileKind.JAVA, FileKind.YAML, FileKind.PROPERTIES);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            if (ctx.file().kind() == FileKind.JAVA) {
                return scanJava(ctx);
            }
            List<Finding> out = new ArrayList<>();
            for (ConfigEntry entry : ctx.facts().configEntriesFor(ctx.file().relativePath())) {
                if (entry.key().equals(SUSPENSION_KEY) && entry.isTrue()) {
                    out.add(finding(ctx, entry.line(),
                            "allow-pool-suspension=true: with HikariCP < 5 the synchronized borrow path pinned carriers on JDK 21–23; Boot 4 ships HikariCP 6 (ReentrantLock), so drop the flag unless you measured a gain",
                            whenVirtualThreads(ctx)));
                }
            }
            return out;
        }

        private List<Finding> scanJava(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = ctx.file().codeLines();
            for (int i = 0; i < lines.size(); i++) {
                String code = lines.get(i);
                boolean method = false;
                int keywordIndex = -1;
                Matcher block = SYNC_BLOCK.matcher(code);
                if (block.find()) {
                    keywordIndex = block.start();
                } else {
                    Matcher modifier = SYNC_MODIFIER.matcher(code);
                    if (modifier.find()) {
                        method = true;
                        keywordIndex = modifier.start();
                    }
                }
                if (keywordIndex < 0) {
                    continue;
                }
                int[] body = locateBody(lines, i, keywordIndex);
                if (body == null) {
                    continue;
                }
                List<String> hits = new ArrayList<>();
                for (int lineIndex = body[0]; lineIndex <= body[1]; lineIndex++) {
                    Matcher blocking = BLOCKING.matcher(lines.get(lineIndex));
                    while (blocking.find()) {
                        hits.add(blocking.group(1) + "()@" + (lineIndex + 1));
                    }
                }
                if (hits.isEmpty()) {
                    continue;
                }
                out.add(finding(ctx, i + 1,
                        (method ? "synchronized method" : "synchronized block") + " contains blocking call(s) "
                                + String.join(", ", hits)
                                + ": JDK 21–23 pin the carrier thread here; on JDK 24+ (JEP 491) the monitor still serializes virtual threads — prefer ReentrantLock or shrink the critical section",
                        whenVirtualThreads(ctx)));
            }
            return out;
        }

        /** Returns [startLine, endLine] (inclusive, 0-based) of the lock body, or null when no brace is found nearby. */
        static int[] locateBody(List<String> lines, int keywordLine, int keywordIndex) {
            int lineIndex = keywordLine;
            int searchFrom = keywordIndex;
            int depth = 0;
            boolean opened = false;
            int limit = Math.min(lines.size(), keywordLine + 2000);
            for (; lineIndex < limit; lineIndex++) {
                String line = lines.get(lineIndex);
                for (int p = lineIndex == keywordLine ? searchFrom : 0; p < line.length(); p++) {
                    char c = line.charAt(p);
                    if (c == '{') {
                        depth++;
                        opened = true;
                    } else if (c == '}') {
                        depth--;
                    }
                }
                if (opened && depth <= 0) {
                    return new int[] {keywordLine, lineIndex};
                }
                if (!opened && lineIndex > keywordLine + 3) {
                    return null;
                }
            }
            return opened ? new int[] {keywordLine, limit - 1} : null;
        }
    }

    /** SB4-030. */
    public static final class ThreadLocalFootprint extends AbstractRule {
        static final Pattern TL_DECLARATION = Pattern.compile("\\b(Inheritable)?ThreadLocal\\s*<[^>]*>\\s+(\\w+)\\s*[=;]");
        static final Pattern TL_RAW = Pattern.compile("\\b(Inheritable)?ThreadLocal\\b");
        static final Pattern STRATEGY_CALL = Pattern.compile("\\bsetStrategyName\\s*\\(");
        static final Pattern STATIC_FORMATTER = Pattern.compile("\\bstatic\\s+(?:final\\s+)?(SimpleDateFormat|DecimalFormat|NumberFormat|MessageFormat)\\b");
        static final Pattern MDC_PUT = Pattern.compile("\\bMDC\\.put\\s*\\(");
        static final Pattern MDC_CLEANUP = Pattern.compile("MDC\\.(?:clear|remove|putCloseable)\\s*\\(|TaskDecorator|ContextSnapshot|MDCContextMap");
        static final RuleInfo INFO = meta("SB4-030", "vt-threadlocal-footprint",
                "ThreadLocal / MDC / static formatter usage that multiplies memory or leaks context under virtual threads",
                Severity.P2, 0.5,
                "Remove ThreadLocal state in finally blocks (or use ScopedValue on Java 25, JEP 506), propagate MDC with a TaskDecorator/ContextSnapshot, replace static SimpleDateFormats with DateTimeFormatter, and avoid MODE_INHERITABLETHREADLOCAL with pooled executors.",
                JEP_506);

        public ThreadLocalFootprint() {
            super(INFO, FileKind.JAVA);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<String> lines = ctx.file().codeLines();
            List<String> rawLines = ctx.file().lines();
            Severity severity = whenVirtualThreads(ctx);
            List<Finding> out = new ArrayList<>();
            Map<String, Integer> declarationLines = new LinkedHashMap<>();
            Set<String> setNames = new HashSet<>();
            Set<String> removedNames = new HashSet<>();
            List<Integer> strategyLines = new ArrayList<>();
            List<Integer> formatterLines = new ArrayList<>();
            List<Integer> mdcLines = new ArrayList<>();
            boolean mdcCleanup = false;
            for (int i = 0; i < lines.size(); i++) {
                String code = lines.get(i);
                Matcher declaration = TL_DECLARATION.matcher(code);
                while (declaration.find()) {
                    declarationLines.put(declaration.group(2), i + 1);
                }
                if (STRATEGY_CALL.matcher(code).find() && rawLines.get(i).contains("MODE_INHERITABLETHREADLOCAL")) {
                    strategyLines.add(i + 1);
                }
                if (STATIC_FORMATTER.matcher(code).find()) {
                    formatterLines.add(i + 1);
                }
                if (MDC_PUT.matcher(code).find()) {
                    mdcLines.add(i + 1);
                }
                if (MDC_CLEANUP.matcher(code).find()) {
                    mdcCleanup = true;
                }
            }
            for (String name : declarationLines.keySet()) {
                Pattern setPattern = Pattern.compile("\\b" + Pattern.quote(name) + "\\s*\\.\\s*set\\s*\\(");
                Pattern removePattern = Pattern.compile("\\b" + Pattern.quote(name) + "\\s*\\.\\s*remove\\s*\\(");
                for (String code : lines) {
                    if (setPattern.matcher(code).find()) {
                        setNames.add(name);
                    }
                    if (removePattern.matcher(code).find()) {
                        removedNames.add(name);
                    }
                }
            }
            for (String name : setNames) {
                if (removedNames.contains(name)) {
                    continue;
                }
                out.add(finding(ctx, declarationLines.get(name),
                        "ThreadLocal '" + name + "' is written but never removed: every virtual thread materialises its own copy (memory amplification) and pooled executors inherit stale values — remove it in finally or use ScopedValue",
                        severity));
            }
            for (int line : strategyLines) {
                out.add(finding(ctx, line,
                        "MODE_INHERITABLETHREADLOCAL inherits the security context into every child thread (and every virtual thread); replace with a TaskDecorator/ContextSnapshot",
                        severity));
            }
            for (int line : formatterLines) {
                out.add(finding(ctx, line,
                        "Shared static SimpleDateFormat/DecimalFormat is not thread-safe; with virtual threads the per-thread-instance fix becomes a memory cost — use DateTimeFormatter (immutable)",
                        severity));
            }
            if (!mdcLines.isEmpty() && !mdcCleanup) {
                for (int line : mdcLines) {
                    out.add(finding(ctx, line,
                            "MDC.put without MDC.clear/remove or a TaskDecorator: trace ids leak or vanish across virtual and pooled threads — clean up in finally or propagate with a decorator",
                            severity));
                }
            }
            return out;
        }
    }

    /** SB4-031. */
    public static final class FixedThreadPool extends AbstractRule {
        static final Pattern PLATFORM_POOL = Pattern.compile(
                "Executors\\.new(?:FixedThreadPool|CachedThreadPool|SingleThreadExecutor|WorkStealingPool|SingleThreadScheduledExecutor)\\s*\\("
                        + "|new\\s+ThreadPoolTaskExecutor\\s*\\(|new\\s+ThreadPoolTaskScheduler\\s*\\(");
        static final RuleInfo INFO = meta("SB4-031", "vt-fixed-thread-pool",
                "Platform-thread pool used for I/O-bound work while virtual threads are (or will be) enabled",
                Severity.P2, 0.5,
                "For I/O-bound tasks use Executors.newVirtualThreadPerTaskExecutor() or set spring.task.execution.simple.concurrency-limit; keep platform pools only for CPU-bound work and document why.",
                "https://docs.spring.io/spring-boot/how-to/concurrency.html");

        public FixedThreadPool() {
            super(INFO, FileKind.JAVA, FileKind.YAML, FileKind.PROPERTIES);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            if (ctx.file().kind() == FileKind.JAVA) {
                List<String> lines = ctx.file().codeLines();
                for (int i = 0; i < lines.size(); i++) {
                    Matcher matcher = PLATFORM_POOL.matcher(lines.get(i));
                    while (matcher.find()) {
                        out.add(finding(ctx, i + 1,
                                "Platform-thread executor (" + matcher.group().replaceAll("\\s+", "") + "): I/O-bound tasks here bypass virtual threads and cap concurrency at the pool size",
                                Severity.P2));
                    }
                }
                return out;
            }
            if (!ctx.facts().virtualThreadsEnabled()) {
                return out;
            }
            for (ConfigEntry entry : ctx.facts().configEntriesFor(ctx.file().relativePath())) {
                if (Facts.PLATFORM_POOL_PROPERTIES.contains(entry.key())) {
                    out.add(finding(ctx, entry.line(),
                            entry.key() + " is ignored when virtual threads are enabled; use spring.task.execution.simple.concurrency-limit (or ...scheduling.simple.concurrency-limit) to bound concurrency",
                            Severity.P2));
                }
            }
            return out;
        }
    }

    public static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new HikariPoolSize());
        rules.add(new SynchronizedBlocking());
        rules.add(new ThreadLocalFootprint());
        rules.add(new FixedThreadPool());
        return rules;
    }
}
