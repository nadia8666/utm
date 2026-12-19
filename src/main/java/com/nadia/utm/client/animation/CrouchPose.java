package com.nadia.utm.client.animation;

public final class CrouchPose {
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
