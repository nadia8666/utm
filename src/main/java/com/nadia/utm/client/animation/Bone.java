package com.nadia.utm.client.animation;

import java.util.HashMap;
import java.util.Map;

public enum Bone {
    HEAD("head"),
    BODY("body"),
    RIGHT_ARM("right_arm"),
    LEFT_ARM("left_arm"),
    RIGHT_LEG("right_leg"),
    LEFT_LEG("left_leg"),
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

    Bone(String key) {
        this(key, 0, 0, 0);
    }

    Bone(String key, float restX, float restY, float restZ) {
        this.key = key;
        this.restX = restX;
        this.restY = restY;
        this.restZ = restZ;
    }

    public static Bone byKey(String key) {
        return BY_KEY.get(key);
    }

    public boolean isItemPivot() {
        return this == RIGHT_ITEM_PIVOT || this == LEFT_ITEM_PIVOT;
    }
}
