package com.nadia.utm.client.animation;

import java.util.HashMap;
import java.util.Map;

public enum Bone {
    HEAD("head", 0, 0),
    BODY("body", 0, 0),
    RIGHT_ARM("right_arm", -5, 2),
    LEFT_ARM("left_arm", 5, 2),
    RIGHT_LEG("right_leg", -1.9f, 12),
    LEFT_LEG("left_leg", 1.9f, 12),
    RIGHT_ITEM_PIVOT("right_item", 0, 10, 0),
    LEFT_ITEM_PIVOT("left_item", 0, 10, 0);

    private static final Map<String, Bone> BY_KEY = new HashMap<>();

    static {
        for (Bone bone : values()) BY_KEY.put(bone.key, bone);
    }

    public final String key;
    public final float restX;
    public final float restY;
    public final float restZ;
    public final float pivotX;
    public final float pivotY;

    Bone(String key, float pivotX, float pivotY) {
        this.key = key;
        this.restX = 0;
        this.restY = 0;
        this.restZ = 0;
        this.pivotX = pivotX;
        this.pivotY = pivotY;
    }

    Bone(String key, float restX, float restY, float restZ) {
        this.key = key;
        this.restX = restX;
        this.restY = restY;
        this.restZ = restZ;
        this.pivotX = 0;
        this.pivotY = 0;
    }

    public static Bone byKey(String key) {
        return BY_KEY.get(key);
    }

    public boolean isItemPivot() {
        return this == RIGHT_ITEM_PIVOT || this == LEFT_ITEM_PIVOT;
    }
}
