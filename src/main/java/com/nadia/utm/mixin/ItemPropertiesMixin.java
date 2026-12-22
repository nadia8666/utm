package com.nadia.utm.mixin;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemProperties.class, remap = false)
public abstract class ItemPropertiesMixin {
    @Inject(method = "getProperty", at = @At("HEAD"), cancellable = true)
    private static void utm$noBlockingPose(ItemStack stack, ResourceLocation id, CallbackInfoReturnable<ItemPropertyFunction> cir) {
        if (id.getPath().equals("blocking")) cir.setReturnValue(null);
    }
}
