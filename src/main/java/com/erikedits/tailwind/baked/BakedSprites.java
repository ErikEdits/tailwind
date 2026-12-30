package com.erikedits.tailwind.baked;

import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.sources.SingleFile;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.properties.WoodType;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The entity textures that baked block entities need, added to the block atlas (the chunk mesh can only use the
 * block atlas). They are read from the same files as the chest / shulker box / bed atlases, so resource packs
 * change them exactly like they change the block entity renderer's textures. Their sprite names live under
 * "tailwind:baked/..." so they never clash with the entity atlases' own names.
 */
public final class BakedSprites {
    public static final String NAMESPACE = "tailwind";
    public static final String PREFIX = "baked/";

    private BakedSprites() {
    }

    /** Every entity texture the baked models can use. */
    static List<Material> materials() {
        Set<Material> set = new LinkedHashSet<>();
        set.add(Sheets.CHEST_LOCATION);
        set.add(Sheets.CHEST_LOCATION_LEFT);
        set.add(Sheets.CHEST_LOCATION_RIGHT);
        set.add(Sheets.CHEST_TRAP_LOCATION);
        set.add(Sheets.CHEST_TRAP_LOCATION_LEFT);
        set.add(Sheets.CHEST_TRAP_LOCATION_RIGHT);
        set.add(Sheets.CHEST_XMAS_LOCATION);
        set.add(Sheets.CHEST_XMAS_LOCATION_LEFT);
        set.add(Sheets.CHEST_XMAS_LOCATION_RIGHT);
        set.add(Sheets.ENDER_CHEST_LOCATION);
        set.add(Sheets.COPPER_CHEST_LOCATION);
        set.add(Sheets.COPPER_CHEST_LOCATION_LEFT);
        set.add(Sheets.COPPER_CHEST_LOCATION_RIGHT);
        set.add(Sheets.EXPOSED_COPPER_CHEST_LOCATION);
        set.add(Sheets.EXPOSED_COPPER_CHEST_LOCATION_LEFT);
        set.add(Sheets.EXPOSED_COPPER_CHEST_LOCATION_RIGHT);
        set.add(Sheets.WEATHERED_COPPER_CHEST_LOCATION);
        set.add(Sheets.WEATHERED_COPPER_CHEST_LOCATION_LEFT);
        set.add(Sheets.WEATHERED_COPPER_CHEST_LOCATION_RIGHT);
        set.add(Sheets.OXIDIZED_COPPER_CHEST_LOCATION);
        set.add(Sheets.OXIDIZED_COPPER_CHEST_LOCATION_LEFT);
        set.add(Sheets.OXIDIZED_COPPER_CHEST_LOCATION_RIGHT);
        set.add(Sheets.DEFAULT_SHULKER_TEXTURE_LOCATION);
        set.addAll(Sheets.SHULKER_TEXTURE_LOCATION);
        for (DyeColor c : DyeColor.values()) {
            set.add(Sheets.getBedMaterial(c));
        }
        WoodType.values().forEach(w -> {
            set.add(Sheets.getSignMaterial(w));
            set.add(Sheets.getHangingSignMaterial(w));
        });
        return new ArrayList<>(set);
    }

    /** Name of the block atlas copy of an entity texture: minecraft:entity/chest/normal -&gt; tailwind:baked/minecraft/entity/chest/normal. */
    public static Identifier spriteId(Material material) {
        Identifier t = material.texture();
        return Identifier.fromNamespaceAndPath(NAMESPACE, PREFIX + t.getNamespace() + "/" + t.getPath());
    }

    public static boolean isOurs(Identifier spriteId) {
        return spriteId.getNamespace().equals(NAMESPACE) && spriteId.getPath().startsWith(PREFIX);
    }

    /** The sources added to atlases/blocks.json (one single-file source per texture). */
    public static List<SpriteSource> sources() {
        List<SpriteSource> list = new ArrayList<>();
        for (Material m : materials()) {
            list.add(new SingleFile(m.texture(), Optional.of(spriteId(m))));
        }
        return list;
    }
}
