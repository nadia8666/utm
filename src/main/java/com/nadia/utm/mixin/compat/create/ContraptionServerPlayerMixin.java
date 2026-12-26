package com.nadia.utm.mixin.compat.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nadia.utm.config.utmServerConfig;
import com.simibubi.create.content.contraptions.ContraptionCollider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ContraptionCollider.class, remap = false)
public class ContraptionServerPlayerMixin {
    @WrapOperation(method = "collideEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isAlive()Z"))
    private static boolean utm$clientOwnsContraption(Entity entity, Operation<Boolean> original) {
        if (entity instanceof ServerPlayer && utmServerConfig.parkourEnabled()) return false;
        return original.call(entity);
    }
}
