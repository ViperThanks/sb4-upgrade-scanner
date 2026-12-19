package io.quietstack.sb4.model;

/**
 * Rule categories. Each category maps to a remediation wave (see {@link #wave()}) in the
 * executive summary: 0 prep, 1 Boot 3.5 latest + JDK 17/21 baseline, 2 Boot 4 + Jackson 3, 3 Security 7,
 * 4 Java 25 + virtual threads.
 */
public enum Category {
    STARTERS("starters", "Starters & packaging", 2),
    JACKSON("jackson", "Jackson 3", 2),
    SECURITY("security", "Spring Security 7", 3),
    TESTING("testing", "Testing", 2),
    PERSISTENCE("persistence", "Hibernate 7 / JPA", 1),
    JAKARTA("jakarta", "Jakarta EE 11", 1),
    JDK("jdk", "JDK 8 → 21/25 runtime", 1),
    PROPERTIES("properties", "Configuration properties", 1),
    VIRTUAL_THREADS("virtual-threads", "Virtual threads & Java 25", 4),
    FRAMEWORK("framework", "Framework 7 & toolchain", 0);

    private final String id;
    private final String title;
    private final int wave;

    Category(String id, String title, int wave) {
        this.id = id;
        this.title = title;
        this.wave = wave;
    }

    /** Stable identifier used in JSON and HTML output. */
    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public int wave() {
        return wave;
    }

    public static Category fromId(String id) {
        for (Category category : values()) {
            if (category.id.equals(id)) {
                return category;
            }
        }
        throw new IllegalArgumentException("Unknown category id: " + id);
    }
}
