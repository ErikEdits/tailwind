package com.erikedits.tailwind.mixin.ui;

import com.erikedits.tailwind.ui.Keys;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the Tailwind key bindings to the vanilla list before options.txt is read (same place Fabric API's key
 * binding module uses; both only append their own keys, so they work side by side).
 */
@Mixin(Options.class)
public abstract class OptionsMixin {
    @Mutable
    @Final
    @Shadow
    public KeyMapping[] keyMappings;

    @Inject(method = "load", at = @At("HEAD"))
    private void tailwind$addKeys(CallbackInfo ci) {
        this.keyMappings = Keys.appendTo(this.keyMappings);
    }
}
