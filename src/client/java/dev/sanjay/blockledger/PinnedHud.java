package dev.sanjay.blockledger;

import dev.sanjay.blockledger.model.Mission;
import java.time.LocalDate;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

final class PinnedHud {
    private record Objective(Mission mission, ItemStack icon, String title, String status, double fraction) {}
    private Objective objective;
    private int revision = -1;
    private LocalDate day;
    private String language = "";

    void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("blockledger", "objective"), this::draw);
    }

    void update(BlockLedger ledger, String selectedLanguage) {
        var today = LocalDate.now();
        if (revision == ledger.revision && today.equals(day) && selectedLanguage.equals(language)) return;
        revision = ledger.revision;
        day = today;
        language = selectedLanguage;
        Mission mission = ledger.pinned();
        if (mission == null || (mission.secret() && !ledger.stamped(mission))) {
            objective = null;
            return;
        }
        var snapshot = ledger.progress(mission);
        double fraction = mission.rules().stream().mapToDouble(rule -> (double) rule.progress(snapshot) / rule.target())
            .average().orElse(0);
        if (ledger.stamped(mission)) fraction = 1;
        String status = ledger.world == null ? "Awaiting statistics" : ledger.stamped(mission) ? "Stamped"
            : String.join(" · ", mission.rules().stream().map(rule -> rule.progress(snapshot) + "/" + rule.target()).toList());
        objective = new Objective(mission, StatCatalog.stack(mission.icon()), Journal.missionName(mission), status, fraction);
    }

    private void draw(GuiGraphicsExtractor gui) {
        var client = Minecraft.getInstance();
        if (objective == null || client.player == null || client.gui.hud.isHidden() || client.gui.screen() != null) return;
        int width = Math.min(gui.guiWidth() - 14, 153);
        if (width < 34) return;
        int corner = BlockLedger.INSTANCE.profile.corner;
        int x = (corner & 1) == 0 ? 7 : gui.guiWidth() - width - 7;
        int y = (corner & 2) == 0 ? 7 : gui.guiHeight() - 65;
        gui.fill(x, y, x + width, y + 34, 0xE9252B34);
        gui.outline(x, y, width, 34, 0xFFD88A55);
        gui.item(objective.icon(), x + 5, y + 6);
        var font = client.font;
        gui.text(font, font.plainSubstrByWidth(objective.title(), width - 31), x + 26, y + 5, 0xFFF6F1DF, false);
        gui.text(font, font.plainSubstrByWidth(objective.status(), width - 31), x + 26, y + 15, 0xFFB5C0CA, false);
        gui.fill(x + 5, y + 27, x + width - 5, y + 30, 0xFF171C24);
        int progress = (int) ((width - 10) * objective.fraction());
        if (progress > 0) gui.fill(x + 5, y + 27, x + 5 + progress, y + 30, 0xFF6DCBB1);
    }
}
