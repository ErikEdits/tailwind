package com.erikedits.tailwind.mixin.clientwork.probe;

import com.erikedits.tailwind.clientwork.Probe;
import net.minecraft.network.PacketListener;
import net.minecraft.network.PacketProcessor;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Diagnostic: every handler (also a bundle's sub-packets) starts its own time segment (see Probe). */
@Mixin(PacketUtils.class)
public abstract class ProbePacketUtilsMixin {
    @Inject(method = "ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            at = @At("RETURN"), require = 0)
    private static <T extends PacketListener> void tailwind$handler(Packet<T> packet, T listener, PacketProcessor processor, CallbackInfo ci) {
        Probe.handlerStart(packet);
    }
}
