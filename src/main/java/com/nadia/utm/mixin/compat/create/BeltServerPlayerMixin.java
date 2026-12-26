package com.nadia.utm.mixin.compat.create;

import com.nadia.utm.config.utmServerConfig;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.BeltMovementHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BeltMovementHandler.class, remap = false)
public class BeltServerPlayerMixin {
    @Inject(method = "transportEntity", at = @At("HEAD"), cancellable = true)
    private static void utm$clientOwnsBelt(BeltBlockEntity belt, Entity entity, BeltMovementHandler.TransportedEntityInfo info, CallbackInfo ci) {
        if (entity instanceof ServerPlayer && utmServerConfig.parkourEnabled()) ci.cancel();
    }
}
