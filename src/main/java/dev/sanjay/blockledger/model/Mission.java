package dev.sanjay.blockledger.model;

import java.util.List;

public record Mission(String id, Scope scope, String title, String icon, String description,
                      String rewardTitle, String secretHint, List<Rule> rules) {
    public enum Scope { WORLD, DAILY, SESSION }

    public boolean secret() { return secretHint != null; }
    public boolean complete(Counters.Snapshot snapshot) {
        return rules.stream().allMatch(rule -> rule.progress(snapshot) == rule.target());
    }

    public record Rule(String family, List<String> entries, boolean distinct, long target) {
        public long progress(Counters.Snapshot snapshot) {
            var counters = entries.isEmpty()
                ? snapshot.values().entrySet().stream()
                    .filter(entry -> entry.getKey().startsWith(family + "/"))
                    .mapToLong(java.util.Map.Entry::getValue)
                : entries.stream().mapToLong(entry -> snapshot.get(Counters.key(family, entry)));
            return Math.min(target, distinct ? counters.filter(value -> value > 0).count() : counters.sum());
        }
    }
}