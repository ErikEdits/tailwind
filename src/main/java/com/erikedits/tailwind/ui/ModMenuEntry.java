package com.erikedits.tailwind.ui;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Mod Menu entry point (only loaded when Mod Menu is installed): the config button opens the Tailwind screen. */
public final class ModMenuEntry implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return TailwindScreen::new;
    }
}
