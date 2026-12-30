package com.erikedits.tailwind.mixin.clientwork.sound;

import com.mojang.blaze3d.audio.Channel;
import net.minecraft.client.sounds.ChannelAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChannelAccess.ChannelHandle.class)
public interface ChannelHandleAccessor {
    @Accessor("channel")
    void tailwind$setChannel(Channel channel);

    @Accessor("stopped")
    void tailwind$setStopped(boolean stopped);
}
