package com.nadia.utm.behavior.parkour;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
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
        player.yBodyRot = yaw;
        player.yBodyRotO = yaw;
        player.yHeadRot = yaw;
        player.yHeadRotO = yaw;
    }

    // serverAiStep equiv
    public static void tickBob(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.getCameraEntity() != player) return;

        player.yBobO = player.yBob;
        player.xBobO = player.xBob;
        player.xBob += (player.getXRot() - player.xBob) * BOB_LERP;
        player.yBob += (player.getYRot() - player.yBob) * BOB_LERP;
    }
}
