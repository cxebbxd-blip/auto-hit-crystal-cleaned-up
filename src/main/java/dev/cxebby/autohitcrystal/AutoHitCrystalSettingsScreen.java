package dev.cxebby.autohitcrystal;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.EnumMap;
import java.util.List;

import static dev.cxebby.autohitcrystal.AutoHitCrystalSettings.Setting;
import static dev.cxebby.autohitcrystal.AutoHitCrystalSettings.Setting.*;

final class AutoHitCrystalSettingsScreen extends Screen {
    private static final List<Setting> SETUP = List.of(
        HIT, RETURN, SWORD, TOTEM, CRYSTAL_START, OTHER,
        PREFER_BASE, CHECK_PLACE, SWITCH_DELAY, SWITCH_CHANCE, BASE_DELAY, BASE_CHANCE, LEFT_CLICK);
    private static final List<Setting> CYCLE = List.of(
        CRYSTAL, SLIMES, PLACE_DELAY, PLACE_CHANCE, BREAK_DELAY, BREAK_CHANCE,
        STOP_ON_KILL, DAMAGE_TICK, ANTI_WEAKNESS, PUNCH, PARTICLES);

    private final Screen parent;
    private final EnumMap<Setting, Integer> draft = AutoHitCrystalSettings.load().copyValues();
    private boolean setupTab = true;
    private int page;
    private int pageCount;
    private boolean saveFailed;

    AutoHitCrystalSettingsScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int panel = Math.min(380, width - 12);
        int left = (width - panel) / 2;
        int half = (panel - 4) / 2;
        int right = left + half + 4;
        int tabY = top() + 17;
        tab(left, tabY, half, true);
        tab(right, tabY, half, false);

        int columns = panel >= 292 ? 2 : 1;
        int widgetWidth = columns == 2 ? half : panel;
        int bodyY = tabY + 24;
        int rows = Math.max(1, (footerY() - 24 - bodyY - 1) / 22);
        int capacity = rows * columns;
        var options = setupTab ? SETUP : CYCLE;
        pageCount = Math.ceilDiv(options.size(), capacity);
        page = Math.clamp(page, 0, pageCount - 1);

        int first = page * capacity;
        for (int i = first; i < Math.min(first + capacity, options.size()); i++) {
            Setting option = options.get(i);
            int index = i - first;
            int x = index % columns == 0 ? left : right;
            int y = bodyY + index / columns * 22;
            if (option.maximum == 1) toggle(option, x, y, widgetWidth);
            else slider(option, x, y, widgetWidth);
        }

        if (pageCount > 1) {
            int navWidth = Math.min(85, (panel - 44) / 2);
            var previous = addRenderableWidget(Button.builder(label("previous"), button -> goToPage(page - 1))
                .bounds(left, footerY() - 24, navWidth, 20).build());
            previous.active = page > 0;
            var next = addRenderableWidget(Button.builder(label("next"), button -> goToPage(page + 1))
                .bounds(left + panel - navWidth, footerY() - 24, navWidth, 20).build());
            next.active = page + 1 < pageCount;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
            .bounds(left, footerY(), half, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> save())
            .bounds(right, footerY(), half, 20).build());
    }

    private void goToPage(int target) {
        page = target;
        rebuildWidgets();
    }

    private void tab(int x, int y, int width, boolean setup) {
        var button = addRenderableWidget(Button.builder(label(setup ? "setup" : "cycle"), widget -> {
            setupTab = setup;
            goToPage(0);
        }).bounds(x, y, width, 20).build());
        button.active = setupTab != setup;
    }

    private void toggle(Setting option, int x, int y, int width) {
        addRenderableWidget(CycleButton.onOffBuilder(draft.get(option) != 0)
            .withTooltip(ignored -> Tooltip.create(label(option.property + ".tip")))
            .create(x, y, width, 20, label(option.property),
                (button, value) -> draft.put(option, value ? 1 : 0)));
    }

    private void slider(Setting option, int x, int y, int width) {
        int startingValue = draft.get(option);
        int range = option.maximum - option.minimum;
        double position = (double) (startingValue - option.minimum) / range;
        var slider = new AbstractSliderButton(x, y, width, 20, amount(option, startingValue), position) {
            private int selectedValue() {
                return option.minimum + (int) Math.round(this.value * range);
            }

            @Override protected void updateMessage() {
                setMessage(amount(option, selectedValue()));
            }

            @Override protected void applyValue() {
                draft.put(option, selectedValue());
            }
        };
        slider.setTooltip(Tooltip.create(label(option.property + ".tip")));
        addRenderableWidget(slider);
    }

    private static Component amount(Setting option, int value) {
        String unit = option.maximum == 100 ? "percent" : value == 1 ? "tick" : "ticks";
        return Component.translatable("autohitcrystal.settings." + unit, label(option.property), value);
    }

    private static Component label(String key) {
        return Component.translatable("autohitcrystal.settings." + key);
    }

    private void save() {
        try {
            AutoHitCrystalSettings.save(new AutoHitCrystalSettings(draft));
            onClose();
        } catch (IOException | SecurityException ex) {
            System.getLogger("Auto Hit Crystal").log(System.Logger.Level.WARNING, "Could not save Auto Hit Crystal settings", ex);
            saveFailed = true;
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private int top() {
        return Math.max(2, (height - 224) / 2);
    }

    private int footerY() {
        return Math.min(height - 22, top() + 202);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float deltaTicks) {
        graphics.centeredText(font, saveFailed ? label("save_error") : title,
            width / 2, top(), saveFailed ? 0xFFFF8888 : 0xFFFFFFFF);
        if (pageCount > 1) {
            Component number = Component.translatable("autohitcrystal.settings.page", page + 1, pageCount);
            graphics.centeredText(font, number, width / 2, footerY() - 18, 0xFFFFFFFF);
        }
        super.extractRenderState(graphics, mouseX, mouseY, deltaTicks);
    }
}
