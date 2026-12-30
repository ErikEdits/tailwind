package com.erikedits.tailwind.mixin.ui;

import com.erikedits.tailwind.ui.BundledLang;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;

/**
 * Without Fabric API nobody adds a mod's assets to the resource manager, so Tailwind's lang files would never be
 * read. This fills in Tailwind keys from the jar where no resource pack provided them (with Fabric API every key
 * is already there and nothing changes; resource packs can still override every text).
 */
@Mixin(ClientLanguage.class)
public abstract class ClientLanguageMixin {
    @Inject(method = "loadFrom", at = @At(value = "INVOKE", target = "Lnet/minecraft/locale/DeprecatedTranslationsInfo;loadFromDefaultResource()Lnet/minecraft/locale/DeprecatedTranslationsInfo;"))
    private static void tailwind$bundledLang(ResourceManager resourceManager, List<String> languages, boolean rightToLeft,
                                            CallbackInfoReturnable<ClientLanguage> cir, @Local Map<String, String> map) {
        BundledLang.fill(languages, map);
    }
}
