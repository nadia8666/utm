package com.nadia.utm.mixin.compat.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nadia.utm.behavior.parkour.Physics;
import com.simibubi.create.content.contraptions.ContraptionCollider;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ContraptionCollider.class, remap = false)
public class ContraptionColliderMixin {
    @WrapOperation(method = "collideEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isAlive()Z"))
    private static boolean utm$ownContraptionPhysics(Entity entity, Operation<Boolean> original) {
        return !Physics.controls(entity) && original.call(entity);
    }
}
