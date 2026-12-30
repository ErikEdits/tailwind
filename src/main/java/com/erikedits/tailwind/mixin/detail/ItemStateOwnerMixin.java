package com.erikedits.tailwind.mixin.detail;

import com.erikedits.tailwind.detail.ItemStatePool;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.FireworkRocketRenderState;
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.entity.state.ItemDisplayEntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Every entity render state that owns item states takes them from {@link ItemStatePool} during the world's entity extract. */
@Mixin({LivingEntityRenderState.class, ArmedEntityRenderState.class, HoldingEntityRenderState.class, AvatarRenderState.class,
        ItemClusterRenderState.class, ItemFrameRenderState.class, ItemDisplayEntityRenderState.class, ThrownItemRenderState.class,
        FireworkRocketRenderState.class})
public abstract class ItemStateOwnerMixin {
    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "()Lnet/minecraft/client/renderer/item/ItemStackRenderState;"))
    private static ItemStackRenderState tailwind$pooledItemState(Operation<ItemStackRenderState> original) {
        if (!ItemStatePool.active()) {
            return original.call();
        }
        ItemStackRenderState s = ItemStatePool.poll();
        if (s == null) {
            s = original.call();
        }
        ItemStatePool.lend(s);
        return s;
    }
}
