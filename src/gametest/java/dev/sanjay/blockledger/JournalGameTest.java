package dev.sanjay.blockledger;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EntityTypes;
import java.util.List;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

@SuppressWarnings("UnstableApiUsage")
public final class JournalGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        testModMenu(context);
        var ledger = BlockLedger.INSTANCE;
        String stone = StatCatalog.key("mined", "stone");
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.waitFor(client -> ledger.world != null, 400);
            context.runOnClient(client -> {
                require(ledger.world.get(stone) == 0, "Fresh survival world must confirm zero stone");
                require(ledger.catalog.rows().stream().filter(row -> row.family().equals("minecraft:mined")).count() > 1000,
                    "The block catalog must come from the entire runtime registry");
                require(ledger.catalog.row(StatCatalog.key("mined", "ice_crystal")) != null, "Ice Crystal must resolve");
                require(ledger.catalog.row(StatCatalog.key("crafted", "ice_ball")) != null, "Ice Ball must resolve");
                require(ledger.catalog.row(StatCatalog.key("killed", "frostbite")) != null, "Frostbite must resolve");
                require(ledger.catalog.row(StatCatalog.key("mined", "air")) != null, "Technical catalog entries must remain visible");
            });
            var stat = Stats.BLOCK_MINED.get(Blocks.STONE);
            world.getServer().runOnServer(server -> {
                var player = world.getConnection().getServerPlayer();
                player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, Items.IRON_PICKAXE.getDefaultInstance());
                var stonePosition = player.blockPosition().above(3);
                for (int block = 0; block < 12; block++) {
                    player.level().setBlock(stonePosition, Blocks.STONE.defaultBlockState(), 3);
                    require(player.gameMode.destroyBlock(stonePosition), "Vanilla mining must succeed");
                }
                player.getStats().sendStats(player);
            });
            context.waitFor(client -> ledger.world != null && ledger.world.get(stone) == 12, 200);
            context.runOnClient(client -> {
                require(ledger.missions.size() == 61, "All missions must resolve against runtime registries");
                require(ledger.session.get(stone) == 12, "Session should include twelve mined stones");
                require(client.player.getStats().getValue(stat) == ledger.world.get(stone), "World total must match vanilla");
            });
            context.waitTicks(45);
            context.runOnClient(client -> client.gui.toastManager().clear());
            context.getInput().resizeWindow(1280, 720);
            context.getInput().pressKey(InputConstants.KEY_K);
            context.waitForScreen(Journal.class);
            context.clickScreenButton("Blocks");
            context.takeScreenshot("blocks-all");
            context.runOnClient(client -> Theme.select(1));
            context.takeScreenshot("blocks-deep-freeze");
            context.runOnClient(client -> Theme.select(2));
            context.takeScreenshot("blocks-darkstone");
            context.runOnClient(client -> Theme.select(0));
            context.clickScreenButton("Mined");
            context.takeScreenshot("blocks-mined");
            context.clickScreenButton("Not mined");
            context.takeScreenshot("blocks-not-mined");
            context.clickScreenButton("All");
            context.runOnClient(client -> {
                var screen = client.gui.screen();
                var search = screen.children().stream()
                    .filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                    .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow();
                screen.setFocused(search);
                search.setFocused(true);
            });
            context.getInput().typeChars("ore");
            context.takeScreenshot("blocks-search");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.clickScreenButton("Mobs");
            context.takeScreenshot("mobs");
            focusSearch(context, "Frostbite");
            context.takeScreenshot("frostbite");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.clickScreenButton("Clear search");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.runOnClient(client -> {
                for (String species : List.of("zombie", "skeleton", "creeper", "spider", "cow", "pig", "sheep",
                        "slime", "fox", "bee", "turtle", "ghast", "villager", "enderman", "axolotl", "wither", "frostbite")) {
                    require(Portraits.load(client, "minecraft:" + species) != null, "Native portrait must resolve: " + species);
                }
                require(Portraits.load(client, "blockledger:cold_sulfur_cube") != null, "Cold Sulfur Cube model must resolve");
                require(Portraits.load(client, "blockledger:missing_model") == null, "Unknown ID must use the fallback");
            });
            context.getInput().resizeWindow(1920, 1080);
            context.waitTicks(4);
            context.takeScreenshot("mobs-1080p");
            context.getInput().resizeWindow(640, 520);
            context.waitTicks(4);
            context.takeScreenshot("mobs-narrow");
            context.getInput().resizeWindow(1280, 720);
            context.waitTicks(4);
            context.clickScreenButton("Items");
            context.takeScreenshot("items");
            context.clickScreenButton("Collections");
            context.takeScreenshot("collections");
            context.clickScreenButton("General");
            context.takeScreenshot("general");
            context.clickScreenButton("Missions");
            context.clickScreenButton("Secrets");
            context.clickScreenButton("Sealed entry. Try a bed that forgets where you live.");
            context.runOnClient(client -> {
                String narration = client.gui.screen().getNarrationMessage().getString();
                require(narration.contains("Sealed entry") && !narration.contains("No Fixed Address"),
                    "Locked secret must keep its title sealed");
            });
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.clickScreenButton("Session");
            context.clickScreenButton("Cave Commute. 12/256 · 0/32");
            context.clickScreenButton("Pin HUD");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitFor(client -> client.gui.screen() == null);
            context.runOnClient(client -> require(ledger.profile.pinned.equals("cave_commute"), "Mission pin must persist"));
            context.takeScreenshot("blockledger-objective");
            context.getInput().pressKey(InputConstants.KEY_F1);
            context.waitFor(client -> client.gui.hud.isHidden());
            context.takeScreenshot("blockledger-hidden-hud");
            context.getInput().pressKey(InputConstants.KEY_F1);
            verifyPartialUpdate(context, world, ledger, stone);
        }
    }

    private static void focusSearch(ClientGameTestContext context, String text) {
        context.runOnClient(client -> {
            var screen = client.gui.screen();
            var search = screen.children().stream()
                .filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow();
            screen.setFocused(search);
            search.setFocused(true);
        });
        context.getInput().typeChars(text);
    }

    private static void testModMenu(ClientGameTestContext context) {
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu")) return;
        context.runOnClient(client -> {
            try {
                var screen = net.minecraft.client.gui.screens.Screen.class;
                var mods = Class.forName("com.terraformersmc.modmenu.gui.ModsScreen");
                var parent = (net.minecraft.client.gui.screens.Screen) mods.getConstructor(screen).newInstance(client.gui.screen());
                client.gui.setScreen(parent);
            } catch (ReflectiveOperationException error) {
                throw new AssertionError(error);
            }
        });
        focusSearch(context, "Block Ledger");
        context.takeScreenshot("mod-menu-icon");
        context.runOnClient(client -> {
            try {
                var parent = client.gui.screen();
                var api = Class.forName("com.terraformersmc.modmenu.ModMenu");
                var settings = api.getMethod("getConfigScreen", String.class, net.minecraft.client.gui.screens.Screen.class)
                    .invoke(null, "blockledger", parent);
                require(settings instanceof Journal, "Mod Menu Configure must return the journal settings page");
                client.gui.setScreen((Journal) settings);
            } catch (ReflectiveOperationException error) {
                throw new AssertionError(error);
            }
        });
        context.takeScreenshot("mod-menu-settings");
    }

    private static void verifyPartialUpdate(ClientGameTestContext context,
            net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world,
            BlockLedger ledger, String stone) {
        List<Stat<?>> representatives = List.of(
            Stats.ITEM_CRAFTED.get(Items.BREAD), Stats.ITEM_USED.get(Items.IRON_PICKAXE),
            Stats.ITEM_BROKEN.get(Items.WOODEN_PICKAXE), Stats.ITEM_PICKED_UP.get(Items.COBBLESTONE),
            Stats.ITEM_DROPPED.get(Items.DIAMOND), Stats.ENTITY_KILLED.get(EntityTypes.ZOMBIE),
            Stats.ENTITY_KILLED_BY.get(EntityTypes.SKELETON), Stats.CUSTOM.get(Stats.SLEEP_IN_STRAW_BED));
        world.getServer().runOnServer(server -> {
            var player = world.getConnection().getServerPlayer();
            for (Stat<?> stat : representatives) player.getStats().setValue(player, stat, 1);
            player.getStats().sendStats(player);
        });
        context.waitFor(client -> ledger.world.get(StatCatalog.key("custom", "sleep_in_straw_bed")) == 1, 200);
        context.runOnClient(client -> {
            require(ledger.world.get(stone) == 12 && ledger.session.get(stone) == 12,
                "Partial packet must preserve world stone and avoid counting it again");
            for (Stat<?> stat : representatives) {
                long value = ledger.world.get(ledger.catalog.accept(stat));
                require(value == 1 && value == client.player.getStats().getValue(stat),
                    "Ledger and vanilla must agree for " + stat);
            }
        });
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}



