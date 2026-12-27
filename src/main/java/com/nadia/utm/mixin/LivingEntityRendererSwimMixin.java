package com.nadia.utm.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nadia.utm.behavior.parkour.States;
import com.nadia.utm.client.animation.SwimPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntityRenderer.class, remap = false)
public class LivingEntityRendererSwimMixin {
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V"))
    private void utm$ladderTilt(LivingEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (entity != Minecraft.getInstance().player) return;

        Quaternionf tilt = States.pipeClimb.tilt();
        if (tilt != null) pose.mulPose(tilt);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
    private void utm$swimFromHead(LivingEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player && ((LivingEntityRenderer<?, ?>) (Object) this).getModel() instanceof PlayerModel<?> model)
            SwimPose.apply(player, model, pose, partialTick);
    }
}
