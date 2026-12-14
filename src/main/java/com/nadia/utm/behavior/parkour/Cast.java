package com.nadia.utm.behavior.parkour;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.UnaryOperator;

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
        Vec3 pos = result.getLocation();
        SubLevel hitFrame = Sable.HELPER.getContaining(mc.level, result.getBlockPos());
        SubLevel rayFrame = Sable.HELPER.getContaining(mc.level, from);
        if (hitFrame != null) {
            pos = hitFrame.logicalPose().transformPosition(pos);
            normal = hitFrame.logicalPose().transformNormal(normal);
        }
        if (rayFrame != null) {
            pos = rayFrame.logicalPose().transformPositionInverse(pos);
            normal = rayFrame.logicalPose().transformNormalInverse(normal);
        }
        normal = normal.normalize();
        double distance = from.distanceTo(pos);

        return new Hit(true, pos, normal, distance, distance / length);
    }

    public static Hit sphere(Vec3 from, Vec3 vec) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        double length = vec.length();
        Vec3 to = from.add(vec);

        if (player == null || mc.level == null || length == 0) return new Hit(false, to, Vec3.ZERO, length, 1);

        double r = SPHERE_RADIUS;
        AABB box = new AABB(from.x - r, from.y - r, from.z - r, from.x + r, from.y + r, from.z + r);
        Vec3 worldAllowed = Entity.collideBoundingBox(player, vec, box, mc.level, List.of());
        Vec3 allowed = withPlotCollisions(player, box, vec, worldAllowed);
        Vec3 blocked = vec.subtract(allowed);
        if (blocked.lengthSqr() <= 1.0E-12) return new Hit(false, to, Vec3.ZERO, length, 1);

        Vec3 normal;
        Vec3 pos;
        if (allowed.equals(worldAllowed)) {
            double blockedX = Math.abs(vec.x) - Math.abs(allowed.x);
            double blockedY = Math.abs(vec.y) - Math.abs(allowed.y);
            double blockedZ = Math.abs(vec.z) - Math.abs(allowed.z);
            double maxBlocked = Math.max(blockedX, Math.max(blockedY, blockedZ));
            Vec3 center = from.add(allowed);

            if (maxBlocked == blockedX) {
                double sign = Math.signum(vec.x);
                normal = new Vec3(-sign, 0, 0);
                pos = center.add(sign * r, 0, 0);
            } else if (maxBlocked == blockedY) {
                double sign = Math.signum(vec.y);
                normal = new Vec3(0, -sign, 0);
                pos = center.add(0, sign * r, 0);
            } else {
                double sign = Math.signum(vec.z);
                normal = new Vec3(0, 0, -sign);
                pos = center.add(0, 0, sign * r);
            }
        } else {
            normal = allowed.subtract(vec).normalize();
            pos = from.add(allowed).subtract(normal.scale(r));
        }

        double distance = from.distanceTo(pos);
        return new Hit(true, pos, normal, distance, Math.min(1, distance / length));
    }

    static Vec3 withPlotCollisions(LocalPlayer player, AABB box, Vec3 move, Vec3 allowed) {
        return withPlotCollisions(player, box, move, allowed, false);
    }

    static Vec3 withPlotCollisions(LocalPlayer player, AABB box, Vec3 move, Vec3 allowed, boolean uprightOnly) {
        if (move.lengthSqr() == 0) return allowed;

        double bestProgress = allowed.dot(move) / move.lengthSqr();
        Level level = player.level();
        SubLevel movementFrame = movementFrame(player);
        AABB worldBox = movementFrame == null
                ? box
                : transformBounds(box, movementFrame.logicalPose()::transformPosition);
        Vec3 worldMove = movementFrame == null
                ? move
                : movementFrame.logicalPose().transformNormal(move);
        AABB swept = worldBox.expandTowards(worldMove);

        for (SubLevel subLevel : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(swept))) {
            var pose = subLevel.logicalPose();
            if (uprightOnly && Math.abs(pose.orientation().w()) < 1 - 1.0E-6) continue;
            AABB localBox = transformBounds(worldBox, pose::transformPositionInverse);
            Vec3 remaining = movementFrame == null
                    ? allowed
                    : movementFrame.logicalPose().transformNormal(allowed);
            Vec3 localMove = pose.transformNormalInverse(remaining);
            Vec3 localAllowed = Entity.collideBoundingBox(player, localMove, localBox, level, List.of());
            Vec3 worldAllowed = pose.transformNormal(localAllowed);
            Vec3 plotAllowed = movementFrame == null
                    ? worldAllowed
                    : movementFrame.logicalPose().transformNormalInverse(worldAllowed);
            double progress = plotAllowed.dot(move) / move.lengthSqr();
            if (progress < bestProgress) {
                allowed = plotAllowed;
                bestProgress = progress;
            }
        }

        return allowed;
    }

    public static boolean boxFree(LocalPlayer player, AABB box) {
        Level level = player.level();
        if (!level.noCollision(player, box)) return false;

        SubLevel movementFrame = movementFrame(player);
        AABB worldBox = movementFrame == null
                ? box
                : transformBounds(box, movementFrame.logicalPose()::transformPosition);

        for (SubLevel subLevel : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(worldBox))) {
            AABB localBox = transformBounds(worldBox, subLevel.logicalPose()::transformPositionInverse);
            if (level.getBlockCollisions(player, localBox).iterator().hasNext()) return false;
        }

        return true;
    }

    private static SubLevel movementFrame(LocalPlayer player) {
        return Sable.HELPER.getContaining(player.level(), player.position());
    }

    private static AABB transformBounds(AABB box, UnaryOperator<Vec3> transform) {
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;

        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    Vec3 point = transform.apply(new Vec3(
                            x == 0 ? box.minX : box.maxX,
                            y == 0 ? box.minY : box.maxY,
                            z == 0 ? box.minZ : box.maxZ
                    ));
                    minX = Math.min(minX, point.x);
                    minY = Math.min(minY, point.y);
                    minZ = Math.min(minZ, point.z);
                    maxX = Math.max(maxX, point.x);
                    maxY = Math.max(maxY, point.y);
                    maxZ = Math.max(maxZ, point.z);
                }
            }
        }

        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static boolean spaceFree(Vec3 feet) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;

        AABB box = player.getDimensions(player.getPose()).makeBoundingBox(feet);
        return boxFree(player, box);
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
        return player != null && boxFree(player, box);
    }

    public static boolean pathFree(LocalPlayer player, Vec3 rootFrom, Vec3 rootTo) {
        double rootHeight = Actor.rootHeight(player);
        Vec3 from = rootFrom.subtract(0, rootHeight, 0);
        Vec3 corner = new Vec3(from.x, rootTo.y - rootHeight, from.z);
        Vec3 to = rootTo.subtract(0, rootHeight, 0);

        var dimensions = player.getDimensions(player.getPose());
        AABB rise = dimensions.makeBoundingBox(from).expandTowards(corner.subtract(from));
        AABB slide = dimensions.makeBoundingBox(corner).expandTowards(to.subtract(corner));

        return boxFree(player, rise) && boxFree(player, slide);
    }
}
