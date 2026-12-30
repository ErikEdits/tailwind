package com.erikedits.tailwind.baked;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.LidBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Chests and shulker boxes whose lid moves (render thread).
 *
 * A lid event from the server (someone opens or closes it) starts tracking. While tracked and closer than
 * baked.animationDistance, the block entity is "dynamic": its section is rebuilt without the baked model and the
 * block entity renderer draws the moving lid. Half a second after both halves of a (double) chest are closed again
 * it is baked again (one more section rebuild). Both rebuilds are marked as caused by the player, so they are done
 * at once and are never held back by a rebuild throttle.
 *
 * The player's own click on a chest starts the switch before the server answers, so the own chest opens without
 * any delay; if nothing opens, it is baked again a second later.
 */
final class Lids {
    /** Ticks a lid must be closed before it is baked again (merges quick open/close). */
    static final int REST_TICKS = 10;
    /** Ticks a clicked chest stays dynamic while waiting for the server's open event. */
    static final int PREWARM_TICKS = 20;

    private static final ObjectArrayList<BlockEntity> TRACKED = new ObjectArrayList<>();
    private static final ConcurrentLinkedQueue<BlockEntity> POSTED = new ConcurrentLinkedQueue<>();
    private static long tick;
    private static double camX, camY, camZ;

    private Lids() {
    }

    /** The lid is not at its rest position (any thread; reads two floats). */
    static boolean moving(BlockEntity be) {
        if (be instanceof LidBlockEntity lid) {
            return lid.getOpenNess(0f) > 0f || lid.getOpenNess(1f) > 0f;
        }
        if (be instanceof ShulkerBoxBlockEntity box) {
            return !box.isClosed() || box.getProgress(0f) > 0f || box.getProgress(1f) > 0f;
        }
        return false;
    }

    /** A builder thread found a moving lid that is not tracked. */
    static void post(BlockEntity be) {
        if (!((BakedMark) be).tailwind$tracked()) {
            POSTED.add(be);
        }
    }

    static int dynamicCount() {
        int n = 0;
        for (int i = 0; i < TRACKED.size(); i++) {
            if (((BakedMark) TRACKED.get(i)).tailwind$dynamic()) {
                n++;
            }
        }
        return n;
    }

    static int trackedCount() {
        return TRACKED.size();
    }

    // ---- events (render thread)

    /** Block event 1 of a chest / ender chest / shulker box on the client: open = someone looks inside. */
    static void onLidEvent(BlockEntity be, boolean open) {
        BakedMark m = (BakedMark) be;
        m.tailwind$setOpenEvent(open);
        if (!relevant(be) || (!open && !m.tailwind$tracked() && !moving(be))) {
            return; // a close event for a lid we never saw open: nothing to do
        }
        updateCamera();
        track(be);
        update(be);
        BlockEntity partner = partner(be);
        if (partner != null) {
            track(partner);
            update(partner);
        }
    }

    /** The player clicked this block entity: get ready for the lid before the server's event arrives. */
    static void prewarm(BlockEntity be) {
        if (!relevant(be)) {
            return;
        }
        updateCamera();
        ((BakedMark) be).tailwind$setPrewarmUntil(tick + PREWARM_TICKS);
        track(be);
        update(be);
        BlockEntity partner = partner(be);
        if (partner != null) {
            ((BakedMark) partner).tailwind$setPrewarmUntil(tick + PREWARM_TICKS);
            track(partner);
            update(partner);
        }
    }

    static void tick() {
        tick++;
        updateCamera();
        BlockEntity posted;
        while ((posted = POSTED.poll()) != null) {
            if (!posted.isRemoved()) {
                track(posted);
                BlockEntity partner = partner(posted);
                if (partner != null) {
                    track(partner);
                }
            }
        }
        for (int i = 0; i < TRACKED.size(); i++) {
            BlockEntity be = TRACKED.get(i);
            if (!update(be)) {
                ((BakedMark) be).tailwind$setTracked(false);
                int last = TRACKED.size() - 1;
                TRACKED.set(i, TRACKED.get(last));
                TRACKED.remove(last);
                i--;
            }
        }
    }

    /** Level change: forget everything (the block entities belong to the old level). */
    static void clear() {
        for (BlockEntity be : TRACKED) {
            BakedMark m = (BakedMark) be;
            m.tailwind$setTracked(false);
            m.tailwind$setDynamic(false);
        }
        TRACKED.clear();
        POSTED.clear();
    }

    // ---- internals

    private static boolean relevant(BlockEntity be) {
        if (be.isRemoved() || be.getLevel() == null || !be.getLevel().isClientSide()) {
            return false;
        }
        BakedModels.Entry e = BakedModels.get(be.getBlockState());
        return e != null && e.kind.hasLid;
    }

    private static void track(BlockEntity be) {
        BakedMark m = (BakedMark) be;
        if (!m.tailwind$tracked()) {
            m.tailwind$setTracked(true);
            m.tailwind$setRestTicks(0);
            TRACKED.add(be);
        }
    }

    private static boolean atRest(BlockEntity be) {
        BakedMark m = (BakedMark) be;
        return !m.tailwind$openEvent() && tick >= m.tailwind$prewarmUntil() && !moving(be);
    }

    /** The other half of a double chest, or null. */
    private static @Nullable BlockEntity partner(BlockEntity be) {
        if (!(be instanceof ChestBlockEntity) || be.getLevel() == null) {
            return null;
        }
        BlockState state = be.getBlockState();
        if (!state.hasProperty(ChestBlock.TYPE) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
            return null;
        }
        BlockPos other = be.getBlockPos().relative(ChestBlock.getConnectedDirection(state));
        BlockEntity p = be.getLevel().getBlockEntity(other);
        return p instanceof ChestBlockEntity && p != be ? p : null;
    }

    private static boolean near(BlockEntity be) {
        BlockPos p = be.getBlockPos();
        double dx = p.getX() + 0.5 - camX;
        double dy = p.getY() + 0.5 - camY;
        double dz = p.getZ() + 0.5 - camZ;
        return dx * dx + dy * dy + dz * dz < Baked.animationDistanceSq;
    }

    private static void updateCamera() {
        Vec3 c = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        camX = c.x;
        camY = c.y;
        camZ = c.z;
    }

    /** Applies the wanted state of one tracked block entity. False = no longer needs tracking. */
    private static boolean update(BlockEntity be) {
        BakedMark m = (BakedMark) be;
        Minecraft mc = Minecraft.getInstance();
        if (be.isRemoved() || be.getLevel() != mc.level) {
            m.tailwind$setDynamic(false);
            return false;
        }
        // both halves of a double chest are tracked from the same event; a half only waits for the other one's lid
        // (tracking it again here would reset its rest time and the two halves would keep each other dynamic)
        BlockEntity partner = partner(be);
        boolean rest = atRest(be) && (partner == null || atRest(partner));
        int restTicks = rest ? m.tailwind$restTicks() + 1 : 0;
        m.tailwind$setRestTicks(restTicks);
        boolean settled = rest && restTicks > REST_TICKS;
        BakedModels.Entry e = BakedModels.get(be.getBlockState());
        boolean want = !settled && e != null && Baked.on(e.kind) && near(be);
        if (want != m.tailwind$dynamic()) {
            m.tailwind$setDynamic(want);
            Baked.rebuild(be.getBlockPos(), true);
        }
        if (settled && !m.tailwind$dynamic()) {
            if (m.tailwind$skippedOpen()) {
                // a mesh left it to the renderer because its lid moved: bake it again
                m.tailwind$setSkippedOpen(false);
                Baked.rebuild(be.getBlockPos(), true);
            }
            return false;
        }
        return true;
    }
}
