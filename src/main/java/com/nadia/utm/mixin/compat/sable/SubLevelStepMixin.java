package com.nadia.utm.mixin.compat.sable;

import com.nadia.utm.behavior.parkour.HumanoidPhysics;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SubLevelEntityCollision.class, remap = false)
public class SubLevelStepMixin {
    @Inject(method = "tryStepUp", at = @At("HEAD"), cancellable = true)
    private static void utm$ownStepUp(CallbackInfoReturnable<Boolean> cir) {
        if (HumanoidPhysics.ownCollision) cir.setReturnValue(false);
    }
}
