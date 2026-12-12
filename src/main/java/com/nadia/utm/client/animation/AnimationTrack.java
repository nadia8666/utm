package com.nadia.utm.client.animation;

import com.nadia.utm.networking.payloads.AnimationPayload;
import org.joml.Quaternionf;

public final class AnimationTrack {
    public final int id;
    public final AnimationDef def;

    private final Animator animator;
    private final Keyframes thirdPerson;
    private final Keyframes firstPerson;
    private final float[] cache = new float[3];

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
        this.weight = weight;
        this.weightTarget = weight;
        this.speed = speed;
        this.fadeInTime = fadeIn;
        this.fade = fadeIn <= 0 ? 1 : 0;
        this.time = startTime;
        this.thirdPerson = AnimationRegistry.keyframes(def.keyframes());
        this.firstPerson = def.firstPersonKeyframes() != null ? AnimationRegistry.keyframes(def.firstPersonKeyframes()) : null;
    }

    public float length() {
        return thirdPerson == null ? 0 : thirdPerson.length();
    }

    public float time() {
        return time;
    }

    boolean missingKeyframes() {
        return thirdPerson == null && AnimationRegistry.keyframes(def.keyframes()) != null;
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
        fadeOutTime = fadeOut;
        if (fadeOut <= 0) finished = true;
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
        float length = length();

        if (syncRoot != null && length > 0 && syncRoot.length() > 0) {
            time = syncRoot.time / syncRoot.length() * length;
            fireMarkers(previous, time, time < previous);
            return;
        }

        time += dt * speed;

        if (length <= 0) {
            if (!def.looped() && !stopping) beginStop(def.fadeOut());
            return;
        }

        boolean wrapped = false;
        if (def.looped()) {
            float looped = ((time % length) + length) % length;
            wrapped = looped < previous;
            time = looped;
        } else if (time >= length && !stopping) {
            time = length;
            beginStop(def.fadeOut());
        }

        fireMarkers(previous, time, wrapped);
    }

    private void fireMarkers(float from, float to, boolean wrapped) {
        if (!animator.isMe || thirdPerson == null || thirdPerson.markers().isEmpty() || speed <= 0) return;

        for (Keyframes.Marker marker : thirdPerson.markers()) {
            boolean hit = wrapped ? (marker.time() > from || marker.time() <= to) : (marker.time() > from && marker.time() <= to);
            if (hit) AnimHandle.fireMarker(def.id(), marker.name());
        }
    }

    boolean sample(Bone bone, boolean firstPersonView, float[] position, Quaternionf rotation, float[] scale) {
        Keyframes keyframes = firstPersonView && firstPerson != null ? firstPerson : thirdPerson;
        if (keyframes == null) return false;

        Keyframes.BoneChannels channels = keyframes.bones().get(bone);
        if (channels == null) return false;

        float length = length();
        float sampleTime = keyframes == thirdPerson || length <= 0 ? time : time / length * keyframes.length();

        if (channels.position() != null) {
            channels.position().sample(sampleTime, cache);
            position[0] = cache[0];
            position[1] = cache[1];
            position[2] = cache[2];
        } else {
            position[0] = 0;
            position[1] = 0;
            position[2] = 0;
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
