package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.core.Hooks;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Start-up of the "ui" area. Called once from Tailwind on client start.
 *
 * Ways into the settings screen: Mod Menu, a button in vanilla's Video Settings, a page in Sodium's video
 * settings (Sodium config API), and the "Open Tailwind settings" key (F8). The toggle key (F7) switches the
 * master switch for an instant A/B check. The F3 screen gets a Tailwind block (see {@link FarmDebugEntry}).
 */
public final class Ui {
    private Ui() {
    }

    public static void init() {
        Hooks.onClientTick(Ui::tick);
        Hooks.onLevelChange(level -> {
            AfkBoost.end(false);
            AbTest.cancelAuto(null);
        });
        Config.onChange(cfg -> FarmDebugEntry.invalidate());
        Tailwind.LOG.debug("Tailwind: keys {} / {}", Keys.TOGGLE.getName(), Keys.SETTINGS.getName());
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        while (Keys.TOGGLE.consumeClick()) {
            toggle();
        }
        while (Keys.SETTINGS.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new TailwindScreen(null));
            }
        }
        AfkBoost.tick(mc);
        AbTest.tick(mc);
    }

    /** The toggle key: master switch on/off, saved, with a short action-bar note and the FPS comparison. */
    public static void toggle() {
        AbTest.cancelAuto(null);
        AfkBoost.end(false);
        boolean on = !Config.get().general.enabled;
        Config.get().general.enabled = on;
        Config.save();
        MutableComponent msg = Component.literal("Tailwind: ").withStyle(ChatFormatting.GOLD)
                .append(on ? Texts.ui("tailwind.toggle.on").withStyle(ChatFormatting.GREEN) : Texts.ui("tailwind.toggle.off").withStyle(ChatFormatting.RED));
        if (Config.get().general.toggleCompare && Minecraft.getInstance().level != null) {
            msg.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY)).append(Texts.ui("tailwind.toggle.measuring").withStyle(ChatFormatting.GRAY));
        }
        actionBar(msg);
        AbTest.onToggled(on);
    }

    /** Saves the settings; a running A/B test or AFK boost is ended first so their temporary values never reach the file. */
    public static void save() {
        AbTest.cancelAuto(null);
        AfkBoost.end(false);
        Config.save();
    }

    /** Applies temporary values (listeners run, nothing is written). */
    static void applyWithoutSaving() {
        Config.applyWithoutSaving();
    }

    /** The last action-bar note (tests read it; the hidden test window shows nothing). */
    public static volatile Component lastActionBar = Component.empty();

    public static void actionBar(Component c) {
        lastActionBar = c;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.gui != null) {
            mc.gui.setOverlayMessage(c, false);
        }
    }

    public static MutableComponent presetName(String name) {
        return Texts.tr("tailwind.preset." + name, Texts.humanize(name));
    }
}
