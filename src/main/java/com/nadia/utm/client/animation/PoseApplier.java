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
            case RIGHT_ITEM_PIVOT, LEFT_ITEM_PIVOT -> null;
        };
    }

    public static void apply(PlayerModel<?> model, Pose pose, float netHeadYaw, float headPitch) {
        for (Bone bone : Bone.values()) {
            if (bone.isItemPivot()) continue;
            int index = bone.ordinal();
            ModelPart part = part(model, bone);
            part.resetPose();

            if (pose.touched[index]) {
                part.x += pose.position[index][0];
                part.y += pose.position[index][1];
                part.z += pose.position[index][2];

                setRotationZYX(part, pose.rotation[index]);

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

    private static void setRotationZYX(ModelPart part, Quaternionf rotation) {
        float x = rotation.x;
        float y = rotation.y;
        float z = rotation.z;
        float w = rotation.w;
        float sinY = Math.clamp(2 * (w * y - x * z), -1, 1);
        float cosY = (float) Math.sqrt(Math.max(0, 1 - sinY * sinY));

        part.yRot = (float) Math.asin(sinY);
        if (cosY > 1.0E-6f) {
            part.xRot = (float) Math.atan2(2 * (w * x + y * z), 1 - 2 * (x * x + y * y));
            part.zRot = (float) Math.atan2(2 * (w * z + x * y), 1 - 2 * (y * y + z * z));
        } else {
            part.xRot = 0;
            float numerator = 2 * (y * z - x * w);
            part.zRot = (float) Math.atan2(sinY > 0 ? numerator : -numerator, 1 - 2 * (x * x + z * z));
        }
    }

    private static void applyGlobal(PlayerModel<?> model, Pose pose) {
        int bodyIndex = Bone.BODY.ordinal();
        PartPose bodyRest = model.body.getInitialPose();
        Vector3f translation = pose.touched[bodyIndex]
                ? new Vector3f(pose.position[bodyIndex][0], pose.position[bodyIndex][1], pose.position[bodyIndex][2])
                : new Vector3f();
        Quaternionf rotation = pose.touched[bodyIndex] ? pose.rotation[bodyIndex] : new Quaternionf();

        for (Bone bone : Bone.values()) {
            if (bone == Bone.BODY || bone.isItemPivot()) continue;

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
