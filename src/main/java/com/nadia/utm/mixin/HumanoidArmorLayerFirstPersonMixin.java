package com.nadia.utm.mixin;

import com.nadia.utm.client.animation.FirstPersonBody;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HumanoidArmorLayer.class, remap = false)
public abstract class HumanoidArmorLayerFirstPersonMixin {
    @Inject(method = "setPartVisibility", at = @At("TAIL"))
    private void utm$hideArmorHeadAndTorso(HumanoidModel<?> model, EquipmentSlot slot, CallbackInfo ci) {
        if (!FirstPersonBody.rendering) return;

        model.head.visible = false;
        model.hat.visible = false;
        model.body.visible = false;
        if (FirstPersonBody.hideLegs) {
            model.leftLeg.visible = false;
            model.rightLeg.visible = false;
        }
    }
}
