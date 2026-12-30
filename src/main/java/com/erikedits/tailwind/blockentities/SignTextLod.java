package com.erikedits.tailwind.blockentities;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Sign text is the expensive part of a sign: up to 8 lines of glyph quads (9 times that for glowing text with
 * an outline) laid out every frame. Vanilla draws it as far as the sign itself (64 blocks), where the letters
 * are one or two pixels high. Here:
 *  - beyond {@code signTextDistance} the sign is drawn without text,
 *  - the side that faces away from the camera is not drawn (the board hides it anyway),
 *  - empty lines are not submitted at all (see AbstractSignRendererMixin).
 */
public final class SignTextLod {
    static final Stats.Counter NO_TEXT = Stats.counter("blockentities.sign_text_skipped");
    static final Stats.Counter BACK_SIDE = Stats.counter("blockentities.sign_back_skipped");

    /** Squared text distance; +inf = like vanilla. Written by the config listener. */
    static volatile double textDistSq = Double.POSITIVE_INFINITY;
    static volatile boolean active;

    /** The camera must be this far in front of or behind the board before the other side is dropped. */
    private static final double SIDE_MARGIN = 0.2;

    /** Stops at the first character: accept() then returns false for any line with text. */
    private static final FormattedCharSink STOP = (index, style, codePoint) -> false;

    private SignTextLod() {
    }

    /** True for a line without a single character (most sign lines, and every line of an unused back side). */
    public static boolean isEmpty(FormattedCharSequence text) {
        return text == FormattedCharSequence.EMPTY || text.accept(STOP);
    }

    /** Called at the end of AbstractSignRenderer.extractRenderState (render thread). */
    public static void apply(SignBlockEntity sign, SignRenderState state, Vec3 camera) {
        if (!active || !Config.enabled()) {
            return;
        }
        BlockPos p = sign.getBlockPos();
        BlockState bs = state.blockState;
        double dx = camera.x - (p.getX() + 0.5);
        double dy = camera.y - (p.getY() + 0.5);
        double dz = camera.z - (p.getZ() + 0.5);
        if (dx * dx + dy * dy + dz * dz > textDistSq) {
            if (state.frontText != null || state.backText != null) {
                NO_TEXT.inc();
            }
            state.frontText = null;
            state.backText = null;
            return;
        }
        if (!(bs.getBlock() instanceof SignBlock signBlock)) {
            return;
        }
        // Same geometry as SignBlockEntity.isFacingFrontText, but from the camera and with a dead zone.
        Vec3 c = signBlock.getSignHitboxCenterPosition(bs);
        double rx = camera.x - (p.getX() + c.x);
        double rz = camera.z - (p.getZ() + c.z);
        double yaw = Math.toRadians(signBlock.getYRotationDegrees(bs));
        double side = -Math.sin(yaw) * rx + Math.cos(yaw) * rz;
        if (side > SIDE_MARGIN) {
            if (state.backText != null) {
                state.backText = null;
                BACK_SIDE.inc();
            }
        } else if (side < -SIDE_MARGIN) {
            if (state.frontText != null) {
                state.frontText = null;
                BACK_SIDE.inc();
            }
        }
    }
}
