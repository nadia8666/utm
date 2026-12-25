package com.nadia.utm.mixin.compat.sable;

import com.llamalad7.mixinextras.sugar.Local;
import com.nadia.utm.behavior.parkour.Physics;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SubLevelEntityCollision.class, remap = false)
public class SubLevelDetachMixin {
    @Inject(method = "collide", at = @At("HEAD"), cancellable = true)
    private static void utm$ownShipPhysics(CallbackInfoReturnable<SubLevelEntityCollision.CollisionInfo> cir,
                                           @Local(argsOnly = true, ordinal = 0) Vec3 motion) {
        if (!Physics.ownCollision) return;

        SubLevelEntityCollision.CollisionInfo info = new SubLevelEntityCollision.CollisionInfo();
        info.motion = motion;
        cir.setReturnValue(info);
    }
}
