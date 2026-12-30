package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.ui.ConfigModel.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The controls of the Tailwind screen. Every value control reads its setting live and calls back on a change. */
final class Widgets {
    static final int H = 20;

    private Widgets() {
    }

    /** Builds the right control for a setting. */
    static AbstractWidget control(Setting s, int width, Consumer<Setting> changed) {
        return switch (s.kind) {
            case BOOLEAN -> new Toggle(s, width, changed);
            case ENUM -> new Cycle(s, width, changed);
            case NUMBER_FREE -> new NumberBox(s, width, changed);
            default -> new Slider(s, width, changed);
        };
    }

    /** Re-reads the value (after presets, resets, the toggle key ...). */
    static void sync(AbstractWidget w) {
        if (w instanceof Synced s) {
            s.sync();
        }
    }

    interface Synced {
        void sync();
    }

    // ---- on/off

    static final class Toggle extends AbstractButton implements Synced {
        private final Setting setting;
        private final Consumer<Setting> changed;
        private boolean shown;

        Toggle(Setting setting, int width, Consumer<Setting> changed) {
            super(0, 0, width, H, Component.empty());
            this.setting = setting;
            this.changed = changed;
            sync();
        }

        @Override
        public void sync() {
            boolean v = setting.getBoolean();
            if (v != shown || getMessage().getString().isEmpty()) {
                shown = v;
                setMessage(Texts.onOff(v));
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            setting.set(!setting.getBoolean());
            sync();
            changed.accept(setting);
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
            renderDefaultSprite(g);
            renderDefaultLabel(g.textRendererForWidget(this, GuiGraphics.HoveredTextEffects.NONE));
        }

        @Override
        protected MutableComponent createNarrationMessage() {
            return Component.empty().append(Texts.label(setting)).append(": ").append(getMessage());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    // ---- enums

    static final class Cycle extends AbstractButton implements Synced {
        private final Setting setting;
        private final Consumer<Setting> changed;
        private Object shown;

        Cycle(Setting setting, int width, Consumer<Setting> changed) {
            super(0, 0, width, H, Component.empty());
            this.setting = setting;
            this.changed = changed;
            sync();
        }

        @Override
        public void sync() {
            Object v = setting.get();
            if (v != shown) {
                shown = v;
                setMessage(v instanceof Enum<?> e ? Texts.enumValue(setting, e) : Component.literal(String.valueOf(v)));
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            step(input.hasShiftDown() ? -1 : 1);
        }

        void step(int dir) {
            Enum<?>[] values = setting.enumValues();
            Object cur = setting.get();
            int i = 0;
            for (int k = 0; k < values.length; k++) {
                if (values[k] == cur) {
                    i = k;
                }
            }
            setting.set(values[Math.floorMod(i + dir, values.length)]);
            sync();
            changed.accept(setting);
        }

        @Override
        public boolean mouseScrolled(double x, double y, double h, double v) {
            if (v != 0) {
                step(v > 0 ? -1 : 1);
                return true;
            }
            return false;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
            renderDefaultSprite(g);
            renderDefaultLabel(g.textRendererForWidget(this, GuiGraphics.HoveredTextEffects.NONE));
        }

        @Override
        protected MutableComponent createNarrationMessage() {
            return Component.empty().append(Texts.label(setting)).append(": ").append(getMessage());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    // ---- numbers with a range

    static final class Slider extends AbstractSliderButton implements Synced {
        private final Setting setting;
        private final Consumer<Setting> changed;
        private final double min;
        private final double step;
        private final int steps;
        private final boolean specialLow;
        private final boolean specialHigh;
        private final int count;

        Slider(Setting setting, int width, Consumer<Setting> changed) {
            super(0, 0, width, H, Component.empty(), 0);
            this.setting = setting;
            this.changed = changed;
            this.min = setting.option.min();
            double max = setting.option.max();
            double st = setting.option.step();
            if (!(st > 0)) {
                st = setting.isIntegral() ? 1 : (max - min) / 100.0;
            }
            this.step = st;
            this.steps = (int) Math.max(1, Math.min(1_000_000, Math.round((max - min) / st)));
            double special = setting.option.special();
            this.specialLow = setting.hasSpecial() && special < min - 1e-9;
            this.specialHigh = setting.hasSpecial() && special > max + 1e-9;
            this.count = steps + 1 + (specialLow ? 1 : 0) + (specialHigh ? 1 : 0);
            sync();
        }

        private double valueAt(int i) {
            if (specialLow) {
                if (i == 0) {
                    return setting.option.special();
                }
                i--;
            }
            if (i > steps) {
                return setting.option.special();
            }
            return setting.snap(min + i * step);
        }

        private int indexOf(double v) {
            if (setting.isSpecial(v) && (specialLow || specialHigh)) {
                return specialLow ? 0 : count - 1;
            }
            int i = (int) Math.round((v - min) / step);
            i = Math.max(0, Math.min(steps, i));
            return i + (specialLow ? 1 : 0);
        }

        private int index() {
            return (int) Math.round(value * (count - 1));
        }

        @Override
        public void sync() {
            if (isDraggingOrEditing()) {
                return;
            }
            int i = indexOf(setting.getNumber());
            double v = count > 1 ? i / (double) (count - 1) : 0;
            if (v != value || getMessage().getString().isEmpty()) {
                value = v;
                updateMessage();
            }
        }

        private boolean isDraggingOrEditing() {
            return isFocused() && canChangeValue && Minecraft.getInstance().mouseHandler.isLeftPressed();
        }

        @Override
        protected void updateMessage() {
            setMessage(Texts.value(setting, valueAt(index())));
        }

        @Override
        protected void applyValue() {
            int i = index();
            value = count > 1 ? i / (double) (count - 1) : 0;
            double v = valueAt(i);
            if (!ConfigModel.Setting.valueEquals(setting.get(), setting.coerce(v))) {
                setting.set(v);
                changed.accept(setting);
            }
        }

        @Override
        public boolean keyPressed(KeyEvent e) {
            if (canChangeValue && (e.isLeft() || e.isRight())) {
                int i = Math.max(0, Math.min(count - 1, index() + (e.isLeft() ? -1 : 1)));
                setValue(count > 1 ? i / (double) (count - 1) : 0);
                return true;
            }
            return super.keyPressed(e);
        }

        @Override
        protected MutableComponent createNarrationMessage() {
            return Component.translatable("gui.narrate.slider", Component.empty().append(Texts.label(setting)).append(": ").append(getMessage()));
        }
    }

    // ---- numbers without a range

    static final class NumberBox extends EditBox implements Synced {
        private final Setting setting;

        NumberBox(Setting setting, int width, Consumer<Setting> changed) {
            super(Minecraft.getInstance().font, 0, 0, width, H, Texts.label(setting));
            this.setting = setting;
            setMaxLength(24);
            setValue(setting.formatNumber(setting.getNumber()));
            setResponder(text -> {
                Object v = setting.coerce(text);
                if (v != null) {
                    setTextColor(0xFFE0E0E0);
                    if (!ConfigModel.Setting.valueEquals(setting.get(), v)) {
                        setting.set(v);
                        changed.accept(setting);
                    }
                } else {
                    setTextColor(0xFFFF6060);
                }
            });
        }

        @Override
        public void sync() {
            if (!isFocused()) {
                String t = setting.formatNumber(setting.getNumber());
                if (!t.equals(getValue())) {
                    setValue(t);
                }
            }
        }
    }

    // ---- small buttons

    /** A plain button whose text, state and tooltip can follow the screen state. */
    static final class Action extends AbstractButton {
        private final Runnable onPress;
        private Supplier<Component> text;
        private BooleanSupplier highlighted;

        Action(Component text, int width, Runnable onPress) {
            super(0, 0, width, H, text);
            this.onPress = onPress;
        }

        Action text(Supplier<Component> text) {
            this.text = text;
            refresh();
            return this;
        }

        Action highlighted(BooleanSupplier highlighted) {
            this.highlighted = highlighted;
            setOverrideRenderHighlightedSprite(() -> isHoveredOrFocused() || highlighted.getAsBoolean());
            return this;
        }

        void refresh() {
            if (text != null) {
                setMessage(text.get());
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            onPress.run();
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
            renderDefaultSprite(g);
            renderDefaultLabel(g.textRendererForWidget(this, GuiGraphics.HoveredTextEffects.NONE));
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    /** 20×20 "back to default" button (inactive while the value is the default). */
    static final class Reset extends AbstractButton {
        private static final Component GLYPH = Component.literal("↺");
        /** A small anticlockwise arrow, drawn with fills (font glyphs for it are tiny, sprites need Fabric API). */
        private static final String[] ICON = {
                "..#......",
                ".######..",
                "..#....#.",
                "........#",
                "........#",
                "#.......#",
                "#.......#",
                ".#.....#.",
                "..#####..",
        };
        private final Setting setting;
        private final Consumer<Setting> changed;

        Reset(Setting setting, Consumer<Setting> changed) {
            super(0, 0, H, H, GLYPH);
            this.setting = setting;
            this.changed = changed;
            setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Texts.ui("tailwind.screen.reset_option", Texts.value(setting, setting.defaultValue()))));
            sync();
        }

        void sync() {
            active = !setting.isDefault();
        }

        @Override
        public void onPress(InputWithModifiers input) {
            setting.reset();
            sync();
            changed.accept(setting);
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
            renderDefaultSprite(g);
            int x0 = getX() + (width - 9) / 2;
            int y0 = getY() + (height - 9) / 2;
            if (active) {
                drawIcon(g, x0 + 1, y0 + 1, 0xFF3F3F3F);
            }
            drawIcon(g, x0, y0, active ? (isHoveredOrFocused() ? 0xFFFFFFA0 : 0xFFFFFFFF) : 0xFF6A6A6A);
        }

        private static void drawIcon(GuiGraphics g, int x0, int y0, int color) {
            for (int y = 0; y < ICON.length; y++) {
                String row = ICON[y];
                int start = -1;
                for (int x = 0; x <= row.length(); x++) {
                    boolean on = x < row.length() && row.charAt(x) == '#';
                    if (on && start < 0) {
                        start = x;
                    } else if (!on && start >= 0) {
                        g.fill(x0 + start, y0 + y, x0 + x, y0 + y + 1, color);
                        start = -1;
                    }
                }
            }
        }

        @Override
        protected MutableComponent createNarrationMessage() {
            return Texts.ui("tailwind.screen.reset_option", Texts.value(setting, setting.defaultValue()));
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    /** Sidebar page button: item icon + left-aligned name; the selected page stays highlighted. */
    static final class PageButton extends AbstractButton {
        private final ItemStack icon;
        private final Runnable onPress;
        private final BooleanSupplier selected;

        PageButton(Component name, ItemStack icon, int width, int height, BooleanSupplier selected, Runnable onPress) {
            super(0, 0, width, height, name);
            this.icon = icon;
            this.onPress = onPress;
            this.selected = selected;
            setOverrideRenderHighlightedSprite(() -> isHoveredOrFocused() || selected.getAsBoolean());
        }

        @Override
        public void onPress(InputWithModifiers input) {
            onPress.run();
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
            renderDefaultSprite(g);
            var font = Minecraft.getInstance().font;
            int x = getX() + 3;
            if (height >= 16) {
                g.renderFakeItem(icon, x, getY() + (height - 16) / 2);
                x += 19;
            }
            boolean sel = selected.getAsBoolean();
            int color = sel ? 0xFFFFE070 : 0xFFFFFFFF;
            Component msg = sel ? getMessage().copy().withStyle(ChatFormatting.BOLD) : getMessage();
            int avail = getX() + width - 4 - x;
            var line = font.width(msg) > avail
                    ? net.minecraft.locale.Language.getInstance().getVisualOrder(font.substrByWidth(msg, Math.max(0, avail - font.width("…"))))
                    : msg.getVisualOrderText();
            g.drawString(font, line, x, getY() + (height - 8) / 2, color, true);
            if (font.width(msg) > avail) {
                g.drawString(font, "…", x + font.width(line), getY() + (height - 8) / 2, color, true);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }
}
