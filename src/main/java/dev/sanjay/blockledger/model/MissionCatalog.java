package dev.sanjay.blockledger.model;

import com.google.gson.*;
import java.io.Reader;
import java.util.*;
import java.util.function.Consumer;

public final class MissionCatalog {
    private MissionCatalog() {}

    public interface Registry {
        boolean icon(String id);
        boolean family(String id);
        boolean entry(String family, String id);
    }

    public static List<Mission> read(Reader reader, Registry registry, Consumer<String> report) {
        var catalog = JsonParser.parseReader(reader).getAsJsonObject();
        if (catalog.get("schemaVersion").getAsInt() != 1 || catalog.get("dailySlots").getAsInt() != 3)
            throw new IllegalArgumentException("Unsupported mission catalog");
        var missions = new ArrayList<Mission>();
        var ids = new HashSet<String>();
        for (var element : catalog.getAsJsonArray("missions")) {
            String id = "<unknown>";
            try {
                var row = element.getAsJsonObject();
                id = row.get("id").getAsString();
                String icon = row.get("icon").getAsString();
                if (!id.matches("[a-z0-9_]+") || ids.contains(id) || !registry.icon(icon))
                    throw new IllegalArgumentException("Invalid ID, duplicate ID or unknown icon " + icon);
                var rules = new ArrayList<Mission.Rule>();
                for (var raw : row.getAsJsonArray("allOf")) {
                    var rule = raw.getAsJsonObject();
                    String family = rule.get("stat").getAsString();
                    String operation = rule.get("operation").getAsString();
                    long target = rule.get("target").getAsBigDecimal().longValueExact();
                    if (!registry.family(family) || target <= 0
                        || !(operation.equals("sum") || operation.equals("distinct")))
                        throw new IllegalArgumentException("Invalid rule " + rule);
                    var entries = new LinkedHashSet<String>();
                    var selectors = rule.get("entries");
                    if (selectors.isJsonArray()) {
                        for (var key : selectors.getAsJsonArray()) {
                            String entry = key.getAsString();
                            if (!registry.entry(family, entry) || !entries.add(entry))
                                throw new IllegalArgumentException("Invalid or duplicate entry " + entry);
                        }
                        if (entries.isEmpty()) throw new IllegalArgumentException("Empty selector");
                    } else if (!selectors.getAsString().equals("*")) {
                        throw new IllegalArgumentException("Invalid wildcard");
                    }
                    rules.add(new Mission.Rule(family, List.copyOf(entries), operation.equals("distinct"), target));
                }
                if (rules.isEmpty()) throw new IllegalArgumentException("No objectives");
                missions.add(new Mission(id, Mission.Scope.valueOf(row.get("scope").getAsString().toUpperCase(Locale.ROOT)),
                    row.get("title").getAsString(), icon, row.get("description").getAsString(),
                    row.get("rewardTitle").getAsString(), row.has("secretHint") ? row.get("secretHint").getAsString() : null,
                    List.copyOf(rules)));
                ids.add(id);
            } catch (RuntimeException invalid) {
                report.accept(id + ": " + invalid.getMessage());
            }
        }
        return List.copyOf(missions);
    }
}