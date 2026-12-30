package com.erikedits.tailwind.mixin.ui;

import com.erikedits.tailwind.ui.TailwindScreen;
import com.erikedits.tailwind.ui.Texts;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A "Tailwind settings…" button at the end of vanilla's Video Settings (without Sodium; Sodium replaces this
 * screen and gets a Tailwind page through its own config API instead).
 */
@Mixin(VideoSettingsScreen.class)
public abstract class VideoSettingsScreenMixin extends OptionsSubScreen {
    private VideoSettingsScreenMixin(Screen screen, Options options, Component component) {
        super(screen, options, component);
    }

    @Inject(method = "addOptions", at = @At("TAIL"))
    private void tailwind$addButton(CallbackInfo ci) {
        if (this.list == null) {
            return;
        }
        Screen self = this;
        this.list.addHeader(Texts.ui("tailwind.video.header"));
        this.list.addSmall(Button.builder(Texts.ui("tailwind.video.button"), b -> this.minecraft.setScreen(new TailwindScreen(self)))
                .width(310)
                .tooltip(Tooltip.create(Texts.ui("tailwind.video.button.tooltip")))
                .build(), null);
    }
}
