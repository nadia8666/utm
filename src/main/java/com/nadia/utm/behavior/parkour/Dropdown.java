package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationList;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public final class Dropdown extends MovementState {
    public static final double S = Actor.SCALE;
    public static final boolean ENABLED = true;
    public static final double DURATION = 0.5;
    public static final double FALL_GRACE = 0.2;

    private enum Phase {SLIDE, FALL}

    public static boolean did = false;
    public static boolean powerslideEntry = false;
    public static double powerslideSpeed = 0;
    public static double lastDropdown = 0;
    public static Vec3 dir = new Vec3(0, 0, -1);

    private static Phase phase = Phase.SLIDE;
    private static Vec3 entryHSpeed = Vec3.ZERO;
    private static Vec3 dropPos = Vec3.ZERO;
    private static Vec3 startPos = Vec3.ZERO;
    private static double start = 0;
    private static double fallStart = 0;

    Dropdown() {
    }

    @Override
    protected void carry(java.util.function.UnaryOperator<Vec3> point, java.util.function.UnaryOperator<Vec3> direction) {
        dropPos = point.apply(dropPos);
        startPos = point.apply(startPos);
        dir = direction.apply(dir);
        entryHSpeed = direction.apply(entryHSpeed);
    }

    @Override
    public void reset() {
        discard();
        did = false;
        powerslideEntry = false;
        Physics.disableGrounding = false;
    }

    public void stop(boolean stopAnim) {
        if (stopAnim) AnimationList.DROPDOWN.safeStop();
        end();
    }

    @Override
    protected void exit() {
        Physics.disableGrounding = false;
        did = false;
        powerslideEntry = false;
    }

    public void start(LocalPlayer p, Vec3 pos, Vec3 look) {
        if (!ENABLED || !claim()) return;

        entryHSpeed = Actor.flat(Actor.velocity);
        dir = look;
        dropPos = pos;
        start = Sim.time;
        startPos = Actor.rootPos(p);
        phase = Phase.SLIDE;

        Physics.disableGrounding = true;
        AnimationList.DROPDOWN.play(0.1f);
        Actor.state = Actor.State.FALLING;
        Actor.ground = false;
        did = true;
    }

    @Override
    protected void update(LocalPlayer p) {
        double now = Sim.time;

        if (Actor.velocity.y > 10 * S) {
            stop(true);
            return;
        }

        if (phase == Phase.SLIDE) {
            if (!did || !Physics.disableGrounding) {
                stop(false);
                return;
            }

            Vec3 root = Actor.rootPos(p);
            double dot = dir.dot(root.subtract(dropPos));

            Physics.setVelocity2(entryHSpeed);
            Actor.bodyVelocity = entryHSpeed;
            Actor.velocity = entryHSpeed;

            double alpha = root.distanceTo(dropPos) / Math.max(startPos.distanceTo(dropPos), 1.0E-6);
            double y = (startPos.y - 2 * S) + (startPos.y - (startPos.y - 2 * S)) * alpha;
            Actor.moveRootTo(p, new Vec3(root.x, y, root.z));

            if (now - start > DURATION || dot > 0) {
                lastDropdown = now;
                Actor.setVelocity(entryHSpeed.subtract(0, 8 * S, 0));
                Actor.state = Actor.State.FALLING;
                fallStart = now;
                phase = Phase.FALL;
            }
        } else if (Actor.rootPos(p).y < dropPos.y || now - fallStart > FALL_GRACE) {
            stop(false);
        }
    }
}
