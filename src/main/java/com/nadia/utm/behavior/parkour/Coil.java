package com.nadia.utm.behavior.parkour;

import net.minecraft.client.player.LocalPlayer;

public final class Coil {
    public static final double SCALE = Actor.SCALE;
    public static final double LIFT = 1.5 * SCALE;
    public static final double LIFT_LENGTH = 0.1;
    public static final double ANIMATION_LENGTH = 2; // TODO: replace when animation is done

    private enum Phase {NONE, RISE, HOLD, LOWER}

    private static Phase phase = Phase.NONE;
    private static double added = 0;
    private static double lifted = 0;
    private static double lowered = 0;
    private static double holdStart = 0;

    public static void reset() {
        Actor.coiling = false;
        phase = Phase.NONE;
        added = 0;
        lifted = 0;
        lowered = 0;
    }

    public static void coil() {
        if (Actor.coiling) return;

        Actor.coiling = true;
        phase = Phase.RISE;
        added = 0;
        lifted = 0;
    }

    private static double moveUp(LocalPlayer p, double amount) {
        double before = p.getY();
        Actor.moveRootTo(p, Actor.rootPos(p).add(0, amount, 0));
        return p.getY() - before;
    }

    public static void step(LocalPlayer p) {
        if (phase == Phase.NONE) return;

        double delta = FixedSim.TICK_DELTA;
        double now = FixedSim.time;
        double perStep = delta / LIFT_LENGTH * SCALE;

        switch (phase) {
            case RISE -> {
                double add = Math.min(perStep, LIFT - added);
                added += add;
                lifted += moveUp(p, add);

                if (added >= LIFT - 1.0E-9) {
                    phase = Phase.HOLD;
                    holdStart = now;
                }
            }
            case HOLD -> {
                if (now - holdStart >= ANIMATION_LENGTH || !Actor.air) {
                    Actor.coiling = false;

                    if (Actor.air && lifted > 0) {
                        phase = Phase.LOWER;
                        lowered = 0;
                    } else {
                        phase = Phase.NONE;
                    }
                }
            }
            case LOWER -> {
                double sub = Math.min(perStep, lifted - lowered);
                lowered += sub;
                moveUp(p, -sub);

                if (lowered >= lifted - 1.0E-9) phase = Phase.NONE;
            }
            default -> {
            }
        }
    }
}
