package com.nadia.utm.behavior.parkour;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public final class ParkourMovement {
    private static float easeOutCirc(float alpha) {
        alpha = Math.clamp(alpha, 0, 1) - 1f;
        return (float) Math.sqrt(1f - (alpha * alpha));
    }

    private static float inverseLerp(float a, float b, float value) {
        return (value - a) / (b - a);
    }

    private static float lerp(float a, float b, float value) {
        return a + (b - a) * value;
    }

    // constants
    private static final float DELTA = (float) FixedSim.TICK_DELTA;
    public static final float BASE_MOMENTUM = 3.36f;
    public static final float MOMENTUM_CAP = 7.28f;
    public static final float MAX_MOMENTUM = 8.96f;
    public static final float SLOW_MOMENTUM_FLOOR = 2.24f;
    public static final float MOMENTUM_ACCEL_FLOOR = 0.07f;
    public static final float MOMENTUM_ACCEL_COEFF = 11.76f;

    public static final float JUMP_FLOAT_DECAY = 64 * 0.28f;
    public static final float JUMP_SPEED_INFLUENCE = 0.4f;
    public static final float JUMP_POWER_BASE = 6 * 0.28f;
    public static final double JUMP_HOLD_WINDOW = 0.05;

    public static final double GRAVITY = 75 * 0.28;
    public static final double GROUNDED_DRAG = 25;
    public static final double AIR_DRAG = 0.1;

    // variables
    public static float momentum = BASE_MOMENTUM;
    private static float timeUnderSlowFloor = 0;

    public static boolean inCoyote = false;
    public static boolean jumpDecayActive = false;
    public static double jumpDecayStart = 0;
    public static float jumpFloatPower = 3;
    public static float jumpPower = 0;
    public static float activeFloatPower = 0;
    public static double gravity = GRAVITY;

    public static void reset() {
        momentum = BASE_MOMENTUM;
        timeUnderSlowFloor = 0;
        inCoyote = false;
        jumpDecayActive = false;
        activeFloatPower = 0;
        gravity = GRAVITY;
    }

    public static void jump(LocalPlayer player) {
        inCoyote = false;
        HumanoidPhysics.grounded = false;
        player.setOnGround(false);
        Humanoid.state = Humanoid.State.JUMPING;

        Vec3 v = Humanoid.velocity;

        jumpPower = JUMP_POWER_BASE + momentum * JUMP_SPEED_INFLUENCE;
        activeFloatPower = jumpPower * jumpFloatPower;

        float yVel = (float) Math.max(0, v.y) + jumpPower;
        Humanoid.velocity = new Vec3(v.x, yVel, v.z);

        jumpDecayActive = true;
        jumpDecayStart = FixedSim.time;
    }

    private static void updateMomentum() {
        // if (Frozen) return;

        Vec3 v = Humanoid.velocity;
        float flatSpeed = (float) Math.hypot(v.x, v.z);
        float alpha = Math.clamp(inverseLerp(BASE_MOMENTUM, MAX_MOMENTUM, momentum), 0, 1);
        timeUnderSlowFloor = flatSpeed <= SLOW_MOMENTUM_FLOOR ? timeUnderSlowFloor + DELTA : 0;

        if (inCoyote) {
            float keepUp = momentum - 0.56f;
            if (flatSpeed > SLOW_MOMENTUM_FLOOR && flatSpeed > keepUp)
                momentum += Math.max(MOMENTUM_ACCEL_FLOOR, (1 - easeOutCirc(alpha)) * MOMENTUM_ACCEL_COEFF) * DELTA;
            else if (flatSpeed < keepUp) momentum -= (0.25f + alpha * 0.75f) * 0.28f * DELTA;

            if (timeUnderSlowFloor > 0.2f) momentum = lerp(momentum, BASE_MOMENTUM, (float) (1 - Math.exp(-8 * DELTA)));
        }

        momentum = Math.clamp(momentum, BASE_MOMENTUM, MOMENTUM_CAP);
    }

    public static void prePhysics(Minecraft mc, LocalPlayer player) {
        inCoyote = HumanoidPhysics.isGrounded(player) || (Humanoid.velocity.y > 0 && inCoyote);

        while (mc.options.keyJump.consumeClick()) {
            if (inCoyote) jump(player);
        }

        updateMomentum();

        Humanoid.walkSpeed = momentum;
        Humanoid.maxSpeed = MAX_MOMENTUM;
        Humanoid.gravity = gravity;
        Humanoid.groundedDrag = GROUNDED_DRAG;
        Humanoid.airDrag = AIR_DRAG;
    }

    public static void postPhysics(Minecraft mc) {
        if (!jumpDecayActive) return;

        if ((FixedSim.time - jumpDecayStart >= JUMP_HOLD_WINDOW && !mc.options.keyJump.isDown()) || activeFloatPower <= 0) {
            jumpDecayActive = false;
            gravity = GRAVITY;
            return;
        }

        gravity = GRAVITY - activeFloatPower;
        activeFloatPower = Math.max(0, activeFloatPower - DELTA * JUMP_FLOAT_DECAY);
    }
}
