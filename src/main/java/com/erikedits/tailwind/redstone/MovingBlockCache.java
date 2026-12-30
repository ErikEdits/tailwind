package com.erikedits.tailwind.redstone;

import com.erikedits.tailwind.compat.Compat;
import com.erikedits.tailwind.stats.Stats;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.feature.BlockFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Moving blocks (pistons) are tessellated again in every frame: model quads, smooth lighting and colours, with
 * Fabric API through its renderer (Indigo or Sodium). For one moving block all of that only depends on its block
 * state, its block position, its biome and the light values around it: the game draws moving blocks against an
 * empty world ({@link MovingBlockRenderState#getBlockState} is air everywhere else), and only the pose (how far the
 * piston has moved) changes from frame to frame.
 *
 * So the first frame records what the renderer writes for the block with an identity pose (the game's own renderer
 * does the work, whichever it is), and the following frames write exactly those vertices again with the current
 * pose, for as long as the light values in the 3x3x3 blocks around it stay the same. Looks exactly the same.
 *
 * Not cached (drawn the normal way, in the same order): models from mods (not vanilla classes), models with animated
 * textures, and everything while an Iris shader pack is on.
 */
public final class MovingBlockCache {
    static final Stats.Counter REPLAYED = Stats.counter("redstone.moving_cached");
    static final Stats.Counter RECORDED = Stats.counter("redstone.moving_recorded");

    /** About 1-2 KB each (a piston head has ~50 vertices): at most ~30 MB, a big farm needs a few thousand. */
    private static final int MAX_ENTRIES = 16_000;
    /** Recordings kept per block position and state for different light around it. */
    private static final int MAX_LIGHT_VARIANTS = 4;
    /** Entries not used for this many client ticks are dropped. */
    private static final int MAX_IDLE_TICKS = 20 * 30;

    static boolean active;
    /** True while the game's renderer draws one block into the recorder (the mixin lets that call through). */
    public static boolean recording;

    private static final Long2ObjectOpenHashMap<Entry> entries = new Long2ObjectOpenHashMap<>();
    /** Block states whose model must not be cached (per model object, so a resource reload checks again). */
    private static final Reference2ObjectOpenHashMap<BlockState, BlockStateModel> uncacheable = new Reference2ObjectOpenHashMap<>();

    /** Test hook: compare the cache with the normal drawing for every moving block of the next frame. */
    public static volatile boolean verifyRequested;
    /** Result of the last comparison: blocks compared and blocks whose vertices differ in any value. */
    public static volatile int verifyChecked = -1;
    public static volatile int verifyMismatches = -1;
    private static MovingBlockRecorder verifyA;
    private static MovingBlockRecorder verifyB;

    private static MovingBlockRecorder recorder;
    private static SubmitNodeCollection single;
    private static final PoseStack IDENTITY = new PoseStack();
    private static final PoseStack replayPose = new PoseStack();
    private static final Vector3f p = new Vector3f();
    private static final Vector3f n = new Vector3f();
    private static final byte[] light = new byte[27];
    private static final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private static int tick;

    /** One cached moving block: key = block position; state, seed position, model and biome must match too. */
    private static final class Entry {
        Entry next; // other states seen at the same position
        BlockState state;
        long seedPos;
        BlockStateModel model;
        Object biome;
        boolean ao;
        final byte[] light = new byte[27];
        int lastUsed;

        RenderType[] segType;
        int[] segEnd;
        float[] pos;
        int[] color;
        float[] uv;
        int[] overlay;
        int[] lightCoords;
        float[] normal;

        boolean matches(BlockState s, long seed, BlockStateModel m, Object b, boolean a) {
            return state == s && seedPos == seed && model == m && biome == b && ao == a;
        }
    }

    private MovingBlockCache() {
    }

    static void refresh(boolean on) {
        active = on && !irisShaders();
        if (!active && !entries.isEmpty()) {
            clear();
        }
    }

    static void clear() {
        entries.clear();
        uncacheable.clear();
    }

    /** Every client tick: drop entries that were not used for a while. */
    static void tick() {
        tick++;
        if ((tick & 63) != 0 || entries.isEmpty()) {
            return;
        }
        int oldest = tick - MAX_IDLE_TICKS;
        ObjectIterator<Long2ObjectOpenHashMap.Entry<Entry>> it = entries.long2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            Long2ObjectOpenHashMap.Entry<Entry> me = it.next();
            Entry head = null, tail = null;
            for (Entry e = me.getValue(); e != null; e = e.next) {
                if (e.lastUsed >= oldest) {
                    if (head == null) {
                        head = e;
                    } else {
                        tail.next = e;
                    }
                    tail = e;
                }
            }
            if (head == null) {
                it.remove();
            } else {
                tail.next = null;
                me.setValue(head);
            }
        }
    }

    /**
     * BlockFeatureRenderer.render asks for the moving blocks of this frame: the cached ones are written right here
     * (in list order), the result is what the normal drawing code still has to do (nothing).
     */
    public static List<SubmitNodeStorage.MovingBlockSubmit> draw(BlockFeatureRenderer self, List<SubmitNodeStorage.MovingBlockSubmit> list,
                                                              MultiBufferSource.BufferSource buffers, BlockRenderDispatcher dispatcher,
                                                              OutlineBufferSource outline) {
        if (recording || !active || list.isEmpty()) {
            return list;
        }
        if (entries.size() > MAX_ENTRIES) {
            entries.clear();
        }
        boolean ao = Minecraft.useAmbientOcclusion();
        if (verifyRequested) {
            verify(self, list, dispatcher, outline, ao);
            verifyRequested = false;
        }
        for (int i = 0, size = list.size(); i < size; i++) {
            SubmitNodeStorage.MovingBlockSubmit submit = list.get(i);
            MovingBlockRenderState rs = submit.movingBlockRenderState();
            Entry e = find(self, rs, dispatcher, outline, ao);
            if (e != null) {
                replay(e, submit.pose(), buffers);
            } else {
                drawNormally(self, submit.pose(), rs, buffers, dispatcher, outline);
            }
        }
        return List.of();
    }

    private static Entry find(BlockFeatureRenderer self, MovingBlockRenderState rs, BlockRenderDispatcher dispatcher,
                              OutlineBufferSource outline, boolean ao) {
        BlockState state = rs.blockState;
        BlockStateModel model = dispatcher.getBlockModel(state);
        if (uncacheable.get(state) == model) {
            return null;
        }
        if (!model.getClass().getName().startsWith("net.minecraft.")) {
            uncacheable.put(state, model); // a mod's model may draw differently each time
            return null;
        }
        long key = rs.blockPos.asLong();
        long seed = rs.randomSeedPos.asLong();
        Object biome = rs.biome;
        if (!readLight(rs)) {
            return null;
        }
        Entry head = entries.get(key);
        Entry oldest = null;
        int variants = 0;
        for (Entry e = head; e != null; e = e.next) {
            if (e.matches(state, seed, model, biome, ao)) {
                if (Arrays.equals(e.light, light)) {
                    e.lastUsed = tick;
                    return e;
                }
                variants++;
                if (oldest == null || e.lastUsed < oldest.lastUsed) {
                    oldest = e;
                }
            }
        }
        if (variants >= MAX_LIGHT_VARIANTS) {
            // the light around it changed again: record again into the variant unused for the longest time
            return record(self, rs, dispatcher, outline, oldest, model) ? oldest : null;
        }
        // farms repeat: the light around a moving block usually alternates between a few patterns, each one is kept
        if (variants == 0 && hasAnimatedTexture(model, state, rs.randomSeedPos)) {
            uncacheable.put(state, model); // Sodium only animates textures it saw being drawn
            return null;
        }
        Entry e = new Entry();
        e.state = state;
        e.seedPos = seed;
        e.model = model;
        e.biome = biome;
        e.ao = ao;
        if (!record(self, rs, dispatcher, outline, e, model)) {
            return null;
        }
        e.next = head;
        entries.put(key, e);
        return e;
    }

    /** The light values (sky and block) of the 3x3x3 blocks around the moving block, into {@link #light}. */
    private static boolean readLight(MovingBlockRenderState rs) {
        LevelLightEngine engine = rs.getLightEngine();
        if (engine == null) {
            return false;
        }
        LayerLightEventListener sky = engine.getLayerListener(LightLayer.SKY);
        LayerLightEventListener block = engine.getLayerListener(LightLayer.BLOCK);
        BlockPos o = rs.blockPos;
        int i = 0;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    cursor.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    light[i++] = (byte) (sky.getLightValue(cursor) << 4 | block.getLightValue(cursor));
                }
            }
        }
        return true;
    }

    private static boolean hasAnimatedTexture(BlockStateModel model, BlockState state, BlockPos seedPos) {
        List<BlockModelPart> parts = model.collectParts(RandomSource.create(state.getSeed(seedPos)));
        for (BlockModelPart part : parts) {
            for (BakedQuad q : part.getQuads(null)) {
                if (q.sprite().contents().isAnimated()) {
                    return true;
                }
            }
            for (Direction d : Direction.values()) {
                for (BakedQuad q : part.getQuads(d)) {
                    if (q.sprite().contents().isAnimated()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** The Sodium recorder only when Sodium is there (see SodiumRecorders: no Sodium class may load otherwise). */
    private static MovingBlockRecorder newRecorder() {
        return Compat.SODIUM ? SodiumRecorders.create() : new MovingBlockRecorder();
    }

    private static SubmitNodeCollection single() {
        if (single == null) {
            single = new SubmitNodeCollection(null);
        }
        single.clear();
        return single;
    }

    /** Lets the game's own renderer draw the block once, with an identity pose, into the recorder. */
    private static boolean record(BlockFeatureRenderer self, MovingBlockRenderState rs, BlockRenderDispatcher dispatcher,
                                  OutlineBufferSource outline, Entry e, BlockStateModel model) {
        if (recorder == null) {
            recorder = newRecorder();
        }
        MovingBlockRecorder r = recorder;
        r.reset();
        SubmitNodeCollection c = single();
        c.submitMovingBlock(IDENTITY, rs);
        recording = true;
        try {
            self.render(c, r.source, dispatcher, outline);
        } finally {
            recording = false;
            c.clear();
        }
        if (r.broken) {
            uncacheable.put(rs.blockState, model);
            return false;
        }
        int nv = r.vertices;
        e.segType = Arrays.copyOf(r.segType, r.segments);
        e.segEnd = Arrays.copyOf(r.segEnd, r.segments);
        e.pos = Arrays.copyOf(r.pos, nv * 3);
        e.color = Arrays.copyOf(r.color, nv);
        e.uv = Arrays.copyOf(r.uv, nv * 2);
        e.overlay = Arrays.copyOf(r.overlay, nv);
        e.lightCoords = Arrays.copyOf(r.light, nv);
        e.normal = Arrays.copyOf(r.normal, nv * 3);
        System.arraycopy(light, 0, e.light, 0, 27);
        e.lastUsed = tick;
        RECORDED.inc();
        return true;
    }

    /** Writes the recorded vertices with the frame's pose, the same way the renderers transform them. */
    private static void replay(Entry e, Matrix4f pose, MultiBufferSource.BufferSource buffers) {
        replayPose.setIdentity();
        replayPose.mulPose(pose);
        PoseStack.Pose last = replayPose.last();
        Matrix4f m = last.pose();
        int v = 0;
        for (int s = 0; s < e.segType.length; s++) {
            int end = e.segEnd[s];
            if (end == v) {
                continue;
            }
            VertexConsumer vc = buffers.getBuffer(e.segType[s]);
            for (; v < end; v++) {
                m.transformPosition(e.pos[v * 3], e.pos[v * 3 + 1], e.pos[v * 3 + 2], p);
                last.transformNormal(e.normal[v * 3], e.normal[v * 3 + 1], e.normal[v * 3 + 2], n);
                vc.addVertex(p.x, p.y, p.z, e.color[v], e.uv[v * 2], e.uv[v * 2 + 1], e.overlay[v], e.lightCoords[v],
                        n.x, n.y, n.z);
            }
        }
        REPLAYED.inc();
    }

    /** A block that is not cached: drawn by the game's renderer with its real pose, at its place in the order. */
    private static void drawNormally(BlockFeatureRenderer self, Matrix4f pose, MovingBlockRenderState rs,
                                     MultiBufferSource.BufferSource buffers, BlockRenderDispatcher dispatcher,
                                     OutlineBufferSource outline) {
        SubmitNodeCollection c = single();
        replayPose.setIdentity();
        replayPose.mulPose(pose);
        c.submitMovingBlock(replayPose, rs);
        recording = true; // let the call through unchanged
        try {
            self.render(c, buffers, dispatcher, outline);
        } finally {
            recording = false;
            c.clear();
        }
    }

    /** Every moving block of the list: the normal drawing with its real pose vs. the replay of its recording. */
    private static void verify(BlockFeatureRenderer self, List<SubmitNodeStorage.MovingBlockSubmit> list,
                               BlockRenderDispatcher dispatcher, OutlineBufferSource outline, boolean ao) {
        if (verifyA == null) {
            verifyA = newRecorder();
            verifyB = new MovingBlockRecorder();
        }
        int checked = 0;
        int bad = 0;
        for (SubmitNodeStorage.MovingBlockSubmit submit : list) {
            MovingBlockRenderState rs = submit.movingBlockRenderState();
            Entry e = find(self, rs, dispatcher, outline, ao);
            if (e == null) {
                continue;
            }
            verifyA.reset();
            SubmitNodeCollection c = single();
            replayPose.setIdentity();
            replayPose.mulPose(submit.pose());
            c.submitMovingBlock(replayPose, rs);
            recording = true;
            try {
                self.render(c, verifyA.source, dispatcher, outline);
            } finally {
                recording = false;
                c.clear();
            }
            verifyB.reset();
            replay(e, submit.pose(), verifyB.source);
            checked++;
            if (!same(verifyA, verifyB)) {
                bad++;
            }
        }
        verifyChecked = checked;
        verifyMismatches = bad;
    }

    private static boolean same(MovingBlockRecorder a, MovingBlockRecorder b) {
        if (a.broken || b.broken || a.vertices != b.vertices) {
            return false;
        }
        // segments: same buffers in the same order (empty segments do not count)
        int sa = 0;
        int sb = 0;
        int va = 0;
        int vb = 0;
        while (true) {
            while (sa < a.segments && a.segEnd[sa] == va) {
                sa++;
            }
            while (sb < b.segments && b.segEnd[sb] == vb) {
                sb++;
            }
            if (sa == a.segments || sb == b.segments) {
                if (sa != a.segments || sb != b.segments) {
                    return false;
                }
                break;
            }
            if (a.segType[sa] != b.segType[sb] || a.segEnd[sa] != b.segEnd[sb]) {
                return false;
            }
            va = a.segEnd[sa];
            vb = b.segEnd[sb];
        }
        int n = a.vertices;
        for (int i = 0; i < n * 3; i++) {
            if (a.pos[i] != b.pos[i] || a.normal[i] != b.normal[i]) {
                return false;
            }
        }
        for (int i = 0; i < n * 2; i++) {
            if (a.uv[i] != b.uv[i]) {
                return false;
            }
        }
        for (int i = 0; i < n; i++) {
            if (a.color[i] != b.color[i] || a.overlay[i] != b.overlay[i] || a.light[i] != b.light[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean irisShaders() {
        return Compat.IRIS && IrisCheck.inUse();
    }

    private static final class IrisCheck {
        static boolean inUse() {
            try {
                return net.irisshaders.iris.api.v0.IrisApi.getInstance().isShaderPackInUse();
            } catch (Throwable t) {
                return false;
            }
        }
    }
}
