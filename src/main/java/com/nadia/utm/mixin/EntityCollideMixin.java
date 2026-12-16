package com.nadia.utm.mixin;

import com.nadia.utm.behavior.parkour.Physics;
import com.nadia.utm.config.utmServerConfig;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Entity.class, remap = false)
public abstract class EntityCollideMixin {
    @Inject(method = "collide", at = @At("HEAD"), cancellable = true)
    private void utm$ownCollision(Vec3 vec, CallbackInfoReturnable<Vec3> cir) {
        if (!utmServerConfig.parkourEnabled()) return;

        if (!Physics.ownCollision || !((Object) this instanceof LocalPlayer)) return;

        if (vec.distanceToSqr(Physics.ownMove) <= 1.0E-10) {
            cir.setReturnValue(vec);
            return;
        }

        Entity self = (Entity) (Object) this;
        AABB box = self.getBoundingBox();
        cir.setReturnValue(Entity.collideBoundingBox(self, vec, box, self.level(),
                self.level().getEntityCollisions(self, box.expandTowards(vec))));
    }

    @ModifyVariable(method = "setOnGroundWithMovement", at = @At("HEAD"), argsOnly = true)
    private boolean utm$ownGround(boolean onGround) {
        if (!utmServerConfig.parkourEnabled()) return onGround;

        return Physics.ownCollision && (Object) this instanceof LocalPlayer ? Physics.moveGrounded || onGround : onGround;
    }

    @Inject(method = "lerpMotion(DDD)V", at = @At("TAIL"))
    private void utm$adoptExternalVelocity(double x, double y, double z, CallbackInfo ci) {
        if (utmServerConfig.parkourEnabled() && (Object) this instanceof LocalPlayer player)
            Physics.adoptPacketVelocity(player, new Vec3(x, y, z));
    }
}
