package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationList;
import net.minecraft.client.player.LocalPlayer;

import static com.nadia.utm.behavior.parkour.States.dropdown;
import static com.nadia.utm.behavior.parkour.States.swing;

public final class Coil extends MovementState {
    public static final double SCALE = Actor.SCALE;
    public static final double LIFT = 1.5 * SCALE;
    public static final double LIFT_LENGTH = 0.1;

    private enum Phase {NONE, RISE, HOLD, LOWER}

    private static Phase phase = Phase.NONE;
    private static double added = 0;
    private static double lifted = 0;
    private static double lowered = 0;

    Coil() {
    }

    @Override
    public void reset() {
        discard();
        Actor.coiling = false;
        phase = Phase.NONE;
        added = 0;
        lifted = 0;
        lowered = 0;
    }

    public void start() {
        if (Actor.coiling || swing.active() || dropdown.active() || !claim()) return;

        Actor.coiling = true;
        AnimationList.COIL.play(0.1f);
        phase = Phase.RISE;
        added = 0;
        lifted = 0;
    }

    private static double moveUp(LocalPlayer player, double amount) {
        double before = player.getY();
        Actor.moveRootTo(player, Actor.rootPos(player).add(0, amount, 0));
        return player.getY() - before;
    }

    @Override
    protected void exit() {
        Actor.coiling = false;
        phase = Phase.NONE;
    }

    @Override
    protected void update(LocalPlayer p) {
        double delta = Sim.TICK_DELTA;
        double now = Sim.time;
        double perStep = delta / LIFT_LENGTH * SCALE;

        switch (phase) {
            case RISE -> {
                double add = Math.min(perStep, LIFT - added);
                added += add;
                lifted += moveUp(p, add);

                if (added >= LIFT - 1.0E-9)
                    phase = Phase.HOLD;
            }
            case HOLD -> {
                if (!AnimationList.COIL.isPlaying() || !Actor.air) {
                    Actor.coiling = false;

                    if (Actor.air && lifted > 0) {
                        phase = Phase.LOWER;
                        lowered = 0;
                    } else
                        end();
                }
            }
            case LOWER -> {
                double sub = Math.min(perStep, lifted - lowered);
                lowered += sub;
                moveUp(p, -sub);

                if (lowered >= lifted - 1.0E-9) end();
            }
            default -> {
            }
        }
    }
}
