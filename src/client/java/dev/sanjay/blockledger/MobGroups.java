package dev.sanjay.blockledger;

import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.MobCategory;

final class MobGroups {
    private static final Set<String> BOSSES = Set.of("ender_dragon", "wither");
    private static final Set<String> NEUTRAL = Set.of("bee", "dolphin", "enderman", "goat", "iron_golem", "llama",
        "panda", "piglin", "polar_bear", "spider", "cave_spider", "trader_llama", "wolf", "zombified_piglin");

    static boolean matches(StatCatalog.Row row, int filter) {
        if (!row.mob()) return false;
        var id = Identifier.parse(row.id());
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElseThrow();
        boolean boss = BOSSES.contains(id.getPath()), neutral = NEUTRAL.contains(id.getPath());
        return switch (filter) {
            case 5 -> !neutral && (boss || type.getCategory() == MobCategory.MONSTER);
            case 6 -> !neutral && !boss && type.getCategory() != MobCategory.MONSTER;
            case 7 -> neutral;
            case 8 -> boss;
            default -> false;
        };
    }

    static boolean collectible(StatCatalog.Row row) {
        return row.mob() && !Set.of("giant", "illusioner", "zombie_horse").contains(Identifier.parse(row.id()).getPath());
    }
}