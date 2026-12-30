package com.erikedits.tailwind.compat;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Which other client mods are installed. Read once at start-up; plain static booleans for the hot path.
 *
 * The mixin plugin uses the same ids for package rules (see TailwindMixinPlugin):
 *   ...mixin.&lt;area&gt;.compat_&lt;modid&gt;.*    only applied when that mod is loaded
 *   ...mixin.&lt;area&gt;.no_&lt;modid&gt;.*        only applied when that mod is NOT loaded
 * (mod ids with '-' use '_' in the package name).
 */
public final class Compat {
    public static final boolean SODIUM = loaded("sodium");
    public static final boolean IRIS = loaded("iris");
    public static final boolean ENTITY_CULLING = loaded("entityculling");
    public static final boolean MORE_CULLING = loaded("moreculling");
    public static final boolean IMMEDIATELY_FAST = loaded("immediatelyfast");
    public static final boolean LITHIUM = loaded("lithium");
    public static final boolean EMF = loaded("entity_model_features");
    public static final boolean ETF = loaded("entity_texture_features");
    public static final boolean DYNAMIC_LIGHTS = loaded("lambdynlights");
    public static final boolean DYNAMIC_FPS = loaded("dynamic_fps");
    public static final boolean MOD_MENU = loaded("modmenu");
    public static final boolean SODIUM_EXTRA = loaded("sodium-extra");
    public static final boolean ENHANCED_BLOCK_ENTITIES = loaded("enhancedblockentities");
    public static final boolean BETTER_BLOCK_ENTITIES = loaded("betterblockentities");
    public static final boolean PARTICLE_CORE = loaded("particle_core");
    public static final boolean SKIN_LAYERS_3D = loaded("skinlayers3d");

    private Compat() {
    }

    public static boolean loaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    /** One line for the log and the F3 screen. */
    public static String summary() {
        StringBuilder b = new StringBuilder();
        add(b, SODIUM, "Sodium");
        add(b, IRIS, "Iris");
        add(b, ENTITY_CULLING, "EntityCulling");
        add(b, MORE_CULLING, "MoreCulling");
        add(b, IMMEDIATELY_FAST, "ImmediatelyFast");
        add(b, LITHIUM, "Lithium");
        add(b, EMF, "EMF");
        add(b, ETF, "ETF");
        add(b, DYNAMIC_LIGHTS, "LambDynamicLights");
        add(b, DYNAMIC_FPS, "DynamicFPS");
        add(b, SODIUM_EXTRA, "SodiumExtra");
        add(b, ENHANCED_BLOCK_ENTITIES, "EnhancedBlockEntities");
        add(b, BETTER_BLOCK_ENTITIES, "BetterBlockEntities");
        add(b, PARTICLE_CORE, "ParticleCore");
        return b.isEmpty() ? "none" : b.toString();
    }

    private static void add(StringBuilder b, boolean on, String name) {
        if (on) {
            if (!b.isEmpty()) {
                b.append(", ");
            }
            b.append(name);
        }
    }
}
