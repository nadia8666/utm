package com.nadia.utm.client.animation;

import com.nadia.utm.utm;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

public record AnimationDef(
        ResourceLocation id,
        ResourceLocation keyframes,
        @Nullable ResourceLocation firstPersonKeyframes,
        AnimationPriority priority,
        AnimType type,
        boolean looped,
        boolean fidget,
        boolean uncancellable,
        float stopEarlyFade,
        float speed,
        float weight,
        float fadeIn,
        float fadeOut,
        @Nullable ResourceLocation syncRoot,
        boolean global,
        boolean series,
        int seriesCount
) {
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

    // should these be.. in a block comment?
    public enum AnimType {
        // stop on Ground
        AIR,
        // stop in Air
        GROUND,
        // stop when NOT MOVING ? (DEVIATION!!)
        STATIONARY,
        // dont stop dont stop dotn stop taklkginto em
        NONE,
        // air: dont end on landing
        AIR_MISC
    }

    public ResourceLocation keyframes(int variant) {
        return inSeries(keyframes, variant);
    }

    public ResourceLocation firstPersonKeyframes(int variant) {
        return firstPersonKeyframes == null ? null : inSeries(firstPersonKeyframes, variant);
    }

    private ResourceLocation inSeries(ResourceLocation base, int variant) {
        return series ? base.withSuffix(String.valueOf(variant + 1)) : base;
    }

    public static Builder builder(String name) {
        return new Builder(name);
    }

    public static final class Builder {
        private final ResourceLocation id;
        private ResourceLocation keyframes;
        private ResourceLocation firstPerson;
        private AnimationPriority priority = AnimationPriority.ACTION;
        private AnimType type = AnimType.NONE;
        private boolean looped = false;
        private boolean fidget = false;
        private boolean uncancellable = false;
        private float stopEarlyFade = -1;
        private float speed = 1;
        private float weight = 1;
        private float fadeIn = 0.1f;
        private float fadeOut = 0.1f;
        private ResourceLocation syncRoot;
        private boolean global = false;
        private boolean series = false;
        private int seriesCount = 1;

        private Builder(String name) {
            this.id = utm.key(name);
            this.keyframes = this.id;
        }

        public Builder keyframes(String name) {
            this.keyframes = utm.key(name);
            return this;
        }

        public Builder firstPerson() {
            this.firstPerson = utm.key(id.getPath() + "_fp");
            return this;
        }

        public Builder firstPerson(String name) {
            this.firstPerson = utm.key(name);
            return this;
        }

        public Builder priority(AnimationPriority priority) {
            this.priority = priority;
            return this;
        }

        public Builder type(AnimType type) {
            this.type = type;
            return this;
        }

        public Builder looped() {
            this.looped = true;
            return this;
        }

        public Builder fidget() {
            this.fidget = true;
            return this;
        }

        public Builder uncancellable() {
            this.uncancellable = true;
            return this;
        }

        public Builder stopsEarly(float fade) {
            this.stopEarlyFade = fade;
            return this;
        }

        public Builder speed(float speed) {
            this.speed = speed;
            return this;
        }

        public Builder weight(float weight) {
            this.weight = weight;
            return this;
        }

        public Builder fade(float in, float out) {
            this.fadeIn = in;
            this.fadeOut = out;
            return this;
        }

        public Builder syncTo(AnimHandle root) {
            this.syncRoot = root.def.id();
            return this;
        }

        public Builder global() {
            this.global = true;
            return this;
        }

        public Builder series(int count) {
            this.series = true;
            this.seriesCount = count;
            return this;
        }

        public AnimHandle register() {
            AnimationDef def = new AnimationDef(id, keyframes, firstPerson, priority, type, looped, fidget, uncancellable,
                    stopEarlyFade, speed, weight, fadeIn, fadeOut, syncRoot, global, series, seriesCount);
            AnimationRegistry.register(def);
            return new AnimHandle(def);
        }
    }
}
