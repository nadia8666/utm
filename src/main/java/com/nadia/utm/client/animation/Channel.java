package com.nadia.utm.client.animation;

import org.joml.Quaternionf;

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
        int segment = findSegment(time);
        if (segment < 0) {
            System.arraycopy(values[0], 0, out, 0, values[0].length);
            return;
        }

        int last = times.length - 1;
        if (segment == last) {
            System.arraycopy(values[last], 0, out, 0, values[last].length);
            return;
        }

        float alpha = alpha(time, segment);
        for (int i = 0; i < values[segment].length; i++)
            out[i] = values[segment][i] + (values[segment + 1][i] - values[segment][i]) * alpha;
    }

    public boolean isQuaternion() {
        return values[0].length == 4;
    }

    public void sampleQuaternion(float time, Quaternionf out) {
        if (!isQuaternion()) throw new IllegalStateException("channel does not contain quaternion values");

        int segment = findSegment(time);
        if (segment < 0) {
            setNormalized(values[0], out);
            return;
        }

        int last = times.length - 1;
        if (segment == last) {
            setNormalized(values[last], out);
            return;
        }

        float[] from = values[segment];
        float[] to = values[segment + 1];
        float alpha = alpha(time, segment);

        float fromLength = lengthSquared(from);
        if (!Float.isFinite(fromLength) || fromLength <= 1.0E-8f) {
            out.identity();
            return;
        }

        float fromScale = 1 / (float) Math.sqrt(fromLength);
        float x0 = from[0] * fromScale;
        float y0 = from[1] * fromScale;
        float z0 = from[2] * fromScale;
        float w0 = from[3] * fromScale;

        float toLength = lengthSquared(to);
        if (!Float.isFinite(toLength) || toLength <= 1.0E-8f) {
            out.identity();
            return;
        }
        float toScale = 1 / (float) Math.sqrt(toLength);
        float x1 = to[0] * toScale;
        float y1 = to[1] * toScale;
        float z1 = to[2] * toScale;
        float w1 = to[3] * toScale;

        float dot = x0 * x1 + y0 * y1 + z0 * z1 + w0 * w1;
        if (dot < 0) {
            dot = -dot;
            x1 = -x1;
            y1 = -y1;
            z1 = -z1;
            w1 = -w1;
        }

        float fromWeight;
        float toWeight;
        if (dot > 0.9995f) {
            fromWeight = 1 - alpha;
            toWeight = alpha;
        } else {
            float angle = (float) Math.acos(Math.clamp(dot, -1, 1));
            float inverseSin = 1 / (float) Math.sin(angle);
            fromWeight = (float) Math.sin((1 - alpha) * angle) * inverseSin;
            toWeight = (float) Math.sin(alpha * angle) * inverseSin;
        }

        out.set(
                x0 * fromWeight + x1 * toWeight,
                y0 * fromWeight + y1 * toWeight,
                z0 * fromWeight + z1 * toWeight,
                w0 * fromWeight + w1 * toWeight
        ).normalize();
    }

    private int findSegment(float time) {
        int last = times.length - 1;
        if (time <= times[0]) return -1;
        if (time >= times[last]) return last;

        int low = 0;
        int high = last;
        while (high - low > 1) {
            int mid = (low + high) >>> 1;
            if (times[mid] <= time) low = mid;
            else high = mid;
        }
        return low;
    }

    private float alpha(float time, int segment) {
        float span = times[segment + 1] - times[segment];
        return span <= 0 ? 0 : easings[segment].apply((time - times[segment]) / span);
    }

    private static void setNormalized(float[] value, Quaternionf out) {
        float length = lengthSquared(value);
        if (!Float.isFinite(length) || length <= 1.0E-8f) {
            out.identity();
            return;
        }

        float scale = 1 / (float) Math.sqrt(length);
        out.set(value[0] * scale, value[1] * scale, value[2] * scale, value[3] * scale);
    }

    private static float lengthSquared(float[] value) {
        return value[0] * value[0] + value[1] * value[1] + value[2] * value[2] + value[3] * value[3];
    }
}
