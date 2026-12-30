package com.erikedits.tailwind.entities;

import com.erikedits.tailwind.compat.Compat;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.EntitySettings;
import com.erikedits.tailwind.core.EntityGate;
import com.erikedits.tailwind.stats.Stats;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Occlusion culling for entities, only used when EntityCulling is not installed (EntityCulling does the same job
 * on its own thread; then this filter is not even registered).
 *
 * An entity is hidden when no straight line from the camera reaches its block box (the blocks its hitbox touches)
 * without passing a solid opaque block. The lines go to the corners of the block grid on the box sides that face
 * the camera; an opening of one block or more always lets at least one of them through. Results are cheap to reuse:
 *  - per grid corner, cached as long as the camera stays within a quarter block (and no opaque block changed),
 *    so all mobs in one farm cell share their lines,
 *  - per entity: visible ones are re-tested every ~8 frames, hidden ones every 2 frames, at most
 *    occlusionTestsPerFrame tests per frame (the rest keeps its last result for a few frames, then is drawn).
 * Never hidden: entities nearer than occlusionMinDistance, beyond occlusionMaxDistance, players (their names show
 * through walls), glowing/named/leashed entities, very big ones, and everything while the camera is inside a block.
 */
final class OcclusionCulling implements EntityGate.Filter {
    static final Stats.Counter TESTS = Stats.counter("entities.occlusion_tests");
    static final Stats.Counter RAYS = Stats.counter("entities.occlusion_rays");
    static final Stats.Counter MICROS = Stats.gauge("entities.occlusion_us");

    private static final double EPOCH_MOVE_SQ = 0.25 * 0.25;
    private static final long FULL_CLEAR_NANOS = 1_000_000_000L;
    /** Time cap for tests per frame: 10% of the last frame, between 0.2 and 1.5 ms. */
    private static final long MIN_CAP_NANOS = 200_000L, MAX_CAP_NANOS = 1_500_000L;
    private static final double MAX_BOX = 4.0;
    private static final byte VISIBLE = 1, BLOCKED = 2;

    private final Minecraft mc = Minecraft.getInstance();
    private final VoxelRay ray = new VoxelRay();
    private final Long2ByteOpenHashMap corners = new Long2ByteOpenHashMap(4096);

    private boolean active;
    private long frame;
    private int epoch = 1;
    private double epochX = Double.NaN, epochY, epochZ;
    private double camX, camY, camZ;
    private double minSq, maxSq;
    private int tests, maxTests;
    private boolean overTime;
    private long spentNanos;
    private long capNanos = MAX_CAP_NANOS;
    private long avgNanos;
    private long lastClear;
    private volatile boolean blocksChanged;

    @Override
    public void beginFrame(Vec3 camera) {
        frame++;
        avgNanos = (avgNanos * 31 + spentNanos) / 32;
        spentNanos = 0;
        MICROS.set(avgNanos / 1000);
        EntitySettings s = Config.get().entities;
        ClientLevel level = mc.level;
        ray.end();
        active = s.occlusionCulling && !Compat.ENTITY_CULLING && level != null;
        if (!active) {
            return;
        }
        camX = camera.x;
        camY = camera.y;
        camZ = camera.z;
        double dx = camX - epochX, dy = camY - epochY, dz = camZ - epochZ;
        long now = System.nanoTime();
        if (!(dx * dx + dy * dy + dz * dz <= EPOCH_MOVE_SQ)) { // also true for the first frame (NaN)
            epoch++;
            if (epoch == 0) {
                epoch = 1;
            }
            epochX = camX;
            epochY = camY;
            epochZ = camZ;
            clearCorners(now);
        } else if (blocksChanged || now - lastClear > FULL_CLEAR_NANOS) {
            clearCorners(now);
        }
        ray.begin(level);
        if (ray.opaque(floor(camX), floor(camY), floor(camZ))) {
            active = false; // camera inside a block (spectator): the world is seen through it
            ray.end();
            return;
        }
        minSq = (double) s.occlusionMinDistance * s.occlusionMinDistance;
        maxSq = (double) s.occlusionMaxDistance * s.occlusionMaxDistance;
        maxTests = s.occlusionTestsPerFrame;
        tests = 0;
        overTime = false;
        capNanos = Math.max(MIN_CAP_NANOS, Math.min(MAX_CAP_NANOS, (long) (Stats.frameMillis() * 100_000)));
    }

    private void clearCorners(long now) {
        corners.clear();
        blocksChanged = false;
        lastClear = now;
    }

    /** An opaque block appeared or disappeared somewhere: cached lines may be wrong now. */
    void blockChanged() {
        blocksChanged = true;
    }

    void reset() {
        corners.clear();
        epoch++;
        epochX = Double.NaN;
        ray.end();
    }

    @Override
    public boolean skip(Entity entity, double distSq) {
        if (!active || distSq < minSq || distSq > maxSq) {
            return false;
        }
        int kind = Kind.of(entity);
        if (kind == Kind.PLAYER || kind == Kind.FOREIGN || kind == Kind.BOSS || entity instanceof Phantom) {
            return false; // players: name through walls; phantoms: wings far outside the hitbox
        }
        EntityData d = (EntityData) entity;
        boolean current = d.tailwind$occEpoch() == epoch;
        boolean visible = d.tailwind$occVisible();
        long age = frame - d.tailwind$occFrame();
        if (current && age < (visible ? 8 + (entity.getId() & 3) : 2)) {
            return !visible && !Kind.keepVisible(entity);
        }
        if (tests >= maxTests || overTime) {
            // no test left this frame: a fresh "hidden" stays for a few frames, anything else is drawn
            return current && !visible && age < 6 && !Kind.keepVisible(entity);
        }
        tests++;
        TESTS.inc();
        long t0 = System.nanoTime();
        visible = visible(entity, kind);
        spentNanos += System.nanoTime() - t0;
        if (spentNanos > capNanos) {
            overTime = true;
        }
        d.tailwind$setOcc(epoch, frame, visible);
        return !visible && !Kind.keepVisible(entity);
    }

    private boolean visible(Entity e, int kind) {
        AABB bb = e.getBoundingBox();
        if (bb.getXsize() > MAX_BOX || bb.getYsize() > MAX_BOX || bb.getZsize() > MAX_BOX) {
            return true;
        }
        // grow the box in the direction the entity moved last tick (it may move on before the next test)
        double mx = (e.getX() - e.xOld) * 3, my = (e.getY() - e.yOld) * 3, mz = (e.getZ() - e.zOld) * 3;
        int x0 = floor(bb.minX + Math.min(mx, 0)), x1 = ceil(bb.maxX + Math.max(mx, 0));
        // minecarts draw their block (chest, hopper, TNT ...) a bit above the hitbox
        double top = kind == Kind.VEHICLE ? 0.45 : 0;
        int y0 = floor(bb.minY + Math.min(my, 0)), y1 = ceil(bb.maxY + top + Math.max(my, 0));
        int z0 = floor(bb.minZ + Math.min(mz, 0)), z1 = ceil(bb.maxZ + Math.max(mz, 0));
        if (x1 - x0 > 8 || y1 - y0 > 8 || z1 - z0 > 8) {
            return true; // fast mover
        }
        if (camX >= x0 && camX <= x1 && camY >= y0 && camY <= y1 && camZ >= z0 && camZ <= z1) {
            return true;
        }
        // sides facing the camera; for each, every grid corner on it
        if (camY > y1 && face(1, y1, x0, x1, z0, z1)) {
            return true;
        }
        if (camY < y0 && face(1, y0, x0, x1, z0, z1)) {
            return true;
        }
        if (camX < x0 && face(0, x0, y0, y1, z0, z1)) {
            return true;
        }
        if (camX > x1 && face(0, x1, y0, y1, z0, z1)) {
            return true;
        }
        if (camZ < z0 && face(2, z0, x0, x1, y0, y1)) {
            return true;
        }
        return camZ > z1 && face(2, z1, x0, x1, y0, y1);
    }

    /** axis 0 = x fixed (a=y, b=z), 1 = y fixed (a=x, b=z), 2 = z fixed (a=x, b=y). */
    private boolean face(int axis, int fixed, int a0, int a1, int b0, int b1) {
        for (int a = a0; a <= a1; a++) {
            for (int b = b0; b <= b1; b++) {
                int x, y, z;
                if (axis == 0) {
                    x = fixed;
                    y = a;
                    z = b;
                } else if (axis == 1) {
                    x = a;
                    y = fixed;
                    z = b;
                } else {
                    x = a;
                    y = b;
                    z = fixed;
                }
                if (corner(x, y, z)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean corner(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        byte r = corners.get(key);
        if (r != 0) {
            return r == VISIBLE;
        }
        RAYS.inc();
        boolean v = ray.clear(camX, camY, camZ, x, y, z);
        corners.put(key, v ? VISIBLE : BLOCKED);
        return v;
    }

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    private static int ceil(double v) {
        int i = (int) v;
        return v > i ? i + 1 : i;
    }
}
