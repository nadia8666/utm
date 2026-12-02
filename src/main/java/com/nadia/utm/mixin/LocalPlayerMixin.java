package com.nadia.utm.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.nadia.utm.behavior.parkour.MovementController;

import net.minecraft.client.player.LocalPlayer;

@Mixin(value = LocalPlayer.class, remap = false)
public abstract class LocalPlayerMixin {
    @Inject(method = "aiStep", at = @At("HEAD"), cancellable = true)
    public void utm$parkourStep(CallbackInfo ci) {
        ci.cancel();

        //MovementController.onTick((LocalPlayer) (Object) this);
    }
}
