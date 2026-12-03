package com.nadia.utm.behavior.parkour;

import java.util.ArrayList;
import java.util.List;

public final class FixedSim {
    public enum Hook {BEFORE_STEP, AFTER_STEP}

    public static final int TICK_RATE = 120;
    public static final double TICK_DELTA = 1.0 / TICK_RATE;
    public static final int MAX_TICKS_PER_FRAME = 8;
    public static final long STEP_BUDGET_NANOS = 12_000_000L;

    public static long tick = 0;
    public static double time = 0;
    public static double accumulator = 0;
    public static boolean stepping = false;

    private static long lastFrameNanos = 0;
    private static final List<Runnable> beforeStep = new ArrayList<>();
    private static final List<Runnable> afterStep = new ArrayList<>();

    public static void addHook(Hook hook, Runnable callback) {
        (hook == Hook.BEFORE_STEP ? beforeStep : afterStep).add(callback);
    }

    public static double now() {
        return stepping ? time : time + accumulator;
    }

    public static float alpha() {
        return (float) (accumulator / TICK_DELTA);
    }

    public static void reset() {
        accumulator = 0;
        lastFrameNanos = 0;
    }

    public static void update(boolean paused, Runnable step) {
        long frameStart = System.nanoTime();
        double frameDelta = lastFrameNanos == 0 ? 0 : (frameStart - lastFrameNanos) / 1.0E9;
        lastFrameNanos = frameStart;

        if (paused) {
            accumulator = 0;
            return;
        }

        beforeStep.forEach(Runnable::run);

        accumulator += Math.min(frameDelta, MAX_TICKS_PER_FRAME * TICK_DELTA);

        int ticks = 0;
        while (accumulator >= TICK_DELTA && ticks < MAX_TICKS_PER_FRAME) {
            accumulator -= TICK_DELTA;

            stepping = true;
            try {
                step.run();
            } finally {
                stepping = false;
            }

            tick++;
            time = (double) tick / TICK_RATE;
            ticks++;

            if (System.nanoTime() - frameStart > STEP_BUDGET_NANOS) break;
        }

        if (accumulator >= TICK_DELTA) accumulator %= TICK_DELTA;

        afterStep.forEach(Runnable::run);
    }
}
