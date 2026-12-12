package com.nadia.utm.client.animation;

public enum AnimationPriority {
    CORE, IDLE, MOVEMENT, ACTION, ACTION2, ACTION3, ACTION4, ITEM_USE, ITEM_ATTACK;

    public static AnimationPriority parse(String value, AnimationPriority fallback) {
        if (value == null) return fallback;

        for (AnimationPriority priority : values()) {
            if (priority.name().equalsIgnoreCase(value)) return priority;
        }
        return fallback;
    }
}
