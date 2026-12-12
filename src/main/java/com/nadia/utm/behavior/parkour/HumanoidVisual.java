package com.nadia.utm.behavior.parkour;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class HumanoidVisual {
    private static final float BOB_LERP = 0.5f;

    private static Vec3 previousPos = null;
    private static Vec3 simPos = null;
    private static Vec3 appliedPos = null;
    private static double previousOffset = 0;
    private static double simOffset = 0;

    public static void reset(LocalPlayer player) {
        previousPos = player.position();
        simPos = previousPos;
        appliedPos = previousPos;
        previousOffset = 0;
        simOffset = 0;
    }

    // triggers before frame
    public static void restoreSim(LocalPlayer player) {
        if (simPos == null) return;

        if (!player.position().equals(appliedPos)) {
            reset(player);
            HumanoidPhysics.stepOffset = 0;
            HumanoidPhysics.adoptExternalVelocity(player);
            return;
        }

        if (!player.position().equals(simPos)) player.setPos(simPos);
    }

    public static void beginStep(LocalPlayer player) {
        previousPos = player.position();
        previousOffset = HumanoidPhysics.stepOffset;
    }

    public static void endStep(LocalPlayer player) {
        simPos = player.position();
        simOffset = HumanoidPhysics.stepOffset;
    }

    // triggers after frame
    public static void applyVisual(LocalPlayer player) {
        if (simPos == null || previousPos == null) return;

        float alpha = FixedSim.alpha();
        double offset = previousOffset + (simOffset - previousOffset) * alpha;

        appliedPos = previousPos.lerp(simPos, alpha).subtract(0, offset, 0);
        player.setPos(appliedPos);
        player.setOldPosAndRot();

        float yaw = player.getYRot();
        if (Powerslide.active) {
            Vec3 dir = Actor.unit(Powerslide.velocity.with(Direction.Axis.Y, 0));
            if (Double.isFinite(dir.x) && Double.isFinite(dir.y) && Double.isFinite(dir.z))
                yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        }
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        player.yBodyRotO = yaw;
        player.yBodyRot = yaw;
        player.yRotO = yaw;
    }
}
