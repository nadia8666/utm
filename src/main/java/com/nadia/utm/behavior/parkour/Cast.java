package com.nadia.utm.behavior.parkour;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class Cast {
    public static final double SPHERE_RADIUS = 0.125;
    private static final double SEAM_EPSILON = 0.002;
    private static final double PASS_MIN = 0.3;
    private static final double PASS_MAX = 2.0;
    private static final double PASS_STEP = 0.1;

    public record Hit(boolean hit, Vec3 pos, Vec3 normal, double length, double alpha) {
    }

    public static Hit ray(Vec3 from, Vec3 vec) {
        Hit exact = rayOnce(from, vec);
        if (exact.hit() || vec.lengthSqr() == 0) return exact;

        Vec3 direction = vec.normalize();
        Vec3 reference = Math.abs(direction.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 sideA = direction.cross(reference).normalize().scale(SEAM_EPSILON);
        Vec3 sideB = direction.cross(sideA).normalize().scale(SEAM_EPSILON);

        Hit best = exact;
        for (Vec3 shift : new Vec3[]{sideA, sideA.reverse(), sideB, sideB.reverse()}) {
            Hit hit = rayOnce(from.add(shift), vec);
            if (hit.hit() && (!best.hit() || hit.length() < best.length())) best = hit;
        }
        return best;
    }

    private static Hit rayOnce(Vec3 from, Vec3 vec) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        double length = vec.length();
        Vec3 to = from.add(vec);

        if (player == null || mc.level == null || length == 0) return new Hit(false, to, Vec3.ZERO, length, 1);

        BlockHitResult result = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (result.getType() == HitResult.Type.MISS) return new Hit(false, to, Vec3.ZERO, length, 1);

        Direction face = result.getDirection();
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        double distance = from.distanceTo(result.getLocation());

        return new Hit(true, result.getLocation(), normal, distance, distance / length);
    }

    public static Hit sphere(Vec3 from, Vec3 vec) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        double length = vec.length();
        Vec3 to = from.add(vec);

        if (player == null || mc.level == null || length == 0) return new Hit(false, to, Vec3.ZERO, length, 1);

        double r = SPHERE_RADIUS;
        AABB box = new AABB(from.x - r, from.y - r, from.z - r, from.x + r, from.y + r, from.z + r);
        Vec3 allowed = Entity.collideBoundingBox(player, vec, box, mc.level, List.of());

        double blockedX = Math.abs(vec.x) - Math.abs(allowed.x);
        double blockedY = Math.abs(vec.y) - Math.abs(allowed.y);
        double blockedZ = Math.abs(vec.z) - Math.abs(allowed.z);
        double blocked = Math.max(blockedX, Math.max(blockedY, blockedZ));
        if (blocked <= 1.0E-6) return new Hit(false, to, Vec3.ZERO, length, 1);

        Vec3 center = from.add(allowed);
        Vec3 normal;
        Vec3 pos;
        if (blocked == blockedX) {
            double sign = Math.signum(vec.x);
            normal = new Vec3(-sign, 0, 0);
            pos = center.add(sign * r, 0, 0);
        } else if (blocked == blockedY) {
            double sign = Math.signum(vec.y);
            normal = new Vec3(0, -sign, 0);
            pos = center.add(0, sign * r, 0);
        } else {
            double sign = Math.signum(vec.z);
            normal = new Vec3(0, 0, -sign);
            pos = center.add(0, 0, sign * r);
        }

        double distance = from.distanceTo(pos);
        return new Hit(true, pos, normal, distance, Math.min(1, distance / length));
    }

    public static boolean spaceFree(Vec3 feet) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;

        AABB box = player.getDimensions(player.getPose()).makeBoundingBox(feet);
        return player.level().noCollision(player, box);
    }

    public static boolean passableAhead(Vec3 feet, Vec3 dir) {
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 1.0E-9) return false;
        flat = flat.normalize();

        for (double distance = PASS_MIN; distance <= PASS_MAX + 1.0E-9; distance += PASS_STEP) {
            if (spaceFree(feet.add(flat.scale(distance)))) return true;
        }
        return false;
    }

    public static boolean columnFree(AABB box) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.level().noCollision(player, box);
    }

    public static boolean pathFree(LocalPlayer player, Vec3 rootFrom, Vec3 rootTo) {
        Vec3 from = rootFrom.subtract(0, Actor.ROOT_HEIGHT, 0);
        Vec3 corner = new Vec3(from.x, rootTo.y - Actor.ROOT_HEIGHT, from.z);
        Vec3 to = rootTo.subtract(0, Actor.ROOT_HEIGHT, 0);

        var dimensions = player.getDimensions(player.getPose());
        AABB rise = dimensions.makeBoundingBox(from).expandTowards(corner.subtract(from));
        AABB slide = dimensions.makeBoundingBox(corner).expandTowards(to.subtract(corner));

        return player.level().noCollision(player, rise) && player.level().noCollision(player, slide);
    }
}
