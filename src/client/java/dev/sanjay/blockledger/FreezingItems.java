package dev.sanjay.blockledger;

import java.util.Set;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

final class FreezingItems {
    private static final Set<String> IDS = Set.of("minecraft:potion", "minecraft:splash_potion",
        "minecraft:lingering_potion", "minecraft:tipped_arrow");

    static boolean supports(String id) { return IDS.contains(id); }

    static ItemStack stack(String id) {
        return PotionContents.createItemStack(StatCatalog.stack(id).getItem(), Potions.FREEZING);
    }
}