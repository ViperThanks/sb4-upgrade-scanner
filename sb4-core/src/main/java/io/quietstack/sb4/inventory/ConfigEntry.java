package io.quietstack.sb4.inventory;

/** A flattened configuration key from a YAML or properties file. */
public record ConfigEntry(String file, String key, String value, int line) {
    public boolean isTrue() {
        return value != null && value.trim().equalsIgnoreCase("true");
    }

    public Integer asInt() {
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
