package com.erikedits.tailwind.mixin.clientwork.sound;

import com.erikedits.tailwind.clientwork.AsyncChannels;
import com.erikedits.tailwind.clientwork.Sounds;
import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.Library;
import net.minecraft.client.sounds.ChannelAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Set;
import java.util.concurrent.Executor;

@Mixin(ChannelAccess.class)
public abstract class ChannelAccessMixin implements AsyncChannels {
    @Shadow
    @Final
    private Set<ChannelAccess.ChannelHandle> channels;

    @Shadow
    @Final
    Library library;

    @Shadow
    @Final
    Executor executor;

    /**
     * Same as vanilla's createHandle, but the handle is returned at once. The source is acquired by the first task
     * of the handle on the sound thread; the handle's own tasks (volume, position, buffer, play) are queued after it
     * on the same thread, so they find the source. No source free (pool full): the handle counts as stopped and
     * vanilla's tick removes the sound, as if it had ended.
     */
    @Override
    public ChannelAccess.ChannelHandle tailwind$createHandleNow(Library.Pool pool) {
        ChannelAccess self = (ChannelAccess) (Object) this;
        ChannelAccess.ChannelHandle handle = self.new ChannelHandle(null);
        this.executor.execute(() -> {
            Channel channel = this.library.acquireChannel(pool);
            if (channel != null) {
                ((ChannelHandleAccessor) handle).tailwind$setChannel(channel);
                this.channels.add(handle);
            } else {
                ((ChannelHandleAccessor) handle).tailwind$setStopped(true);
                Sounds.ASYNC_NO_CHANNEL.incAtomic();
            }
        });
        return handle;
    }
}
