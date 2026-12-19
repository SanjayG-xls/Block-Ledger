package dev.sanjay.blockledger.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LedgerTest {
    private static final String STONE = "minecraft:mined/minecraft:stone";
    private static final String DIRT = "minecraft:mined/minecraft:dirt";
    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);

    private final List<String> errors = new ArrayList<>();

    private List<Mission> catalog() {
        var stream = Objects.requireNonNull(getClass().getResourceAsStream("/assets/blockledger/missions.json"));
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return MissionCatalog.read(reader, new MissionCatalog.Registry() {
                @Override public boolean icon(String id) { return id.matches("minecraft:[a-z_]+"); }
                @Override public boolean family(String id) {
                    return Set.of("minecraft:mined", "minecraft:crafted", "minecraft:broken", "minecraft:custom",
                        "minecraft:killed", "minecraft:picked_up", "minecraft:dropped", "minecraft:used").contains(id);
                }
                @Override public boolean entry(String family, String id) { return icon(id); }
            }, errors::add);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static Counters.Snapshot stone(long count) { return new Counters.Snapshot(Map.of(STONE, count)); }
    private static Mission mission(List<Mission> missions, String id) {
        return missions.stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
    }

    @Test void absoluteUpdatesAreIdempotentAndResetsRebase() {
        var initial = stone(800);
        var mined = stone(812);
        var session = Counters.advance(initial, mined, Counters.EMPTY);
        assertEquals(812, mined.get(STONE));
        assertEquals(12, session.get(STONE));
        assertEquals(session, Counters.advance(mined, mined, session));
        var merged = new Counters.Snapshot(Map.of(STONE, 812L, DIRT, 1L));
        assertEquals(12, Counters.advance(mined, merged, session).get(STONE));
        session = Counters.advance(merged, stone(2), session);
        assertEquals(12, session.get(STONE));
        assertEquals(15, Counters.advance(stone(2), stone(5), session).get(STONE));
    }

    @Test void catalogHasUniqueIdsAndCorrectPools() {
        var missions = catalog();
        assertEquals(List.of(), errors);
        assertEquals(61, missions.size());
        assertEquals(61, missions.stream().map(Mission::id).distinct().count());
        assertEquals(12, missions.stream().filter(m -> m.scope() == Mission.Scope.DAILY).count());
        assertEquals(6, missions.stream().filter(m -> m.scope() == Mission.Scope.SESSION).count());
        assertEquals(11, missions.stream().filter(Mission::secret).count());
        assertTrue(missions.stream().filter(Mission::secret).allMatch(m -> !m.secretHint().isBlank()));
    }

    @Test void deepFreezeObjectivesUseVanillaAndLocalSources() {
        var missions = catalog();
        assertEquals(25, missions.stream().filter(m -> m.id().startsWith("freeze_")).count());
        var coldWar = mission(missions, "freeze_war");
        assertFalse(coldWar.complete(new Counters.Snapshot(Map.of("minecraft:killed/minecraft:frostbite", 50L))));
        assertTrue(coldWar.complete(new Counters.Snapshot(Map.of("minecraft:killed/minecraft:frostbite", 25L,
            "minecraft:killed/minecraft:stray", 25L))));
        var expedition = mission(missions, "freeze_explorer");
        assertFalse(expedition.complete(Counters.EMPTY));
        assertTrue(expedition.complete(new Counters.Snapshot(Map.of("minecraft:custom/minecraft:ledger_ice_cm", 500000L))));
    }

    @Test void everyDiamondObjectiveMustPass() {
        var vision = mission(catalog(), "double_vision");
        String diamond = "minecraft:mined/minecraft:diamond_ore";
        String deep = "minecraft:mined/minecraft:deepslate_diamond_ore";
        var partial = new Counters.Snapshot(Map.of(diamond, 100L));
        assertFalse(vision.complete(partial));
        assertEquals(1, vision.rules().getFirst().progress(partial));
        assertEquals(0, vision.rules().getLast().progress(partial));
        assertTrue(vision.complete(new Counters.Snapshot(Map.of(diamond, 1L, deep, 1L))));
    }

    @Test void dailyDistinctUsesPerCounterDeltasAndRollsOver(@TempDir Path directory) throws IOException {
        var missions = catalog();
        var store = new ProfileStore(directory.resolve("profile.json"));
        var profile = store.load();
        profile.syncDay("player", DAY, stone(500), missions);
        assertEquals(3, new HashSet<>(profile.daily).size());
        assertTrue(mission(missions, "first_shift").complete(stone(500)));
        var takeFive = mission(missions, "take_five").rules().getFirst();
        assertEquals(0, takeFive.progress(new Counters.Snapshot(profile.dailyProgress)));
        store.save(profile);
        var reconnected = store.load();
        assertEquals(profile.daily, reconnected.daily);
        reconnected.syncDay("player", DAY, stone(501), missions);
        assertEquals(1, takeFive.progress(new Counters.Snapshot(reconnected.dailyProgress)));
        reconnected.syncDay("player", DAY.plusDays(1), stone(570), missions);
        assertEquals(0, takeFive.progress(new Counters.Snapshot(reconnected.dailyProgress)));
        assertEquals(2, reconnected.history.size());
    }

    @Test void profileIdentitySeparatesPlayersWorldsAndSlots() {
        assertNotEquals(Profile.hash("one/server/0"), Profile.hash("two/server/0"));
        assertNotEquals(Profile.hash("one/server/0"), Profile.hash("one/other/0"));
        assertNotEquals(Profile.hash("one/server/0"), Profile.hash("one/server/1"));
    }

    @Test void malformedStoreRecoversLastBackup(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("profile.json");
        var store = new ProfileStore(file);
        Files.writeString(file, "invalid");
        assertTrue(store.load().favorites.isEmpty());
        var profile = new Profile();
        profile.favorites.add(STONE);
        store.save(profile);
        profile.favorites.clear();
        store.save(profile);
        Files.writeString(file, "{\"favorites\": null}");
        assertEquals(Set.of(STONE), store.load().favorites);
    }

    @Test void missingReplyBacksOffAndDelayedReplyCanRecover() {
        class MutableClock extends Clock {
            Instant now = Instant.EPOCH;
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { throw new UnsupportedOperationException(); }
            @Override public Instant instant() { return now; }
        }
        var clock = new MutableClock();
        var refresh = new Refresh(clock);
        assertTrue(refresh.request());
        assertFalse(refresh.request());
        assertNull(refresh.last());
        clock.now = Instant.EPOCH.plusSeconds(11);
        refresh.expire();
        assertFalse(refresh.pending());
        assertFalse(refresh.request());
        assertNull(refresh.last());
        refresh.received();
        assertEquals(clock.now, refresh.last());
        assertFalse(refresh.request());
        clock.now = Instant.EPOCH.plusSeconds(71);
        assertTrue(refresh.stale(60));
        assertTrue(refresh.request());
    }
}