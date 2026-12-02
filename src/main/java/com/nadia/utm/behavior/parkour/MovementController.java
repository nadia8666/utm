package com.nadia.utm.behavior.parkour;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

@ForceLoad(dist = Dist.CLIENT)
public class MovementController {
    private static Camera camera;

    public static float map(boolean input) {
        return input ? 1 : 0;
    }

    public static final float BASE_MOMENTUM = 3.36f;
    public static final float MOMENTUM_CAP = 7.28f;
    public static final float MAX_MOMENTUM = 8.96f;
    public static final float SLOW_MOMENTUM_FLOOR = 2.24f;
    public static final float MOMENTUM_ACCEL_FLOOR = 0.07f;
    public static final float MOMENTUM_ACCEL_COEFF = 11.76f;

    public static float momentum = BASE_MOMENTUM;
    private static float timeUnderSlowFloor;

    public static float easeOutCirc(float alpha) {
        alpha = Math.clamp(alpha, 0, 1);
        alpha -= 1f;
        return (float) Math.sqrt(1f - (alpha * alpha));
    }

    private static float inverseLerp(float a, float b, float value) {
        return (value - a) / (b - a);
    }

    private static float lerp(float a, float b, float value) {
        return a + (b - a) * value;
    }

    // TODO: use delta later, for now assuming 1/20 tps.
    public static final float DELTA = 1f/120f;

    public static void UpdateSpeed(Vec3 velocity, float delta) {
        // if (Frozen) return;

        float flatSpeed = (float) velocity.with(Axis.Y, 0).length();
        float alpha = Math.clamp(inverseLerp(BASE_MOMENTUM, MAX_MOMENTUM, momentum), 0, 1);
        timeUnderSlowFloor = flatSpeed <= SLOW_MOMENTUM_FLOOR ? timeUnderSlowFloor + delta : 0;

        // if (InCoyote) // should it factor in coyote? i dont think so... but maybe
        // {
        float keepUp = momentum - 0.56f;
        if (flatSpeed > SLOW_MOMENTUM_FLOOR && flatSpeed > keepUp)
            momentum += Math.max(MOMENTUM_ACCEL_FLOOR, (1 - easeOutCirc(alpha)) * MOMENTUM_ACCEL_COEFF) * delta;
        else if (flatSpeed < keepUp)
            momentum -= (0.25f + alpha * 0.75f) * 0.28f * delta;

        if (timeUnderSlowFloor > 0.2f)
            momentum = lerp(momentum, BASE_MOMENTUM, (float) (1 - Math.exp(-8 * delta)));
        // }

        momentum = Math.clamp(momentum, BASE_MOMENTUM, MOMENTUM_CAP);
    }

    public static void onTick(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        if (camera == null) {
            camera = mc.gameRenderer.getMainCamera();
        }

        float yaw = camera.getYRot();
        player.setYRot(yaw);
        player.setYHeadRot(yaw);

        Vec3 velocity = player.getDeltaMovement();
        Vec3 input = new Vec3(
                map(mc.options.keyRight.isDown()) - map(mc.options.keyLeft.isDown()),
                0,
                map(mc.options.keyUp.isDown()) - map(mc.options.keyDown.isDown())).normalize(); // auto handles nan!

        UpdateSpeed(velocity, DELTA);

        if (input.lengthSqr() > 0) {
            Vec3 forward = player.getLookAngle().multiply(1, 0, 1).normalize();
            Vec3 right = new Vec3(-forward.z, 0, forward.x);

            input = right.scale(input.x).add(forward.scale(input.z)).normalize();
        }

        double influence = player.onGround() ? 0.6 : 0.1;
        double angleInfluence = 1;

        Vec3 horiz = velocity.with(Axis.Y, 0);
        if (horiz.length() > momentum & input.lengthSqr() > 0) {
            angleInfluence = Math.min(1 - horiz.normalize().dot(input), 1);
        }

        if (input.lengthSqr() > 0) {
            Vec3 target = input.scale(momentum);

            double a = Math.min(DELTA * 20 * influence * angleInfluence, 1);
            horiz = horiz.lerp(target, a);
        }

        velocity = horiz.with(Axis.Y, velocity.y);

        player.setDeltaMovement(velocity);
        player.move(MoverType.SELF, velocity);
    }

    public static double acc = 0;

    public static void onRender(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null || mc.isPaused()) {
            acc = 0;

            return;
        }

        acc += event.getPartialTick().getRealtimeDeltaTicks() / 20f;
        acc = Math.min(acc, 10); // dont run away now :)

        while (acc >= DELTA) {
            onTick(player);
            acc -= DELTA;
        }
    }

    static {
        utmEventHost.register(RenderFrameEvent.Pre.class, MovementController::onRender);
    }
}
