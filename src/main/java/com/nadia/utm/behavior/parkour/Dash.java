package com.nadia.utm.behavior.parkour;

import com.nadia.utm.utm;
import net.minecraft.client.Minecraft;

import static com.nadia.utm.behavior.parkour.States.*;

public final class Dash {
    public static final double LENGTH = 2;
    public static final double CHARGE_TIME = 0.5;
    public static final double COOLDOWN = 1;
    public static final double SWIM_CHARGE_TIME = 0.35;
    public static final double AIR_COOLDOWN = 0.5;
    public static final double WALLBOOST_COOLDOWN = 0.5;
    public static final double WALLKICK_WINDOW = 0.2;
    public static final double AFTERBOOST_WINDOW = 0.2;
    public static final double MIN_AFTERBOOST_WINDOW = 0.05;
    public static final double AFTERBOOST_MIN_PERCENT = 0.5;
    public static final double AFTERBOOST_DURATION = 0.2;

    private enum Pending {NONE, GROUND, AIR}

    public static boolean active = false;
    public static boolean afterboosted = false;
    public static boolean afterboostTrying = false;
    public static boolean holdForLanding = false;
    public static boolean airActive = false;
    public static boolean overcharge = false;
    public static int totalChainJumps = 0;
    public static double lastUse = 0;
    public static double lastRelease = 0;
    public static double lastAirUse = 0;
    public static double lastWallBoost = 0;
    public static double lastLongJump = 0;
    public static double currentAirCooldown = 1;
    public static double afterboostTargetWindow = 0;
    public static int epoch = 0;
    public static boolean wallkickExhausted = false;

    private static Pending pending = Pending.NONE;
    private static int pendingEpoch = 0;

    public static void reset() {
        active = false;
        afterboosted = false;
        afterboostTrying = false;
        holdForLanding = false;
        lastUse = 0;
        lastRelease = 0;
        lastAirUse = 0;
        airActive = false;
        overcharge = false;
        totalChainJumps = 0;
        pending = Pending.NONE;
        epoch += 1;
    }

    public static void dropChain() {
        overcharge = false;
        totalChainJumps = 0;
    }

    public static void press() {
        double now = Sim.time;
        pendingEpoch = epoch;

        boolean groundish = Actor.ground
                || (now - Actor.lastLandedTick < 0.1 && !Actor.isJumping())
                || afterboostTrying
                || climb.active()
                || vault.active()
                || swim.active()
                || powerslide.active()
                || Dropdown.did;

        if (groundish && (swim.active() || Actor.localInputVector.length() > 0) && !active) {
            if (afterboostTrying && !afterboosted) {
                afterboost();
                utm.LOGGER.info("i'm afterboost");
                return;
            }

            pending = Pending.GROUND;
            step();
        } else if (!Actor.parkourIs() && Actor.air) {
            pending = Pending.AIR;
            step();
        }
    }

    // rwe Dont have engine.wait here
    public static void step() {
        if (pending == Pending.NONE) return;

        double now = Sim.time;
        boolean held = Binds.isDown(Binds.Bind.DASH);

        if (pending == Pending.GROUND || swim.active()) {
            if (!swim.active() && now - lastRelease < cooldown() && held) return;

            pending = Pending.NONE;
            if (epoch != pendingEpoch) return;

            if (held && Binds.downTime(Binds.Bind.DASH) > lastUse) {
                afterboosted = false;
                active = true;
                lastUse = now;

                if (Actor.sliding)
                    Sounds.play("roll");
            }
        } else {
            if (now - lastAirUse < currentAirCooldown && held) return;

            pending = Pending.NONE;
            if (epoch != pendingEpoch) return;

            if (held && Binds.downTime(Binds.Bind.DASH) > lastAirUse) {
                currentAirCooldown = AIR_COOLDOWN;
                lastAirUse = now;
                airActive = true;
            }
        }
    }

    public static float alpha() {
        if (afterboostTrying || (active && afterboosted))
            return 1f;
        else
            return active ? (float) Math.clamp((Sim.time - lastUse) / chargeTime(), 0, 1) : 0;
    }

    public static float airAlpha() {
        if (!airActive)
            return (float) Math.clamp((Sim.time - lastAirUse) / AIR_COOLDOWN, 0, 1);
        return 1f;
    }

    public static void release(boolean automatic) {
        double now = Sim.time;

        if (active && automatic && swim.active() && afterboosted) {
            active = false;
            lastRelease = now;
            return;
        }

        if (active && (!afterboosted || automatic)) {
            active = false;
            lastRelease = now;

            double duration = now - lastUse;
            double charge = chargeTime();
            if (duration >= charge * AFTERBOOST_MIN_PERCENT) {
                afterboostTrying = true;

                duration = Math.min(duration, charge);
                double range = (duration - charge * AFTERBOOST_MIN_PERCENT) / (charge - charge * AFTERBOOST_MIN_PERCENT);
                double eased = 1 - Math.cos(range * Math.PI / 2);
                afterboostTargetWindow = swim.active() ? AFTERBOOST_WINDOW : MIN_AFTERBOOST_WINDOW + (AFTERBOOST_WINDOW - MIN_AFTERBOOST_WINDOW) * eased;
            }
        }

        if (airActive && now - lastAirUse >= WALLKICK_WINDOW) {
            airActive = false;
            lastAirUse = now;
        }
    }

    public static void afterboost() {
        afterboosted = true;
        afterboostTrying = false;
        active = true;
        lastUse = Sim.time;

        Actor.setVelocity(Actor.velocity.scale(Settings.afterboostMultiplier));
        if (swim.active())
            Swim.push(Minecraft.getInstance().player);

        if (powerslide.active() && Settings.powerslideDashEnabled) {
            Powerslide.velocity = Powerslide.velocity.scale(Settings.afterboostMultiplier);
            Powerslide.entrySpeed *= Settings.afterboostMultiplier;
        }
    }

    public static double chargeTime() {
        return swim.active() ? SWIM_CHARGE_TIME : CHARGE_TIME;
    }

    public static double cooldown() {
        return COOLDOWN;
    }
}
