package com.erikedits.tailwind.entities;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OminousItemSpawner;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;

/**
 * Coarse entity categories of the entities area. Worked out once per entity and cached in {@link EntityData}.
 */
public final class Kind {
    public static final int HOSTILE = 0;
    public static final int PASSIVE = 1;
    public static final int VILLAGER = 2;
    public static final int GOLEM = 3;
    public static final int WATER = 4;
    public static final int AMBIENT = 5;
    public static final int PROJECTILE = 6;
    public static final int VEHICLE = 7;
    public static final int ARMOR_STAND = 8;
    public static final int HANGING = 9;
    public static final int OTHER = 10;
    public static final int PLAYER = 11;
    /** Items, XP orbs, item frames, display entities: handled by the items area, never touched here. */
    public static final int FOREIGN = 12;
    /** Ender dragon, wither: never touched. */
    public static final int BOSS = 13;
    public static final int COUNT = 14;

    private Kind() {
    }

    /** Category of the entity (cached on the entity). */
    public static int of(Entity entity) {
        EntityData d = (EntityData) entity;
        byte k = d.tailwind$kind();
        if (k != 0) {
            return k - 1;
        }
        int kind = classify(entity);
        d.tailwind$setTypeId(BuiltInRegistries.ENTITY_TYPE.getId(entity.getType()));
        d.tailwind$setKind((byte) (kind + 1));
        return kind;
    }

    private static int classify(Entity e) {
        if (e instanceof Player) {
            return PLAYER;
        }
        if (e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof ItemFrame || e instanceof Display
                || e instanceof OminousItemSpawner) {
            return FOREIGN;
        }
        if (e instanceof EnderDragon || e instanceof WitherBoss || e instanceof EnderDragonPart) {
            return BOSS;
        }
        if (e instanceof AbstractVillager) {
            return VILLAGER;
        }
        if (e instanceof AbstractGolem && !(e instanceof Enemy)) {
            return GOLEM;
        }
        if (e instanceof ArmorStand || e instanceof Mannequin) {
            return ARMOR_STAND;
        }
        if (e instanceof Projectile) {
            return PROJECTILE;
        }
        if (e instanceof VehicleEntity) {
            return VEHICLE;
        }
        if (e instanceof BlockAttachedEntity) {
            return HANGING;
        }
        switch (e.getType().getCategory()) {
            case MONSTER:
                return HOSTILE;
            case CREATURE:
                return PASSIVE;
            case AMBIENT:
                return AMBIENT;
            case WATER_CREATURE:
            case WATER_AMBIENT:
            case UNDERGROUND_WATER_CREATURE:
            case AXOLOTLS:
                return WATER;
            default:
                if (e instanceof Enemy) {
                    return HOSTILE;
                }
                return e instanceof Mob ? PASSIVE : OTHER;
        }
    }

    /**
     * Entities that must stay visible whatever the "looks the same / far / hidden" filters think: glowing ones
     * (their outline is drawn through walls), ones with an always-visible name, leashed ones, vehicles and
     * passengers (drawn together). Only called for entities a filter is about to hide.
     */
    public static boolean keepVisible(Entity e) {
        if (e.isPassenger() || e.isVehicle() || e.isCustomNameVisible()) {
            return true;
        }
        if (Minecraft.getInstance().shouldEntityAppearGlowing(e)) {
            return true;
        }
        return e instanceof Leashable l && l.isLeashed();
    }
}
