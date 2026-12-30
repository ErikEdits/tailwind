package com.erikedits.tailwind.redstone;

import com.erikedits.tailwind.stats.Stats;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Block light changes in the client world (LevelChunk.setBlockState asks the light engine to check the changed
 * block). The server works out the same light and sends every light section it changed
 * (ClientboundLightUpdatePacket), so for a far block the client's own result is only an early guess that the
 * server's data replaces a tick or two later. Far changes skip that guess; near ones (what the player builds or
 * breaks) are computed at once as in vanilla. ServerLight then rebuilds exactly the sections the server's light
 * changed.
 */
public final class ClientLight {
    public static final Stats.Counter SKIPPED = Stats.counter("redstone.client_light_checks_skipped");

    static volatile double limitSq;

    private ClientLight() {
    }

    /** True = let the client's light engine check this changed block (vanilla); false = leave it to the server. */
    public static boolean check(Level level, BlockPos pos) {
        double lim = limitSq;
        if (lim <= 0 || !level.isClientSide()) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (level != mc.level || mc.getConnection() == null || !mc.isSameThread()) {
            return true;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        if (!camera.isInitialized()) {
            return true;
        }
        Vec3 c = camera.position();
        double dx = pos.getX() + 0.5 - c.x, dy = pos.getY() + 0.5 - c.y, dz = pos.getZ() + 0.5 - c.z;
        if (dx * dx + dy * dy + dz * dz <= lim) {
            return true;
        }
        SKIPPED.inc();
        return false;
    }
}
