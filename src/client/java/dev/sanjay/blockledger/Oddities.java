package dev.sanjay.blockledger;

import dev.sanjay.blockledger.model.Counters;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import static dev.sanjay.blockledger.StatCatalog.key;

final class Oddities {
    record Card(String id, String title, String icon, String line, List<String> sources) {
        Component heading() { return Component.translatableWithFallback("oddity.blockledger." + id, title); }
    }

    static List<Card> cards(StatCatalog catalog, Counters.Snapshot values) {
        var cards = new ArrayList<Card>();
        String stone = key("mined", "stone"), deepslate = key("mined", "deepslate");
        String diamond = key("mined", "diamond_ore"), deepDiamond = key("mined", "deepslate_diamond_ore");
        long stones = values.get(stone) + values.get(deepslate);
        if (stones > 0 && values.get(diamond) == 0 && values.get(deepDiamond) == 0)
            add(cards, "stone", "The Stone Industry Thanks You", "stone",
                "%,d blocks. Still on the stone payroll.".formatted(stones), stone, deepslate, diamond, deepDiamond);

        var picks = ranked(catalog, values, row -> row.family().equals("minecraft:broken") && row.pickaxe());
        if (!picks.isEmpty())
            cards.add(new Card("pickaxes", "Pickaxe Graveyard", "iron_pickaxe",
                "%,d worn out. Leading model: %s.".formatted(total(picks, values), picks.getFirst().name().getString()),
                picks.stream().map(StatCatalog.Row::key).toList()));

        String chest = key("custom", "open_chest"), time = key("custom", "play_time");
        if (values.get(chest) > 0) {
            String rate = values.get(time) == 0 ? "—" : "%,.1f".formatted(values.get(chest) * 72000.0 / values.get(time));
            add(cards, "chest", "Chest Amnesia", "chest", rate + " opens/hour. Maybe it's in the next one.", chest, time);
        }

        String fall = key("custom", "fall_one_cm");
        if (values.get(fall) > 0)
            add(cards, "fall", "Pocket Staircase", "ladder",
                "Equivalent to %,d three-metre floors.".formatted(values.get(fall) / 300), fall);

        String talks = key("custom", "talked_to_villager"), trades = key("custom", "traded_with_villager");
        if (values.get(talks) + values.get(trades) > 0)
            add(cards, "villager", "Unpaid Intern", "emerald",
                "%,d chats, %,d trades. The interview process continues.".formatted(values.get(talks), values.get(trades)),
                talks, trades);

        String table = key("crafted", "crafting_table");
        if (values.get(table) > 1)
            add(cards, "tables", "Emergency Workbenches", "crafting_table",
                "%,d spare workbenches. Very prepared.".formatted(values.get(table) - 1), table);

        String jump = key("custom", "jump");
        if (values.get(jump) > 0)
            add(cards, "jumps", "Spacebar Mileage", "rabbit_foot",
                "%,d jumps. The floor has been very patient.".formatted(values.get(jump)), jump);

        if (values.get(stone) >= 1728)
            add(cards, "shipping", "Shulker Shipping Co.", "shulker_box",
                "%,d full box equivalents of stone. 27 stacks of 64 per box.".formatted(values.get(stone) / 1728), stone);

        var logs = ranked(catalog, values, row -> row.family().equals("minecraft:mined") && row.group().equals("Wood"));
        if (!logs.isEmpty())
            cards.add(new Card("logs", "Local Branch Manager", "oak_log",
                "%,d logs. Leading branch: %s.".formatted(total(logs, values), logs.getFirst().name().getString()),
                logs.stream().map(StatCatalog.Row::key).toList()));

        String bed = key("custom", "sleep_in_straw_bed");
        if (values.get(bed) > 0)
            add(cards, "bed", "One Night Only", "straw_bed",
                "%,d straw bed sleeps. Check-out is mandatory.".formatted(values.get(bed)), bed);

        String bread = key("crafted", "bread");
        if (values.get(bread) > 0)
            add(cards, "bread", "Complimentary Bread", "bread",
                "%,d full stacks and %d loose loaves.".formatted(values.get(bread) / 64, values.get(bread) % 64), bread);

        var wanted = ranked(catalog, values, row -> row.family().equals("minecraft:killed_by"));
        if (!wanted.isEmpty()) {
            var leader = wanted.getFirst();
            add(cards, "wanted", "Most Wanted", "skeleton_skull",
                "%s has your number. %,d defeats.".formatted(leader.name().getString(), values.get(leader.key())), leader.key());
        }
        FreezeOddities.append(cards, values);
        return List.copyOf(cards);
    }

    static List<StatCatalog.Row> ranked(StatCatalog catalog, Counters.Snapshot values, Predicate<StatCatalog.Row> filter) {
        return catalog.rows().stream().filter(filter).filter(row -> values.get(row.key()) > 0)
            .sorted(Comparator.<StatCatalog.Row>comparingLong(row -> values.get(row.key())).reversed()
                .thenComparing(StatCatalog.Row::id)).toList();
    }

    private static long total(List<StatCatalog.Row> rows, Counters.Snapshot values) {
        return rows.stream().mapToLong(row -> values.get(row.key())).sum();
    }

    private static void add(List<Card> cards, String id, String title, String icon, String line, String... sources) {
        cards.add(new Card(id, title, "minecraft:" + icon, line, List.of(sources)));
    }
}