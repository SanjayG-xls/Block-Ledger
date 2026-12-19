package dev.sanjay.blockledger.model;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class RepairTest {
    private static final String MINED = "minecraft:mined";

    @Test void suppliedFixtureCoversSparseJoinQueriesAndAbsoluteUpdates() throws Exception {
        JsonObject fixture;
        try (var input = Files.newBufferedReader(Path.of("BlockLedger-Repair", "test-cases.json"))) {
            fixture = JsonParser.parseReader(input).getAsJsonObject();
        }
        var ids = fixture.getAsJsonArray("blockCatalog").asList().stream().map(row -> row.getAsString()).toList();
        var absolute = new HashMap<String, Long>();
        fixture.getAsJsonObject("minedSparse").entrySet().forEach(e ->
            absolute.put(Counters.key(MINED, e.getKey()), e.getValue().getAsLong()));
        var world = new Counters.Snapshot(absolute);
        assertEquals(304, world.sum(MINED));
        assertEquals(12, filtered(ids, world, "", 0, 0, true).size());
        assertEquals(9, filtered(ids, world, "", 1, 0, true).size());
        assertEquals(3, filtered(ids, world, "", 2, 0, true).size());
        assertEquals(List.of("minecraft:stone"), filtered(ids, world, "", 1, 100, true));
        assertEquals(5, filtered(ids, world, "ore", 0, 0, true).size());
        assertEquals(List.of("minecraft:emerald_ore"), filtered(ids, world, "ore", 2, 0, true));
        assertEquals(12, filtered(ids, Counters.EMPTY, "", 0, 0, false).size());
        assertEquals(0, filtered(ids, Counters.EMPTY, "", 2, 0, false).size());
        assertEquals(12, filtered(ids, Counters.EMPTY, "", 2, 0, true).size());
        var session = Counters.EMPTY;
        for (var update : fixture.getAsJsonArray("updatesAfterInitialSnapshot")) {
            var step = update.getAsJsonObject();
            step.getAsJsonObject("changedMined").entrySet().forEach(e ->
                absolute.put(Counters.key(MINED, e.getKey()), e.getValue().getAsLong()));
            var next = new Counters.Snapshot(absolute);
            session = Counters.advance(world, next, session);
            world = next;
            String stone = Counters.key(MINED, "minecraft:stone");
            assertEquals(step.get("expectedStoneWorld").getAsLong(), world.get(stone));
            assertEquals(step.get("expectedStoneSession").getAsLong(), session.get(stone));
            assertEquals(step.get("expectedWorldTotal").getAsLong(), world.sum(MINED));
        }
        for (var mob : fixture.getAsJsonObject("mobs").entrySet()) {
            var counters = mob.getValue().getAsJsonObject();
            var kills = counters.get("killed").getAsLong();
            var deaths = counters.get("killed_by").getAsLong();
            assertTrue(CollectionFilter.mobs(0, true, true, kills, deaths));
            assertEquals(kills > 0, CollectionFilter.mobs(1, true, true, kills, deaths));
            assertEquals(deaths > 0, CollectionFilter.mobs(3, true, true, kills, deaths));
        }
        assertTrue(CollectionFilter.mobs(3, true, true, 0, 1));
        assertFalse(CollectionFilter.mobs(3, true, true, 1, 0));
        assertFalse(CollectionFilter.mobs(2, false, true, 0, 0));
    }

    @Test void legacyProfileDefaultsToAllWithoutLosingFavorites(@TempDir Path directory) throws Exception {
        Path profileFile = directory.resolve("legacy.json");
        Files.writeString(profileFile, "{\"version\":1,\"zeros\":false,\"favorites\":[\"minecraft:mined/minecraft:stone\"]}");
        var store = new ProfileStore(profileFile);
        Profile profile = store.load();
        assertEquals("All", profile.defaultBlockFilter);
        assertEquals(Set.of("minecraft:mined/minecraft:stone"), profile.favorites);
        profile.defaultBlockFilter = "Not mined";
        store.save(profile);
        assertEquals("Not mined", store.load().defaultBlockFilter);
    }

    private static List<String> filtered(List<String> ids, Counters.Snapshot world, String query,
                                         int filter, int minimum, boolean known) {
        return ids.stream().filter(id -> CollectionFilter.matches(query, id, id))
            .filter(id -> CollectionFilter.mined(filter, known, true, world.get(Counters.key(MINED, id)), minimum))
            .toList();
    }
}