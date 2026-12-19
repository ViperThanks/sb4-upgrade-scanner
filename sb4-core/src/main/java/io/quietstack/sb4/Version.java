package io.quietstack.sb4;

/** Tool identity. Keep in sync with the Maven version (asserted by a test in sb4-core). */
public final class Version {
    public static final String TOOL_NAME = "sb4-upgrade-scanner";
    public static final String VERSION = "0.3.0";
    public static final String SCHEMA = "sb4-scan/v1";

    private Version() {
    }

    public static String toolVersion() {
        return TOOL_NAME + " " + VERSION;
    }
}
