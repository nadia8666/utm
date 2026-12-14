package com.nadia.utm.mixin;

import com.nadia.utm.behavior.parkour.HumanoidPhysics;
import com.nadia.utm.behavior.parkour.MovementController;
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
        if (!MovementController.enabled()) return;

        if (!HumanoidPhysics.ownCollision || !((Object) this instanceof LocalPlayer)) return;

        if (vec.distanceToSqr(HumanoidPhysics.ownMove) <= 1.0E-10) {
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
        if (!MovementController.enabled()) return onGround;

        return HumanoidPhysics.ownCollision && (Object) this instanceof LocalPlayer ? HumanoidPhysics.moveGrounded || onGround : onGround;
    }

    @Inject(method = "lerpMotion(DDD)V", at = @At("TAIL"))
    private void utm$adoptExternalVelocity(double x, double y, double z, CallbackInfo ci) {
        if (MovementController.enabled() && (Object) this instanceof LocalPlayer player)
            HumanoidPhysics.adoptPacketVelocity(player, new Vec3(x, y, z));
    }
}
