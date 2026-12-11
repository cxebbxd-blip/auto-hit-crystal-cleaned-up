package dev.cxebby.autohitcrystal;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

final class AutoHitCrystalSettingsScreen extends AutoHitCrystalSettingsWidgets {
    AutoHitCrystalSettingsScreen(Screen parent) {
        super(parent);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float deltaTicks) {
        drawHeadings((message, x, y, color) -> graphics.centeredText(font, message, x, y, color));
        super.extractRenderState(graphics, mouseX, mouseY, deltaTicks);
    }
}
