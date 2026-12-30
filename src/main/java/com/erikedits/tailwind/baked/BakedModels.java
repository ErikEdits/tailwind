package com.erikedits.tailwind.baked;

import com.erikedits.tailwind.Tailwind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.shulker.ShulkerModel;
import net.minecraft.client.model.object.chest.ChestModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.client.renderer.blockentity.SignRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.util.RandomSource;
import net.minecraft.util.SpecialDates;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.block.TrappedChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The baked models of every block state that can be baked, rebuilt after each resource reload (render thread).
 *
 * Built in two steps because the block atlas and the block models of a reload are applied in an unknown order:
 * {@link #onAtlasReloaded()} makes the models from the new block atlas sprites, {@link #onBlockModelsReloaded()}
 * notes the block states whose own block model draws something (a resource pack that gives chests a real block
 * model: those are left alone). The map the builder threads read is replaced as a whole (volatile).
 */
public final class BakedModels {
    /** One block state: the kind and its two variants (entity lighting / block shading). */
    public static final class Entry {
        public final BakedKind kind;
        final BlockStateModel tinted;
        final BlockStateModel shaded;
        final int quads;

        Entry(BakedKind kind, BlockStateModel tinted, BlockStateModel shaded, int quads) {
            this.kind = kind;
            this.tinted = tinted;
            this.shaded = shaded;
            this.quads = quads;
        }

        public BlockStateModel model(boolean entityShading) {
            return entityShading ? tinted : shaded;
        }
    }

    private static volatile Map<BlockState, Entry> map = new Reference2ObjectOpenHashMap<>();
    private static Map<BlockState, Entry> candidates = new Reference2ObjectOpenHashMap<>();
    private static Set<BlockState> ownModel = new ReferenceOpenHashSet<>();
    /** Types a resource pack customises for ETF/EMF (see PackCheck); index = BakedKind.ordinal(). */
    static volatile boolean[] customised = new boolean[BakedKind.VALUES.length];

    private BakedModels() {
    }

    /** The entry of a block state or null (not bakeable, texture missing or not solid). Any thread. */
    public static @Nullable Entry get(BlockState state) {
        return map.get(state);
    }

    public static int size() {
        return map.size();
    }

    // ---- reload steps (render thread)

    public static void onAtlasReloaded() {
        try {
            candidates = buildAll();
            customised = PackCheck.check(Minecraft.getInstance().getResourceManager());
        } catch (Throwable t) {
            Tailwind.LOG.error("Tailwind: could not build the baked block entity models; baking is off until the next resource reload", t);
            candidates = new Reference2ObjectOpenHashMap<>();
        }
        publish();
    }

    public static void onBlockModelsReloaded() {
        try {
            ownModel = statesWithOwnModel(candidates.keySet().isEmpty() ? allStates() : candidates.keySet());
        } catch (Throwable t) {
            Tailwind.LOG.error("Tailwind: could not check the block models of baked block entities", t);
            ownModel = new ReferenceOpenHashSet<>();
        }
        publish();
    }

    private static void publish() {
        Reference2ObjectOpenHashMap<BlockState, Entry> next = new Reference2ObjectOpenHashMap<>(candidates.size());
        candidates.forEach((state, e) -> {
            if (!ownModel.contains(state)) {
                next.put(state, e);
            }
        });
        map = next;
        Baked.modelsChanged();
    }

    // ---- building

    /** Vanilla blocks only: a modded chest may look different and has its own renderer. */
    private static boolean vanilla(Block b) {
        return BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals("minecraft");
    }

    private static List<BlockState> allStates() {
        List<BlockState> list = new ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (vanilla(b) && kindOf(b) != null) {
                list.addAll(b.getStateDefinition().getPossibleStates());
            }
        }
        return list;
    }

    static @Nullable BakedKind kindOf(Block b) {
        if (b instanceof ChestBlock || b instanceof EnderChestBlock) {
            return BakedKind.CHEST;
        }
        if (b instanceof ShulkerBoxBlock) {
            return BakedKind.SHULKER_BOX;
        }
        if (b instanceof BedBlock) {
            return BakedKind.BED;
        }
        if (b instanceof SignBlock) {
            return BakedKind.SIGN;
        }
        return null;
    }

    private static Set<BlockState> statesWithOwnModel(Iterable<BlockState> states) {
        Set<BlockState> set = new ReferenceOpenHashSet<>();
        BlockModelShaper shaper = Minecraft.getInstance().getModelManager().getBlockModelShaper();
        RandomSource random = RandomSource.create(42L);
        List<BlockModelPart> parts = new ArrayList<>();
        for (BlockState s : states) {
            parts.clear();
            shaper.getBlockModel(s).collectParts(random, parts);
            for (BlockModelPart p : parts) {
                boolean any = !p.getQuads(null).isEmpty();
                for (Direction d : Direction.values()) {
                    any |= !p.getQuads(d).isEmpty();
                }
                if (any) {
                    set.add(s);
                    break;
                }
            }
        }
        if (!set.isEmpty()) {
            Tailwind.LOG.info("Tailwind: {} chest/shulker box/bed states have their own block model (resource pack); they are not baked", set.size());
        }
        return set;
    }

    private static Map<BlockState, Entry> buildAll() {
        TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        boolean xmas = SpecialDates.isExtendedChristmas(); // same as ChestRenderer (decided at each reload)
        Map<BlockState, Entry> out = new Reference2ObjectOpenHashMap<>();
        Map<Object, Entry> byKey = new HashMap<>();
        Map<Material, Boolean> usable = new HashMap<>();
        List<String> skipped = new ArrayList<>();

        ModelPart chestSingle = ChestModel.createSingleBodyLayer().bakeRoot();
        ModelPart chestLeft = ChestModel.createDoubleBodyLeftLayer().bakeRoot();
        ModelPart chestRight = ChestModel.createDoubleBodyRightLayer().bakeRoot();
        ModelPart shulker = ShulkerModel.createBoxLayer().bakeRoot();
        ModelPart bedHead = BedRenderer.createHeadLayer().bakeRoot();
        ModelPart bedFoot = BedRenderer.createFootLayer().bakeRoot();
        ModelPart signStanding = SignRenderer.createSignLayer(true).bakeRoot();
        ModelPart signWall = SignRenderer.createSignLayer(false).bakeRoot();
        Map<HangingSignRenderer.AttachmentType, ModelPart> hanging = new HashMap<>();
        for (HangingSignRenderer.AttachmentType t : HangingSignRenderer.AttachmentType.values()) {
            hanging.put(t, HangingSignRenderer.createHangingSignLayer(t).bakeRoot());
        }

        for (Block block : BuiltInRegistries.BLOCK) {
            BakedKind kind = kindOf(block);
            if (kind == null || !vanilla(block)) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                Material material;
                Object key;
                ModelPart root;
                PoseStack pose = new PoseStack();
                switch (kind) {
                    case CHEST -> {
                        ChestType type = state.hasProperty(ChestBlock.TYPE) ? state.getValue(ChestBlock.TYPE) : ChestType.SINGLE;
                        Direction facing = state.getValue(ChestBlock.FACING);
                        material = Sheets.chooseMaterial(chestMaterial(block, xmas), type);
                        root = type == ChestType.LEFT ? chestLeft : type == ChestType.RIGHT ? chestRight : chestSingle;
                        key = List.of(material, type, facing);
                        // ChestRenderer.submit
                        pose.translate(0.5F, 0.5F, 0.5F);
                        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
                        pose.translate(-0.5F, -0.5F, -0.5F);
                    }
                    case SHULKER_BOX -> {
                        DyeColor color = ((ShulkerBoxBlock) block).getColor();
                        Direction facing = state.getValue(ShulkerBoxBlock.FACING);
                        material = color == null ? Sheets.DEFAULT_SHULKER_TEXTURE_LOCATION : Sheets.getShulkerBoxMaterial(color);
                        root = shulker;
                        key = List.of(material, facing);
                        // ShulkerBoxRenderer.prepareModel with progress 0 (lid at its rest pose)
                        pose.translate(0.5F, 0.5F, 0.5F);
                        pose.scale(0.9995F, 0.9995F, 0.9995F);
                        pose.mulPose(facing.getRotation());
                        pose.scale(1.0F, -1.0F, -1.0F);
                        pose.translate(0.0F, -1.0F, 0.0F);
                    }
                    case BED -> {
                        DyeColor color = ((BedBlock) block).getColor();
                        Direction facing = state.getValue(BedBlock.FACING);
                        boolean head = state.getValue(BedBlock.PART) == BedPart.HEAD;
                        material = Sheets.getBedMaterial(color);
                        root = head ? bedHead : bedFoot;
                        key = List.of(material, facing, head);
                        // BedRenderer.preparePose (world beds are drawn without the foot offset)
                        pose.translate(0.0F, 0.5625F, 0.0F);
                        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
                        pose.translate(0.5F, 0.5F, 0.5F);
                        pose.mulPose(Axis.ZP.rotationDegrees(180.0F + facing.toYRot()));
                        pose.translate(-0.5F, -0.5F, -0.5F);
                    }
                    case SIGN -> {
                        SignBlock sign = (SignBlock) block;
                        WoodType wood = sign.type();
                        float rot = -sign.getYRotationDegrees(state);
                        if (block instanceof CeilingHangingSignBlock || block instanceof WallHangingSignBlock) {
                            HangingSignRenderer.AttachmentType att = HangingSignRenderer.AttachmentType.byBlockState(state);
                            material = Sheets.getHangingSignMaterial(wood);
                            root = hanging.get(att);
                            key = List.of(material, att, rot);
                            // HangingSignRenderer.translateSign + submitSign (scale 1)
                            pose.translate(0.5F, 0.9375F, 0.5F);
                            pose.mulPose(Axis.YP.rotationDegrees(rot));
                            pose.translate(0.0F, -0.3125F, 0.0F);
                            pose.scale(1.0F, -1.0F, -1.0F);
                        } else {
                            boolean standing = block instanceof StandingSignBlock;
                            material = Sheets.getSignMaterial(wood);
                            root = standing ? signStanding : signWall;
                            key = List.of(material, standing, rot);
                            // SignRenderer.translateSign + submitSign (scale 2/3)
                            pose.translate(0.5F, 0.5F, 0.5F);
                            pose.mulPose(Axis.YP.rotationDegrees(rot));
                            if (!standing) {
                                pose.translate(0.0F, -0.3125F, -0.4375F);
                            }
                            pose.scale(0.6666667F, -0.6666667F, -0.6666667F);
                        }
                    }
                    default -> throw new IllegalStateException();
                }
                Entry e = byKey.get(key);
                if (e == null) {
                    if (byKey.containsKey(key)) {
                        continue;
                    }
                    e = build(kind, root, pose, material, atlas, usable, skipped);
                    byKey.put(key, e);
                    if (e == null) {
                        continue;
                    }
                }
                out.put(state, e);
            }
        }
        int quads = 0;
        for (Entry e : byKey.values()) {
            if (e != null) {
                quads += e.quads;
            }
        }
        Tailwind.LOG.info("Tailwind: baked models for {} block states ({} models, {} quads){}", out.size(), byKey.size(), quads,
                skipped.isEmpty() ? "" : "; kept with their renderer (texture missing or too complex): " + String.join(", ", skipped));
        return out;
    }

    private static @Nullable Entry build(BakedKind kind, ModelPart root, PoseStack pose, Material material, TextureAtlas atlas,
                                         Map<Material, Boolean> usable, List<String> skipped) {
        if (Boolean.FALSE.equals(usable.get(material))) {
            return null;
        }
        TextureAtlasSprite sprite = atlas.getSprite(BakedSprites.spriteId(material));
        List<BakedGeometry.Face> faces = null;
        if (!sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
            // beds are drawn solid by vanilla (entitySolid), chests and shulker boxes with cutout
            faces = BakedGeometry.visible(BakedGeometry.capture(root, pose), sprite.contents(), kind != BakedKind.BED,
                    kind == BakedKind.SIGN || kind == BakedKind.SHULKER_BOX);
        }
        if (faces == null || faces.isEmpty()) {
            if (usable.put(material, false) == null) {
                skipped.add(material.texture().toString());
            }
            return null;
        }
        usable.put(material, true);
        BlockStateModel tinted = BakedGeometry.build(faces, sprite, sprite, true);
        BlockStateModel shaded = BakedGeometry.build(faces, sprite, sprite, false);
        return new Entry(kind, tinted, shaded, ((BakedGeometry.Model) tinted).quadCount());
    }

    /** ChestRenderer.getChestMaterial, by block instead of block entity. */
    private static ChestRenderState.ChestMaterialType chestMaterial(Block block, boolean xmas) {
        if (block instanceof EnderChestBlock) {
            return ChestRenderState.ChestMaterialType.ENDER_CHEST;
        }
        if (xmas) {
            return ChestRenderState.ChestMaterialType.CHRISTMAS;
        }
        if (block instanceof TrappedChestBlock) {
            return ChestRenderState.ChestMaterialType.TRAPPED;
        }
        if (block instanceof CopperChestBlock copper) {
            return switch (copper.getState()) {
                case UNAFFECTED -> ChestRenderState.ChestMaterialType.COPPER_UNAFFECTED;
                case EXPOSED -> ChestRenderState.ChestMaterialType.COPPER_EXPOSED;
                case WEATHERED -> ChestRenderState.ChestMaterialType.COPPER_WEATHERED;
                case OXIDIZED -> ChestRenderState.ChestMaterialType.COPPER_OXIDIZED;
            };
        }
        return ChestRenderState.ChestMaterialType.REGULAR;
    }
}
