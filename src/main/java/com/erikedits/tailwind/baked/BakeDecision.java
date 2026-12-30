package com.erikedits.tailwind.baked;

import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The one decision of the chunk builder threads: is this block entity baked into the mesh being built, or left to
 * its block entity renderer? Asked once per block entity and section build; the answer is used twice (the block
 * model to draw and whether the block entity goes into the section's block entity list), so a mesh and its block
 * entity list always agree: the switch between baked and renderer happens in the frame the new mesh is shown.
 *
 * The answer is kept per builder thread between the two calls (vanilla asks for the block entity first and the model
 * right after, Sodium the other way round).
 */
public final class BakeDecision {
    static final Stats.Counter MESHED = Stats.counter("baked.meshed");

    private static final class Stash {
        long pos = Long.MIN_VALUE;
        @Nullable BlockState state;
        @Nullable BlockStateModel model;
        @Nullable BlockEntity blockEntity;
        boolean baked;
    }

    private static final ThreadLocal<Stash> STASH = ThreadLocal.withInitial(Stash::new);

    private BakeDecision() {
    }

    /** The model to bake for this block entity now, or null (renderer draws it). Builder threads and render thread. */
    public static @Nullable BlockStateModel decide(BlockState state, @Nullable BlockEntity be) {
        if (!Baked.active || be == null) {
            return null;
        }
        BakedModels.Entry e = BakedModels.get(state);
        if (e == null || !Baked.on(e.kind) || be.isRemoved()) {
            return null;
        }
        BakedMark mark = (BakedMark) be;
        if (mark.tailwind$dynamic()) {
            return null;
        }
        if (e.kind.hasLid && Lids.moving(be)) {
            // a lid that moves without being tracked (should not happen, every lid event is seen): leave it to the
            // renderer and let the render thread track it, so it is baked again once it is closed
            mark.tailwind$setSkippedOpen(true);
            Lids.post(be);
            return null;
        }
        return e.model(Baked.entityShading);
    }

    // ---- vanilla SectionCompiler: block entity first, model of the same block right after

    /** True = add the block entity to the section's list as usual; false = it is baked (model stashed). */
    public static boolean vanillaKeepBlockEntity(BlockEntity be, BlockState state) {
        BlockStateModel model = decide(state, be);
        if (model == null) {
            return true;
        }
        Stash s = STASH.get();
        s.state = state;
        s.model = model;
        MESHED.incAtomic();
        return keepsRenderer(state);
    }

    private static boolean keepsRenderer(BlockState state) {
        BakedModels.Entry e = BakedModels.get(state);
        return e != null && e.kind.keepsRenderer;
    }

    /** The stashed baked model for the block whose block entity was just handled, or null. */
    public static @Nullable BlockStateModel vanillaModel(BlockState state) {
        Stash s = STASH.get();
        BlockStateModel m = s.model;
        if (m != null) {
            s.model = null;
            if (s.state == state) {
                return m;
            }
        }
        return null;
    }

    // ---- Sodium: model first, block entity of the same block right after (render predicate)

    /** The baked model for the block at pos, or null (keep Sodium's model). Only for states with a block entity. */
    public static @Nullable BlockStateModel sodiumModel(BlockState state, BlockGetter level, BlockPos pos) {
        if (!Baked.active || BakedModels.get(state) == null) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        BlockStateModel m = decide(state, be);
        Stash s = STASH.get();
        s.pos = pos.asLong();
        s.blockEntity = be;
        s.baked = m != null && !keepsRenderer(state);
        if (m != null) {
            MESHED.incAtomic();
        }
        return m;
    }

    /** Sodium render predicate: false = baked, keep it out of the section's block entity list. */
    public static boolean sodiumKeepBlockEntity(BlockEntity be, BlockPos pos) {
        Stash s = STASH.get();
        if (s.blockEntity == be && s.pos == pos.asLong()) {
            s.blockEntity = null;
            return !s.baked;
        }
        return true;
    }
}
