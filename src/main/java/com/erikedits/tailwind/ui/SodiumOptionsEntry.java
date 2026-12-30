package com.erikedits.tailwind.ui;

import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Sodium config API entry point ("sodium:config_api_user", only called when Sodium is installed): Sodium
 * replaces vanilla's Video Settings, so Tailwind gets its own entry in Sodium's page list there, which opens
 * the Tailwind screen.
 */
public final class SodiumOptionsEntry implements ConfigEntryPoint {
    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        builder.registerOwnModOptions()
                .setIcon(Identifier.fromNamespaceAndPath("tailwind", "textures/gui/sodium_icon.png"))
                .addPage(builder.createExternalPage()
                        .setName(Texts.ui("tailwind.sodium.page"))
                        .setScreenConsumer(previous -> Minecraft.getInstance().setScreen(new TailwindScreen(previous))));
    }
}
