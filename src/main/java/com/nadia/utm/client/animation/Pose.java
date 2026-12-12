package com.nadia.utm.client.animation;

import org.joml.Quaternionf;

public final class Pose {
    public final float[][] position = new float[Bone.values().length][3];
    public final Quaternionf[] rotation = new Quaternionf[Bone.values().length];
    public final float[][] scale = new float[Bone.values().length][3];
    public final boolean[] touched = new boolean[Bone.values().length];
    public final float[] globalShare = new float[Bone.values().length];

    public Pose() {
        for (int i = 0; i < rotation.length; i++) {
            rotation[i] = new Quaternionf();
            scale[i][0] = 1;
            scale[i][1] = 1;
            scale[i][2] = 1;
        }
    }
}
