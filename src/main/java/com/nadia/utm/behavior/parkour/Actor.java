package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.registry.attribute.utmAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

public final class Actor {
    public static final double SCALE = Humanoid.SCALE;
    public static final double ROOT_HEIGHT = Humanoid.ROOT_HEIGHT;
    public static final double BASE_SPEED = 12 * SCALE;
    public static final double MAX_SPEED = 32 * SCALE;
    public static final double SPRINT_THRESHOLD = 24 * SCALE;
    public static final double INPUT_ZERO_THRESHOLD = 0.35;
    public static final double PARKOUR_FALLING_THRESHOLD = -75 * SCALE;
    public static final double MAX_TIME_FALLING_TO_WALLCLIMB = 0.4;
    public static final double COYOTE_TIME = 0.15;
    public static final double SPOOF_COYOTE_TIME = 0.1;
    public static final double GRAVITY = 75 * SCALE;

    // state
    public static Vec3 velocity = Vec3.ZERO;
    public static Vec3 lastVelocity = Vec3.ZERO;
    public static Vec3 airVelocity = Vec3.ZERO;
    public static Vec3 inputVector = Vec3.ZERO;
    public static Vec3 localInputVector = Vec3.ZERO;

    public static boolean ground = false;
    public static boolean air = true;
    public static boolean landed = false;
    public static boolean lastAir = true;
    public static boolean sliding = false;
    public static boolean coiling = false;
    public static boolean rolling = false;
    public static boolean inFalseCoyote = false;
    public static boolean ammoJump = true;
    public static int ammoWallrun = 2;
    public static int ammoWallclimb = 1;
    public static int ammoWallkick = 1;
    public static boolean wallkickDid = false;

    public static double jumpingTime = -1;
    public static double lastJumpBuffer = 0;
    public static double lastLandedTick = 0;
    public static double lastAirTick = 0;
    public static double lastUngroundedTick = 0;
    public static double lastVaultJump = 0;
    public static double lastSlideJump = 0;
    public static double lastSlideEnd = 0;
    public static double spoofAirborneLast = 0;
    public static double airTime = 0;
    public static double groundTime = 0;
    public static double timeFalling = 0;
    public static double bonusMomentum = 0;
    public static double preparing = -1;
    public static double lastPreparing = 0;
    public static double preparingClearAt = 0;
    public static String jumpPhase = "left";

    private static boolean lastSlide = false;
    private static Vec3 lastRoot = null;
    private static double boostRemaining = 0;
    private static double boostUntil = 0;
    private static final Set<String> freezeInstances = new HashSet<>();

    // help me!
    public static double clamp(double v, double a, double b) {
        return Math.clamp(v, a, b);
    }

    public static double alphaFromRange(double v, double a, double b, double c, double d) {
        return clamp((v - a) / (b - a), 0, 1) * (d - c) + c;
    }

    public static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0, v.z);
    }

    public static Vec3 unit(Vec3 v) {
        double length = v.length();
        return length > 1.0E-9 ? v.scale(1 / length) : Vec3.ZERO;
    }

    public static Vec3 rootPos(LocalPlayer p) {
        return p.position().add(0, rootHeight(p), 0);
    }

    public static double heightScale(LocalPlayer p) {
        var attribute = p.getAttribute(utmAttributes.CHARACTER_HEIGHT);
        return attribute == null ? 1 : attribute.getValue();
    }

    public static double scaledHeight(LocalPlayer p, double height) {
        return height * heightScale(p);
    }

    public static double rootHeight(LocalPlayer p) {
        return scaledHeight(p, ROOT_HEIGHT);
    }

    public static Vec3 rootLook(LocalPlayer p) {
        double yaw = Math.toRadians(p.getYRot());
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    public static void setRootPos(LocalPlayer p, Vec3 root) {
        p.setPos(root.subtract(0, rootHeight(p), 0));
    }

    public static Vec3 moveRootTo(LocalPlayer p, Vec3 target) {
        Vec3 wanted = target.subtract(rootPos(p));
        Vec3 got = HumanoidPhysics.sweep(p, wanted);

        p.setPos(p.position().add(got));
        return wanted.subtract(got);
    }

    public static boolean isJumping() {
        return jumpingTime >= 0;
    }

    public static boolean alive() {
        return true;
    }

    public static boolean frozen() {
        return !freezeInstances.isEmpty();
    }

    public static boolean frozenInputsDisabled() {
        return freezeInstances.contains("land");
    }

    public static void freeze(String name, boolean keepVelocity) {
        boolean added = freezeInstances.add(name);
        if (added && !keepVelocity) setVelocity(Vec3.ZERO);
    }

    public static void unfreeze(String name, boolean keepVelocity) {
        boolean removed = freezeInstances.remove(name);
        if (removed && !keepVelocity) setVelocity(Vec3.ZERO);
    }

    public static void thaw() {
        freezeInstances.clear();
    }

    public static void setVelocity(Vec3 v) {
        HumanoidPhysics.setVelocity(v);
        Humanoid.velocity = v;
        velocity = v;
    }

    public static double speed() {
        return clamp(ParkourMovement.momentum + bonusMomentum, 0, ParkourMovement.MOMENTUM_CAP);
    }

    public static void setSpeed(double speed) {
        ParkourMovement.momentum = (float) clamp(speed, 0, MAX_SPEED);
    }

    public static void incSpeed(double inc) {
        setSpeed(ParkourMovement.momentum + inc);
    }

    public static void speedBoost() {
        double add = Math.min(1.25 * SCALE, (ParkourMovement.MOMENTUM_CAP - ParkourMovement.momentum) / 25);
        boostRemaining = add;
        boostUntil = FixedSim.time + 0.2;
        incSpeed(add);
    }

    public static double jumpPower() {
        return Math.max(ParkourMovement.MINIMUM_JUMP_POWER, ParkourMovement.JUMP_POWER_BASE + speed() * ParkourMovement.JUMP_SPEED_INFLUENCE);
    }

    public static void swapJumpPhase() {
        jumpPhase = jumpPhase.equals("left") ? "right" : "left";
    }

    public static boolean withinCoyote() {
        return inFalseCoyote || FixedSim.time - lastLandedTick <= COYOTE_TIME || Powerslide.active;
    }

    public static boolean shouldBoostExpire() {
        return FixedSim.time - lastAirTick > 0.2;
    }

    public static boolean canCoyoteJump() {
        return withinCoyote() && ammoJump && !isJumping();
    }

    public static boolean parkourIs() {
        return Wallrun.active || Climb.active || Climb.vaultActive;
    }

    public static void resetAmmo() {
        ammoJump = true;
        ammoWallrun = 2;
        ammoWallclimb = 1;
        ammoWallkick = 1;
        Dash.wallkickExhausted = false;
        Wallrun.resetNormal();
    }

    public static void reset() {
        velocity = Vec3.ZERO;
        lastVelocity = Vec3.ZERO;
        airVelocity = Vec3.ZERO;
        ground = false;
        air = true;
        landed = false;
        lastAir = true;
        coiling = false;
        jumpingTime = -1;
        bonusMomentum = 0;
        preparing = -1;
        boostRemaining = 0;
        lastRoot = null;
        wallkickDid = false;
        freezeInstances.clear();
        resetAmmo();
    }

    private static boolean groundState(Humanoid.State state) {
        return state == Humanoid.State.IDLE || state == Humanoid.State.RUNNING
                || state == Humanoid.State.WALKING || state == Humanoid.State.SLIDING;
    }

    public static boolean physicsDisabled() {
        return Wallrun.active || Climb.active || Climb.barrierVault;
    }

    private static boolean falseGround(LocalPlayer p, Vec3 previous, Vec3 current, Vec3 look) {
        double out = 3 * SCALE;
        double mag = Math.ceil(previous.distanceTo(current) / SCALE);
        double castHeight = heightScale(p);

        for (int r = 0; r <= 8; r++) {
            double angle = Math.toRadians(360.0 * r / 8.0);
            Vec3 target = new Vec3(
                    look.x * Math.cos(angle) + look.z * Math.sin(angle), 0,
                    -look.x * Math.sin(angle) + look.z * Math.cos(angle));

            for (int i = 0; i <= mag; i++) {
                Vec3 pos = current.lerp(previous, i / mag);
                Cast.Hit front = Cast.ray(pos, target.scale(out));
                if (!front.hit()) continue;

                Cast.Hit ledge = Cast.ray(pos.add(0, SCALE * castHeight, 0), target.scale(out));
                if (!ledge.hit()) {
                    for (int k = 0; k <= 40; k++) {
                        Vec3 probe = front.pos().add(0, SCALE * castHeight, 0).add(target.scale(k * 0.025 * SCALE));
                        if (Cast.ray(probe, new Vec3(0, -1.1 * SCALE * castHeight, 0)).hit()) return true;
                    }
                }
                break;
            }
        }

        return false;
    }

    // per step
    public static void update(Minecraft mc, LocalPlayer p) {
        double delta = FixedSim.TICK_DELTA;
        double now = FixedSim.time;

        lastVelocity = velocity;
        velocity = Humanoid.velocity;

        if (air) {
            airTime += delta;
            groundTime = 0;
        } else {
            airTime = 0;
            groundTime += delta;
        }

        lastAir = air;
        ground = groundState(Humanoid.state);
        air = !(ground || Climb.active);
        sliding = Humanoid.state == Humanoid.State.SLIDING;
        inputVector = Humanoid.inputVector;
        localInputVector = Humanoid.localInputVector;
        if (air) airVelocity = velocity;
        timeFalling = air && velocity.y < 0 ? timeFalling + delta : 0;

        if (preparingClearAt > 0 && now >= preparingClearAt) {
            if (lastPreparing + 0.1 <= preparingClearAt + 1.0E-9) preparing = -1;
            preparingClearAt = 0;
        }

        if (boostRemaining > 0 && now < boostUntil) {
            double change = boostRemaining * Math.min(delta * 15, 1);
            incSpeed(change);
            boostRemaining -= change;
        }

        // humanoid
        double flatSpeedStuds = flat(velocity).length() / SCALE;
        double base = 1 - alphaFromRange(flatSpeedStuds, 24, 200, 0, 0.65);
        double speedAlpha = base <= 0 ? 0 : Math.pow(2, 10 * base - 10);
        if (Dash.afterboosted && Dash.active && !air && !Dash.holdForLanding) speedAlpha *= 0.15;
        speedAlpha *= alphaFromRange(now - Dash.lastLongJump, 0, 0.25, 0, 1);

        Humanoid.moveInfluence = 0.25 * speedAlpha;
        Humanoid.groundedDrag = 10 * speedAlpha;
        Humanoid.groundedMoveInfluence = 0.6 * speedAlpha;
        Humanoid.airDrag = 0.1;
        Humanoid.slideMoveInfluence = 0;
        Humanoid.walkThreshold = 0.2;
        Humanoid.maxSpeed = MAX_SPEED;
        Humanoid.gravity = parkourIs() ? 0 : ParkourMovement.gravity;
        Humanoid.disabled = physicsDisabled();

        Vec3 rootNow = rootPos(p);
        if (air && lastRoot != null && !lastRoot.equals(rootNow) && velocity.y > 30 * SCALE && !parkourIs()) {
            if (falseGround(p, lastRoot, rootNow, rootLook(p))) {
                air = false;
                ground = true;

                if (Settings.newGrounding) {
                    Humanoid.state = Humanoid.State.RUNNING;
                    HumanoidPhysics.grounded = true;
                }
            }
        }
        lastRoot = rootNow;

        if (ground) {
            wallkickDid = false;
            resetAmmo();
            jumpingTime = -1;
        }

        if (!air && lastAir) {
            AnimationList.WALLKICK_BACK.safeStop();
            Landing.land(p);
        }

        inFalseCoyote = now - spoofAirborneLast <= SPOOF_COYOTE_TIME;
        landed = !air;
        if (air) lastAirTick = now;
        if (!inFalseCoyote && landed) lastLandedTick = now;
        if (inFalseCoyote || !ground) lastUngroundedTick = now;

        if (!air) {
            Dropdown.did = false;
            lastJumpBuffer = 0;
        }

        // dash and bonus speed
        if (Dash.afterboostTrying && now - Dash.lastRelease > Dash.afterboostTargetWindow)
            Dash.afterboostTrying = false;

        boolean slide = Powerslide.active || sliding;
        if (lastSlide != slide) {
            lastSlide = slide;
            if (!slide) lastSlideEnd = now;
        }

        if (ground && !parkourIs()) {
            if (Dash.active || (now - Dash.lastRelease < Dash.AFTERBOOST_WINDOW && !Dash.afterboosted) || Dash.holdForLanding) {
                double lastUse = now - Dash.lastUse;
                bonusMomentum = (Dash.afterboosted ? 4 : lastUse < Dash.CHARGE_TIME ? lastUse / Dash.CHARGE_TIME : 2) * SCALE;
            } else if (!Powerslide.active && !sliding && (!Settings.newGroundingKeepChain || shouldBoostExpire())) {
                bonusMomentum = 0;
            }

            if (now - lastAirTick > 0.2 && now - lastSlideEnd > 0.2) {
                if (!Settings.newGroundingKeepChain || shouldBoostExpire()) Dash.holdForLanding = false;
                if (!slide && (!Settings.newGroundingKeepChain || shouldBoostExpire())) Dash.dropChain();
            }

            if (Dash.wallkickExhausted) {
                Dash.wallkickExhausted = false;
                Dash.lastAirUse = now;
            }
        }

        if (air) {
            if (!withinCoyote()) Powerslide.last = 0;
            if (wallkickDid && Dash.afterboosted && Dash.active) Dash.lastUse = now;
        }

        boolean clutching = Wallrun.active && Wallrun.vertical && Wallrun.wallboostAttempt;
        if (Dash.active) {
            if (now - Dash.lastUse > Dash.LENGTH || (Dash.afterboosted && now - Dash.lastUse > Dash.AFTERBOOST_DURATION))
                Dash.release(true);
        } else if (Dash.airActive && (now - Dash.lastAirUse > Dash.LENGTH || (!Binds.isDown(Binds.Bind.DASH) && !clutching))) {
            Dash.release(true);
        }

        // lock movemnt
        Vec3 rootLook = rootLook(p);
        if (frozen() || Climb.active || Wallrun.active || AnimationList.LANDSTRAIGHT.isPlaying()) {
            Humanoid.inputVector = Vec3.ZERO;
        } else if (rolling && inputVector.length() < INPUT_ZERO_THRESHOLD) {
            Humanoid.inputVector = rootLook;
        } else if (Dropdown.active) {
            Humanoid.inputVector = Dropdown.dir;
        } else if (Powerslide.active && Powerslide.velocity.lengthSqr() > 0) {
            Humanoid.inputVector = unit(Powerslide.velocity);
        }
    }
}
