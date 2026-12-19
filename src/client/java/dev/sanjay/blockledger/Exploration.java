package dev.sanjay.blockledger;

import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;

final class Exploration {
    static final Set<String> COUNTERS = Set.of("ledger_ice_visits", "ledger_ice_ticks", "ledger_ice_cm",
        "ledger_bare_ice_ticks", "ledger_ice_surface_cm", "ledger_freezing_survived", "ledger_return_advancement");
    private Object level;
    private Object player;
    private Vec3 last;
    private boolean caves, freezing;
    private double caveRemainder, surfaceRemainder;

    boolean tick(Minecraft client, dev.sanjay.blockledger.model.Profile profile) {
        var local = client.player;
        if (local == null || client.level == null || client.isPaused()) return false;
        if (level != client.level || player != local) reset();
        level = client.level;
        player = local;
        var pos = local.position();
        var biome = client.level.getBiome(local.blockPosition()).unwrapKey().map(key -> key.identifier().toString()).orElse("");
        boolean changed = !biome.isEmpty() && profile.discoveredBiomes.add(biome);
        double movement = last == null ? 0 : Math.hypot(pos.x - last.x, pos.z - last.z) * 100;
        if (movement > 800 || !local.isAlive()) movement = 0;
        last = pos;
        if (biome.equals("minecraft:ice_caves")) {
            if (!caves) changed |= add(profile, "ledger_ice_visits", 1);
            else caveRemainder += movement;
            changed |= add(profile, "ledger_ice_ticks", 1);
            changed |= add(profile, "ledger_ice_cm", (long) caveRemainder);
            caveRemainder %= 1;
            caves = true;
        } else {
            caves = false;
        }
        var under = client.level.getBlockState(local.getBlockPosBelowThatAffectsMyMovement());
        if (under.is(net.minecraft.tags.BlockTags.ICE)) {
            surfaceRemainder += movement;
            changed |= add(profile, "ledger_ice_surface_cm", (long) surfaceRemainder);
            surfaceRemainder %= 1;
            if (local.getItemBySlot(EquipmentSlot.FEET).isEmpty()) changed |= add(profile, "ledger_bare_ice_ticks", 1);
        }
        boolean effect = local.hasEffect(MobEffects.FREEZING);
        if (freezing && !effect && local.isAlive()) changed |= add(profile, "ledger_freezing_survived", 1);
        freezing = effect && local.isAlive();
        return changed;
    }

    boolean advancement(Minecraft client, dev.sanjay.blockledger.model.Profile profile) {
        var advancements = client.getConnection().getAdvancements();
        var holder = advancements.get(Identifier.withDefaultNamespace("adventure/what_goes_around_comes_around"));
        var progress = holder == null ? null : advancements.progress().get(holder);
        return progress != null && progress.isDone() && !profile.localCounters.containsKey("ledger_return_advancement")
            && add(profile, "ledger_return_advancement", 1);
    }

    private static boolean add(dev.sanjay.blockledger.model.Profile profile, String key, long number) {
        if (number <= 0) return false;
        profile.localCounters.merge(key, number, Long::sum);
        return true;
    }

    void reset() {
        level = null;
        player = null;
        last = null;
        caves = freezing = false;
        caveRemainder = surfaceRemainder = 0;
    }
}