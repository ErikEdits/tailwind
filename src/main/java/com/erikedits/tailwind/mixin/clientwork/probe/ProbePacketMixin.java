package com.erikedits.tailwind.mixin.clientwork.probe;

import com.erikedits.tailwind.clientwork.Probe;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Diagnostic: time of each queued packet on the main thread (see Probe). */
@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
public abstract class ProbePacketMixin {
    @Shadow
    @Final
    private Packet<?> packet;

    @Inject(method = "handle", at = @At("HEAD"), require = 0)
    private void tailwind$begin(CallbackInfo ci) {
        Probe.packetStart(this.packet);
    }

    @Inject(method = "handle", at = @At("RETURN"), require = 0)
    private void tailwind$end(CallbackInfo ci) {
        Probe.packetEnd();
    }
}
