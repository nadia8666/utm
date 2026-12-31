package com.nadia.utm.client.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

public final class SwimPose {
    public static void apply(AbstractClientPlayer player, PlayerModel<?> model, PoseStack pose, float partialTick) {
        float weight = weight(player);
        if (weight <= 0) return;

        ModelPart head = model.head;
        float x = head.x / 16;
        float y = head.y / 16;
        float z = head.z / 16;
        float pitch = player.getViewXRot(partialTick) * Mth.DEG_TO_RAD * weight;

        pose.translate(0, 1.15f * weight, 0);
        pose.translate(x * (1 - weight), y * (1 - weight), z * (1 - weight));
        pose.mulPose(Axis.XP.rotation(pitch));
        pose.translate(-x, -y, -z);

        head.xRot -= pitch;
        model.hat.xRot -= pitch;
    }

    public static float weight(AbstractClientPlayer player) {
        Animator animator = AnimationController.get(player);
        if (animator == null || !AnimationController.enabled()) return 0;

        float weight = 0;
        for (AnimationTrack track : animator.tracks()) {
            if (track.def.id().equals(AnimationList.SWIM.def.id()) || track.def.id().equals(AnimationList.SWIM_AFTERBOOST.def.id()))
                weight += track.effectiveWeight();
        }
        return Math.min(weight, 1);
    }
}
