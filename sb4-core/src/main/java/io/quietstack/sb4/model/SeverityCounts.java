package io.quietstack.sb4.model;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;

/** Count of findings per severity. */
public final class SeverityCounts {
    private final Map<Severity, Integer> counts;

    public SeverityCounts(Collection<Finding> findings) {
        Map<Severity, Integer> mutable = new EnumMap<>(Severity.class);
        for (Severity severity : Severity.values()) {
            mutable.put(severity, 0);
        }
        for (Finding finding : findings) {
            mutable.merge(finding.severity(), 1, Integer::sum);
        }
        this.counts = Map.copyOf(mutable);
    }

    public int get(Severity severity) {
        return counts.getOrDefault(severity, 0);
    }

    public int total() {
        int total = 0;
        for (int value : counts.values()) {
            total += value;
        }
        return total;
    }

    @Override
    public String toString() {
        return "P0=" + get(Severity.P0) + " P1=" + get(Severity.P1) + " P2=" + get(Severity.P2);
    }
}
