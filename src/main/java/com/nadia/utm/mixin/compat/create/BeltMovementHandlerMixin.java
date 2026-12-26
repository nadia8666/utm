package com.nadia.utm.mixin.compat.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nadia.utm.behavior.parkour.Physics;
import com.simibubi.create.content.kinetics.belt.transport.BeltMovementHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BeltMovementHandler.class, remap = false)
public abstract class BeltMovementHandlerMixin {
    @WrapOperation(method = "transportEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private static void utm$carry(Entity entity, MoverType type, Vec3 movement, Operation<Void> original) {
        if (Physics.controls(entity)) Physics.carry(movement.multiply(1, 0, 1));
        else original.call(entity, type, movement);
    }

    @WrapOperation(method = "transportEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void utm$keepMotion(Entity entity, Vec3 motion, Operation<Void> original) {
        if (!Physics.controls(entity)) original.call(entity, motion);
    }

    @WrapOperation(method = "transportEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;setDeltaMovement(DDD)V"))
    private static void utm$keepVelocity(Entity entity, double x, double y, double z, Operation<Void> original) {
        if (!Physics.controls(entity)) original.call(entity, x, y, z);
    }

    @WrapOperation(method = "transportEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;setPos(DDD)V"))
    private static void utm$skipSlopeLift(Entity entity, double x, double y, double z, Operation<Void> original) {
        if (!Physics.controls(entity)) original.call(entity, x, y, z);
    }

    @WrapOperation(method = "transportEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;setOnGround(Z)V"))
    private static void utm$ownGround(Entity entity, boolean onGround, Operation<Void> original) {
        if (!Physics.controls(entity)) original.call(entity, onGround);
    }
}