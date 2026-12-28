package com.nadia.utm.mixin.renderer;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nadia.utm.client.renderer.gear.FiguraPivots;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = CustomHeadLayer.class, remap = false)
public class CustomHeadLayerPivotMixin {
    @WrapMethod(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V")
    private void utm$gogglesPivot(PoseStack pose, MultiBufferSource buffer, int light, LivingEntity entity, float limbSwing, float limbSwingAmount,
                                  float partialTick, float age, float headYaw, float headPitch, Operation<Void> original) {
        Runnable render = () -> original.call(pose, buffer, light, entity, limbSwing, limbSwingAmount, partialTick, age, headYaw, headPitch);
        EntityModel<?> model = ((RenderLayer<?, ?>) (Object) this).getParentModel();
        if (model instanceof HeadedModel headed && FiguraPivots.isGoggles(entity.getItemBySlot(EquipmentSlot.HEAD))) // TODO: curios support
            FiguraPivots.at(entity, FiguraPivots.GOGGLES, headed.getHead(), pose, render);
        else
            render.run();
    }
}
