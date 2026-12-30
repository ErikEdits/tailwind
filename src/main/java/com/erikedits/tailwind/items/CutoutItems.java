package com.erikedits.tailwind.items;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ARGB;

import java.util.List;

/**
 * Opaque items without depth sorting.
 *
 * Vanilla draws every flat (sprite) item model with Sheets.translucentItemSheet(), a render type that sorts all
 * its quads back to front every frame (MeshData.sortQuads), for every dropped item, framed item and held item in
 * view. Most item textures have no see-through pixels at all: every pixel is either fully opaque or so
 * transparent that the shader throws it away (alpha below 0.1). For those the blending and the sorting change
 * nothing, so they can be drawn like block items already are (the entity cutout pipeline on the item atlas):
 * same texture, same lighting, same fog, same glint, no sorting. Like vanilla's item type it writes into the
 * item entity target (used by Improved Transparency) and is drawn at the moment vanilla draws the items, so
 * what ends up in front of what is unchanged.
 *
 * The check runs when item models are baked (every resource reload, so resource packs count), over every pixel
 * of every animation frame of every sprite of the model. Sprites with smoothly blended animation frames only
 * pass when each pixel keeps its opacity in all frames.
 */
public final class CutoutItems {
    /** Highest alpha (0..255) both item shaders discard (they drop pixels with alpha below 0.1). */
    private static final int CLEAR_MAX = 25;

    private static RenderType cutout;

    private CutoutItems() {
    }

    /** The render type used instead of the translucent item sheet (render thread). */
    public static RenderType type() {
        RenderType t = cutout;
        if (t == null) {
            RenderSetup setup = RenderSetup.builder(RenderPipelines.ENTITY_CUTOUT)
                    .withTexture("Sampler0", TextureAtlas.LOCATION_ITEMS)
                    .setOutputTarget(OutputTarget.ITEM_ENTITY_TARGET)
                    .useLightmap()
                    .useOverlay()
                    .affectsCrumbling()
                    .setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
                    .createRenderSetup();
            t = RenderType.create("tailwind_item_cutout", setup);
            cutout = t;
        }
        return t;
    }

    /** True for the cutout item type (without creating it). */
    public static boolean is(RenderType type) {
        return type != null && type == cutout;
    }

    /**
     * Bake time, any thread: true when the model may be drawn without blending. Every quad must use an
     * item-atlas sprite whose pixels are only "opaque" or "discarded".
     */
    public static boolean eligible(List<BakedQuad> quads) {
        if (quads.isEmpty()) {
            return false;
        }
        TextureAtlasSprite checkedA = null;
        TextureAtlasSprite checkedB = null;
        try {
            for (BakedQuad quad : quads) {
                TextureAtlasSprite sprite = quad.sprite();
                if (sprite == checkedA || sprite == checkedB) {
                    continue;
                }
                if (!TextureAtlas.LOCATION_ITEMS.equals(sprite.atlasLocation()) || !opaqueOrClear(sprite.contents())) {
                    return false;
                }
                checkedB = checkedA;
                checkedA = sprite;
            }
            return true;
        } catch (Throwable t) {
            // image already freed or in another format: keep vanilla
            return false;
        }
    }

    private static boolean opaqueOrClear(SpriteContents contents) {
        NativeImage image = contents.originalImage;
        int w = contents.width();
        int h = contents.height();
        if (image == null || w <= 0 || h <= 0) {
            return false;
        }
        int cols = Math.max(1, image.getWidth() / w);
        int rows = Math.max(1, image.getHeight() / h);
        // blended animations mix neighbouring frames, so a pixel must keep its opacity in every frame
        boolean blended = contents.animatedTexture != null && contents.animatedTexture.interpolateFrames;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int first = -1;
                for (int fy = 0; fy < rows; fy++) {
                    for (int fx = 0; fx < cols; fx++) {
                        int a = ARGB.alpha(image.getPixel(fx * w + x, fy * h + y));
                        int kind;
                        if (a == 255) {
                            kind = 1;
                        } else if (a <= CLEAR_MAX) {
                            kind = 0;
                        } else {
                            return false;
                        }
                        if (first < 0) {
                            first = kind;
                        } else if (blended && kind != first) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }
}
