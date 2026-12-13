package com.nadia.utm.behavior.parkour;

import net.minecraft.world.phys.Vec3;

public final class Humanoid {
    public enum State {NO_PHYSICS, IDLE, RUNNING, WALKING, JUMPING, FALLING, SLIDING}

    public static final double SCALE = 0.28;
    public static final double JUMP_GRAVITY = 75 * SCALE;
    public static final double ROOT_HEIGHT = 3 * SCALE;

    // state
    public static State state = State.IDLE;
    public static Vec3 velocity = Vec3.ZERO;
    public static Vec3 inputVector = Vec3.ZERO;
    public static Vec3 localInputVector = Vec3.ZERO;
    public static Vec3 goalDirection = Vec3.ZERO;
    public static double inputScale = 1;

    // tuning
    public static double walkSpeed = 16 * SCALE;
    public static double maxSpeed = 32 * SCALE;
    public static double gravity = 196.5 * SCALE;
    public static double groundedDrag = 25;
    public static double airDrag = 1.5;
    public static double moveInfluence = 0.1;
    public static double groundedMoveInfluence = 0.6;
    public static double slideMoveInfluence = 0.05;
    public static double walkThreshold = -1;
    public static double elasticity = 1;

    // flags
    public static boolean disabled = false;
    public static boolean frozen = false;
    public static boolean gravityCancelled = false;
    public static boolean sliding = false;
    public static boolean falseAirborne = false;
    public static boolean bounceOnFlatGround = false;

    public static void reset() {
        state = State.IDLE;
        velocity = Vec3.ZERO;
        inputVector = Vec3.ZERO;
        localInputVector = Vec3.ZERO;
        goalDirection = Vec3.ZERO;
        inputScale = 1;
    }
}
