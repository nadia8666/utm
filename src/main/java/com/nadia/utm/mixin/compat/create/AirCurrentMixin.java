package com.nadia.utm.mixin.compat.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nadia.utm.behavior.parkour.Physics;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AirCurrent.class, remap = false)
public abstract class AirCurrentMixin {
    @WrapOperation(method = "tickAffectedEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getDeltaMovement()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 utm$tickVel(Entity entity, Operation<Vec3> original) {
        return Physics.controls(entity) ? Physics.perTickVelocity() : original.call(entity);
    }

    @WrapOperation(method = "tickAffectedEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void utm$hiimAIRFLOWBUILDING(Entity entity, Vec3 deltaMovement, Operation<Void> original) {
        if (Physics.controls(entity)) Physics.airflow(Physics.perTickVelocity(), deltaMovement);
        else original.call(entity, deltaMovement);
    }
}
