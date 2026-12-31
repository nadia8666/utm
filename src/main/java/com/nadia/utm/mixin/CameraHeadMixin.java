package com.nadia.utm.mixin;

import com.nadia.utm.behavior.parkour.ViewSync;
import com.nadia.utm.behavior.parkour.Visual;
import com.nadia.utm.client.animation.AnimationController;
import com.nadia.utm.client.animation.SwimPose;
import com.nadia.utm.client.renderer.NestedRender;
import com.nadia.utm.registry.attribute.utmAttributes;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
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

    @Unique
    private static final double UTM_DUCK_HEIGHT = 0.75;

    @Unique
    private static final double UTM_MIN_HEIGHT = 0.1;

    @Shadow
    protected abstract void setPosition(Vec3 position);


    @Shadow
    public abstract Vec3 getPosition();

    @Inject(method = "setup", at = @At("TAIL"))
    private void utm$attachToHead(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (!(entity instanceof LocalPlayer player) || !NestedRender.isMain((Camera) (Object) this)) return;
        if (detached) {
            ViewSync.record(player, AnimationController.headPosition(player, partialTick), partialTick);
            return;
        }
        utm$applyHead(level, entity, player, partialTick);
        ViewSync.record(player, getPosition(), partialTick);
    }

    @Unique
    private void utm$applyHead(BlockGetter level, Entity entity, LocalPlayer player, float partialTick) {
        if (player.getPose() == Pose.STANDING) {
            double eye = player.getDefaultDimensions(Pose.STANDING).eyeHeight() * player.getScale();
            double height = player.getAttributeBaseValue(utmAttributes.CHARACTER_HEIGHT);
            eye *= height;
            Vec3 current = getPosition();
            setPosition(new Vec3(current.x, player.getPosition(partialTick).y + eye, current.z));
        }

        Vec3 offset = AnimationController.cameraOffset(player, partialTick);
        if (offset == null) offset = Vec3.ZERO;

        double duck = Visual.cameraDuck();
        float swimOffset = 1.15f * SwimPose.weight(Minecraft.getInstance().player);
        duck += swimOffset;

        if (offset.lengthSqr() < 1.0E-8 && duck <= 0) return;

        Vec3 base = getPosition();
        if (duck > 0) {
            // Dont Go Into The Ceiling
            Vec3 feet = player.getPosition(partialTick);
            HitResult above = level.clip(new ClipContext(feet.add(0, UTM_MIN_HEIGHT, 0), feet.add(0, UTM_DUCK_HEIGHT + UTM_PROBE_SPREAD, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
            double ceiling = above.getType() == HitResult.Type.MISS ? feet.y + UTM_DUCK_HEIGHT : above.getLocation().y - UTM_PROBE_SPREAD;
            Vec3 target = base.add(offset);
            double targetY = target.y + (Math.min(target.y, ceiling) - target.y) * duck;
            base = new Vec3(base.x, base.y + (Math.min(base.y, ceiling) - base.y) * duck, base.z);
            offset = new Vec3(target.x, targetY, target.z).subtract(base);
        }

        double length = offset.length();
        if (length < 1.0E-4) {
            setPosition(base);
            return;
        }

        double allowed = length;
        for (int corner = 0; corner < 4; corner++) {
            Vec3 spread = new Vec3(
                    ((corner & 1) * 2 - 1) * UTM_PROBE_SPREAD,
                    0,
                    ((corner >> 1 & 1) * 2 - 1) * UTM_PROBE_SPREAD
            );
            Vec3 from = base.add(spread);
            Vec3 to = base.add(offset).add(spread);
            HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) allowed = Math.min(allowed, hit.getLocation().distanceTo(from));
        }

        double floor = player.getPosition(partialTick).y + UTM_MIN_HEIGHT;
        Vec3 result = base.add(offset.scale(allowed / length)).with(Direction.Axis.Y, base.y + offset.y);
        setPosition(result.with(Direction.Axis.Y, Math.max(result.y, floor)));
    }
}
