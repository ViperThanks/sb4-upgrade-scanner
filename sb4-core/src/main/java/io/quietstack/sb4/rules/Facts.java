package io.quietstack.sb4.rules;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Version-sensitive facts behind the rules. Spring Boot 4.0 → 4.x minors keep moving property names and
 * packages; everything that can drift lives here with a {@link #VERIFIED_ON} date so the CLI can print it
 * and reviewers can re-verify against the target Boot / Rewrite BOM before an audit.
 */
public final class Facts {
    /** Date on which the tables below were last checked (Boot 4 migration notes; JVM flags on OpenJDK 25). */
    public static final String VERIFIED_ON = "2026-12-19";

    /**
     * A JVM flag that no longer exists on JDK 21/25.
     *
     * @param removedIn    release that dropped it, with the JEP when there is one
     * @param replacement  what to use instead ("none" when the flag should simply be deleted)
     * @param fatal        true when the JVM refuses to start ({@code Unrecognized VM option}); false when the JVM
     *                    starts but only prints a warning and silently changes behaviour
     */
    public record JvmFlag(String removedIn, String replacement, boolean fatal) {
    }

    /**
     * HotSpot flags that JDK 8 launch scripts still carry. {@code fatal} was verified by starting
     * {@code java -XX:<flag> -version} on OpenJDK 25; the GC logging flags map to {@code -Xlog} (JEP 158),
     * the CMS family went away with JEP 363 and PermGen with JEP 122.
     */
    public static final Map<String, JvmFlag> REMOVED_JVM_FLAGS = jvmFlags(
            "UseConcMarkSweepGC", "JDK 14 (JEP 363)", "-XX:+UseG1GC (default) or -XX:+UseZGC", true,
            "UseParNewGC", "JDK 14 (JEP 363)", "none (G1, ZGC and Parallel need no ParNew flag)", true,
            "CMSParallelRemarkEnabled", "JDK 14 (JEP 363)", "-XX:+UseG1GC (default) or -XX:+UseZGC", true,
            "CMSInitiatingOccupancyFraction", "JDK 14 (JEP 363)", "-XX:InitiatingHeapOccupancyPercent (G1)", true,
            "UseCMSCompactAtFullCollection", "JDK 14 (JEP 363)", "-XX:+UseG1GC (default) or -XX:+UseZGC", true,
            "CMSFullGCsBeforeCompaction", "JDK 14 (JEP 363)", "-XX:+UseG1GC (default) or -XX:+UseZGC", true,
            "UseCMSInitiatingOccupancyOnly", "JDK 14 (JEP 363)", "-XX:+UseG1GC (default) or -XX:+UseZGC", true,
            "PermSize", "JDK 8 (JEP 122)", "-XX:MaxMetaspaceSize", true,
            "MaxPermSize", "JDK 8 (JEP 122)", "-XX:MaxMetaspaceSize", true,
            "UseAdaptivePermGenSizePolicy", "JDK 8 (JEP 122)", "-XX:MaxMetaspaceSize", true,
            "AggressiveOpts", "JDK 11", "none (its optimisations became defaults)", true,
            "TraceClassLoading", "JDK 9 (JEP 158)", "-Xlog:class+load=info", true,
            "TraceClassUnloading", "JDK 9 (JEP 158)", "-Xlog:class+unload=info", true,
            "TraceClassInitialization", "JDK 9 (JEP 158)", "-Xlog:class+init=info", true,
            "PrintGCDetails", "JDK 9 (JEP 158)", "-Xlog:gc*:file=gc.log:time,uptime,level,tags", false,
            "PrintGC", "JDK 9 (JEP 158)", "-Xlog:gc", false,
            "PrintGCDateStamps", "JDK 9 (JEP 158)", "-Xlog:gc* with the time decorator", true,
            "PrintGCTimeStamps", "JDK 9 (JEP 158)", "-Xlog:gc* with the uptime decorator", true,
            "PrintGCCause", "JDK 9 (JEP 158)", "-Xlog:gc* (the cause is part of the unified log line)", true,
            "PrintGCTaskTimeStamps", "JDK 9 (JEP 158)", "-Xlog:gc* (task timestamps are included)", true,
            "PrintHeapAtGC", "JDK 9 (JEP 158)", "-Xlog:gc+heap=trace", true,
            "PrintGCApplicationStoppedTime", "JDK 9 (JEP 158)", "-Xlog:safepoint", true,
            "PrintTLAB", "JDK 9 (JEP 158)", "-Xlog:gc+tlab=trace", true,
            "PrintReferenceGC", "JDK 9 (JEP 158)", "-Xlog:gc+ref*=debug", true,
            "PrintSafepointStatistics", "JDK 9 (JEP 158)", "-Xlog:safepoint=debug", true,
            "UseSplitVerifier", "JDK 13", "none (the split verifier is gone)", true,
            "UseBiasedLocking", "JDK 18 (JEP 374)", "none (biased locking is disabled since JDK 15)", true,
            "UseCompressedStrings", "JDK 9", "-XX:+CompactStrings (default since JDK 9)", true,
            "UseFastAccessorMethods", "JDK 9", "none (JIT and method handles cover it)", true);

    /** Boot 3.x property → Boot 4 replacement; an empty replacement means the property was removed. */
    public static final Map<String, String> MOVED_PROPERTIES = ordered(
            "spring.mvc.static-path-pattern", "spring.web.resources.static-path-pattern",
            "spring.mvc.locale", "spring.web.locale",
            "spring.mvc.locale-resolver", "spring.web.locale-resolver",
            "server.max-http-header-size", "server.max-http-request-header-size",
            "spring.mvc.pathmatch.matching-strategy", "",
            "spring.mvc.converters.preferred-json-mapper", "",
            "server.tomcat.max-http-form-post-size", "",
            "server.tomcat.max-swallow-size", "");

    /** Property prefixes that moved wholesale (Boot 3 → Boot 4). */
    public static final Map<String, String> MOVED_PROPERTY_PREFIXES = ordered(
            "spring.resources.", "spring.web.resources.");

    /** Hibernate / JPA properties that no longer exist or no longer have an effect. */
    public static final Set<String> DEPRECATED_JPA_PROPERTIES = Set.of(
            "spring.jpa.properties.hibernate.dialect",
            "spring.jpa.properties.hibernate.id.new_generator_mappings",
            "spring.jpa.properties.hibernate.transaction.jta_platform",
            "spring.jpa.hibernate.use-new-id-generator-mappings");

    /** Boot 3 auto-configuration package prefix → Boot 4 module package prefix. */
    public static final Map<String, String> AUTOCONFIGURE_PACKAGE_MOVES = ordered(
            "org.springframework.boot.autoconfigure.jdbc.", "org.springframework.boot.jdbc.autoconfigure.",
            "org.springframework.boot.autoconfigure.orm.jpa.", "org.springframework.boot.jpa.autoconfigure.",
            "org.springframework.boot.autoconfigure.data.jpa.", "org.springframework.boot.data.jpa.autoconfigure.",
            "org.springframework.boot.autoconfigure.flyway.", "org.springframework.boot.flyway.autoconfigure.",
            "org.springframework.boot.autoconfigure.liquibase.", "org.springframework.boot.liquibase.autoconfigure.",
            "org.springframework.boot.autoconfigure.security.", "org.springframework.boot.security.autoconfigure.",
            "org.springframework.boot.autoconfigure.web.client.", "org.springframework.boot.restclient.autoconfigure.",
            "org.springframework.boot.autoconfigure.web.servlet.", "org.springframework.boot.webmvc.autoconfigure.",
            "org.springframework.boot.autoconfigure.web.reactive.", "org.springframework.boot.webflux.autoconfigure.",
            "org.springframework.boot.autoconfigure.jackson.", "org.springframework.boot.jackson.autoconfigure.",
            "org.springframework.boot.autoconfigure.amqp.", "org.springframework.boot.amqp.autoconfigure.",
            "org.springframework.boot.autoconfigure.kafka.", "org.springframework.boot.kafka.autoconfigure.",
            "org.springframework.boot.autoconfigure.mail.", "org.springframework.boot.mail.autoconfigure.",
            "org.springframework.boot.autoconfigure.data.redis.", "org.springframework.boot.data.redis.autoconfigure.",
            "org.springframework.boot.autoconfigure.data.mongodb.", "org.springframework.boot.data.mongodb.autoconfigure.");

    /** Actuator packages that moved into the dedicated health / micrometer modules. */
    public static final Map<String, String> ACTUATOR_PACKAGE_MOVES = ordered(
            "org.springframework.boot.actuate.health.", "org.springframework.boot.health.contributor.",
            "org.springframework.boot.actuate.metrics.", "org.springframework.boot.micrometer.metrics.");

    /** Jackson 2 packages that no longer exist in Jackson 3 (the annotation package is unchanged and not listed). */
    public static final Map<String, String> JACKSON_PACKAGE_MOVES = ordered(
            "com.fasterxml.jackson.databind.", "tools.jackson.databind.",
            "com.fasterxml.jackson.core.", "tools.jackson.core.",
            "com.fasterxml.jackson.dataformat.", "tools.jackson.dataformat.",
            "com.fasterxml.jackson.module.", "tools.jackson.module.",
            "com.fasterxml.jackson.jaxrs.", "tools.jackson.jaxrs.",
            "com.fasterxml.jackson.datatype.jsr310.", "");

    /** Java EE {@code javax.*} packages that are Jakarta EE in Boot 3+ and have no Jakarta EE 11 successor. */
    public static final List<String> JAVAX_EE_PREFIXES = List.of(
            "javax.servlet.", "javax.validation.", "javax.persistence.", "javax.xml.bind.", "javax.transaction.",
            "javax.ejb.", "javax.jms.", "javax.mail.", "javax.ws.rs.", "javax.json.", "javax.enterprise.",
            "javax.annotation.PostConstruct", "javax.annotation.PreDestroy", "javax.annotation.Resource",
            "javax.annotation.ManagedBean", "javax.annotation.Priority", "javax.annotation.Generated",
            "javax.inject.");

    /** Configuration keys Spring Boot ignores when virtual threads are enabled. */
    public static final Set<String> PLATFORM_POOL_PROPERTIES = Set.of(
            "spring.task.execution.pool.size",
            "spring.task.execution.pool.queue-capacity",
            "spring.task.execution.pool.max-size",
            "spring.task.execution.pool.keep-alive",
            "spring.task.execution.pool.allow-core-thread-timeout",
            "spring.task.scheduling.pool.size",
            "spring.task.scheduling.pool.keep-alive",
            "spring.task.scheduling.thread-name-prefix");

    /** Property key controlling Jackson property ordering (Jackson 3 default: true). */
    public static final String SORT_PROPERTIES_KEY = "spring.jackson.mapper.sort-properties-alphabetically";

    private Facts() {
    }

    /** Moved or removed Boot 4 property for a key, or null when the key is still valid. */
    public static String movedProperty(String key) {
        if (MOVED_PROPERTIES.containsKey(key)) {
            return MOVED_PROPERTIES.get(key);
        }
        for (Map.Entry<String, String> prefix : MOVED_PROPERTY_PREFIXES.entrySet()) {
            if (key.startsWith(prefix.getKey())) {
                return prefix.getValue() + key.substring(prefix.getKey().length());
            }
        }
        return null;
    }

    private static Map<String, String> ordered(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return java.util.Collections.unmodifiableMap(map);
    }

    private static Map<String, JvmFlag> jvmFlags(Object... quadruples) {
        Map<String, JvmFlag> map = new LinkedHashMap<>();
        for (int i = 0; i + 3 < quadruples.length; i += 4) {
            map.put((String) quadruples[i], new JvmFlag((String) quadruples[i + 1], (String) quadruples[i + 2], (Boolean) quadruples[i + 3]));
        }
        return java.util.Collections.unmodifiableMap(map);
    }

    /** Human-readable dump of every table (used by {@code sb4scan facts} and the README). */
    public static String markdown() {
        StringBuilder sb = new StringBuilder();
        sb.append("# Spring Boot 4 facts table\n\nVerified on: ").append(VERIFIED_ON).append('\n');
        sb.append("\n## Moved / removed properties\n\n| Boot 3.x key | Boot 4 replacement |\n|---|---|\n");
        for (Map.Entry<String, String> e : MOVED_PROPERTIES.entrySet()) {
            sb.append("| `").append(e.getKey()).append("` | ")
                    .append(e.getValue().isEmpty() ? "_removed_" : "`" + e.getValue() + "`").append(" |\n");
        }
        for (Map.Entry<String, String> e : MOVED_PROPERTY_PREFIXES.entrySet()) {
            sb.append("| `").append(e.getKey()).append("*` | `").append(e.getValue()).append("*` |\n");
        }
        sb.append("\n## Deprecated JPA / Hibernate properties\n\n");
        for (String key : DEPRECATED_JPA_PROPERTIES) {
            sb.append("- `").append(key).append("`\n");
        }
        sb.append("\n## Auto-configuration package moves\n\n| Boot 3 package | Boot 4 package |\n|---|---|\n");
        for (Map.Entry<String, String> e : AUTOCONFIGURE_PACKAGE_MOVES.entrySet()) {
            sb.append("| `").append(e.getKey()).append("` | `").append(e.getValue()).append("` |\n");
        }
        sb.append("\n## Actuator package moves\n\n| Boot 3 package | Boot 4 package |\n|---|---|\n");
        for (Map.Entry<String, String> e : ACTUATOR_PACKAGE_MOVES.entrySet()) {
            sb.append("| `").append(e.getKey()).append("` | `").append(e.getValue()).append("` |\n");
        }
        sb.append("\n## Jackson 2 → 3 package moves\n\n| Jackson 2 package | Jackson 3 package |\n|---|---|\n");
        for (Map.Entry<String, String> e : JACKSON_PACKAGE_MOVES.entrySet()) {
            sb.append("| `").append(e.getKey()).append("` | ")
                    .append(e.getValue().isEmpty() ? "_no counterpart_" : "`" + e.getValue() + "`").append(" |\n");
        }
        sb.append("\n## javax.* remnants without a Jakarta EE 11 successor\n\n");
        for (String prefix : JAVAX_EE_PREFIXES) {
            sb.append("- `").append(prefix).append("`\n");
        }
        sb.append("\n## JVM flags removed before JDK 21 (verified on OpenJDK 25)\n\n");
        sb.append("| Flag | Removed in | JDK 21/25 behaviour | Use instead |\n|---|---|---|---|\n");
        for (Map.Entry<String, JvmFlag> e : REMOVED_JVM_FLAGS.entrySet()) {
            JvmFlag flag = e.getValue();
            sb.append("| `-XX:").append(e.getKey()).append("` | ").append(flag.removedIn())
                    .append(" | ").append(flag.fatal() ? "refuses to start (Unrecognized VM option)" : "starts with a warning, behaviour changes silently")
                    .append(" | ").append(flag.replacement()).append(" |\n");
        }
        return sb.toString();
    }
}
