package com.nadia.utm.client.animation;

public final class Channel {
    public enum Easing {
        LINEAR, STEP, EASE_IN, EASE_OUT, EASE_IN_OUT;

        public static Easing parse(String value) {
            if (value == null) return LINEAR;

            return switch (value.toLowerCase()) {
                case "step", "constant" -> STEP;
                case "ease_in", "easein" -> EASE_IN;
                case "ease_out", "easeout" -> EASE_OUT;
                case "ease_in_out", "easeinout", "smooth" -> EASE_IN_OUT; // EASING STYLES
                default -> LINEAR;
            };
        }

        float apply(float t) {
            return switch (this) {
                case STEP -> 0;
                case EASE_IN -> t * t * t;
                case EASE_OUT -> 1 - (1 - t) * (1 - t) * (1 - t);
                case EASE_IN_OUT -> t * t * (3 - 2 * t);
                default -> t;
            };
        }
    }

    private final float[] times;
    private final float[][] values;
    private final Easing[] easings;

    public Channel(float[] times, float[][] values, Easing[] easings) {
        this.times = times;
        this.values = values;
        this.easings = easings;
    }

    public void sample(float time, float[] out) {
        int last = times.length - 1;

        if (time <= times[0]) {
            System.arraycopy(values[0], 0, out, 0, 3);
            return;
        }
        if (time >= times[last]) {
            System.arraycopy(values[last], 0, out, 0, 3);
            return;
        }

        int low = 0;
        int high = last;
        while (high - low > 1) {
            int mid = (low + high) >>> 1;
            if (times[mid] <= time) low = mid;
            else high = mid;
        }

        float span = times[high] - times[low];
        float alpha = span <= 0 ? 0 : easings[low].apply((time - times[low]) / span);

        for (int i = 0; i < 3; i++) out[i] = values[low][i] + (values[high][i] - values[low][i]) * alpha;
    }
}
