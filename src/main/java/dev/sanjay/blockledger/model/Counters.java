package dev.sanjay.blockledger.model;

import java.util.HashMap;
import java.util.Map;

public final class Counters {
    private Counters() {}

    public static String key(String family, String entry) {
        return family + "/" + entry;
    }

    public record Snapshot(Map<String, Long> values) {
        public Snapshot { values = Map.copyOf(values); }
        public long get(String key) { return values.getOrDefault(key, 0L); }
        public long sum(String family) {
            String prefix = family + "/";
            return values.entrySet().stream().filter(e -> e.getKey().startsWith(prefix))
                .mapToLong(Map.Entry::getValue).sum();
        }
    }

    public static Snapshot advance(Snapshot previous, Snapshot current, Snapshot accrued) {
        Map<String, Long> result = new HashMap<>(accrued.values());
        current.values().forEach((key, value) -> {
            long increase = value - previous.get(key);
            if (increase > 0) result.merge(key, increase, Long::sum);
        });
        return new Snapshot(result);
    }

    public static final Snapshot EMPTY = new Snapshot(Map.of());
}