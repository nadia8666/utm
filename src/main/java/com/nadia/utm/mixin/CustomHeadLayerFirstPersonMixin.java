package com.nadia.utm.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nadia.utm.client.animation.FirstPersonBody;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CustomHeadLayer.class, remap = false)
public abstract class CustomHeadLayerFirstPersonMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void utm$hideHeadItems(PoseStack poseStack, MultiBufferSource buffer, int packedLight, LivingEntity entity,
                                   float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch,
                                   CallbackInfo ci) {
        if (FirstPersonBody.rendering) ci.cancel();
    }
}
