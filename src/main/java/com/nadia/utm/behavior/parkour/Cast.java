package com.nadia.utm.behavior.parkour;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Cast {
    public record Hit(boolean hit, Vec3 pos, Vec3 normal, double length, double alpha) {
    }

    public static Hit ray(Vec3 from, Vec3 vec) {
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

    public static boolean spaceFree(Vec3 feet) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;

        AABB box = player.getDimensions(player.getPose()).makeBoundingBox(feet);
        return player.level().noCollision(player, box);
    }

    public static boolean columnFree(AABB box) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.level().noCollision(player, box);
    }
}
