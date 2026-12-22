package com.nadia.utm.behavior.parkour.gear.bounce;

import com.nadia.utm.behavior.parkour.Actor;
import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.behavior.parkour.gear.GearItem;
import com.nadia.utm.behavior.parkour.gear.GearModel;
import com.nadia.utm.client.animation.AnimHandle;
import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.registry.item.utmItems;
import com.nadia.utm.registry.model.utmModels;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.nadia.utm.behavior.parkour.States.wallrun;

public class BounceRail extends Gear {
    private static final double RANGE = 6 * Actor.SCALE;
    private static final double MAX_FALL_SPEED = -85 * Actor.SCALE;
    private static final double FULL_REDIRECT_SPEED = 40 * Actor.SCALE;
    private static final double MIN_REDIRECT = 0.65;
    private static final double UP_PITCH = 0.7;
    private static final double UP_SPEED = 40 * Actor.SCALE;
    private static final double ADD_FLAT = 10 * Actor.SCALE;
    private static final double ADD_UP = 20 * Actor.SCALE;
    private static final double ADD_UP_FALLOFF_SPEED = 55 * Actor.SCALE;
    private static final double ADD_UP_MAX_FALLOFF = 0.25;
    private static final float ANIM_SPEED = 1.25f;
    private static final float EARLY_STOP = 0.35f;

    private boolean armed = true;
    private boolean lastWallrun = false;
    private boolean lastWallkick = false;

    @Override
    public GearItem item() {
        return utmItems.BOUNCE_RAIL.get();
    }

    public BounceRail() {
        super(1, new int[]{1, 2}, new GearModel(new GearModel.Part(utmModels.BOUNCE_RAIL, GearModel.Limb.RIGHT_LEG, -2, 6, 0)));
    }

    @Override
    public void refillAmmo() {
        super.refillAmmo();
        armed = true;
    }

    @Override
    public void step(LivingEntity bound, double delta) {
        boolean wallrunEnded = lastWallrun && !wallrun.active();
        boolean wallkicked = !lastWallkick && Actor.wallkickDid;
        if (level >= 1 && (wallrunEnded || wallkicked)) armed = true;

        lastWallrun = wallrun.active();
        lastWallkick = Actor.wallkickDid;

        stopEarly(AnimationList.MAG_BOUNCE_LEFT);
        stopEarly(AnimationList.MAG_BOUNCE_RIGHT);
    }

    private static void stopEarly(AnimHandle anim) {
        if (anim.isPlaying() && anim.time() >= anim.length() - EARLY_STOP) anim.safeStop(EARLY_STOP);
    }

    @Override
    public boolean use(LivingEntity player) {
        Vec3 velocity = Actor.bodyVelocity;
        if (!armed || !canActivate() || wallrun.active() || velocity.y < MAX_FALL_SPEED) return false;
        if (Actor.ground && velocity.y <= 0) return false;
        Vec3 root = Actor.rootPos(player);
        Vec3 surface = nearestSurface(player, root);
        if (surface == null) return false;

        decrementAmmo();
        armed = false;
        Vec3 look = Actor.rootLook(player);
        boolean right = surface.subtract(root).dot(look.cross(new Vec3(0, 1, 0))) >= 0;
        launch(bounce(velocity, player.getLookAngle(), look));
        (right ? AnimationList.MAG_BOUNCE_RIGHT : AnimationList.MAG_BOUNCE_LEFT).play(0, 1, ANIM_SPEED);
        // Sounds.play("mag_slap");
        return true;
    }

    private static Vec3 nearestSurface(LivingEntity player, Vec3 center) {
        Vec3 best = nearestBlockPoint(player, center);
        AABB area = AABB.ofSize(center, RANGE * 2, RANGE * 2, RANGE * 2);

        for (SubLevel ship : Sable.HELPER.getAllIntersecting(player.level(), new BoundingBox3d(area))) {
            Vec3 local = nearestBlockPoint(player, ship.logicalPose().transformPositionInverse(center));
            if (local == null) continue;

            Vec3 point = ship.logicalPose().transformPosition(local);
            if (best == null || point.distanceToSqr(center) < best.distanceToSqr(center)) best = point;
        }
        return best;
    }

    private static Vec3 nearestBlockPoint(LivingEntity player, Vec3 center) {
        AABB area = AABB.ofSize(center, RANGE * 2, RANGE * 2, RANGE * 2);
        Vec3 best = null;

        for (VoxelShape shape : player.level().getBlockCollisions(player, area))
            for (AABB box : shape.toAabbs()) {
                Vec3 point = new Vec3(Math.clamp(center.x, box.minX, box.maxX), Math.clamp(center.y, box.minY, box.maxY), Math.clamp(center.z, box.minZ, box.maxZ));
                double distance = point.distanceToSqr(center);
                if (distance <= RANGE * RANGE && (best == null || distance < best.distanceToSqr(center))) best = point;
            }

        return best;
    }

    private static Vec3 bounce(Vec3 velocity, Vec3 rawLook, Vec3 rootLook) {
        Vec3 flat = Actor.flat(velocity);
        Vec3 flatLook = Actor.flat(rawLook);
        Vec3 look = flatLook.lengthSqr() > 1.0E-9 ? flatLook.normalize() : rootLook;
        boolean up = rawLook.y > 0 && 1 - flatLook.length() >= UP_PITCH;

        double redirect = Math.clamp(flat.length() / FULL_REDIRECT_SPEED, MIN_REDIRECT, 1);
        double rise = Math.max(velocity.y, up ? UP_SPEED : 0);
        double addUp = up ? 0 : ADD_UP * (1 - Math.min(ADD_UP_MAX_FALLOFF, rise / ADD_UP_FALLOFF_SPEED));
        double speed = flat.length() + ADD_FLAT;

        return look.scale(speed * redirect).add(Actor.unit(flat).scale(speed * (1 - redirect))).add(0, rise + addUp, 0);
    }
}
