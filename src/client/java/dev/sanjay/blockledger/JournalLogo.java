package dev.sanjay.blockledger;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

final class JournalLogo {
    private static final Identifier ICON = Identifier.fromNamespaceAndPath("blockledger", "textures/gui/icon.png");

    private JournalLogo() {}

    static void draw(GuiGraphicsExtractor gui, int x, int centerY) {
        int size = 20;
        gui.blit(GuiPipeline.TEXTURED, ICON, x, centerY - size / 2,
            0, 0, size, size, 512, 512, 512, 512);
    }
}