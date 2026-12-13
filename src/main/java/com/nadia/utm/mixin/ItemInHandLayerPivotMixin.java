package com.nadia.utm.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nadia.utm.client.animation.*;
import com.nadia.utm.config.utmClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemInHandLayer.class, remap = false)
public abstract class ItemInHandLayerPivotMixin<T extends LivingEntity, M extends EntityModel<T> & ArmedModel> {
    @Shadow
    @Final
    private ItemInHandRenderer itemInHandRenderer;

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void utm$renderWithItemPivot(
            LivingEntity livingEntity,
            ItemStack itemStack,
            ItemDisplayContext displayContext,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        if (itemStack.isEmpty() || !utmClientConfig.ANIMATION_SYSTEM.getAsBoolean()) return;
        if (!(livingEntity instanceof AbstractClientPlayer player)) return;

        Animator animator = AnimationController.get(player);
        if (animator == null) return;

        Bone pivot = arm == HumanoidArm.RIGHT ? Bone.RIGHT_ITEM_PIVOT : Bone.LEFT_ITEM_PIVOT;
        Pose pose = animator.evaluate(FirstPersonBody.rendering && player == Minecraft.getInstance().player);
        int index = pivot.ordinal();
        if (!pose.touched[index]) return;

        poseStack.pushPose();
        ((ItemInHandLayer<?, ?>) (Object) this).getParentModel().translateToHand(arm, poseStack);
        poseStack.translate(
                pose.position[index][0] / 16.0f,
                pose.position[index][1] / 16.0f,
                pose.position[index][2] / 16.0f
        );
        poseStack.mulPose(pose.rotation[index]);
        poseStack.scale(pose.scale[index][0], pose.scale[index][1], pose.scale[index][2]);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0f));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
        poseStack.translate((arm == HumanoidArm.LEFT ? -1.0f : 1.0f) / 16.0f, 0.125f, 0.0f);
        itemInHandRenderer.renderItem(livingEntity, itemStack, displayContext, arm == HumanoidArm.LEFT, poseStack, buffer, packedLight);
        poseStack.popPose();
        ci.cancel();
    }
}
