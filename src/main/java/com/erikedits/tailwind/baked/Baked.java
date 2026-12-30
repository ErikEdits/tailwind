package com.erikedits.tailwind.baked;

import com.erikedits.tailwind.Tailwind;
import com.erikedits.tailwind.compat.Compat;
import com.erikedits.tailwind.config.BakedSettings;
import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.config.TailwindConfig;
import com.erikedits.tailwind.core.Hooks;
import com.erikedits.tailwind.mixin.baked.ItemBlockRenderTypesAccessor;
import com.erikedits.tailwind.mixin.baked.LevelRendererInvoker;
import com.erikedits.tailwind.stats.Stats;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.HashMap;
import java.util.Map;

/**
 * Start-up and shared state of the "baked" area: chests, shulker boxes and beds drawn as part of the
 * chunk mesh instead of by their block entity renderer every frame.
 *
 * How it fits together:
 *  - BakedSprites: the entity textures are added to the block atlas (mixin SpriteSourceListMixin)
 *  - BakedModels: after each resource reload, block models are made from the vanilla entity models
 *  - BakeDecision: the chunk builders (vanilla SectionCompilerMixin, Sodium ChunkBuilderMeshingTaskMixin) use the
 *    baked model and leave the block entity out of the section's block entity list
 *  - Lids: chests / shulker boxes whose lid moves are switched back to the renderer (section rebuild) and baked
 *    again once closed
 *  - settings changes rebuild every section with such block entities (no restart, no F3+A)
 */
public final class Baked {
    static final Stats.Counter BAKED = Stats.gauge("baked.baked");
    static final Stats.Counter DYNAMIC = Stats.gauge("baked.dynamic");
    static final Stats.Counter REBUILDS = Stats.counter("baked.rebuilds");

    /** Anything is baked at all (master switches). Read by the builder threads. */
    static volatile boolean active;
    private static volatile boolean chests, shulkerBoxes, beds, signs;
    /** Use the tinted (entity lighting) variant; false with block shading or while a shader pack is on. */
    static volatile boolean entityShading = true;
    static volatile double animationDistanceSq = 32 * 32;

    private static int signature = Integer.MIN_VALUE;
    private static long rebuildsTotal;
    private static boolean shaders;
    private static int countdown;
    private static Map<Block, ChunkSectionLayer> bedLayers;

    private Baked() {
    }

    public static void init() {
        Config.onChange(Baked::configChanged);
        Hooks.onClientTick(Baked::tick);
        Hooks.onLevelChange(level -> Lids.clear());
        if (Compat.SODIUM) {
            SodiumBaked.register();
        }
    }

    public static boolean on(BakedKind kind) {
        return switch (kind) {
            case CHEST -> chests;
            case SHULKER_BOX -> shulkerBoxes;
            case BED -> beds;
            case SIGN -> signs;
        };
    }

    /** Section rebuilds caused by baking since the start (tests, debugging). */
    public static long rebuildsTotal() {
        return rebuildsTotal;
    }

    /** Chests / shulker boxes currently switched to their renderer because the lid moves. */
    public static int dynamicCount() {
        return Lids.dynamicCount();
    }

    // ---- hooks from the mixins

    /** Lid block event on the client (chests, ender chests, shulker boxes). */
    public static void onLidEvent(BlockEntity be, boolean open) {
        if (Minecraft.getInstance().isSameThread()) {
            Lids.onLidEvent(be, open);
        }
    }

    /** The player is about to use (right-click) this block entity. */
    public static void onUse(BlockEntity be) {
        if (active && Minecraft.getInstance().isSameThread()) {
            Lids.prewarm(be);
        }
    }

    /** The sign's board is part of the chunk mesh: its renderer draws only the text. Render thread. */
    public static boolean signBoardBaked(BlockState state) {
        if (!signs) {
            return false;
        }
        BakedModels.Entry e = BakedModels.get(state);
        return e != null && e.kind == BakedKind.SIGN;
    }

    /** New baked models after a resource reload. */
    static void modelsChanged() {
        signature = Integer.MIN_VALUE;
        refresh(Config.get());
    }

    // ---- state

    private static void configChanged(TailwindConfig cfg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && !mc.isSameThread()) {
            mc.execute(() -> refresh(Config.get()));
        } else {
            refresh(cfg);
        }
    }

    private static void refresh(TailwindConfig cfg) {
        BakedSettings s = cfg.baked;
        // Enhanced/Better Block Entities bake these block entities themselves: leave it to them
        boolean master = cfg.general.enabled && s.enabled && !Compat.ENHANCED_BLOCK_ENTITIES && !Compat.BETTER_BLOCK_ENTITIES;
        boolean[] custom = s.respectCustomPacks ? BakedModels.customised : new boolean[BakedKind.VALUES.length];
        chests = master && s.chests && !custom[BakedKind.CHEST.ordinal()];
        shulkerBoxes = master && s.shulkerBoxes && !custom[BakedKind.SHULKER_BOX.ordinal()];
        beds = master && s.beds && !custom[BakedKind.BED.ordinal()];
        signs = master && s.signs && !custom[BakedKind.SIGN.ordinal()];
        active = chests || shulkerBoxes || beds || signs;
        entityShading = s.matchEntityShading && !shaders;
        // a moving lid is drawn by the renderer: never farther than the block entity distance limit allows
        int anim = Math.min(s.animationDistance, storageDistance(cfg));
        animationDistanceSq = (double) anim * anim;
        int sig = (chests ? 1 : 0) | (shulkerBoxes ? 2 : 0) | (beds ? 4 : 0) | (signs ? 16 : 0) | (entityShading ? 8 : 0);
        if (sig != signature) {
            signature = sig;
            setBedLayers(beds);
            rebuildAll();
        }
    }

    /**
     * blockEntities.storageDistance (blockentities area): chests and shulker boxes farther away are not drawn by
     * their renderer, so a lid there stays baked (closed) instead of disappearing. 64 = vanilla = no limit.
     */
    private static int storageDistance(TailwindConfig cfg) {
        int d = cfg.blockEntities.storageDistance;
        return d >= 64 ? Integer.MAX_VALUE : d;
    }

    /**
     * Beds are in vanilla's cutout layer (their block model is empty, so it never mattered). Baked bed quads are
     * solid like the renderer's (entitySolid): the solid layer avoids alpha-tested mip edges and is cheaper.
     */
    private static void setBedLayers(boolean solid) {
        Map<Block, ChunkSectionLayer> map = ItemBlockRenderTypesAccessor.tailwind$typeByBlock();
        if (bedLayers == null) {
            bedLayers = new HashMap<>();
            for (Block b : BuiltInRegistries.BLOCK) {
                if (b instanceof BedBlock && map.containsKey(b)) {
                    bedLayers.put(b, map.get(b));
                }
            }
        }
        bedLayers.forEach((b, layer) -> map.put(b, solid ? ChunkSectionLayer.SOLID : layer));
    }

    private static void tick() {
        boolean nowShaders = Compat.IRIS && BakedIris.shadersOn();
        if (nowShaders != shaders) {
            shaders = nowShaders;
            refresh(Config.get());
        }
        Lids.tick();
        if (--countdown <= 0) {
            countdown = 20;
            countBaked();
        }
    }

    // ---- section rebuilds

    /** Rebuilds the section of pos. important = caused by the player (done at once, never throttled). */
    static void rebuild(BlockPos pos, boolean important) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        ((LevelRendererInvoker) mc.levelRenderer).tailwind$setSectionDirty(
                SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getY()),
                SectionPos.blockToSectionCoord(pos.getZ()), important);
        REBUILDS.inc();
        rebuildsTotal++;
    }

    /** Rebuilds every loaded section that has a chest, shulker box or bed (after a settings change or reload). */
    static void rebuildAll() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || mc.levelRenderer == null || !mc.isSameThread()) {
            return;
        }
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        LongOpenHashSet sections = new LongOpenHashSet();
        forEachLoaded(level, be -> {
            if (BakedModels.kindOf(be.getBlockState().getBlock()) != null) {
                BlockPos p = be.getBlockPos();
                sections.add(SectionPos.asLong(SectionPos.blockToSectionCoord(p.getX()), SectionPos.blockToSectionCoord(p.getY()),
                        SectionPos.blockToSectionCoord(p.getZ())));
            }
        });
        LevelRendererInvoker lr = (LevelRendererInvoker) mc.levelRenderer;
        sections.forEach(l -> lr.tailwind$setSectionDirty(SectionPos.x(l), SectionPos.y(l), SectionPos.z(l), false));
        REBUILDS.add(sections.size());
        rebuildsTotal += sections.size();
        Tailwind.LOG.debug("Tailwind: baked block entities: {} sections rebuilt", sections.size());
    }

    private static void countBaked() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        DYNAMIC.set(Lids.dynamicCount());
        if (level == null || !active) {
            BAKED.set(0);
            return;
        }
        long[] n = new long[1];
        forEachLoaded(level, be -> {
            BakedModels.Entry e = BakedModels.get(be.getBlockState());
            if (e != null && on(e.kind) && !((BakedMark) be).tailwind$dynamic()) {
                n[0]++;
            }
        });
        BAKED.set(n[0]);
    }

    private static void forEachLoaded(ClientLevel level, java.util.function.Consumer<BlockEntity> action) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos cam = BlockPos.containing(mc.gameRenderer.getMainCamera().position());
        int cx = SectionPos.blockToSectionCoord(cam.getX());
        int cz = SectionPos.blockToSectionCoord(cam.getZ());
        int r = mc.options.getEffectiveRenderDistance() + 2;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk != null) {
                    for (BlockEntity be : chunk.getBlockEntities().values()) {
                        action.accept(be);
                    }
                }
            }
        }
    }
}
