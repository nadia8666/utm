package com.nadia.utm.client.animation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SwimPose {
    static void post(AbstractClientPlayer player, Pose pose) {
        float weight = weight(player);
        if (weight <= 0) return;

        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        Quaternionf tilt = new Quaternionf().rotationX(player.getViewXRot(partialTick) * Mth.DEG_TO_RAD * weight);
        float[] head = pose.position[Bone.HEAD.ordinal()];
        Vector3f center = new Vector3f(head[0], head[1], head[2]);

        for (Bone bone : Bone.values()) {
            if (bone.isItemPivot()) continue;

            int index = bone.ordinal();
            float[] position = pose.position[index];
            Vector3f moved = new Vector3f(bone.pivotX + position[0], bone.pivotY + position[1], position[2]).sub(center);
            tilt.transform(moved).add(new Vector3f(center).mul(1 - weight)).add(0, 18.4f * weight, 0);

            position[0] = moved.x - bone.pivotX;
            position[1] = moved.y - bone.pivotY;
            position[2] = moved.z;
            if (bone != Bone.HEAD) pose.rotation[index].premul(tilt);
            pose.touched[index] = true;
        }
    }

    private static float weight(AbstractClientPlayer player) {
        if (!AnimationController.enabled()) return 0;

        Animator animator = AnimationController.get(player);
        float weight = 0;
        for (AnimationTrack track : animator.tracks()) {
            if (track.def.id().equals(AnimationList.SWIM.def.id()) || track.def.id().equals(AnimationList.SWIM_AFTERBOOST.def.id()))
                weight += track.effectiveWeight();
        }
        return Math.min(weight, 1);
    }
}
