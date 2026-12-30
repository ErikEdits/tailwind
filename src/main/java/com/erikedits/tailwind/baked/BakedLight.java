package com.erikedits.tailwind.baked;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jspecify.annotations.Nullable;

/**
 * Light of baked quads, the same as the block entity renderer uses: the light at the block for every side (the
 * chunk mesher would light sides on the block boundary, and every side of a full-cube shulker box, from the block
 * in front of it), and for double chests and beds the brighter of both halves (vanilla's BrightnessCombiner), so
 * both halves look the same and nothing changes when a lid starts to move.
 */
public final class BakedLight {
    private static final ThreadLocal<BlockPos.MutableBlockPos> PARTNER = ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);
    /** Section being built by SectionCompiler on this thread (Indigo's flat lighting has no level at hand). */
    private static final ThreadLocal<@Nullable BlockAndTintGetter> REGION = new ThreadLocal<>();

    private BakedLight() {
    }

    /**
     * The renderer's light for a quad of the block at pos, or -1 when the block is not baked (keep the mesher's
     * light). Called by the chunk meshers for every flat-lit quad (Sodium: every quad), so the cheap checks come first.
     * Only baked quads can reach the lookup: the own block models of these states are empty.
     */
    public static int of(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        if (!Baked.active || !state.hasBlockEntity()) {
            return -1;
        }
        BakedModels.Entry e = BakedModels.get(state);
        if (e == null) {
            return -1;
        }
        int own = LevelRenderer.getLightColor(level, pos);
        Direction d = partner(e.kind, state);
        if (d == null) {
            return own;
        }
        BlockPos.MutableBlockPos p = PARTNER.get().setWithOffset(pos, d);
        if (level.getBlockState(p).getBlock() != state.getBlock()) {
            return own;
        }
        int other = LevelRenderer.getLightColor(level, p);
        return LightTexture.pack(Math.max(LightTexture.block(own), LightTexture.block(other)),
                Math.max(LightTexture.sky(own), LightTexture.sky(other)));
    }

    private static @Nullable Direction partner(BakedKind kind, BlockState state) {
        if (kind == BakedKind.BED) {
            return BedBlock.getConnectedDirection(state);
        }
        if (kind == BakedKind.CHEST && state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            return ChestBlock.getConnectedDirection(state);
        }
        return null;
    }

    /** Indigo: like {@link #of}, in the section SectionCompiler is building on this thread. */
    public static int ofCompiling(BlockState state, BlockPos pos) {
        if (!Baked.active || !state.hasBlockEntity()) {
            return -1;
        }
        BlockAndTintGetter region = REGION.get();
        return region == null ? -1 : of(state, region, pos);
    }

    public static void compiling(@Nullable BlockAndTintGetter region) {
        REGION.set(region);
    }
}
