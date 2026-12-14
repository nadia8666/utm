package com.nadia.utm.mixin.compat.sable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nadia.utm.behavior.parkour.FixedSim;
import com.nadia.utm.behavior.parkour.HumanoidPhysics;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SubLevelEntityCollision.class, remap = false)
public class SubLevelCarryMixin {
    @WrapOperation(method = "collide", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/sublevel/SubLevel;lastPose()Ldev/ryanhcode/sable/companion/math/Pose3dc;"))
    private static Pose3dc utm$carryPerStep(SubLevel subLevel, Operation<Pose3dc> original) {
        Pose3dc last = original.call(subLevel);
        if (!HumanoidPhysics.ownCollision) return last;

        return new Pose3d(last).lerp(subLevel.logicalPose(), 1 - 20.0 / FixedSim.TICK_RATE, new Pose3d());
    }
}
