package com.erikedits.tailwind;

import com.erikedits.tailwind.compat.Compat;
import com.erikedits.tailwind.config.Config;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tailwind: client-only FPS mod (items, entities, redstone, light, particles). Nothing is needed on the server.
 *
 * Start-up order: config, then each area's init (registers its render filters and config listeners).
 * An area's init lives in its own package (entities.Entities, items.Items, ...); add the call below.
 */
public final class Tailwind implements ClientModInitializer {
    public static final String MOD_ID = "tailwind";
    public static final Logger LOG = LoggerFactory.getLogger("Tailwind");

    @Override
    public void onInitializeClient() {
        Config.load();
        LOG.info("Tailwind ready (other mods seen: {})", Compat.summary());
        Areas.init();
    }
}
