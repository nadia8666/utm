package com.nadia.utm.mixin.renderer;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nadia.utm.client.renderer.gear.FiguraPivots;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.client.render.BackpackLayerRenderer;
import net.p3pp3rf1y.sophisticatedbackpacks.client.render.IBackpackModel;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = BackpackLayerRenderer.class, remap = false)
public class BackpackPivotMixin {
    @WrapMethod(method = "renderBackpack")
    private static <T extends LivingEntity, M extends EntityModel<T>> void utm$backpackPivot(
            M parent, LivingEntity entity, PoseStack pose, MultiBufferSource buffer, int light, ItemStack stack, boolean worn, IBackpackModel backpack,
            Operation<Void> original) {
        Runnable render = () -> original.call(parent, entity, pose, buffer, light, stack, worn, backpack);
        if (parent instanceof HumanoidModel<?> model)
            FiguraPivots.at(entity, FiguraPivots.BACKPACK, model.body, pose, render);
        else
            render.run();
    }
}
