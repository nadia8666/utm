package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimHandle;
import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.client.animation.ItemAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

import static com.nadia.utm.behavior.parkour.States.swim;

public final class Animation {
    private static final double SCALE = Actor.SCALE;
    private static final double WALK_THRESHOLD = 0.2;
    private static final double SLOW_THRESHOLD = 8;
    private static final double RUN_ANIM_MULTIPLIER = 24;
    private static final double MIN_FIDGET_TIME = 15;
    private static final double MAX_FIDGET_TIME = 35;
    private static final float MIN_WEIGHT = 0.0001f;

    private static final Random RANDOM = new Random();

    public static double timeSlow = 0;
    public static double timeMoving = 0;
    public static double stabilization = 0.001;
    public static boolean freefalling = false;
    private static double airborneTime = 0;

    private static double fidgetBuildup = 0;
    private static double nextFidget = MIN_FIDGET_TIME + RANDOM.nextDouble() * (MAX_FIDGET_TIME - MIN_FIDGET_TIME);

    public static void reset() {
        ItemAnimation.reset();
        timeSlow = 0;
        timeMoving = 0;
        stabilization = 0.001;
        freefalling = false;
        airborneTime = 0;
        fidgetBuildup = 0;
    }

    private static float clamp(double v, double a, double b) {
        return (float) Actor.clamp(v, a, b);
    }

    private record Locomotion(AnimHandle idle, AnimHandle run, double runScale) {
    }

    private static final Locomotion CRAWLING = new Locomotion(AnimationList.CRAWL_IDLE, AnimationList.CRAWL, 2);
    private static final Locomotion CROUCHING = new Locomotion(AnimationList.CROUCH_IDLE, AnimationList.CROUCH_RUN, 1);
    private static final List<Locomotion> LOW_STANCES = List.of(CRAWLING, CROUCHING);
    private static final float STANCE_FADE = 0.5f;
    private static final float STANCE_IDLE_SPEED = 0.6f;
    private static final float STANDING_IDLE_FADE = 0.1f;
    private static final float RUN_FADE = 0.1f;
    private static final float SWIM_FADE = 0.25f;
    private static final float MIN_SWIM_ANIM_SPEED = 0.05f;

    private static boolean leftArmHolding = false;
    private static boolean rightArmHolding = false;

    private static Locomotion lowStance() {
        return Crouch.crawling ? CRAWLING : Crouch.active ? CROUCHING : null;
    }

    private static double runDirection(LocalPlayer p) {
        return p.getLookAngle().dot(Actor.velocity) < 0.05 ? -1 : 1;
    }

    private static void lowStanceAnimations(LocalPlayer p, boolean grounded, double speedStuds) {
        Locomotion current = lowStance();
        boolean moving = grounded && speedStuds > WALK_THRESHOLD;

        if (grounded) {
            for (Locomotion stance : LOW_STANCES) {
                if (stance == current) stance.idle().safePlay(STANCE_FADE, 1, STANCE_IDLE_SPEED);
                else stance.idle().safeStop(STANCE_FADE);
            }

            if (current == null) AnimationList.IDLE_ANIM.safePlay(STANDING_IDLE_FADE, 1, STANCE_IDLE_SPEED);
            else AnimationList.IDLE_ANIM.safeStop();
        }

        for (Locomotion stance : LOW_STANCES) {
            if (stance != current || !moving) {
                stance.run().safeStop();
                continue;
            }

            float speed = (float) (Actor.speed() / SCALE / RUN_ANIM_MULTIPLIER * stance.runScale() * runDirection(p));
            for (AnimHandle anim : AnimationList.runAnims()) anim.safeStop();
            AnimationList.RUN_INTERNAL.safePlay(RUN_FADE, MIN_WEIGHT, 1);
            stance.run().safePlay(STANCE_FADE, 1, speed);
            stance.run().adjustSpeed(speed);
            AnimationList.RUN_INTERNAL.adjustSpeed(speed);
        }
    }

    private static void swimAnimation(double speedStuds) {
        if (!swim.active()) {
            AnimationList.SWIM.safeStop(SWIM_FADE);
            return;
        }

        float speed = (float) Math.max(MIN_SWIM_ANIM_SPEED, speedStuds / (Swim.SPEED / SCALE));
        AnimationList.SWIM.safePlay(SWIM_FADE, 1, speed);
        AnimationList.SWIM.adjustSpeed(speed);
    }

    public static void step(Minecraft mc, LocalPlayer p) {
        double delta = Sim.TICK_DELTA;
        double now = Sim.time;
        boolean grounded = Actor.ground;
        double speedStuds = grounded ? (Actor.velocity.with(Direction.Axis.Y, 0).length() / SCALE) : Actor.velocity.length() / SCALE;

        boolean fallCandidate = !grounded && !Actor.rolling && !Actor.parkourIs() && !swim.active();
        boolean wasFalling = airborneTime > 0;
        airborneTime = fallCandidate ? airborneTime + delta : 0;

        if (airborneTime > 0 && !swim.active()) {
            AnimationList.FALL.safePlay(.25f);
            if (!wasFalling && Actor.velocity.y <= 0) AnimationList.DROP.safePlay();
        } else if (!fallCandidate) {
            AnimationList.FALL.safeStop();
            AnimationList.DROP.safeStop();
        }

        if (Actor.parkourIs()) AnimationList.ROLL.safeStop();

        lowStanceAnimations(p, grounded, speedStuds);
        swimAnimation(speedStuds);

        // run blending
        boolean dashHeld = Dash.active && Binds.isDown(Binds.Bind.DASH);

        if (lowStance() == null && speedStuds > WALK_THRESHOLD && grounded) {
            double runSpeedAlpha = runDirection(p);
            float animSpeed = (float) (Actor.speed() / SCALE / RUN_ANIM_MULTIPLIER * runSpeedAlpha);

            double speed = speedStuds + (Dash.active ? 12 : 0);
            double sprintT = Actor.alphaFromRange(speed, 24, 32, 0, 1);
            double runT = Actor.alphaFromRange(speed, WALK_THRESHOLD, 24, 0, 1);
            double jogT = Actor.clamp(speed / 12, 0, 1);
            double dashT = dashHeld ? Actor.clamp((now - Dash.lastUse) / Dash.chargeTime(), 0, 1) : 0;

            float sprintWeight = clamp(sprintT - dashT, MIN_WEIGHT, 1);
            float runWeight = clamp(runT - sprintT - dashT, MIN_WEIGHT, 1);
            float jogWeight = clamp(jogT - runT - dashT, MIN_WEIGHT, 1);
            float dashWeight = clamp(dashT, MIN_WEIGHT, 1);

            AnimationList.RUN_INTERNAL.safePlay(0.1f, MIN_WEIGHT, 1);
            AnimationList.SPRINT.safePlay(0.1f, sprintWeight, animSpeed);
            AnimationList.RUN.safePlay(0.1f, runWeight, animSpeed);
            AnimationList.JOG.safePlay(0.1f, jogWeight, animSpeed);

            if (dashHeld) AnimationList.DASH.safePlay(0.1f, dashWeight, animSpeed);
            else AnimationList.DASH.safeStop();

            AnimationList.SPRINT.adjustWeight(sprintWeight, 0.1f);
            AnimationList.RUN.adjustWeight(runWeight, 0.1f);
            AnimationList.JOG.adjustWeight(jogWeight, 0.1f);
            AnimationList.DASH.adjustWeight(dashWeight, 0.1f);
            for (AnimHandle anim : AnimationList.runAnims()) anim.adjustSpeed(animSpeed);
            AnimationList.RUN_INTERNAL.adjustSpeed(animSpeed);
        }

        if (!dashHeld || speedStuds <= WALK_THRESHOLD) AnimationList.DASH.safeStop();

        // slow down
        if (speedStuds <= SLOW_THRESHOLD && !Actor.frozen()) {
            timeMoving = 0;
            timeSlow = Actor.parkourIs() ? 0 : timeSlow + delta;

            if (speedStuds <= WALK_THRESHOLD) {
                for (AnimHandle anim : AnimationList.runAnims()) anim.safeStop();
                AnimationList.RUN_INTERNAL.safeStop();
            }
        } else {
            timeMoving += delta;
            timeSlow = 0;
        }

        // hard landing
        boolean toFreeze = AnimationList.LANDHARD.isPlaying() || AnimationList.LANDHARD_BACKWARDS.isPlaying();
        if (!Actor.frozen() && toFreeze && Actor.ground) Actor.freeze("land", false);
        else if (Actor.frozen() && !toFreeze) Actor.unfreeze("land", !Actor.ground);

        // long falls
        freefalling = ((Actor.airVelocity.y / SCALE < -210 + 75) || AnimationList.LONGFALL.isPlaying()) && Actor.air && !Actor.parkourIs();
        if (freefalling) {
            AnimationList.STABILIZEFALL.safePlay(0.25f);
            AnimationList.STABILIZEFALL.adjustWeight((float) stabilization);

            if (Binds.isDown(Binds.Bind.UPMOVE) && Binds.isDown(Binds.Bind.DOWNMOVE))
                stabilization = Math.min(1, stabilization + delta);
            else stabilization = Math.max(0.001, stabilization - delta);

            AnimationList.LONGFALL.safePlay(1.25f, 1, 0.75f);
        } else {
            AnimationList.LONGFALL.safeStop(0.1f);
            AnimationList.STABILIZEFALL.safeStop(0.25f);
        }

        // fidgets
        if (mc.isWindowActive() && !Crouch.active && !Crouch.crawling) {
            fidgetBuildup += delta * (timeSlow > 1 ? 1 : 2);

            if (fidgetBuildup > nextFidget && timeSlow > 1 && !Actor.frozen()) {
                nextFidget = MIN_FIDGET_TIME + RANDOM.nextDouble() * (MAX_FIDGET_TIME - MIN_FIDGET_TIME);

                List<AnimHandle> fidgets = AnimationList.FIDGETS;
                AnimHandle fidget = fidgets.get(RANDOM.nextInt(fidgets.size()));
                fidget.play();
                fidgetBuildup = -fidget.length();
            }
        }

        Actor.rolling = AnimationList.ROLL.isPlaying();

        boolean mainIsMap = p.getMainHandItem().getItem() instanceof MapItem;
        boolean offIsMap = p.getOffhandItem().getItem() instanceof MapItem;

        HumanoidArm mainHand = p.getMainArm();

        boolean leftPlaying = mainHand == HumanoidArm.LEFT ? mainIsMap : offIsMap;
        boolean rightPlaying = mainHand == HumanoidArm.RIGHT ? mainIsMap : offIsMap;

        if (leftArmHolding != leftPlaying)
            AnimationList.HOLD_MAP_L.safeSet(leftPlaying);

        if (rightArmHolding != rightPlaying)
            AnimationList.HOLD_MAP_R.safeSet(rightPlaying);

        leftArmHolding = leftPlaying;
        rightArmHolding = rightPlaying;
    }

    public static Vec3 rollDirection(LocalPlayer p) {
        return Actor.rootLook(p);
    }
}
