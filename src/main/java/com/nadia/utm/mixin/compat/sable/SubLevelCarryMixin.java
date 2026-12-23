package com.nadia.utm.mixin.compat.sable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nadia.utm.behavior.parkour.Cast;
import com.nadia.utm.behavior.parkour.Physics;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = SubLevelEntityCollision.class, remap = false)
public class SubLevelCarryMixin {
    @WrapOperation(method = "collide", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/sublevel/SubLevel;lastPose()Ldev/ryanhcode/sable/companion/math/Pose3dc;"))
    private static Pose3dc utm$previousStepPose(SubLevel subLevel, Operation<Pose3dc> original) {
        return Physics.ownCollision ? Cast.previousPose(subLevel) : original.call(subLevel);
    }

    @WrapOperation(method = "collide", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/sublevel/SubLevel;logicalPose()Ldev/ryanhcode/sable/companion/math/Pose3d;"))
    private static Pose3d utm$currentStepPose(SubLevel subLevel, Operation<Pose3d> original) {
        return Physics.ownCollision ? Cast.pose(subLevel) : original.call(subLevel);
    }

    @ModifyVariable(method = "collide", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private static Vec3 utm$noStaleVelocity(Vec3 velocity) {
        return Physics.ownCollision ? Vec3.ZERO : velocity;
    }
}
