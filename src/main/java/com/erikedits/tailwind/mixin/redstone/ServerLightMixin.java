package com.erikedits.tailwind.mixin.redstone;

import com.erikedits.tailwind.redstone.ServerLight;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.BitSet;
import java.util.Iterator;

/**
 * Light update packets: rebuild only what the new light really changes (see ServerLight). readSectionList queues the
 * server's data for a section and then marks the 27 sections around it dirty; the data is compared with the client's
 * just before it is queued.
 */
@Mixin(ClientPacketListener.class)
public abstract class ServerLightMixin {
    @WrapOperation(method = "readSectionList",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/lighting/LevelLightEngine;queueSectionData(Lnet/minecraft/world/level/LightLayer;Lnet/minecraft/core/SectionPos;Lnet/minecraft/world/level/chunk/DataLayer;)V"))
    private void tailwind$compareLight(LevelLightEngine engine, LightLayer layer, SectionPos pos, DataLayer data,
                                      Operation<Void> original,
                                      int chunkX, int chunkZ, LevelLightEngine engine2, LightLayer layer2, BitSet mask,
                                      BitSet emptyMask, Iterator<byte[]> updates, boolean markDirty) {
        if (markDirty && ServerLight.active()) {
            ServerLight.compare(pos.asLong(), data, engine.getLayerListener(layer).getDataLayerData(pos));
        }
        original.call(engine, layer, pos, data);
    }

    @WrapOperation(method = "readSectionList",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;setSectionDirtyWithNeighbors(III)V"))
    private void tailwind$markLightDirty(ClientLevel level, int x, int y, int z, Operation<Void> original) {
        if (!ServerLight.active() || !ServerLight.markDirty(level, x, y, z, SectionPos.asLong(x, y, z))) {
            original.call(level, x, y, z);
        }
    }
}
