package com.nadia.utm.client.animation;

import com.nadia.utm.behavior.parkour.Stance;
import net.minecraft.Util;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CrouchPose {
    private static final class Blend {
        float amount = 0;
        long nanos = 0;
    }

    private static final Map<UUID, Blend> BLENDS = new HashMap<>();

    public static float amount(AbstractClientPlayer player) {
        if (BLENDS.size() > 64) BLENDS.clear();
        Blend blend = BLENDS.computeIfAbsent(player.getUUID(), id -> new Blend());

        long now = Util.getNanos();
        double dt = Mth.clamp((now - blend.nanos) / 1.0E9, 0, 0.1);
        blend.nanos = now;

        float target = Stance.kind(player) == Stance.Kind.CROUCH ? 1 : 0;
        float step = (float) (16 * dt);
        blend.amount += Mth.clamp(target - blend.amount, -step, step);
        return blend.amount;
    }

    static void pre(AbstractClientPlayer player, Pose pose) {
        float amount = amount(player);
        if (amount <= 0) return;

        add(pose, Bone.BODY, 3.6f * amount, 0, 0.62f * amount);
        add(pose, Bone.RIGHT_ARM, 0, 0, -0.4f * amount);
        add(pose, Bone.LEFT_ARM, 0, 0, -0.4f * amount);
        add(pose, Bone.RIGHT_LEG, -amount, 3 * amount, 0.15f * amount);
        add(pose, Bone.LEFT_LEG, -amount, 3 * amount, 0.15f * amount);
    }

    static void post(AbstractClientPlayer player, Pose pose) {
        if (amount(player) <= 0) return;

        pose.globalShare[Bone.HEAD.ordinal()] = 1;
        pose.globalShare[Bone.RIGHT_ARM.ordinal()] = 1;
        pose.globalShare[Bone.LEFT_ARM.ordinal()] = 1;
    }

    private static void add(Pose pose, Bone bone, float y, float z, float lean) {
        int index = bone.ordinal();
        pose.position[index][1] += y;
        pose.position[index][2] += z;
        pose.rotation[index].rotateX(lean);
        pose.touched[index] = true;
    }
}
