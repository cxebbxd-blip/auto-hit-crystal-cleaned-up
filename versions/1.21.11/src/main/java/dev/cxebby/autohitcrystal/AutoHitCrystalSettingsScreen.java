package dev.cxebby.autohitcrystal;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

final class AutoHitCrystalSettingsScreen extends AutoHitCrystalSettingsWidgets {
    AutoHitCrystalSettingsScreen(Screen parent) {
        super(parent);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float deltaTicks) {
        drawHeadings((message, x, y, color) -> graphics.drawCenteredString(font, message, x, y, color));
        super.render(graphics, mouseX, mouseY, deltaTicks);
    }
}
