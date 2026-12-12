package com.nadia.utm.behavior.parkour;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

// TODO: merge this and the humanoid modules into actor
public final class ParkourMovement {
    private static float easeOutCirc(float alpha) {
        alpha = Math.clamp(alpha, 0, 1) - 1f;
        return (float) Math.sqrt(1f - (alpha * alpha));
    }

    private static float inverseLerp(float value) {
        return (value - ParkourMovement.BASE_MOMENTUM) / (ParkourMovement.MAX_MOMENTUM - ParkourMovement.BASE_MOMENTUM);
    }

    private static float lerp(float a, float value) {
        return a + (ParkourMovement.BASE_MOMENTUM - a) * value;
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
    public static final double MINIMUM_JUMP_POWER = 4.09;
    public static final double JUMP_HOLD_WINDOW = 0.05;

    public static final double GRAVITY = Humanoid.JUMP_GRAVITY;

    // variables
    public static float momentum = BASE_MOMENTUM;
    private static float timeUnderSlowFloor = 0;

    public static boolean inCoyote = false;
    public static boolean jumpDecayActive = false;
    public static double jumpDecayStart = 0;
    public static float jumpFloatPower = 3;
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

    private static void updateMomentum() {
        if (Actor.frozen()) return;

        float spd = (float) Humanoid.velocity.length();
        float alpha = Math.clamp(inverseLerp(momentum), 0, 1);
        timeUnderSlowFloor = spd <= SLOW_MOMENTUM_FLOOR ? timeUnderSlowFloor + DELTA : 0;

        if (inCoyote) {
            float keepUp = momentum - 0.56f;
            if (spd > SLOW_MOMENTUM_FLOOR && spd > keepUp && momentum < MOMENTUM_CAP)
                momentum += Math.max(MOMENTUM_ACCEL_FLOOR, (1 - easeOutCirc(alpha)) * MOMENTUM_ACCEL_COEFF) * DELTA;
            else if (spd < keepUp) momentum -= (0.25f + alpha * 0.75f) * 0.28f * DELTA;

            if (timeUnderSlowFloor > 0.2f) momentum = lerp(momentum, (float) (1 - Math.exp(-8 * DELTA)));
        }

        momentum = Math.clamp(momentum, BASE_MOMENTUM, MOMENTUM_CAP);
    }

    public static void prePhysics(Minecraft mc, LocalPlayer player) {
        inCoyote = HumanoidPhysics.isGrounded(player) || (Humanoid.velocity.y > 0 && inCoyote);

        updateMomentum();

        Humanoid.walkSpeed = Actor.frozen() ? 0 : Powerslide.active ? Powerslide.velocity.length() : Actor.speed();
        Humanoid.maxSpeed = MAX_MOMENTUM;
    }

    public static void postPhysics(Minecraft mc) {
        if (!jumpDecayActive) return;

        boolean released = FixedSim.time - jumpDecayStart >= JUMP_HOLD_WINDOW && !Binds.isDown(Binds.Bind.UPMOVE);

        if (Actor.ground || !Actor.isJumping() || released || activeFloatPower <= 0) {
            jumpDecayActive = false;
            gravity = GRAVITY;
            return;
        }

        gravity = GRAVITY - activeFloatPower;
        activeFloatPower = Math.max(0, activeFloatPower - DELTA * JUMP_FLOAT_DECAY);
    }
}
