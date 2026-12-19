package dev.sanjay.blockledger;

import dev.sanjay.blockledger.model.Counters;
import dev.sanjay.blockledger.model.MissionCatalog;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;

public final class StatCatalog implements MissionCatalog.Registry {
    public record Row(String key, String family, String id, Component name, ItemStack icon,
                      Stat<?> stat, String group, boolean pickaxe, boolean trackable, boolean mob) {
        public String format(long value) {
            return value <= Integer.MAX_VALUE ? stat.format((int) value) : "%,d".formatted(value);
        }
    }

    private static final Set<String> NEW = loadIds("new-26.4.txt");
    private static final Set<String> CRAFTABLE = loadIds("crafted-goals.txt");

    private static Set<String> loadIds(String name) {
        try (var stream = StatCatalog.class.getResourceAsStream("/assets/blockledger/" + name);
             var reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                 java.util.Objects.requireNonNull(stream), java.nio.charset.StandardCharsets.UTF_8))) {
            return Set.copyOf(reader.lines().toList());
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
    }

    static boolean newContent(String id) { return NEW.contains(id); }
    static boolean craftable(String id) { return CRAFTABLE.contains(id); }

    private final Map<String, Row> rows = new LinkedHashMap<>();

    public StatCatalog() {
        for (var type : BuiltInRegistries.STAT_TYPE) registerType(type);
    }

    public static String vanilla(String path) { return "minecraft:" + path; }
    public static String key(String family, String entry) {
        return Counters.key(vanilla(family), "minecraft:" + entry);
    }
    public static ItemStack stack(String id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).map(Item::getDefaultInstance)
            .orElse(ItemStack.EMPTY);
    }

    private <T> void registerType(StatType<T> type) {
        for (T value : type.getRegistry()) add(type.get(value), value);
    }

    public <T> String accept(Stat<T> stat) { return add(stat, stat.getValue()); }

    private <T> String add(Stat<T> stat, T value) {
        String family = BuiltInRegistries.STAT_TYPE.getKey(stat.getType()).toString();
        Identifier entry = stat.getType().getRegistry().getKey(value);
        if (entry == null) return null;
        String key = Counters.key(family, entry.toString());
        if (rows.containsKey(key)) return key;
        Component label = Component.literal(entry.toString());
        ItemStack icon = ItemStack.EMPTY;
        String group = "Other";
        boolean pickaxe = false;
        boolean trackable = true;
        boolean mob = false;
        if (value instanceof Block block) {
            var state = block.defaultBlockState();
            trackable = !state.isAir() && !Set.of("barrier", "structure_void", "moving_piston", "light", "end_portal", "nether_portal", "end_gateway", "water", "lava", "fire", "soul_fire", "bedrock").contains(entry.getPath());
            label = block.getName();
            icon = block.asItem().getDefaultInstance();
            if (state.is(BlockTags.LOGS)) group = "Wood";
            else if (state.is(BlockTags.ORES) || entry.getPath().endsWith("_ore") || entry.getPath().equals("ancient_debris")) group = "Ore";
            else if (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)) group = "Stone";
            if (!trackable || icon.isEmpty() || !entry.getNamespace().equals("minecraft")) group = "Technical / modded";
        } else if (value instanceof Item item) {
            icon = item.getDefaultInstance();
            label = icon.getHoverName();
            pickaxe = icon.is(ItemTags.PICKAXES);
            if (pickaxe) group = "Pickaxes";
        } else if (value instanceof EntityType<?> entity) {
            label = entity.getDescription();
            mob = entity.getCategory() != MobCategory.MISC || Set.of("villager", "wandering_trader", "iron_golem",
                "snow_golem", "ender_dragon", "shulker", "giant", "illusioner", "allay", "frostbite").contains(entry.getPath());
        } else if (value instanceof Identifier id) {
            label = Component.translatableWithFallback("stat." + id.toString().replace(':', '.'), id.toString());
            String path = id.getPath();
            icon = stack("minecraft:" + switch (path) {
                case "walk_one_cm" -> "leather_boots";
                case "sprint_one_cm" -> "golden_boots";
                case "crouch_one_cm" -> "chainmail_boots";
                case "jump" -> "rabbit_foot";
                case "fall_one_cm" -> "feather";
                case "swim_one_cm", "walk_under_water_one_cm" -> "water_bucket";
                case "play_time", "total_world_time", "time_since_death", "time_since_rest" -> "clock";
                case "sleep_in_bed" -> "red_bed";
                case "sleep_in_straw_bed" -> "straw_bed";
                case "traded_with_villager", "talked_to_villager" -> "emerald";
                case "open_chest" -> "chest";
                default -> "compass";
            });
            if (path.endsWith("_one_cm")) group = "Movement";
            else if (path.contains("time")) group = "Time";
            else if (path.startsWith("damage") || path.equals("deaths")) group = "Combat";
            else if (path.startsWith("interact") || path.startsWith("open") || path.startsWith("sleep")) group = "Interactions";
        }
        rows.put(key, new Row(key, family, entry.toString(), label, icon, stat, group, pickaxe, trackable, mob));
        return key;
    }

    public Collection<Row> rows() { return Collections.unmodifiableCollection(rows.values()); }
    public Row row(String key) { return rows.get(key); }
    @Override public boolean icon(String id) { return !stack(id).isEmpty(); }
    @Override public boolean family(String id) { return BuiltInRegistries.STAT_TYPE.containsKey(Identifier.parse(id)); }
    @Override public boolean entry(String family, String id) { return rows.containsKey(Counters.key(family, id)) || (family.equals("minecraft:custom")
        && id.startsWith("minecraft:") && Exploration.COUNTERS.contains(id.substring(10))); }
}
