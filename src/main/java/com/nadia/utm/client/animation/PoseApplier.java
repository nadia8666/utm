package com.nadia.utm.client.animation;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PoseApplier {
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);

    private static ModelPart part(PlayerModel<?> model, Bone bone) {
        return switch (bone) {
            case HEAD -> model.head;
            case BODY -> model.body;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
        };
    }

    public static void apply(PlayerModel<?> model, Pose pose, float netHeadYaw, float headPitch) {
        Vector3f euler = new Vector3f();

        for (Bone bone : Bone.values()) {
            int index = bone.ordinal();
            ModelPart part = part(model, bone);
            part.resetPose();

            if (pose.touched[index]) {
                part.x += pose.position[index][0];
                part.y += pose.position[index][1];
                part.z += pose.position[index][2];

                pose.rotation[index].getEulerAnglesZYX(euler);
                part.xRot = euler.x;
                part.yRot = euler.y;
                part.zRot = euler.z;

                part.xScale = pose.scale[index][0];
                part.yScale = pose.scale[index][1];
                part.zScale = pose.scale[index][2];
            }
        }

        applyGlobal(model, pose);

        model.head.yRot += netHeadYaw * DEG_TO_RAD;
        model.head.xRot += headPitch * DEG_TO_RAD;

        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }

    private static void applyGlobal(PlayerModel<?> model, Pose pose) {
        int bodyIndex = Bone.BODY.ordinal();
        PartPose bodyRest = model.body.getInitialPose();
        Vector3f translation = pose.touched[bodyIndex]
                ? new Vector3f(pose.position[bodyIndex][0], pose.position[bodyIndex][1], pose.position[bodyIndex][2])
                : new Vector3f();
        Quaternionf rotation = pose.touched[bodyIndex] ? pose.rotation[bodyIndex] : new Quaternionf();

        for (Bone bone : Bone.values()) {
            if (bone == Bone.BODY) continue;

            float share = pose.globalShare[bone.ordinal()];
            if (share <= 0) continue;

            ModelPart part = part(model, bone);
            PartPose rest = part.getInitialPose();

            Vector3f offsetFromBody = new Vector3f(rest.x - bodyRest.x, rest.y - bodyRest.y, rest.z - bodyRest.z);
            Vector3f rotated = rotation.transform(new Vector3f(offsetFromBody));
            Vector3f shift = rotated.sub(offsetFromBody).add(translation);

            part.x += shift.x * share;
            part.y += shift.y * share;
            part.z += shift.z * share;
        }
    }
}
