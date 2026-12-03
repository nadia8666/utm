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
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

@ForceLoad(dist = Dist.CLIENT)
public class MovementController {
    // UTILITIES
    public static float map(boolean input) {
        return input ? 1 : 0;
    }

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

    private static long now() {
        return System.currentTimeMillis();
    }

    // GLOBALS
    private static Camera camera;
    private static LocalPlayer player;
    private static Minecraft mc;

    // CONSTANTS
    public static final float DELTA = 1f / 120f;
    public static final float BASE_MOMENTUM = 3.36f;
    public static final float MOMENTUM_CAP = 7.28f;
    public static final float MAX_MOMENTUM = 8.96f;
    public static final float SLOW_MOMENTUM_FLOOR = 2.24f;
    public static final float MOMENTUM_ACCEL_FLOOR = 0.07f;
    public static final float MOMENTUM_ACCEL_COEFF = 11.76f;

    public static final float JUMP_FLOAT_DECAY = 64 * 0.28f;
    public static final float JUMP_SPEED_INFLUENCE = 0.4f;
    public static final float JUMP_POWER_BASE = 6 * 0.28f;

    public static final double GRAVITY = 75 * 0.28;

    // VARIABLES
    public static Vec3 input = Vec3.ZERO;
    public static Vec3 velocity = Vec3.ZERO;

    public static boolean inCoyote = false;
    public static boolean grounded = false;

    public static float momentum = BASE_MOMENTUM;
    private static float timeUnderSlowFloor = 0;

    public static boolean jumpDecayActive = false;
    public static long jumpDecayStart = 0;
    public static double jumpLastQuery = 0;
    public static float jumpFloatPower = 3;
    public static float jumpPower = 0;
    public static float activeFloatPower = 0;

    public static double gravity = GRAVITY;

    // CORE METHODS
    public static void jump() {
        inCoyote = false;
        grounded = false;
        player.setOnGround(false);

        float horizPower = (float) velocity.with(Axis.Y, 0).length();
        Vec3 hDir = horizPower <= 0 ? Vec3.ZERO : velocity.with(Axis.Y, 0).normalize();

        jumpPower = JUMP_POWER_BASE + momentum * JUMP_SPEED_INFLUENCE;
        activeFloatPower = jumpPower * jumpFloatPower;

        float yVel = (float) Math.max(0, velocity.y) + jumpPower;
        velocity = (hDir.scale(horizPower)).with(Axis.Y, yVel);

        jumpDecayActive = true;
        jumpDecayStart = now();
    }

    public static void stepMovement() {
        if (jumpDecayActive) {
            if ((now() - jumpDecayStart >= 0.05f && !mc.options.keyJump.isDown()) || activeFloatPower <= 0) {
                jumpDecayActive = false;
                gravity = GRAVITY;
                return;
            }

            gravity = GRAVITY - activeFloatPower;
            activeFloatPower = Math.max(0, activeFloatPower - DELTA * JUMP_FLOAT_DECAY);
        }
    }

    public static void accelerateToInput() {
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
    }

    private static Vec3 applyDrag(Vec3 velocity, double dragX) {
        double x = Math.max(0, 1 - dragX / 120);
        double y = Math.max(0, 1 - (double) 0 / 120);
        double exp = DELTA * 120;

        return new Vec3(
                velocity.x * Math.pow(x, exp),
                velocity.y * Math.pow(y, exp),
                velocity.z * Math.pow(x, exp)
        );
    }

    public static void updateMomentum() {
        // if (Frozen) return;

        float flatSpeed = (float) velocity.with(Axis.Y, 0).length();
        float alpha = Math.clamp(inverseLerp(BASE_MOMENTUM, MAX_MOMENTUM, momentum), 0, 1);
        timeUnderSlowFloor = flatSpeed <= SLOW_MOMENTUM_FLOOR ? timeUnderSlowFloor + DELTA : 0;

        if (inCoyote) // should it factor in coyote? i dont think so... but maybe
        {
            float keepUp = momentum - 0.56f;
            if (flatSpeed > SLOW_MOMENTUM_FLOOR && flatSpeed > keepUp)
                momentum += Math.max(MOMENTUM_ACCEL_FLOOR, (1 - easeOutCirc(alpha)) * MOMENTUM_ACCEL_COEFF) * DELTA;
            else if (flatSpeed < keepUp) momentum -= (0.25f + alpha * 0.75f) * 0.28f * DELTA;

            if (timeUnderSlowFloor > 0.2f) momentum = lerp(momentum, BASE_MOMENTUM, (float) (1 - Math.exp(-8 * DELTA)));
        }

        momentum = Math.clamp(momentum, BASE_MOMENTUM, MOMENTUM_CAP);
    }

    public static void onTick() {
        // update previous states
        grounded = player.onGround();
        inCoyote = grounded || (velocity.y > 0 && inCoyote);

        velocity = player.getDeltaMovement();

        float yaw = camera.getYRot();
        player.setYHeadRot(yaw);

        input = new Vec3(map(mc.options.keyRight.isDown()) - map(mc.options.keyLeft.isDown()), 0, map(mc.options.keyUp.isDown()) - map(mc.options.keyDown.isDown())).normalize(); // auto handles nan!

        // prevelocity
        velocity = velocity.subtract(0, gravity * DELTA, 0);
        updateMomentum();

        velocity = applyDrag(velocity, player.onGround() ? 25 : 0.1);
        accelerateToInput();

        // edit velocity
        stepMovement();

        // finalities
        player.setDeltaMovement(velocity);
        player.move(MoverType.SELF, velocity.scale(DELTA));
    }

    public static double acc = 0;

    public static void onRender(RenderFrameEvent.Pre event) {
        if (mc == null) mc = Minecraft.getInstance();
        if (camera == null) camera = mc.gameRenderer.getMainCamera();
        if (player == null) player = mc.player;

        if (player == null || mc.isPaused()) {
            acc = 0;

            return;
        }

        acc += event.getPartialTick().getRealtimeDeltaTicks() / 20f;
        acc = Math.min(acc, 1); // dont run away now :)

        while (acc >= DELTA) {
            onTick();
            acc -= DELTA;
        }
    }

    public static void processInput(InputEvent.Key event) {
        while (mc.options.keyJump.consumeClick() && inCoyote) jump();
    }

    static {
        utmEventHost.register(RenderFrameEvent.Pre.class, MovementController::onRender);
        utmEventHost.register(InputEvent.Key.class, MovementController::processInput);
    }
}
