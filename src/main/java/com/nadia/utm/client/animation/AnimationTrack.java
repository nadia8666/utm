package com.nadia.utm.client.animation;

import com.nadia.utm.client.animation.AnimationRegistry.Keyframes;
import com.nadia.utm.networking.payloads.AnimationPayload;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

public final class AnimationTrack {
    private static final float MIN_FADE = 0.1f;

    public final int id;
    public final AnimationDef def;

    private final Animator animator;
    private final float[] cache = new float[3];
    private final int variant;

    private float time;
    private float speed;
    private float weight;
    private float fade;
    private float fadeInTime;
    private float fadeOutTime;
    private boolean stopping;
    private boolean finished;
    private float weightTarget;
    private float weightRate;

    AnimationTrack(Animator animator, int id, AnimationDef def, float weight, float speed, float fadeIn, float startTime) {
        this.animator = animator;
        this.id = id;
        this.def = def;
        this.variant = def.series() ? Math.floorMod(Mth.murmurHash3Mixer(id), def.seriesCount()) : 0; // i promise its absolutely imperative we use murmurHash3Mixer
        this.weight = weight;
        this.weightTarget = weight;
        this.speed = speed;
        this.fadeInTime = Math.max(fadeIn, MIN_FADE);
        this.fade = 0;
        this.time = startTime;
    }

    public float length() {
        Keyframes keyframes = AnimationRegistry.keyframes(def.keyframes(variant));
        return keyframes == null ? 0 : keyframes.length();
    }

    public float time() {
        return time;
    }

    boolean missingKeyframes() {
        return AnimationRegistry.keyframes(def.keyframes(variant)) == null;
    }

    public void setTime(float time) {
        this.time = time;
    }

    public boolean isPlaying() {
        return !stopping && !finished;
    }

    public boolean isStopping() {
        return stopping;
    }

    public float weightTarget() {
        return weightTarget;
    }

    public float speed() {
        return speed;
    }

    public boolean isFinished() {
        return finished;
    }

    public float effectiveWeight() {
        float ease = Math.clamp(fade, 0, 1);
        return weight * ease * ease * (3 - 2 * ease); // TODO: this is dumb
    }

    public void stop() {
        stop(def.fadeOut());
    }

    public void stop(float fadeOut) {
        if (stopping || finished) return;

        animator.record(AnimationPayload.Operator.stop(id, fadeOut));
        beginStop(fadeOut);
    }

    public void setWeight(float newWeight, float over) {
        animator.record(AnimationPayload.Operator.weight(id, newWeight, over));
        applyWeight(newWeight, over);
    }

    public void setSpeed(float newSpeed) {
        animator.record(AnimationPayload.Operator.speed(id, newSpeed));
        this.speed = newSpeed;
    }

    void beginStop(float fadeOut) {
        stopping = true;
        fadeOutTime = Math.max(fadeOut, MIN_FADE);
    }

    void applyWeight(float newWeight, float over) {
        if (over <= 0) {
            weight = newWeight;
            weightTarget = newWeight;
            weightRate = 0;
        } else {
            weightTarget = newWeight;
            weightRate = (newWeight - weight) / over;
        }
    }

    void applySpeed(float newSpeed) {
        this.speed = newSpeed;
    }

    void tick(float dt, AnimationTrack syncRoot) {
        if (finished) return;

        if (weightRate != 0) {
            weight += weightRate * dt;
            if ((weightRate > 0 && weight >= weightTarget) || (weightRate < 0 && weight <= weightTarget)) {
                weight = weightTarget;
                weightRate = 0;
            }
        }

        if (stopping) {
            fade -= fadeOutTime <= 0 ? 1 : dt / fadeOutTime;
            if (fade <= 0) {
                fade = 0;
                finished = true;
                return;
            }
        } else if (fade < 1) {
            fade = fadeInTime <= 0 ? 1 : Math.min(1, fade + dt / fadeInTime);
        }

        float previous = time;
        Keyframes thirdPerson = AnimationRegistry.keyframes(def.keyframes(variant));
        float length = thirdPerson == null ? 0 : thirdPerson.length();

        if (syncRoot != null && length > 0 && syncRoot.length() > 0) {
            time = syncRoot.time / syncRoot.length() * length;
            fireMarkers(previous, time, time < previous);
            return;
        }

        time += dt * speed;

        if (length <= 0) {
            if (!stopping) stop();
            return;
        }

        boolean wrapped = false;
        if (def.looped()) {
            float looped = ((time % length) + length) % length;
            wrapped = looped < previous;
            time = looped;
        } else if (time >= length && !stopping) {
            time = length;
            stop();
        }

        fireMarkers(previous, time, wrapped);
    }

    private void fireMarkers(float from, float to, boolean wrapped) {
        Keyframes thirdPerson = AnimationRegistry.keyframes(def.keyframes(variant));
        if (!animator.isMe || thirdPerson == null || thirdPerson.markers().isEmpty() || speed <= 0) return;

        for (Keyframes.Marker marker : thirdPerson.markers()) {
            boolean hit = wrapped ? (marker.time() > from || marker.time() <= to) : (marker.time() > from && marker.time() <= to);
            if (hit) AnimHandle.fireMarker(def.id(), marker.name());
        }
    }

    boolean sample(Bone bone, boolean firstPersonView, float[] position, Quaternionf rotation, float[] scale) {
        Keyframes thirdPerson = AnimationRegistry.keyframes(def.keyframes(variant));
        Keyframes firstPerson = def.firstPersonKeyframes(variant) == null
                ? null
                : AnimationRegistry.keyframes(def.firstPersonKeyframes(variant));
        Keyframes keyframes = firstPersonView && firstPerson != null ? firstPerson : thirdPerson;
        if (keyframes == null) return false;

        Keyframes.BoneChannels channels = keyframes.bones().get(bone);
        if (channels == null) return false;

        float length = thirdPerson == null ? 0 : thirdPerson.length();
        float sampleTime = keyframes == thirdPerson || length <= 0 ? time : time / length * keyframes.length();

        if (channels.position() != null) {
            channels.position().sample(sampleTime, cache);
            position[0] = cache[0];
            position[1] = cache[1];
            position[2] = cache[2];
        } else {
            position[0] = bone.restX;
            position[1] = bone.restY;
            position[2] = bone.restZ;
        }

        if (channels.rotation() != null) {
            Channel rotationChannel = channels.rotation();
            if (rotationChannel.isQuaternion()) {
                rotationChannel.sampleQuaternion(sampleTime, rotation);
            } else {
                rotationChannel.sample(sampleTime, cache);
                rotation.rotationZYX(
                        (float) Math.toRadians(cache[2]),
                        (float) Math.toRadians(cache[1]),
                        (float) Math.toRadians(cache[0])
                );
            }
        } else {
            rotation.identity();
        }

        if (channels.scale() != null) {
            channels.scale().sample(sampleTime, cache);
            scale[0] = cache[0];
            scale[1] = cache[1];
            scale[2] = cache[2];
        } else {
            scale[0] = 1;
            scale[1] = 1;
            scale[2] = 1;
        }

        return true;
    }
}
