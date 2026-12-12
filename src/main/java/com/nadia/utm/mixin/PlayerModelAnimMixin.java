package com.nadia.utm.mixin;

import com.nadia.utm.client.animation.AnimationController;
import com.nadia.utm.client.animation.Animator;
import com.nadia.utm.client.animation.FirstPersonBody;
import com.nadia.utm.client.animation.PoseApplier;
import com.nadia.utm.config.utmClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerModel.class, remap = false)
public abstract class PlayerModelAnimMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"), cancellable = true)
    private void utm$animate(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof AbstractClientPlayer player)) return;
        if (!utmClientConfig.ANIMATION_SYSTEM.getAsBoolean()) return;

        Animator animator = AnimationController.get(player);
        if (animator == null || !animator.hasActive()) return;

        boolean firstPerson = FirstPersonBody.rendering && player == Minecraft.getInstance().player;
        PoseApplier.apply((PlayerModel<?>) (Object) this, animator.evaluate(firstPerson), netHeadYaw, headPitch);
        ci.cancel();
    }
}
