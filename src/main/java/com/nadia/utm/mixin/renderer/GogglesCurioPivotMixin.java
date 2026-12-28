package com.nadia.utm.mixin.renderer;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nadia.utm.client.renderer.gear.FiguraPivots;
import com.simibubi.create.compat.curios.GogglesCurioRenderer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import top.theillusivec4.curios.api.SlotContext;

@Mixin(value = GogglesCurioRenderer.class, remap = false)
public class GogglesCurioPivotMixin {
    @WrapMethod(method = "render")
    private <T extends LivingEntity, M extends EntityModel<T>> void utm$gogglesPivot(
            ItemStack stack, SlotContext context, PoseStack pose, RenderLayerParent<T, M> parent, MultiBufferSource buffer, int light,
            float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch, Operation<Void> original) {
        Runnable render = () -> original.call(stack, context, pose, parent, buffer, light, limbSwing, limbSwingAmount, partialTick, age, headYaw, headPitch);
        if (parent.getModel() instanceof HumanoidModel<?> model)
            FiguraPivots.at(context.entity(), FiguraPivots.GOGGLES, model.head, pose, render);
        else
            render.run();
    }
}
