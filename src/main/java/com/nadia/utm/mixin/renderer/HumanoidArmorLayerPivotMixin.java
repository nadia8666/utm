package com.nadia.utm.mixin.renderer;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nadia.utm.client.renderer.gear.FiguraPivots;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = HumanoidArmorLayer.class, remap = false)
public class HumanoidArmorLayerPivotMixin {
    @WrapMethod(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V")
    private void utm$gogglesPivot(PoseStack pose, MultiBufferSource buffer, LivingEntity entity, EquipmentSlot slot, int light, HumanoidModel<?> armor,
                                  float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch,
                                  Operation<Void> original) {
        Runnable render = () -> original.call(pose, buffer, entity, slot, light, armor, limbSwing, limbSwingAmount, partialTick, age, headYaw, headPitch);
        if (slot == EquipmentSlot.HEAD && ((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> model
                && FiguraPivots.isGoggles(entity.getItemBySlot(slot)))
            FiguraPivots.at(entity, FiguraPivots.GOGGLES, model.head, pose, render);
        else
            render.run();
    }
}
