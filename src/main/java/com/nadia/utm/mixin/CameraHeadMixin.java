package com.nadia.utm.mixin;

import com.nadia.utm.client.animation.AnimationController;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Camera.class, remap = false)
public abstract class CameraHeadMixin {
    @Unique
    private static final double UTM_PROBE_SPREAD = 0.1;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    public abstract Vec3 getPosition();

    @Inject(method = "setup", at = @At("TAIL"))
    private void utm$attachToHead(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (detached || !(entity instanceof LocalPlayer player)) return;

        Vec3 offset = AnimationController.cameraOffset(player, partialTick);
        if (offset == null) return;

        Vec3 base = getPosition();
        double length = offset.length();
        if (length < 1.0E-4) return;

        double allowed = length;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 spread = new Vec3(
                    ((corner & 1) * 2 - 1) * UTM_PROBE_SPREAD,
                    ((corner >> 1 & 1) * 2 - 1) * UTM_PROBE_SPREAD,
                    ((corner >> 2 & 1) * 2 - 1) * UTM_PROBE_SPREAD
            );
            Vec3 from = base.add(spread);
            Vec3 to = base.add(offset).add(spread);
            HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) allowed = Math.min(allowed, hit.getLocation().distanceTo(from));
        }

        setPosition(base.add(offset.scale(allowed / length)));
    }
}
