package com.nadia.utm.mixin.compat.sophisticatedbackpacks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nadia.utm.client.animation.FirstPersonBody;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.client.render.BackpackLayerRenderer;
import net.p3pp3rf1y.sophisticatedbackpacks.client.render.IBackpackModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BackpackLayerRenderer.class, remap = false)
public class BackpackLayerRendererMixin {
    @Inject(method = "renderBackpack", at = @At("HEAD"), cancellable = true)
    private static void utm$cancelParkourBackpack(EntityModel<LivingEntity> parentModel, LivingEntity livingEntity, PoseStack matrixStack, MultiBufferSource buffer, int packedLight, ItemStack backpack, boolean wearsArmor, IBackpackModel model, CallbackInfo ci) {
        if (livingEntity instanceof LocalPlayer player && FirstPersonBody.enabled(Minecraft.getInstance()))
            ci.cancel();
    }
}
