package dev.sanjay.blockledger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import net.fabricmc.loader.api.FabricLoader;

enum Theme {
    CLASSIC("Deepslate and Copper", 0xFFD88A55, 0xFF6DCBB1, 0xFF236457, 0xFF171C24, 0xFF252B34),
    FREEZE("Deep Freeze", 0xFF86D8F4, 0xFFE5F8FF, 0xFF28526D, 0xFF182531, 0xFF293946),
    DARKSTONE("Darkstone", 0xFFAB93B3, 0xFFCAB6D4, 0xFF483857, 0xFF15131C, 0xFF24202C);

    final String label;
    final int metal, highlight, selected, slot, surface;

    Theme(String label, int metal, int highlight, int selected, int slot, int surface) {
        this.label = label;
        this.metal = metal;
        this.highlight = highlight;
        this.selected = selected;
        this.slot = slot;
        this.surface = surface;
    }

    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("blockledger-theme.txt");
    private static Theme current = read();

    private static Theme read() {
        try {
            return valueOf(Files.readString(PATH).strip());
        } catch (IOException | IllegalArgumentException unavailable) {
            return CLASSIC;
        }
    }

    static Theme current() { return current; }

    static void select(int index) {
        current = values()[index];
        try {
            Files.createDirectories(PATH.getParent());
            Files.writeString(PATH, current.name());
        } catch (IOException error) {
            com.mojang.logging.LogUtils.getLogger().warn("Unable to save Block Ledger theme", error);
        }
    }
}