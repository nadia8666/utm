package com.nadia.utm.client.animation;

import com.nadia.utm.client.animation.AnimationRegistry.Keyframes;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AnimHandle {
    private static final Logger LOGGER = LoggerFactory.getLogger("utm");
    public static final float DEFAULT_FADE = 0.1f;
    private static final float ADJUST_TOLERANCE = 0.02f;

    private static final Map<ResourceLocation, AnimHandle> HANDLES = new HashMap<>();
    private static final List<DelayedStop> DELAYED = new ArrayList<>();

    private record DelayedStop(AnimHandle handle, AnimationTrack track, double at, float fade) {
    }

    public final AnimationDef def;

    private final Map<String, List<Runnable>> markers = new HashMap<>();
    private AnimationTrack track;

    AnimHandle(AnimationDef def) {
        this.def = def;
        HANDLES.put(def.id(), this);
    }

    static void fireMarker(ResourceLocation animation, String marker) {
        AnimHandle handle = HANDLES.get(animation);
        if (handle == null) return;

        List<Runnable> listeners = handle.markers.get(marker);
        if (listeners != null) listeners.forEach(Runnable::run);
    }

    static void resetAll() {
        for (AnimHandle handle : HANDLES.values()) handle.track = null;
        DELAYED.clear();
    }

    static void tickDelayed(double now) {
        DELAYED.removeIf(delayed -> {
            if (now < delayed.at()) return false;

            if (delayed.handle().track == delayed.track()) delayed.handle().stop(delayed.fade());
            return true;
        });
    }

    private static boolean ready() {
        return Minecraft.getInstance().player != null;
    }

    public void onMarker(String name, Runnable listener) {
        markers.computeIfAbsent(name, key -> new ArrayList<>()).add(listener);
    }

    public AnimationTrack track() {
        return track;
    }

    public float length() {
        Keyframes keyframes = AnimationRegistry.keyframes(def.keyframes(0));
        return keyframes == null ? 0 : keyframes.length();
    }

    public boolean isPlaying() {
        if (track == null || track.isFinished()) return false;

        String stale = staleReason();
        if (stale == null) return true;

        LOGGER.warn("[UTM] dropping stale track for {} ({})", def.id(), stale);
        track.stop(0);
        track = null;
        return false;
    }

    private String staleReason() {
        Animator animator = AnimationController.localOrNull();
        if (animator == null) return "no local animator";
        if (!animator.contains(track)) return "track missing from animator";
        if (track.missingKeyframes()) return "keyframes are unavailable";
        return null;
    }

    public float weightTarget() {
        return isPlaying() ? track.weightTarget() : 0;
    }

    public float weightCurrent() {
        return isPlaying() ? track.effectiveWeight() : 0;
    }

    public float time() {
        return isPlaying() ? track.time() : 0;
    }

    public void play() {
        play(DEFAULT_FADE, 1, 1);
    }

    public void play(float fade) {
        play(fade, 1, 1);
    }

    public void play(float fade, float weight, float speed) {
        play(fade, weight, speed, 0);
    }

    public void play(float fade, float weight, float speed, float startTime) {
        if (!ready()) return;

        if (isPlaying() && !track.isStopping()) {
            track.setWeight(weight, fade);
            track.setSpeed(speed);
            track.setTime(0);
            return;
        }

        track = AnimationController.local().play(def, weight, speed, fade, startTime);
    }

    public void stop() {
        stop(DEFAULT_FADE);
    }

    public void stop(float fade) {
        if (track != null && !track.isFinished()) track.stop(fade);
    }

    public void stopAfter(double seconds, float fade, double now) {
        if (isPlaying()) DELAYED.add(new DelayedStop(this, track, now + seconds, fade));
    }

    public void safePlay() {
        safePlay(DEFAULT_FADE, 1, 1);
    }

    public void safePlay(float fade) {
        safePlay(fade, 1, 1);
    }

    public void safePlay(float fade, float weight, float speed) {
        if (!isPlaying() || track.isStopping()) play(fade, weight, speed);
    }

    public void safeStop() {
        safeStop(DEFAULT_FADE);
    }

    public void safeStop(float fade) {
        if (isPlaying()) stop(fade);
    }

    // cant wait until i use these!
    public void safeSet(boolean playing) {
        if (playing) safePlay();
        else safeStop();
    }

    public void safeSet(boolean playing, float fade) {
        if (playing) safePlay(fade);
        else safeStop(fade);
    }

    public void syncPlay(AnimHandle target, float fade) {
        if (isPlaying() || !target.isPlaying()) return;

        play(fade, target.weightTarget(), target.track.speed(), target.time());
    }

    public void adjustWeight(float weight, float over) {
        weight = Math.max(weight, 0.001f);

        if (isPlaying() && Math.abs(track.weightTarget() - weight) > ADJUST_TOLERANCE) track.setWeight(weight, over);
    }

    public void adjustWeight(float weight) {
        adjustWeight(weight, 0);
    }

    public void adjustSpeed(float speed) {
        if (isPlaying() && Math.abs(track.speed() - speed) > ADJUST_TOLERANCE) track.setSpeed(speed);
    }
}
