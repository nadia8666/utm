package com.nadia.utm.behavior.parkour;

import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.client.animation.AnimationController;
import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.client.renderer.gear.LanternLights;
import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.registry.attribute.utmAttributes;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.index.SimClickInteractions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.function.UnaryOperator;

import static com.nadia.utm.behavior.parkour.States.*;

@SuppressWarnings("BooleanMethodIsAlwaysInverted")
@ForceLoad(dist = Dist.CLIENT)
@OnlyIn(Dist.CLIENT)
public final class Actor {
    public enum State {NO_PHYSICS, IDLE, RUNNING, WALKING, JUMPING, FALLING,}

    public static final double SCALE = 0.28;
    public static final double ROOT_HEIGHT = 3 * SCALE;
    public static final double SPRINT_THRESHOLD = 24 * SCALE;
    public static final double INPUT_ZERO_THRESHOLD = 0.35;
    public static final double PARKOUR_FALLING_THRESHOLD = -75 * SCALE;
    public static final double MAX_TIME_FALLING_TO_WALLCLIMB = 0.4;
    public static final double COYOTE_TIME = 0.15;
    public static final double SPOOF_COYOTE_TIME = 0.1;
    public static final double GRAVITY = 75 * SCALE;

    private static final double DELTA = (float) Sim.TICK_DELTA;
    public static final double BASE_MOMENTUM = 3.36f;
    public static final double MAX_MOMENTUM = 8.96f;
    public static final double SLOW_MOMENTUM_FLOOR = 2.24f;
    public static final double MOMENTUM_ACCEL_FLOOR = 0.07f;
    public static final double MOMENTUM_ACCEL_COEFF = 11.76f;

    public static final float JUMP_FLOAT_DECAY = 64 * 0.28f;
    public static final float JUMP_SPEED_INFLUENCE = 0.4f;
    public static final float JUMP_POWER_BASE = 6 * 0.28f;
    public static final double MINIMUM_JUMP_POWER = 4.09;
    public static final double JUMP_HOLD_WINDOW = 0.05;

    public static double momentum = 0;
    private static double timeUnderSlowFloor = 0;

    public static boolean jumpDecayActive = false;
    public static double jumpDecayStart = 0;
    public static float jumpFloatPower = 3;
    public static float activeFloatPower = 0;
    public static double jumpGravity = GRAVITY;

    public static State state = State.IDLE;
    public static Vec3 bodyVelocity = Vec3.ZERO;
    public static Vec3 moveInput = Vec3.ZERO;
    public static double inputScale = 1;

    public static double walkSpeed = 16 * SCALE;
    public static double gravity = 196.5 * SCALE;
    public static double groundedDrag = 25;
    public static double airDrag = 1.5;
    public static double moveInfluence = 0.1;
    public static double groundedMoveInfluence = 0.6;
    public static double walkThreshold = -1;
    public static double elasticity = 1;

    public static boolean physicsPaused = false;

    public static LocalPlayer bound;
    public static boolean lastEnabled = false;
    private static boolean lastRiding = false;
    private static boolean heldHandle = false;
    private static SubLevel mountedShip = null;
    private static SubLevel bedShip = null;
    private static final double BED_PIN_TIME = 0.5;

    public static Vec3 velocity = Vec3.ZERO;
    public static Vec3 lastVelocity = Vec3.ZERO;
    public static Vec3 airVelocity = Vec3.ZERO;
    public static Vec3 inputVector = Vec3.ZERO;
    public static Vec3 localInputVector = Vec3.ZERO;

    public static boolean ground = false;
    public static boolean air = true;
    public static boolean landed = false;
    public static boolean lastAir = true;
    public static boolean coiling = false;
    public static boolean rolling = false;
    public static boolean inFalseCoyote = false;
    public static boolean ammoJump = true;
    public static int ammoWallrun = 2;
    public static int ammoWallclimb = 1;
    public static int ammoWallkick = 1;
    public static boolean wallkickDid = false;

    private static final double VAULT_GROUND_GRACE = 0.2;
    public static double jumpingTime = -1;
    public static double lastJumpBuffer = 0;
    public static double lastLandedTick = 0;
    public static double lastAirTick = 0;
    public static double lastUngroundedTick = 0;
    public static double lastVaultJump = 0;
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

    static void carry(UnaryOperator<Vec3> point, UnaryOperator<Vec3> direction) {
        bodyVelocity = direction.apply(bodyVelocity);
        if (lastRoot != null) lastRoot = point.apply(lastRoot);
    }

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

    public static Vec3 rootPos(LivingEntity p) {
        return p.position().add(0, rootHeight(p), 0);
    }

    public static double heightScale(LivingEntity p) {
        var attribute = p.getAttribute(utmAttributes.CHARACTER_HEIGHT);
        return attribute == null ? 1 : attribute.getValue();
    }

    public static double scaledHeight(LivingEntity p, double height) {
        return height * heightScale(p);
    }

    public static double rootHeight(LivingEntity p) {
        return scaledHeight(p, ROOT_HEIGHT);
    }

    public static Vec3 rootLook(LivingEntity p) {
        double yaw = Math.toRadians(p.getYRot());
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    public static void setRootPos(LocalPlayer p, Vec3 root) {
        p.setPos(root.subtract(0, rootHeight(p), 0));
    }

    public static Vec3 moveRootTo(LocalPlayer p, Vec3 target) {
        Vec3 wanted = target.subtract(rootPos(p));
        Vec3 got = Physics.sweep(p, wanted);

        p.setPos(p.position().add(got));
        return wanted.subtract(got);
    }

    public static boolean vaultLaunching() {
        return vault.active() || Sim.time - lastVaultJump < VAULT_GROUND_GRACE;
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
        Physics.setVelocity(v);
        bodyVelocity = v;
        velocity = v;
    }

    // momentum and speed are two separate things
    // momentum is the Raw values that drives speed. it can go Over the momentum cap until it reaches momentum max
    public static double speed() {
        return clamp(momentum + bonusMomentum, 0, MAX_MOMENTUM * Crouch.speedLimit());
    }

    public static void setMomentum(double speed) {
        momentum = (float) clamp(speed, 0, MAX_MOMENTUM);
    }

    public static void incMomentum(double inc) {
        setMomentum(momentum + inc);
    }

    public static void speedBoost() {
        double add = Math.min(1.25 * SCALE, (MAX_MOMENTUM - momentum) / 25);
        boostRemaining = add;
        boostUntil = Sim.time + 0.2;
        incMomentum(add);
    }

    public static double jumpPower() {
        return Math.max(MINIMUM_JUMP_POWER, JUMP_POWER_BASE + speed() * JUMP_SPEED_INFLUENCE);
    }

    public static void swapJumpPhase() {
        jumpPhase = jumpPhase.equals("left") ? "right" : "left";
    }

    public static boolean withinCoyote() {
        return inFalseCoyote || Sim.time - lastLandedTick <= COYOTE_TIME || powerslide.active();
    }

    public static boolean shouldBoostExpire() {
        return Sim.time - lastAirTick > 0.2;
    }

    public static boolean canCoyoteJump() {
        return withinCoyote() && ammoJump && !isJumping();
    }

    public static boolean parkourIs() {
        return wallrun.active() || climb.active() || vault.active() || States.pipeClimb.active();
    }

    public static void resetAmmo() {
        ammoJump = true;
        ammoWallrun = 2;
        ammoWallclimb = 1;
        ammoWallkick = 1;
        Dash.wallkickExhausted = false;
        Wallrun.resetNormal();
        Gear.refillAllAmmo();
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
        Gear.resetAll();
        resetAmmo();
        momentum = BASE_MOMENTUM;
        timeUnderSlowFloor = 0;
        jumpDecayActive = false;
        activeFloatPower = 0;
        jumpGravity = GRAVITY;
    }

    public static void resetBody() {
        state = State.IDLE;
        bodyVelocity = Vec3.ZERO;
        moveInput = Vec3.ZERO;
        localInputVector = Vec3.ZERO;
        inputScale = 1;
    }

    private static boolean groundState(State state) {
        return state == State.IDLE || state == State.RUNNING || state == State.WALKING;
    }

    public static boolean physicsDisabled() {
        return wallrun.active() || climb.active() || Climb.barrierVault || States.pipeClimb.active();
    }

    private static boolean falseGround(LocalPlayer p, Vec3 previous, Vec3 current, Vec3 look) {
        double out = 3 * SCALE;
        double mag = Math.ceil(previous.distanceTo(current) / SCALE);
        double castHeight = heightScale(p);

        for (int r = 0; r <= 8; r++) {
            double angle = Math.toRadians(360.0 * r / 8.0);
            Vec3 target = new Vec3(look.x * Math.cos(angle) + look.z * Math.sin(angle), 0, -look.x * Math.sin(angle) + look.z * Math.cos(angle));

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

    public static void update(Minecraft mc, LocalPlayer p) {
        double delta = Sim.TICK_DELTA;
        double now = Sim.time;

        lastVelocity = velocity;
        velocity = bodyVelocity;
        swim.refresh(p);
        Crouch.update(p);
        Stance.update(p);

        if (air) {
            airTime += delta;
            groundTime = 0;
        } else {
            airTime = 0;
            groundTime += delta;
        }

        lastAir = air;
        ground = groundState(state) && !vaultLaunching();
        air = !(ground || climb.active());
        inputVector = moveInput;
        if (air) airVelocity = velocity;
        timeFalling = air && velocity.y < 0 ? timeFalling + delta : 0;

        if (preparingClearAt > 0 && now >= preparingClearAt) {
            if (lastPreparing + 0.1 <= preparingClearAt + 1.0E-9) preparing = -1;
            preparingClearAt = 0;
        }

        if (boostRemaining > 0 && now < boostUntil) {
            double change = boostRemaining * Math.min(delta * 15, 1);
            incMomentum(change);
            boostRemaining -= change;
        }

        double flatSpeedStuds = flat(velocity).length() / SCALE;
        double base = 1 - alphaFromRange(flatSpeedStuds, 24, 200, 0, 0.65);
        double speedAlpha = base <= 0 ? 0 : Math.pow(2, 10 * base - 10);
        if (Dash.afterboosted && Dash.active && !air && !Dash.holdForLanding) speedAlpha *= 0.15;
        speedAlpha *= alphaFromRange(now - Dash.lastLongJump, 0, 0.25, 0, 1);

        moveInfluence = 0.25 * speedAlpha;
        groundedDrag = 10 * speedAlpha;
        groundedMoveInfluence = 0.6 * speedAlpha;
        airDrag = 0.1;
        walkThreshold = 0.2;
        gravity = parkourIs() ? 0 : jumpGravity * p.getAttributeValue(Attributes.GRAVITY) / Attributes.GRAVITY.value().getDefaultValue();
        physicsPaused = physicsDisabled();

        Vec3 rootNow = rootPos(p);
        if (air && lastRoot != null && !lastRoot.equals(rootNow) && velocity.y > 7 && !parkourIs() && !vaultLaunching()) {
            if (falseGround(p, lastRoot, rootNow, rootLook(p))) {
                air = false;
                ground = true;

                if (Settings.newGrounding) {
                    state = State.RUNNING;
                    Physics.grounded = true;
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

        if (Dash.afterboostTrying && now - Dash.lastRelease > Dash.afterboostTargetWindow)
            Dash.afterboostTrying = false;

        boolean slide = powerslide.active();
        if (lastSlide != slide) {
            lastSlide = slide;
            if (!slide) lastSlideEnd = now;
        }

        if (ground && !parkourIs()) {
            if (Dash.active || (now - Dash.lastRelease < Dash.AFTERBOOST_WINDOW && !Dash.afterboosted) || Dash.holdForLanding) {
                double lastUse = now - Dash.lastUse;
                bonusMomentum = (Dash.afterboosted ? 4 : lastUse < Dash.CHARGE_TIME ? lastUse / Dash.CHARGE_TIME : 2) * SCALE;
            } else if (!powerslide.active() && (!Settings.newGroundingKeepChain || shouldBoostExpire())) {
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

        boolean clutching = wallrun.active() && Wallrun.vertical && Wallrun.wallboostAttempt;
        if (Dash.active) {
            if (now - Dash.lastUse > Dash.LENGTH || (Dash.afterboosted && now - Dash.lastUse > Dash.AFTERBOOST_DURATION))
                Dash.release(true);
        } else if (Dash.airActive && (now - Dash.lastAirUse > Dash.LENGTH || (!Binds.isDown(Binds.Bind.DASH) && !clutching))) {
            Dash.release(true);
        }

        Vec3 rootLook = rootLook(p);
        if (frozen() || climb.active() || wallrun.active() || AnimationList.LANDSTRAIGHT.isPlaying()) {
            moveInput = Vec3.ZERO;
        } else if (rolling && inputVector.length() < INPUT_ZERO_THRESHOLD) {
            moveInput = rootLook;
        } else if (dropdown.active()) {
            moveInput = Dropdown.dir;
        } else if (powerslide.active() && Powerslide.velocity.lengthSqr() > 0) {
            moveInput = unit(Powerslide.velocity);
        }
    }

    private static double easeOutCirc(double alpha) {
        alpha = Math.clamp(alpha, 0, 1) - 1f;
        return Math.sqrt(1f - (alpha * alpha));
    }

    private static double momentumAlpha(double value) {
        return (value - BASE_MOMENTUM) / (MAX_MOMENTUM - BASE_MOMENTUM);
    }

    private static double towardBase(double a, double value) {
        return a + (BASE_MOMENTUM - a) * value;
    }

    private static void updateMomentum() {
        if (frozen()) return;

        double spd = bodyVelocity.length();
        double alpha = Math.clamp(momentumAlpha(momentum), 0, 1);
        timeUnderSlowFloor = spd <= SLOW_MOMENTUM_FLOOR ? timeUnderSlowFloor + DELTA : 0;

        if (!air && !States.pipeClimb.active()) {
            double keepUp = momentum - 0.56;
            if (spd > SLOW_MOMENTUM_FLOOR && spd > keepUp && (!Dash.active || momentum < MAX_MOMENTUM)) {
                double acceleration = Math.max(0.25 * Actor.SCALE, (1 - easeOutCirc(alpha)) * MOMENTUM_ACCEL_COEFF * (Dash.active ? 2 : 1));
                momentum = Math.min(MAX_MOMENTUM, momentum + acceleration * Sim.TICK_DELTA);
            }

            if (timeUnderSlowFloor > 0.2f) momentum = towardBase(momentum, 1 - Math.exp(-8 * DELTA));

            if (spd < keepUp)
                momentum = Math.max(BASE_MOMENTUM, momentum - (0.25f + alpha * 0.75f) * 0.28f * Sim.TICK_DELTA);
        }
    }

    public static void prePhysics(Minecraft mc, LocalPlayer player) {
        updateMomentum();

        walkSpeed = frozen() ? 0 : powerslide.active() ? Powerslide.velocity.length() : speed();
    }

    public static void postPhysics(Minecraft mc) {
        if (!jumpDecayActive) return;

        boolean released = Sim.time - jumpDecayStart >= JUMP_HOLD_WINDOW && !Binds.isDown(Binds.Bind.UPMOVE);

        if (ground || !isJumping() || released || activeFloatPower <= 0) {
            jumpDecayActive = false;
            jumpGravity = GRAVITY;
            return;
        }

        jumpGravity = GRAVITY - activeFloatPower;
        activeFloatPower = (float) Math.max(0, activeFloatPower - DELTA * JUMP_FLOAT_DECAY);
    }

    public static boolean vanillaDriven(LocalPlayer player) {
        return player.isPassenger() || player.isSleeping() || SimClickInteractions.HANDLE_HANDLER.isActive();
    }

    private static void bind(LocalPlayer player) {
        bound = player;
        Sim.reset();
        Physics.reset(player);
        Visual.reset(player);
        Binds.reset();
        reset();
        ActorFunction.ALL.forEach(ActorFunction::reset);
        Animation.reset();
    }

    private static void step() {
        Minecraft mc = Minecraft.getInstance();

        Visual.beginStep(bound);
        Physics.follow(bound);
        Physics.adoptExternalVelocity(bound);
        Binds.drain(mc, bound);
        Binds.sample(mc, bound);
        update(mc, bound);
        AnimationList.step();
        Animation.step(mc, bound);

        ActorFunction.ALL.forEach(function -> function.step(bound));

        prePhysics(mc, bound);
        Shatter.touch(bound);
        Physics.step(bound);
        postPhysics(mc);
        Physics.attach(bound);
        Visual.endStep(bound);
    }

    public static void onRender(RenderFrameEvent.Pre event) {
        if (!utmServerConfig.parkourEnabled()) {
            if (lastEnabled && powerslide.active()) powerslide.reset();
            if (lastRiding) {
                AnimationList.SIT.stop(0);
                AnimationController.onFrame(event);
                lastRiding = false;
            }
            if (lastEnabled) lastEnabled = false;
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null || mc.level == null || !lastEnabled) {
            lastEnabled = true;
            bound = null;
            Sim.reset();
            LanternLights.clearLights();
            return;
        }

        if (player != bound) bind(player);

        if (vanillaDriven(player)) {
            if (powerslide.active()) powerslide.reset();
            boolean holding = SimClickInteractions.HANDLE_HANDLER.isActive();
            if (!lastRiding) {
                Visual.restoreSim(player);
                Visual.reset(player);
                Physics.reset(player);
                Sim.reset();
                AnimationList.safeStopAll();
                if (!holding) player.setDeltaMovement(Vec3.ZERO);
                bedShip = player.isSleeping() ? Physics.standShip : null;
                Physics.pinUntil = -1;
                lastRiding = true;
            }
            heldHandle = holding;
            if (player.isPassenger()) {
                Entity vehicle = player.getVehicle();
                SubLevel containing = Sable.HELPER.getContaining(player.level(), vehicle.position());
                mountedShip = containing != null ? containing : Sable.HELPER.getTrackingSubLevel(vehicle);
            } else {
                mountedShip = null;
            }

            if (player.isPassenger()) AnimationList.SIT.safePlay();
            if (!player.isSleeping()) Physics.dropShip();

            AnimationController.onFrame(event);
            return;
        }

        if (lastRiding) {
            AnimationList.SIT.stop();
            bind(player);
            bodyVelocity = heldHandle ? player.getDeltaMovement().scale(Physics.TPS) : Vec3.ZERO;
            if (bedShip != null && !bedShip.isRemoved()) {
                player.setPos(Cast.pose(bedShip).transformPosition(Physics.standSpot));
                Physics.ship = bedShip;
                Physics.pinShip = bedShip;
                Physics.pinSpot = Physics.standSpot;
                Physics.pinUntil = Sim.time + BED_PIN_TIME;
            } else if (mountedShip != null && mountedShip.getLevel() == player.level()) {
                if (mountedShip.isRemoved()) {
                    if (mountedShip.getPlot().contains(player.position()))
                        player.setPos(mountedShip.logicalPose().transformPosition(player.position()));
                } else if (Sable.HELPER.getContaining(player.level(), player.position()) == null)
                    player.setPos(Cast.pose(mountedShip).transformPosition(mountedShip.logicalPose().transformPositionInverse(player.position())));
                Physics.ship = mountedShip;
            }
            lastRiding = false;
        }

        Sim.update(mc.isPaused(), Actor::step);
        AnimationController.onFrame(event);

    }

    static {
        Sim.addHook(Sim.Hook.BEFORE_STEP, () -> {
            if (utmServerConfig.parkourEnabled()) Visual.restoreSim(bound);
        });

        Sim.addHook(Sim.Hook.AFTER_STEP, () -> {
            if (utmServerConfig.parkourEnabled()) Visual.applyVisual(bound);
        });

        utmEventHost.register(RenderFrameEvent.Pre.class, Actor::onRender);
    }
}
