package dev.sanjay.blockledger;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sanjay.blockledger.mixin.StatsAccess;
import dev.sanjay.blockledger.model.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ClientboundAwardStatsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

public final class BlockLedger implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("Block Ledger");
    private static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId();
    private static final Clock CLOCK = Clock.systemDefaultZone();
    static final BlockLedger INSTANCE = new BlockLedger();
    private final PinnedHud hud = new PinnedHud();
    StatCatalog catalog;
    List<Mission> missions = List.of();
    Profile profile = new Profile();
    Refresh refresh = new Refresh(CLOCK);
    Counters.Snapshot world;
    Counters.Snapshot session = Counters.EMPTY;
    final Set<String> sessionAwards = new HashSet<>();
    int revision;
    private String identity;
    private String profileKey;
    private ClientPacketListener connection;
    private ProfileStore store;
    private int slot;
    private boolean dirty;
    private boolean localDirty;
    private int localTicks;
    private final Exploration exploration = new Exploration();

    @Override
    public void onInitializeClient() {
        INSTANCE.hud.register();
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("blockledger", "journal"));
        var mapping = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.blockledger.journal", InputConstants.KEY_K, category));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
            if (listener == INSTANCE.connection) INSTANCE.disconnect();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> INSTANCE.tick(client, mapping));
    }

    private void tick(Minecraft client, KeyMapping mapping) {
        if (client.player == null || client.getConnection() == null) return;
        if (connection == null) connect(client);
        refresh.expire();
        if (world != null) {
            localDirty |= exploration.tick(client, profile);
            if (++localTicks % 100 == 0) {
                localDirty |= exploration.advancement(client, profile);
                flushExploration(client);
            }
        }
        hud.update(this, client.getLanguageManager().getSelected());
        while (mapping.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new Journal(this));
                if (refresh.stale(15)) request();
            }
        }
        boolean visible = client.gui.screen() instanceof Journal || (!profile.pinned.isEmpty() && !client.gui.hud.isHidden());
        if (!refresh.attempted() || (visible && profile.interval > 0 && refresh.stale(profile.interval))) request();
        if (dirty) save();
    }

    private void connect(Minecraft client) {
        connection = client.getConnection();
        var server = client.getSingleplayerServer();
        String location;
        if (server != null) {
            location = "save:" + server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        } else if (client.getCurrentServer() != null) {
            var address = ServerAddress.parseString(client.getCurrentServer().ip);
            location = "server:" + address.getHost().toLowerCase(Locale.ROOT).replaceFirst("\\.$", "") + ":" + address.getPort();
        } else {
            location = "connection:" + connection.getConnection().getRemoteAddress();
        }
        identity = client.player.getUUID() + "/" + location;
        catalog = new StatCatalog();
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            var families = new TreeMap<String, Integer>();
            catalog.rows().forEach(row -> families.merge(row.family(), 1, Integer::sum));
            LOG.info("Registry catalog by family: {}", families);
        }
        try (var stream = BlockLedger.class.getResourceAsStream("/assets/blockledger/missions.json")) {
            missions = MissionCatalog.read(new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8),
                catalog, error -> LOG.warn("Mission {}", error));
            LOG.info("Validated {} Block Ledger missions", missions.size());
        } catch (IOException | RuntimeException invalid) {
            LOG.error("Could not load missions", invalid);
            missions = List.of();
        }
        loadSlot(0);
    }

    int slot() { return slot; }
    void nextSlot() {
        flushExploration(Minecraft.getInstance());
        save();
        exploration.reset();
        loadSlot((slot + 1) % 4);
        if (world != null) {
            var totals = new HashMap<>(world.values());
            totals.keySet().removeIf(key -> key.startsWith("minecraft:custom/minecraft:ledger_"));
            withLocal(totals);
            world = new Counters.Snapshot(totals);
            var accrued = new HashMap<>(session.values());
            accrued.keySet().removeIf(key -> key.startsWith("minecraft:custom/minecraft:ledger_"));
            session = new Counters.Snapshot(accrued);
            apply(Minecraft.getInstance(), false);
        }
    }

    private void loadSlot(int selected) {
        slot = selected;
        profileKey = Profile.hash(identity + "/" + slot);
        store = new ProfileStore(FabricLoader.getInstance().getConfigDir().resolve("blockledger").resolve(profileKey + ".json"));
        profile = store.load();
        revision++;
    }

    private void disconnect() {
        flushExploration(Minecraft.getInstance());
        exploration.reset();
        localTicks = 0;
        if (dirty) save();
        connection = null;
        store = null;
        world = null;
        session = Counters.EMPTY;
        sessionAwards.clear();
        profile = new Profile();
        refresh = new Refresh(CLOCK);
        revision++;
    }

    void request() {
        if (connection != null && refresh.request())
            connection.send(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.REQUEST_STATS));
    }

    public static void receive(ClientPacketListener listener, ClientboundAwardStatsPacket packet) {
        INSTANCE.accept(Minecraft.getInstance(), listener, packet);
    }

    private void accept(Minecraft client, ClientPacketListener listener, ClientboundAwardStatsPacket packet) {
        if (listener != connection || client.getConnection() != listener || client.player == null) return;
        Map<String, Long> values = new HashMap<>();
        var stats = ((StatsAccess) client.player.getStats()).blockledger$getStats();
        for (var entry : stats.object2IntEntrySet()) {
            String key = catalog.accept(entry.getKey());
            if (key != null && entry.getIntValue() >= 0) values.put(key, (long) entry.getIntValue());
        }
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            var families = new TreeMap<String, Integer>();
            values.keySet().forEach(key -> families.merge(key.substring(0, key.indexOf('/')), 1, Integer::sum));
            var changed = new TreeMap<String, Integer>();
            packet.stats().keySet().forEach(stat -> {
                var family = net.minecraft.core.registries.BuiltInRegistries.STAT_TYPE.getKey(stat.getType());
                if (family != null) changed.merge(family.toString(), 1, Integer::sum);
            });
            LOG.info("Vanilla stats reply: changed={}, merged={}, stone={}",
                changed, families, values.get(StatCatalog.key("mined", "stone")));
        }
        withLocal(values);
        localDirty = false;
        refresh.received();
        var current = new Counters.Snapshot(values);
        if (world != null) session = Counters.advance(world, current, session);
        world = current;
        apply(client, true);
    }

    private void withLocal(Map<String, Long> values) {
        profile.localCounters.forEach((key, value) -> values.put(StatCatalog.key("custom", key), value));
    }

    private void flushExploration(Minecraft client) {
        if (world == null || !localDirty) return;
        var values = new HashMap<>(world.values());
        withLocal(values);
        var current = new Counters.Snapshot(values);
        session = Counters.advance(world, current, session);
        world = current;
        localDirty = false;
        apply(client, client.player != null);
    }

    private void apply(Minecraft client, boolean notify) {
        profile.syncDay(profileKey, LocalDate.now(CLOCK), world, missions);
        boolean imported = profile.imported;
        var unlocked = new ArrayList<Mission>();
        for (Mission mission : missions) {
            if (!available(mission) || !mission.complete(progress(mission))) continue;
            boolean fresh = switch (mission.scope()) {
                case WORLD -> !profile.earned.contains(mission.id());
                case DAILY -> profile.completedToday.add(mission.id());
                case SESSION -> sessionAwards.add(profileKey + "/" + mission.id());
            };
            if (fresh) {
                profile.earned.add(mission.id());
                unlocked.add(mission);
            }
        }
        profile.imported = true;
        if (notify && profile.notifications && !unlocked.isEmpty()) {
            Component message = !imported ? Component.literal("Filed " + unlocked.size() + " past stamps")
                : unlocked.size() == 1 ? label(unlocked.getFirst(), "title", unlocked.getFirst().title())
                : Component.literal(unlocked.size() + " new stamps");
            SystemToast.add(client.gui.toastManager(), TOAST, Component.literal("Block Ledger"), message);
            if (imported && profile.sound) client.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance
                .forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 0.8F, 0.25F));
        }
        changed();
    }

    boolean available(Mission mission) {
        return mission.scope() != Mission.Scope.DAILY
            || (profile.date.equals(LocalDate.now(CLOCK).toString()) && profile.daily.contains(mission.id()));
    }

    Counters.Snapshot progress(Mission mission) {
        return switch (mission.scope()) {
            case WORLD -> world == null ? Counters.EMPTY : world;
            case SESSION -> session;
            case DAILY -> new Counters.Snapshot(profile.dailyProgress);
        };
    }

    boolean stamped(Mission mission) {
        return switch (mission.scope()) {
            case WORLD -> profile.earned.contains(mission.id());
            case DAILY -> profile.completedToday.contains(mission.id());
            case SESSION -> sessionAwards.contains(profileKey + "/" + mission.id());
        };
    }

    Mission pinned() {
        return missions.stream().filter(m -> m.id().equals(profile.pinned) && available(m)).findFirst().orElse(null);
    }

    static Component label(Mission mission, String field, String fallback) {
        return Component.translatableWithFallback("mission.blockledger." + mission.id() + "." + field, fallback);
    }

    void changed() { dirty = true; revision++; }
    private void save() {
        dirty = false;
        if (store == null) return;
        try {
            store.save(profile);
        } catch (IOException failure) {
            LOG.warn("Could not save journal profile", failure);
        }
    }
}


