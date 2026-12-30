package com.erikedits.tailwind.clientwork;

import com.mojang.blaze3d.audio.Library;
import net.minecraft.client.sounds.ChannelAccess;

/** Added to ChannelAccess: a handle that gets its OpenAL source later, on the sound thread. */
public interface AsyncChannels {
    ChannelAccess.ChannelHandle tailwind$createHandleNow(Library.Pool pool);
}
