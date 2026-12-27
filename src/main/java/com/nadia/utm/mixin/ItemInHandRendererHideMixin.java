package com.nadia.utm.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nadia.utm.client.animation.FirstPersonBody;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemInHandRenderer.class, remap = false)
public abstract class ItemInHandRendererHideMixin {
    @Shadow
    private void renderMap(PoseStack poseStack, MultiBufferSource buffer, int combinedLight, ItemStack stack) {
    }

    @Inject(method = "renderItem", at = @At("HEAD"), cancellable = true)
    private void utm$heldMap(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack poseStack, MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (FirstPersonBody.rendering && entity.isUsingItem() && stack.is(Items.SPYGLASS)) {
            ci.cancel();
            return;
        }

        if (!(stack.getItem() instanceof MapItem) || context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
            return;

        poseStack.pushPose();
        renderMap(poseStack, buffer, light, stack);
        poseStack.popPose();
        ci.cancel();
    }

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void utm$hideVanillaHands(float partialTicks, PoseStack poseStack, MultiBufferSource.BufferSource buffer, LocalPlayer player, int combinedLight, CallbackInfo ci) {
        if (FirstPersonBody.enabled(Minecraft.getInstance())) ci.cancel();
    }
}
