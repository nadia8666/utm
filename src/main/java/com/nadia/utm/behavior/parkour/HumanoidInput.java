package com.nadia.utm.behavior.parkour;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public final class HumanoidInput {
    private static double map(boolean down) {
        return down ? 1 : 0;
    }

    public static void sample(Minecraft mc, LocalPlayer player) {
        if (mc.screen != null) {
            Humanoid.inputVector = Vec3.ZERO;
            Humanoid.localInputVector = Vec3.ZERO;
            Humanoid.inputScale = 1;
            return;
        }

        Humanoid.inputScale = player.isUsingItem() ? 0.75 : 1;
        Vec3 goal = new Vec3(
                Math.clamp(map(mc.options.keyRight.isDown()) - map(mc.options.keyLeft.isDown()), -1, 1),
                0,
                Math.clamp(map(mc.options.keyUp.isDown()) - map(mc.options.keyDown.isDown()), -1, 1)
        );

        if (goal.lengthSqr() > 0) {
            double yaw = Math.toRadians(player.getYRot());
            Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3 right = new Vec3(-forward.z, 0, forward.x);

            Humanoid.inputVector = right.scale(goal.x).add(forward.scale(goal.z)).normalize();
            Humanoid.localInputVector = goal;
        } else {
            Humanoid.inputVector = Vec3.ZERO;
            Humanoid.localInputVector = Vec3.ZERO;
        }
    }
}
