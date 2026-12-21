package com.nadia.utm.mixin;

import com.nadia.utm.registry.dimension.utmDimensions;
import com.nadia.utm.util.Eyes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Entity.class, remap = false)
public abstract class EntityMixin {
    @Shadow
    public abstract Level level();

    @Inject(method = "shouldRenderAtSqrDistance", at = @At("RETURN"), cancellable = true)
    private void utm$forceRenderSqr(double distance, CallbackInfoReturnable<Boolean> cir) {
        if (level().dimension().equals(utmDimensions.SPACE_KEY))
            cir.setReturnValue(true);
    }

    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private void utm$forceRender(double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (level().dimension().equals(utmDimensions.SPACE_KEY))
            cir.setReturnValue(true);
    }

    @Inject(method = "getEyePosition()Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"), cancellable = true)
    private void utm$cameraEyes(CallbackInfoReturnable<Vec3> cir) {
        Entity self = (Entity) (Object) this;
        Vec3 offset = Eyes.offset(self);
        if (offset != null) cir.setReturnValue(self.position().add(offset));
    }

    @Inject(method = "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"), cancellable = true)
    private void utm$cameraEyesLerped(float partialTick, CallbackInfoReturnable<Vec3> cir) {
        Entity self = (Entity) (Object) this;
        Vec3 offset = Eyes.offset(self);
        if (offset != null) cir.setReturnValue(self.getPosition(partialTick).add(offset));
    }

    @Inject(method = "getEyeY", at = @At("RETURN"), cancellable = true)
    private void utm$cameraEyeY(CallbackInfoReturnable<Double> cir) {
        Entity self = (Entity) (Object) this;
        Vec3 offset = Eyes.offset(self);
        if (offset != null) cir.setReturnValue(self.getY() + offset.y);
    }
}
