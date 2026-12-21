package com.nadia.utm.mixin.compat.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nadia.utm.behavior.parkour.Physics;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.ContraptionCollider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ContraptionCollider.class, remap = false)
public abstract class ContraptionColliderMixin {
    @WrapOperation(method = "collideEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getDeltaMovement()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 utm$perTickVelocity(Entity entity, Operation<Vec3> original) {
        return Physics.controls(entity) ? Physics.perTickVelocity() : original.call(entity);
    }

    @WrapOperation(method = "collideEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void utm$adoptVelocity(Entity entity, Vec3 motion, Operation<Void> original) {
        if (Physics.controls(entity)) Physics.adoptVelocity(motion);
        else original.call(entity, motion);
    }

    @WrapOperation(method = "collideEntities", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/AbstractContraptionEntity;getContactPointMotion(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 utm$platform(AbstractContraptionEntity contraption, Vec3 position, Operation<Vec3> original) {
        Vec3 motion = original.call(contraption, position);
        if (!Physics.controlsAt(position)) return motion;
        Physics.contraptionContact(motion);
        return Vec3.ZERO;
    }
}
