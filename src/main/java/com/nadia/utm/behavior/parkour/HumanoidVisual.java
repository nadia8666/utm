package com.nadia.utm.behavior.parkour;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public final class HumanoidVisual {
    private static final float BOB_LERP = 0.5f;

    private static Vec3 previousPos = null;
    private static Vec3 simPos = null;
    private static Vec3 appliedPos = null;

    public static void reset(LocalPlayer player) {
        previousPos = player.position();
        simPos = previousPos;
        appliedPos = previousPos;
    }

    public static void restoreSim(LocalPlayer player) {
        if (simPos == null) return;

        if (!player.position().equals(appliedPos)) {
            reset(player);
            HumanoidPhysics.adoptExternalVelocity(player);
            return;
        }

        if (!player.position().equals(simPos)) player.setPos(simPos);
    }

    public static void beginStep(LocalPlayer player) {
        previousPos = player.position();
    }

    public static void endStep(LocalPlayer player) {
        simPos = player.position();
    }

    public static void applyVisual(LocalPlayer player) {
        if (simPos == null || previousPos == null) return;

        appliedPos = previousPos.lerp(simPos, FixedSim.alpha());
        player.setPos(appliedPos);
        player.setOldPosAndRot();

        float yaw = player.getYRot();
        player.yBodyRot = yaw;
        player.yBodyRotO = yaw;
        player.yHeadRot = yaw;
        player.yHeadRotO = yaw;
    }

    public static void tickBob(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.getCameraEntity() != player) return;

        player.yBobO = player.yBob;
        player.xBobO = player.xBob;
        player.xBob += (player.getXRot() - player.xBob) * BOB_LERP;
        player.yBob += (player.getYRot() - player.yBob) * BOB_LERP;
    }
}
