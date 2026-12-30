package com.erikedits.tailwind.detail;

import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.renderer.entity.layers.BlockDecorationLayer;
import net.minecraft.client.renderer.entity.layers.BreezeEyesLayer;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.CarriedBlockLayer;
import net.minecraft.client.renderer.entity.layers.CatCollarLayer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.Deadmau5EarsLayer;
import net.minecraft.client.renderer.entity.layers.DolphinCarryingItemLayer;
import net.minecraft.client.renderer.entity.layers.DrownedOuterLayer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.FoxHeldItemLayer;
import net.minecraft.client.renderer.entity.layers.HorseMarkingLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemCrackinessLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemFlowerLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.entity.layers.LlamaDecorLayer;
import net.minecraft.client.renderer.entity.layers.MushroomCowMushroomLayer;
import net.minecraft.client.renderer.entity.layers.PandaHoldsItemLayer;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.RopesLayer;
import net.minecraft.client.renderer.entity.layers.SimpleEquipmentLayer;
import net.minecraft.client.renderer.entity.layers.SkeletonClothingLayer;
import net.minecraft.client.renderer.entity.layers.StuckInBodyLayer;
import net.minecraft.client.renderer.entity.layers.TropicalFishPatternLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.layers.WolfArmorLayer;
import net.minecraft.client.renderer.entity.layers.WolfCollarLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.EntityType;

/**
 * Extra model layers of far mobs.
 *
 * A mob is drawn as its base model plus one pass per {@link RenderLayer}: a villager is drawn 4 times
 * (body, biome outfit, profession outfit, level badge), a zombie once more per armor piece plus its weapon,
 * an iron golem once more for its cracks. Each pass transforms every vertex of the model again. Far away these
 * passes are a few pixels; Tailwind skips them by group, each with its own distance:
 *
 *  EQUIPMENT  held items, armor, heads/skulls, elytra, saddles and horse/wolf armor, carried blocks
 *  OVERLAY    villager and zombie villager outfits, iron golem cracks, glowing eyes, drowned/stray/bogged
 *             clothes, horse markings, tropical fish patterns
 *  SMALL      villager level badge, collars, mooshroom mushrooms, the iron golem's flower, stuck arrows
 *
 * Layers that make up the look of a mob (sheep wool, slime outer cube, snow golem pumpkin, charged creeper)
 * and every layer Tailwind does not know (other mods) are never skipped. Players and armor stands keep all
 * layers unless "also on players" is on. Big mobs keep their layers longer (distance scaled by height), and
 * all distances grow while zoomed in (spyglass or zoom mods), so nothing gets lost that is big on screen.
 */
public final class Layers {
    public static final byte UNKNOWN = 0;
    public static final byte KEEP = 1;
    public static final byte EQUIPMENT = 2;
    public static final byte OVERLAY = 3;
    public static final byte SMALL = 4;

    public static final Stats.Counter SKIPPED = Stats.counter("detail.layers_skipped");

    /** True while LevelRenderer submits the world's entities (not GUI previews). */
    public static boolean inLevel;
    /** max(1, zoom) squared: distances are multiplied by the zoom factor. */
    public static double zoomSq = 1.0;

    private Layers() {
    }

    /** Group of a layer (computed once per layer object, see the RenderLayer mixin). */
    public static byte categoryOf(RenderLayer<?, ?> layer) {
        // overlays
        if (layer instanceof VillagerProfessionLayer<?, ?> || layer instanceof IronGolemCrackinessLayer
                || layer instanceof EyesLayer<?, ?> || layer instanceof LivingEntityEmissiveLayer<?, ?>
                || layer instanceof DrownedOuterLayer || layer instanceof SkeletonClothingLayer<?, ?>
                || layer instanceof HorseMarkingLayer || layer instanceof TropicalFishPatternLayer
                || layer instanceof BreezeEyesLayer) {
            return OVERLAY;
        }
        // equipment
        if (layer instanceof ItemInHandLayer<?, ?> || layer instanceof CrossedArmsItemLayer<?, ?>
                || layer instanceof HumanoidArmorLayer<?, ?, ?> || layer instanceof CustomHeadLayer<?, ?>
                || layer instanceof WingsLayer<?, ?> || layer instanceof SimpleEquipmentLayer<?, ?, ?>
                || layer instanceof WolfArmorLayer || layer instanceof LlamaDecorLayer
                || layer instanceof CarriedBlockLayer || layer instanceof FoxHeldItemLayer
                || layer instanceof PandaHoldsItemLayer || layer instanceof DolphinCarryingItemLayer
                || layer instanceof BlockDecorationLayer<?, ?> || layer instanceof CapeLayer
                || layer instanceof ParrotOnShoulderLayer) {
            return EQUIPMENT;
        }
        // small details
        if (layer instanceof IronGolemFlowerLayer || layer instanceof CatCollarLayer || layer instanceof WolfCollarLayer
                || layer instanceof MushroomCowMushroomLayer || layer instanceof StuckInBodyLayer<?, ?>
                || layer instanceof Deadmau5EarsLayer || layer instanceof RopesLayer<?>) {
            return SMALL;
        }
        return KEEP;
    }

    /** Squared distance beyond which a layer group is skipped. */
    public static double limitSq(byte category) {
        return switch (category) {
            case EQUIPMENT -> DetailState.equipmentSq;
            case OVERLAY -> DetailState.overlaySq;
            case SMALL -> DetailState.smallSq;
            default -> DetailState.NEVER;
        };
    }

    /**
     * The distance Tailwind compares with the layer distances: the real squared distance, made smaller for
     * big mobs (height above 1.8 blocks, up to 4x) and while zoomed in. Returns -1 when the entity always keeps
     * its layers (players, armor stands, GUI rendering, feature off).
     */
    public static double effectiveDistSq(LivingEntityRenderState state) {
        if (!DetailState.layersActive || !inLevel) {
            return -1;
        }
        return scaledDistSq(state);
    }

    /** Distance used for the layer limits: bigger mobs and zooming in count as nearer. -1 = never limited (players, armor stands). */
    private static double scaledDistSq(LivingEntityRenderState state) {
        if (!DetailState.layersOnPlayers && (state instanceof AvatarRenderState || state.entityType == EntityType.ARMOR_STAND)) {
            return -1;
        }
        double d = state.distanceToCameraSq;
        float h = state.boundingBoxHeight; // already includes the entity scale and baby size
        if (h > 1.8F) {
            double f = Math.min(4.0, h / 1.8);
            d /= f * f;
        }
        return d / zoomSq;
    }
}
