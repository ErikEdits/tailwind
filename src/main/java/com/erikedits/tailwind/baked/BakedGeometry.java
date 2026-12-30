package com.erikedits.tailwind.baked;

import com.erikedits.tailwind.mixin.baked.SpriteContentsAccessor;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the vanilla block entity model (the same ModelPart cuboids, poses and texture coordinates the block entity
 * renderer draws) into block model quads on the block atlas copy of its texture.
 *
 * Faces that lie exactly on the block boundary go into the cull lists of their side (culled when a full block
 * covers them, like any block face); all others are never culled. No ambient occlusion: the block entity
 * renderer has none either.
 */
final class BakedGeometry {
    /** Tint indices used for "entity lighting": TINT_BASE + BakedTint.slot (sides, then turned faces). */
    static final int TINT_BASE = 0x4642; // "FB"
    private static final float EPS = 1.0e-5f;

    private BakedGeometry() {
    }

    /**
     * One face of the captured model, positions in block space (0..1), texture coordinates 0..1 of the texture.
     * light = entity light slot (see BakedTint.slot): the side, or the exact direction of a turned face.
     * cube = index of the cube in the model, plane = the cube has no thickness (hanging sign chains).
     */
    record Face(Vector3f[] pos, float[] u, float[] v, Direction dir, boolean flush, int light, int cube, boolean plane) {
    }

    /** All faces of the model part tree, transformed by pose (exactly like ModelPart.render does it). */
    static List<Face> capture(ModelPart root, PoseStack pose) {
        List<Face> faces = new ArrayList<>();
        int[] next = {0};
        root.visit(pose, (p, path, index, cube) -> {
            int id = next[0]++;
            boolean plane = cube.minX == cube.maxX || cube.minY == cube.maxY || cube.minZ == cube.maxZ;
            for (ModelPart.Polygon polygon : cube.polygons) {
                ModelPart.Vertex[] vs = polygon.vertices();
                if (vs.length != 4) {
                    continue;
                }
                Vector3f[] pos = new Vector3f[4];
                float[] u = new float[4];
                float[] v = new float[4];
                for (int i = 0; i < 4; i++) {
                    Vector3f q = p.pose().transformPosition(vs[i].worldX(), vs[i].worldY(), vs[i].worldZ(), new Vector3f());
                    q.set(snap(q.x), snap(q.y), snap(q.z));
                    pos[i] = q;
                    u[i] = vs[i].u();
                    v[i] = vs[i].v();
                }
                if (area(pos) < 1.0e-7f) {
                    continue; // zero-size cube side
                }
                Vector3f n = p.transformNormal(polygon.normal(), new Vector3f());
                Direction dir = Direction.getApproximateNearest(n.x, n.y, n.z);
                faces.add(new Face(pos, u, v, dir, flush(pos, dir), BakedTint.slot(n, dir), id, plane));
            }
        });
        return faces;
    }

    /** Float noise of the rotations removed: values within 1e-5 of a 1/16 step become that step. */
    private static float snap(float c) {
        float r = Math.round(c * 16f) / 16f;
        return Math.abs(r - c) < EPS ? r : c;
    }

    private static float area(Vector3f[] p) {
        Vector3f a = new Vector3f(p[2]).sub(p[0]);
        Vector3f b = new Vector3f(p[3]).sub(p[1]);
        return a.cross(b).length() * 0.5f;
    }

    /** All four corners on the block side the face points to (or less than 1/1000 inside, like shulker boxes). */
    private static boolean flush(Vector3f[] pos, Direction dir) {
        float target = dir.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1f : 0f;
        for (Vector3f p : pos) {
            float c = switch (dir.getAxis()) {
                case X -> p.x;
                case Y -> p.y;
                case Z -> p.z;
            };
            if (Math.abs(c - target) > 1.0e-3f) {
                return false;
            }
        }
        return true;
    }

    /** Most rectangles one material may need after splitting faces with holes (more = keep the renderer). */
    private static final int MAX_PIECES = 512;

    /**
     * The faces as the block entity renderer shows them. Its cutout render types drop texels with alpha &lt; 0.1:
     * faces that are fully transparent in the texture (the inner sides of double chest halves, the hidden rims of
     * the shulker box lid and base) are left out, faces with holes are cut into their solid rectangles, so the baked
     * model can use the solid terrain layer and still looks exactly the same. cutout = false (beds, drawn solid by
     * vanilla): only fully transparent faces are left out (they are hidden inside the bed).
     * noCull = the renderer draws both sides of every face (signs, shulker boxes): a cube without thickness whose
     * texture is only on one side (hanging sign chains) gets that side a second time, facing the other way.
     *
     * @return null when a resource pack texture needs too many pieces (keep the renderer for it)
     */
    static @Nullable List<Face> visible(List<Face> faces, SpriteContents contents, boolean cutout, boolean noCull) {
        NativeImage image = ((SpriteContentsAccessor) contents).tailwind$originalImage();
        int w = contents.width();
        int h = contents.height();
        List<Face> out = new ArrayList<>(faces.size());
        int pieces = 0;
        for (Face f : faces) {
            float uMin = Math.min(Math.min(f.u[0], f.u[1]), Math.min(f.u[2], f.u[3]));
            float uMax = Math.max(Math.max(f.u[0], f.u[1]), Math.max(f.u[2], f.u[3]));
            float vMin = Math.min(Math.min(f.v[0], f.v[1]), Math.min(f.v[2], f.v[3]));
            float vMax = Math.max(Math.max(f.v[0], f.v[1]), Math.max(f.v[2], f.v[3]));
            int x0 = clamp(Math.round(uMin * w), w);
            int x1 = clamp(Math.round(uMax * w), w);
            int y0 = clamp(Math.round(vMin * h), h);
            int y1 = clamp(Math.round(vMax * h), h);
            int cw = x1 - x0;
            int ch = y1 - y0;
            if (cw <= 0 || ch <= 0) {
                continue; // no texels: nothing would be drawn
            }
            boolean[] solid = new boolean[cw * ch];
            int count = 0;
            for (int y = 0; y < ch; y++) {
                for (int x = 0; x < cw; x++) {
                    boolean s = ARGB.alpha(image.getPixel(x0 + x, y0 + y)) >= 26;
                    solid[y * cw + x] = s;
                    if (s) {
                        count++;
                    }
                }
            }
            if (count == 0) {
                continue;
            }
            if (count == solid.length || !cutout) {
                out.add(f);
                pieces++;
                continue;
            }
            // greedy rectangles over the solid texels
            boolean[] used = new boolean[solid.length];
            for (int y = 0; y < ch; y++) {
                for (int x = 0; x < cw; x++) {
                    if (!solid[y * cw + x] || used[y * cw + x]) {
                        continue;
                    }
                    int rw = 1;
                    while (x + rw < cw && solid[y * cw + x + rw] && !used[y * cw + x + rw]) {
                        rw++;
                    }
                    int rh = 1;
                    grow:
                    while (y + rh < ch) {
                        for (int i = 0; i < rw; i++) {
                            int k = (y + rh) * cw + x + i;
                            if (!solid[k] || used[k]) {
                                break grow;
                            }
                        }
                        rh++;
                    }
                    for (int j = 0; j < rh; j++) {
                        for (int i = 0; i < rw; i++) {
                            used[(y + j) * cw + x + i] = true;
                        }
                    }
                    out.add(piece(f, uMin, uMax, vMin, vMax, (x0 + x) / (float) w, (x0 + x + rw) / (float) w,
                            (y0 + y) / (float) h, (y0 + y + rh) / (float) h));
                    if (++pieces > MAX_PIECES) {
                        return null;
                    }
                }
            }
        }
        if (noCull) {
            addBackSides(out);
        }
        return out;
    }

    /** Planes seen from behind: vanilla draws them without culling, so the textured side shows from both sides. */
    private static void addBackSides(List<Face> faces) {
        Map<Integer, Integer> sides = new HashMap<>();
        for (Face f : faces) {
            if (f.plane) {
                sides.merge(f.cube, 1 << f.dir.ordinal(), (a, b) -> a | b);
            }
        }
        int n = faces.size();
        for (int i = 0; i < n; i++) {
            Face f = faces.get(i);
            if (f.plane && Integer.bitCount(sides.get(f.cube)) == 1) {
                // reversed corners = the same texels facing the other way; the light stays the front's, like the
                // entity shader that lights both sides with the face normal
                faces.add(new Face(new Vector3f[]{f.pos[3], f.pos[2], f.pos[1], f.pos[0]},
                        new float[]{f.u[3], f.u[2], f.u[1], f.u[0]}, new float[]{f.v[3], f.v[2], f.v[1], f.v[0]},
                        f.dir.getOpposite(), false, f.light, f.cube, true));
            }
        }
    }

    private static int clamp(int c, int size) {
        return Math.max(0, Math.min(size, c));
    }

    /** The part of face f that shows the texture rectangle [pu0, pu1] x [pv0, pv1] (same corner order and winding). */
    private static Face piece(Face f, float uMin, float uMax, float vMin, float vMax, float pu0, float pu1, float pv0, float pv1) {
        // affine map texture coordinates -> position through corners 0, 1, 2
        float du1 = f.u[1] - f.u[0], dv1 = f.v[1] - f.v[0];
        float du2 = f.u[2] - f.u[0], dv2 = f.v[2] - f.v[0];
        float det = du1 * dv2 - du2 * dv1;
        Vector3f e1 = new Vector3f(f.pos[1]).sub(f.pos[0]);
        Vector3f e2 = new Vector3f(f.pos[2]).sub(f.pos[0]);
        Vector3f[] pos = new Vector3f[4];
        float[] u = new float[4];
        float[] v = new float[4];
        for (int i = 0; i < 4; i++) {
            u[i] = Math.abs(f.u[i] - uMin) < Math.abs(f.u[i] - uMax) ? pu0 : pu1;
            v[i] = Math.abs(f.v[i] - vMin) < Math.abs(f.v[i] - vMax) ? pv0 : pv1;
            float du = u[i] - f.u[0], dv = v[i] - f.v[0];
            float a = (du * dv2 - du2 * dv) / det;
            float b = (du1 * dv - du * dv1) / det;
            Vector3f p = new Vector3f(f.pos[0]).add(e1.x * a + e2.x * b, e1.y * a + e2.y * b, e1.z * a + e2.z * b);
            p.set(snap(p.x), snap(p.y), snap(p.z));
            pos[i] = p;
        }
        return new Face(pos, u, v, f.dir, f.flush, f.light, f.cube, f.plane);
    }

    /**
     * Builds the block model. tinted = per-side brightness through the tint index (see BakedTint) and no block
     * shading; otherwise normal block shading and no tint.
     */
    static BlockStateModel build(List<Face> faces, TextureAtlasSprite sprite, TextureAtlasSprite particle, boolean tinted) {
        @SuppressWarnings("unchecked")
        List<BakedQuad>[] byDir = new List[6];
        for (int i = 0; i < 6; i++) {
            byDir[i] = new ArrayList<>();
        }
        List<BakedQuad> unculled = new ArrayList<>();
        for (Face f : faces) {
            long[] uv = new long[4];
            for (int i = 0; i < 4; i++) {
                uv[i] = UVPair.pack(sprite.getU(f.u[i]), sprite.getV(f.v[i]));
            }
            BakedQuad quad = new BakedQuad(f.pos[0], f.pos[1], f.pos[2], f.pos[3], uv[0], uv[1], uv[2], uv[3],
                    tinted ? TINT_BASE + f.light : -1, f.dir, sprite, !tinted, 0);
            (f.flush ? byDir[f.dir.ordinal()] : unculled).add(quad);
        }
        @SuppressWarnings("unchecked")
        List<BakedQuad>[] frozen = new List[6];
        for (int i = 0; i < 6; i++) {
            frozen[i] = List.copyOf(byDir[i]);
        }
        Part part = new Part(frozen, List.copyOf(unculled), particle);
        return new Model(part);
    }

    /** One model part with no ambient occlusion. */
    record Part(List<BakedQuad>[] byDir, List<BakedQuad> unculled, TextureAtlasSprite particle) implements BlockModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? unculled : byDir[direction.ordinal()];
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public TextureAtlasSprite particleIcon() {
            return particle;
        }
    }

    /** The block state model handed to the chunk mesher (one part, no random variants). */
    record Model(Part part) implements BlockStateModel {
        @Override
        public void collectParts(RandomSource random, List<BlockModelPart> list) {
            list.add(part);
        }

        @Override
        public TextureAtlasSprite particleIcon() {
            return part.particle;
        }

        int quadCount() {
            int n = part.unculled.size();
            for (List<BakedQuad> l : part.byDir) {
                n += l.size();
            }
            return n;
        }
    }
}
