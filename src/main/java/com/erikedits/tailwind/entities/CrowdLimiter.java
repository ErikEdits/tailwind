package com.erikedits.tailwind.entities;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.EntitySettings;
import com.erikedits.tailwind.core.EntityGate;
import com.erikedits.tailwind.stats.Stats;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.ints.IntComparator;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.fish.Salmon;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerDataHolder;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/**
 * Crowd limiter: of the entities of the same kind (type + look) that stand in one small cell, only the
 * {@code crowdMaxPerCell} nearest to the camera are drawn. Piles of identical mobs (kill chambers, breeders,
 * chicken/cow farms, minecart or TNT stacks) then cost what a few mobs cost, and look the same.
 *
 * Decided once per client tick (20/s) for all entities, independent of the view direction, so turning the
 * camera never changes the choice. Stable over time:
 *  - each entity keeps its cell while it is within a quarter cell of it (no flicker on cell borders),
 *  - entities that were drawn last round get a head start of {@link #STICKY} blocks in the distance ranking
 *    (no swapping between nearly equally far mobs),
 *  - ties are broken by entity id.
 * Cost per tick: one pass over the entities with a primitive hash map count; only entities in crowded cells are
 * sorted. The per-frame check is one field compare.
 */
final class CrowdLimiter implements EntityGate.Filter {
    static final Stats.Counter CROWDED_CELLS = Stats.gauge("entities.crowd_cells");
    static final Stats.Counter PASS_MICROS = Stats.gauge("entities.crowd_pass_us");

    /** Ranking head start (blocks) of entities that were drawn in the last round. */
    private static final double STICKY = 0.75;
    /** An entity keeps its cell while it is at most this share of a cell outside it. */
    private static final double CELL_MARGIN = 0.25;

    private final Minecraft mc = Minecraft.getInstance();
    /** Current round; an entity with tailwind$crowdRound() == round is hidden. Starts above 0 (0 = never). */
    private long round = 1;
    private int cellGen = 1;
    private long passNanos;
    private double cellSizeForGen = -1;

    // frame state
    private boolean active;
    private double minDistSq;

    // per-tick scratch (kept between ticks, cleared of entity references after each pass)
    private Entity[] ents = new Entity[1024];
    private long[] cells = new long[1024];
    private long[] looks = new long[1024];
    private double[] scores = new double[1024];
    private int[] order = new int[1024];
    private final Long2IntOpenHashMap counts = new Long2IntOpenHashMap(1024);
    private final IntComparator byCellLookScore = this::compare;

    @Override
    public void beginFrame(Vec3 camera) {
        EntitySettings s = Config.get().entities;
        active = s.crowdLimit;
        minDistSq = (double) s.crowdMinDistance * s.crowdMinDistance;
    }

    @Override
    public boolean skip(Entity entity, double distSq) {
        return active && ((EntityData) entity).tailwind$crowdRound() == round && distSq >= minDistSq;
    }

    boolean hidden(Entity entity) {
        return ((EntityData) entity).tailwind$crowdRound() == round;
    }

    /** Client tick: choose which entities of crowded cells are hidden until the next tick. */
    void tick() {
        ClientLevel level = mc.level;
        EntitySettings s = Config.get().entities;
        long prev = round;
        long next = round + 1;
        if (level == null || !Config.enabled() || !s.crowdLimit) {
            round = next; // nothing matches the new round: everything is drawn
            CROWDED_CELLS.set(0);
            return;
        }
        long start = System.nanoTime();
        double cs = s.crowdCellSize;
        if (cs != cellSizeForGen) {
            cellSizeForGen = cs;
            cellGen++;
            if (cellGen == 0) {
                cellGen = 1;
            }
        }
        int max = s.crowdMaxPerCell;
        boolean variants = s.crowdKeepVariants;
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        double camX = cam.x, camY = cam.y, camZ = cam.z;
        Entity self = mc.player;
        Entity camEntity = mc.getCameraEntity();

        int n = 0;
        counts.clear();
        for (Entity e : level.entitiesForRendering()) {
            if (e == self || e == camEntity || e.isRemoved() || !candidate(e)) {
                continue;
            }
            if (n == ents.length) {
                grow();
            }
            EntityData d = (EntityData) e;
            long cell = cellOf(e, d, cs);
            long look = look(e, variants);
            ents[n] = e;
            cells[n] = cell;
            looks[n] = look;
            n++;
            counts.addTo(HashCommon.mix(cell * 0x9E3779B97F4A7C15L + look), 1);
        }

        // entities in cells with more than "max" of their kind (hash count first, exact grouping by the sort)
        int m = 0;
        for (int i = 0; i < n; i++) {
            if (counts.get(HashCommon.mix(cells[i] * 0x9E3779B97F4A7C15L + looks[i])) > max) {
                Entity e = ents[i];
                double dx = e.getX() - camX, dy = e.getY() - camY, dz = e.getZ() - camZ;
                double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (((EntityData) e).tailwind$crowdRound() != prev) {
                    dist -= STICKY; // was drawn last round
                }
                scores[i] = dist;
                order[m++] = i;
            }
        }
        int crowded = 0;
        if (m > 0) {
            IntArrays.quickSort(order, 0, m, byCellLookScore);
            int runStart = 0;
            for (int k = 0; k < m; k++) {
                int i = order[k];
                if (k > 0) {
                    int p = order[k - 1];
                    if (cells[p] != cells[i] || looks[p] != looks[i]) {
                        runStart = k;
                    }
                }
                if (k - runStart == max) {
                    crowded++;
                }
                if (k - runStart >= max) {
                    ((EntityData) ents[i]).tailwind$setCrowdRound(next);
                }
            }
        }
        round = next;
        Arrays.fill(ents, 0, n, null);
        CROWDED_CELLS.set(crowded);
        long t = System.nanoTime() - start;
        passNanos = passNanos == 0 ? t : (passNanos * 15 + t) / 16;
        PASS_MICROS.set(passNanos / 1000);
    }

    void reset() {
        round += 2;
        Arrays.fill(ents, null);
    }

    private static boolean candidate(Entity e) {
        int kind = Kind.of(e);
        switch (kind) {
            case Kind.HOSTILE, Kind.PASSIVE, Kind.VILLAGER, Kind.GOLEM, Kind.WATER, Kind.AMBIENT, Kind.VEHICLE, Kind.OTHER:
                break;
            case Kind.PROJECTILE:
                if (e instanceof FishingHook) {
                    return false;
                }
                break;
            default:
                return false;
        }
        // dying (death animation): drawn, but it does not take one of the cell's places, so a kill chamber pile
        // stays full while the hit ones fall over; named, glowing, leashed, riding/ridden: drawn, not counted
        if (e instanceof LivingEntity living && living.isDeadOrDying()) {
            return false;
        }
        return !e.hasCustomName() && !Kind.keepVisible(e);
    }

    /** Cell of the entity with hysteresis: it stays in its last cell while it is less than a quarter cell outside. */
    private long cellOf(Entity e, EntityData d, double cs) {
        double x = e.getX(), y = e.getY(), z = e.getZ();
        if (d.tailwind$cellGen() == cellGen) {
            long c = d.tailwind$cell();
            int cx = unpackX(c), cy = unpackY(c), cz = unpackZ(c);
            double margin = cs * CELL_MARGIN;
            if (x >= cx * cs - margin && x < (cx + 1) * cs + margin
                    && y >= cy * cs - margin && y < (cy + 1) * cs + margin
                    && z >= cz * cs - margin && z < (cz + 1) * cs + margin) {
                return c;
            }
        }
        long c = pack((int) Math.floor(x / cs), (int) Math.floor(y / cs), (int) Math.floor(z / cs));
        d.tailwind$setCell(c, cellGen);
        return c;
    }

    /** Entity type, plus the visible variant when variants are kept apart (Kind.of already ran: type id is set). */
    private static long look(Entity e, boolean variants) {
        long type = (long) ((EntityData) e).tailwind$typeId() << 32;
        if (!variants) {
            return type;
        }
        return type | (variant(e) & 0xFFFFFFFFL);
    }

    private static int variant(Entity e) {
        int v = 0;
        if (e instanceof LivingEntity living && living.isBaby()) {
            v = 1;
        }
        if (e instanceof VillagerDataHolder holder) {
            VillagerData data = holder.getVillagerData();
            return v ^ 31 * System.identityHashCode(data.profession().value()) ^ 961 * System.identityHashCode(data.type().value());
        }
        if (e instanceof Sheep sheep) {
            return v ^ (sheep.getColor().ordinal() << 1) ^ (sheep.isSheared() ? 1 << 6 : 0);
        }
        if (e instanceof Cow cow) {
            return v ^ 31 * System.identityHashCode(cow.getVariant().value());
        }
        if (e instanceof Chicken chicken) {
            return v ^ 31 * System.identityHashCode(chicken.getVariant().value());
        }
        if (e instanceof Pig pig) {
            return v ^ 31 * System.identityHashCode(pig.getVariant().value());
        }
        if (e instanceof Slime slime) {
            return v ^ (slime.getSize() << 1);
        }
        if (e instanceof FallingBlockEntity falling) {
            return Block.getId(falling.getBlockState());
        }
        if (e instanceof MushroomCow cow) {
            return v ^ (cow.getVariant().ordinal() << 1);
        }
        if (e instanceof Rabbit rabbit) {
            return v ^ (rabbit.getVariant().ordinal() << 1);
        }
        if (e instanceof Frog frog) {
            return v ^ 31 * System.identityHashCode(frog.getVariant().value());
        }
        if (e instanceof Cat cat) {
            return v ^ 31 * System.identityHashCode(cat.getVariant().value());
        }
        if (e instanceof Horse horse) {
            return v ^ (horse.getVariant().ordinal() << 1);
        }
        if (e instanceof Llama llama) {
            return v ^ (llama.getVariant().ordinal() << 1);
        }
        if (e instanceof Axolotl axolotl) {
            return v ^ (axolotl.getVariant().ordinal() << 1);
        }
        if (e instanceof Fox fox) {
            return v ^ (fox.getVariant().ordinal() << 1);
        }
        if (e instanceof Parrot parrot) {
            return v ^ (parrot.getVariant().ordinal() << 1);
        }
        if (e instanceof Salmon salmon) {
            return v ^ (salmon.getVariant().ordinal() << 1);
        }
        return v;
    }

    private int compare(int a, int b) {
        int c = Long.compare(cells[a], cells[b]);
        if (c != 0) {
            return c;
        }
        c = Long.compare(looks[a], looks[b]);
        if (c != 0) {
            return c;
        }
        c = Double.compare(scores[a], scores[b]);
        if (c != 0) {
            return c;
        }
        return Integer.compare(ents[a].getId(), ents[b].getId());
    }

    private void grow() {
        int len = ents.length * 2;
        ents = Arrays.copyOf(ents, len);
        cells = Arrays.copyOf(cells, len);
        looks = Arrays.copyOf(looks, len);
        scores = Arrays.copyOf(scores, len);
        order = Arrays.copyOf(order, len);
    }

    // cell coordinates packed like BlockPos.asLong: x 26 bits, z 26 bits, y 12 bits
    private static long pack(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) << 38 | ((long) z & 0x3FFFFFFL) << 12 | ((long) y & 0xFFFL);
    }

    private static int unpackX(long c) {
        return (int) (c >> 38);
    }

    private static int unpackY(long c) {
        return (int) (c << 52 >> 52);
    }

    private static int unpackZ(long c) {
        return (int) (c << 26 >> 38);
    }
}
