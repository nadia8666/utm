package com.nadia.utm.client.animation;

import java.util.HashMap;
import java.util.Map;

public enum Bone {
    HEAD("head"),
    BODY("body"),
    RIGHT_ARM("right_arm"),
    LEFT_ARM("left_arm"),
    RIGHT_LEG("right_leg"),
    LEFT_LEG("left_leg");

    private static final Map<String, Bone> BY_KEY = new HashMap<>();

    static {
        for (Bone bone : values()) BY_KEY.put(bone.key, bone);
    }

    public final String key;

    Bone(String key) {
        this.key = key;
    }

    public static Bone byKey(String key) {
        return BY_KEY.get(key);
    }
}
