package com.nadia.utm.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nadia.utm.behavior.parkour.HUD;
import com.nadia.utm.behavior.slop.KirkerHUD;
import com.nadia.utm.config.utmServerConfig;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Gui.class, remap = false)
public class GuiMixin {
    // I learned while making this...
    //and it doesnt work anyways. So. Who cares.

    /*
    @Definition(id = "crosshairPickEntity", field = "Lnet/minecraft/client/Minecraft;crosshairPickEntity:Lnet/minecraft/world/entity/Entity;")
    @Definition(id = "minecraft", field = "Lnet/minecraft/client/gui/Gui;minecraft:Lnet/minecraft/client/Minecraft;")
    @Definition(id = "LivingEntity", type = LivingEntity.class)
    @Definition(id = "f", method = "Lnet/minecraft/client/player/LocalPlayer;getAttackStrengthScale(F)F")
    @Expression({"this.minecraft.crosshairPickEntity != null", "this.minecraft.crosshairPickEntity instanceof LivingEntity", "f >= 1.0"})
    @ModifyExpressionValue(method = "renderCrosshair", at = @At(value = "MIXINEXTRAS:EXPRESSION"))
    private boolean condition(boolean original) {

        return original || (this.minecraft.player.getInventory().getSelected().is(utmTools.SWORD2.ITEM()));
   }
    */

    //                    if ((this.minecraft.crosshairPickEntity != null && this.minecraft.crosshairPickEntity instanceof LivingEntity && f >= 1.0F) || this.minecraft.player.getInventory().getSelected().is(utmTools.SWORD2.ITEM())) {
    //Big Mambo rewrite this code so its not poop and stupid // no need! its DISABLED.

/*
     @Definition(id = "f", local = @Local(type = float.class))
     @Expression("f < 1.0")
      @ModifyExpressionValue(method = "renderCrosshair", at = @At(value = "MIXINEXTRAS:EXPRESSION"))
      private boolean condition(boolean original) {
        // still not what i wanted so i am going to kill myself
         return original || (this.minecraft.player.getInventory().getSelected().is(utmTools.SWORD_OF_KIRK.ITEM()));
     }

*/

    @ModifyExpressionValue(method = "renderCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
    private boolean utm$showInThirdPerson(boolean original) {
        return original || utmServerConfig.parkourEnabled();
    }

    @WrapOperation(method = "renderCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void utm$parkourCursor(GuiGraphics guiGraphics, ResourceLocation sprite, int x, int y, int width, int height, Operation<Void> original) {
        if (utmServerConfig.parkourEnabled()) HUD.drawCursor(guiGraphics);
        else original.call(guiGraphics, sprite, x, y, width, height);
    }

    @Inject(method = "renderCrosshair", at = @At(value = "TAIL"))
    private void enhancedAttackIndicator$showPlus(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        KirkerHUD.kirk(guiGraphics);
    }
}
