package com.erikedits.tailwind.particles;

import net.minecraft.client.particle.ElderGuardianParticle;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * Kinds of particles with their own cap. The kind of a particle type is computed once and kept in a field of
 * the ParticleType (ParticleTypeMixin); each particle remembers its kind (ParticleMixin).
 */
public final class ParticleKind {
    /** No cap of its own (only the global limit and the distances apply). */
    public static final int OTHER = 0;
    public static final int BUBBLE = 1;
    public static final int SPLASH = 2;
    public static final int SMOKE = 3;
    public static final int FLAME = 4;
    public static final int POOF = 5;
    public static final int COMBAT = 6;
    public static final int VILLAGER = 7;
    public static final int BREAK = 8;
    public static final int DRIP = 9;
    public static final int DUST = 10;
    public static final int EFFECT = 11;
    public static final int PORTAL = 12;
    /** Never refused: totem of undying, elder guardian, item pickup, barrier/light markers. */
    public static final int EXEMPT = 13;
    public static final int COUNT = 14;

    /** Added to ParticleType by the mixin. */
    public interface TypeHolder {
        int tailwind$kind();

        void tailwind$setKind(int kind);
    }

    private ParticleKind() {
    }

    public static int of(ParticleType<?> type) {
        TypeHolder h = (TypeHolder) type;
        int k = h.tailwind$kind();
        if (k < 0) {
            Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(type);
            k = id == null || !id.getNamespace().equals("minecraft") ? OTHER : byName(id.getPath());
            h.tailwind$setKind(k);
        }
        return k;
    }

    /** For particles added directly (without a particle type). */
    public static int of(Particle particle) {
        if (particle instanceof TerrainParticle) {
            return BREAK;
        }
        if (particle instanceof ItemPickupParticle || particle instanceof ElderGuardianParticle) {
            return EXEMPT;
        }
        return OTHER;
    }

    static int byName(String n) {
        switch (n) {
            case "bubble", "bubble_column_up", "bubble_pop", "current_down":
                return BUBBLE;
            case "splash", "rain", "fishing", "underwater":
                return SPLASH;
            case "smoke", "large_smoke", "white_smoke", "campfire_cosy_smoke", "campfire_signal_smoke":
                return SMOKE;
            case "flame", "small_flame", "soul_fire_flame", "copper_fire_flame", "lava":
                return FLAME;
            case "poof", "explosion", "cloud":
                return POOF;
            case "crit", "enchanted_hit", "damage_indicator", "sweep_attack":
                return COMBAT;
            case "happy_villager", "angry_villager", "heart", "composter":
                return VILLAGER;
            case "block", "item", "item_slime", "item_snowball", "item_cobweb", "falling_dust", "dust_pillar", "block_crumble":
                return BREAK;
            case "dust", "dust_color_transition":
                return DUST;
            case "effect", "entity_effect", "instant_effect", "witch":
                return EFFECT;
            case "portal", "reverse_portal":
                return PORTAL;
            case "totem_of_undying", "elder_guardian", "block_marker":
                return EXEMPT;
            default:
                break;
        }
        if (n.startsWith("dripping_") || n.startsWith("falling_") || n.startsWith("landing_")) {
            return DRIP;
        }
        return OTHER;
    }
}
