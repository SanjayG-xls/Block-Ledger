package dev.sanjay.blockledger;

import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class Portraits {
    record Preview(LivingEntityRenderState state, float scale, float center, float side) {}
    private final LinkedHashMap<String, Preview> previews = new LinkedHashMap<>(96, .75f, true);
    private Object world, language;

    void draw(GuiGraphicsExtractor gui, String id, int x, int y, int size) {
        var client = Minecraft.getInstance();
        var translations = net.minecraft.locale.Language.getInstance();
        if (world != client.level || language != translations) {
            previews.clear();
            world = client.level;
            language = translations;
        }
        if (!previews.containsKey(id)) {
            if (previews.size() >= 96) previews.pollFirstEntry();
            previews.put(id, load(client, id));
        }
        var preview = previews.get(id);
        gui.fill(x + size / 5, y + size - 3, x + size * 4 / 5, y + size - 2, 0xAA080B0E);
        if (preview != null) {
            float pitch = (float) Math.toRadians(-15);
            var camera = new Quaternionf().rotateX(pitch);
            var rotation = new Quaternionf().rotateZ((float) Math.PI).mul(camera);
            gui.entity(preview.state, size * preview.scale, new Vector3f(preview.side, preview.center, 0),
                rotation, camera, x, y, x + size, y + size);
        } else {
            silhouette(gui, id, x, y, size);
        }
    }

    static Preview load(Minecraft client, String id) {
        if (client.level == null) return null;
        try {
            boolean cold = id.equals("blockledger:cold_sulfur_cube");
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(
                Identifier.parse(cold ? "minecraft:sulfur_cube" : id)).orElse(null);
            if (type == null || !(type.create(client.level, new EntitySpawnRequest(EntitySpawnReason.COMMAND, true)) instanceof LivingEntity living)) return null;
            // The item layer uses the ID for its render seed. The preview never joins a level.
            living.setId(-1);
            if (cold) living.setItemSlot(net.minecraft.world.entity.EquipmentSlot.BODY,
                net.minecraft.world.item.Items.BLUE_ICE.getDefaultInstance());
            var renderer = client.getEntityRenderDispatcher().getRenderer(living);
            if (!(renderer.createRenderState(living, 1) instanceof LivingEntityRenderState state)) return null;
            state.bodyRot = 208;
            state.yRot = 0;
            state.xRot = 0;
            state.shadowPieces.clear();
            state.outlineColor = 0;
            float w = state.boundingBoxWidth, h = state.boundingBoxHeight;
            String path = Identifier.parse(id).getPath();
            boolean whole = switch (path) {
                case "bee", "turtle", "spider", "cave_spider", "ghast", "happy_ghast", "axolotl",
                    "ender_dragon", "wither", "slime", "magma_cube", "sulfur_cube", "cold_sulfur_cube", "squid", "glow_squid" -> true;
                default -> false;
            };
            float scale = whole ? .78f / Math.max(w, h) : .95f / Math.max(w, h * .45f);
            float center = whole ? h * .48f : h * .84f;
            float side = 0;
            switch (path) {
                case "cow", "pig", "sheep", "mooshroom", "goat" -> {
                    center = h * .84f;
                    side = w * .24f;
                    scale *= .78f;
                }
                case "fox", "cat", "wolf" -> {
                    center = h * .61f;
                    side = w * .15f;
                    scale *= .78f;
                }
                case "bee", "axolotl", "ghast", "happy_ghast" -> {
                    center = h * .48f;
                    scale *= .76f;
                }
                case "zombie", "husk", "drowned", "skeleton", "stray", "enderman", "villager" -> {
                    center = h * .89f;
                    scale *= .94f;
                }
                default -> { }
            }
            return new Preview(state, scale, center, side);
        } catch (RuntimeException | LinkageError unsupported) {
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())
                com.mojang.logging.LogUtils.getLogger().debug("Cannot preview {}", id, unsupported);
            return null;
        }
    }

    static void silhouette(GuiGraphicsExtractor gui, String id, int x, int y, int size) {
        int u = Math.max(1, size / 10);
        x += (size - 9 * u) / 2;
        y += (size - 8 * u) / 2;
        String species = id.substring(id.indexOf(':') + 1);
        int color = switch (species) {
            case "zombie", "husk", "creeper" -> 0xFF608A42;
            case "skeleton", "ghast" -> 0xFFC7BEB1;
            case "fox" -> 0xFFC77A3D;
            case "pig", "axolotl" -> 0xFFD88E9C;
            case "bee" -> 0xFFE7B645;
            case "turtle", "slime" -> 0xFF588445;
            case "spider", "cave_spider" -> 0xFF453E3D;
            case "enderman" -> 0xFF393045;
            case "villager", "cow" -> 0xFF976848;
            default -> 0xFF586371;
        };
        gui.fill(x, y + u, x + 9*u, y + 8*u, 0xFF0E1116);
        gui.fill(x + 2*u, y, x + 7*u, y + 2*u, 0xFF0E1116);
        gui.fill(x + u, y + 2*u, x + 8*u, y + 7*u, color);
        gui.fill(x + 2*u, y + u, x + 7*u, y + 3*u, color);
        gui.fill(x + 6*u, y + 3*u, x + 8*u, y + 7*u, 0x50202825);
        if (species.equals("block")) {
            gui.fill(x + u, y + 2*u, x + 6*u, y + 3*u, 0xFF87929F);
            gui.fill(x + 4*u, y + 3*u, x + 5*u, y + 7*u, 0x80303840);
            return;
        }
        if (species.equals("fox") || species.equals("cow") || species.equals("axolotl")) {
            int ear = species.equals("cow") ? 0xFFE0CFB1 : color;
            gui.fill(x + u, y - u, x + 3*u, y + 2*u, ear);
            gui.fill(x + 6*u, y - u, x + 8*u, y + 2*u, ear);
        } else if (species.equals("ghast")) {
            for (int i = 2; i < 8; i += 2)
                gui.fill(x + i*u, y + 7*u, x + (i+1)*u, y + 9*u, color);
        } else if (species.equals("bee")) {
            gui.fill(x + u, y - u, x + 4*u, y + u, 0xFFDEDCD4);
            gui.fill(x + 5*u, y - u, x + 8*u, y + u, 0xFFDEDCD4);
        }
        if (!species.equals("block")) {
            gui.fill(x + 2*u, y + 4*u, x + 3*u, y + 5*u, 0xFF10151B);
            gui.fill(x + 5*u, y + 4*u, x + 6*u, y + 5*u, 0xFF10151B);
            gui.fill(x + 3*u, y + 6*u, x + 5*u, y + 7*u, 0xFF10151B);
        }
    }
}





