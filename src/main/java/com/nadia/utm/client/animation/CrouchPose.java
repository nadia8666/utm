package com.nadia.utm.client.animation;

import com.nadia.utm.behavior.parkour.Stance;
import net.minecraft.Util;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CrouchPose {
    private static final float RATE = 16;
    private static final double MAX_STEP = 0.1;
    private static final int MAX_STATES = 64;

    private static final class Blend {
        float amount = 0;
        long nanos = 0;
    }

    private static final Map<UUID, Blend> BLENDS = new HashMap<>();

    public static float amount(AbstractClientPlayer player) {
        if (BLENDS.size() > MAX_STATES) BLENDS.clear();
        Blend blend = BLENDS.computeIfAbsent(player.getUUID(), id -> new Blend());

        long now = Util.getNanos();
        double dt = Mth.clamp((now - blend.nanos) / 1.0E9, 0, MAX_STEP);
        blend.nanos = now;

        float target = Stance.kind(player) == Stance.Kind.CROUCH ? 1 : 0;
        float step = (float) (RATE * dt);
        blend.amount += Mth.clamp(target - blend.amount, -step, step);
        return blend.amount;
    }

    private static final float BODY_LEAN = 0.62f;
    private static final float BODY_DROP = 3.6f;
    private static final float ARM_LEAN = 0.4f;
    private static final float LEG_LIFT = 1.0f;
    private static final float LEG_BACK = 3.0f;
    private static final float LEG_TILT = 0.15f;

    public static void apply(Pose pose, float amount) {
        add(pose, Bone.BODY, 0, BODY_DROP * amount, 0, BODY_LEAN * amount);
        add(pose, Bone.RIGHT_ARM, 0, 0, 0, ARM_LEAN * amount * -1);
        add(pose, Bone.LEFT_ARM, 0, 0, 0, ARM_LEAN * amount * -1);
        add(pose, Bone.RIGHT_LEG, 0, -LEG_LIFT * amount, LEG_BACK * amount, LEG_TILT * amount);
        add(pose, Bone.LEFT_LEG, 0, -LEG_LIFT * amount, LEG_BACK * amount, LEG_TILT * amount);

        share(pose, Bone.HEAD);
        share(pose, Bone.RIGHT_ARM);
        share(pose, Bone.LEFT_ARM);
    }

    public static float headDrop(float amount) {
        return BODY_DROP * amount;
    }

    private static void add(Pose pose, Bone bone, float x, float y, float z, float lean) {
        int index = bone.ordinal();
        pose.position[index][0] += x;
        pose.position[index][1] += y;
        pose.position[index][2] += z;
        pose.rotation[index].rotateX(lean);
        pose.touched[index] = true;
    }

    private static void share(Pose pose, Bone bone) {
        int index = bone.ordinal();
        pose.globalShare[index] = Math.max(pose.globalShare[index], 1);
    }
}
