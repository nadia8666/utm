package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationDef;
import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.config.utmClientConfig;
import com.nadia.utm.networking.payloads.ParkourDamagePayload;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.function.Consumer;

import static com.nadia.utm.behavior.parkour.States.dropkick;
import static com.nadia.utm.behavior.parkour.States.powerslide;

public final class Landing {
    public static final double S = Actor.SCALE;
    public static final double DEBOUNCE = 0.5;
    public static final double FATAL_DISTANCE = 65;
    public static final double MIN_LANDING_HEIGHT = 8;
    public static final double MIN_DAMAGE_HEIGHT = 20;
    public static final double MIN_DAMAGE = 20;
    public static final double MS_ROLL = 175;
    public static final double MS_PRECISE = 90;
    public static final double MS_PERFECT = 50;
    public static final double MULT_UNPREPARED = 0.58;
    public static final double MULT_BAD = 0.75;
    public static final double MULT_NORMAL = 0.8;
    public static final double MULT_IMPERFECT = 0.95;
    public static final double MAX_SLIDE_SLOPE = 44;
    public static final double GRAVITY_STUDS = 75;

    public record Result(String type, double damage, double rawDamage, double studsFallen, double prepMs) {
    }

    public static Consumer<Result> onLand = result -> {
    };
    public static double health = 100;
    public static double maxHealth = 100;

    private static double last = 0;

    public static void reset() {
        last = 0;
    }

    public static double criticalDistance(double prepMs, boolean prepared) {
        if (!prepared) return FATAL_DISTANCE * MULT_UNPREPARED;
        if (prepMs > MS_ROLL) return FATAL_DISTANCE * MULT_BAD;
        if (prepMs > MS_PRECISE) return FATAL_DISTANCE * MULT_NORMAL;
        if (prepMs > MS_PERFECT) return FATAL_DISTANCE * MULT_IMPERFECT;
        return FATAL_DISTANCE;
    }

    private static double circularIn(double t) {
        t = Actor.clamp(t, 0, 1);
        return 1 - Math.sqrt(1 - t * t);
    }

    public static double damage(double studsFallen, double criticalDistance, boolean didDropdown) {
        double alpha = circularIn((studsFallen - MIN_DAMAGE_HEIGHT - (didDropdown ? 5 : 0)) / (criticalDistance - MIN_DAMAGE_HEIGHT));
        return MIN_DAMAGE + alpha * (maxHealth - MIN_DAMAGE);
    }

    public static double damageMultiplier(double prepMs) {
        return prepMs < MS_PRECISE ? 0 : Actor.alphaFromRange(prepMs, MS_PRECISE, 500, 0.35, 1);
    }

    public static void land(LocalPlayer p) {
        double now = Sim.time;
        double delta = Sim.TICK_DELTA;

        boolean accepted = false;
        String type = null;
        double damage = 0;

        if (p.onGround() && Physics.hasGroundSupport(p)
                && Actor.velocity.y < 10 * S && !Actor.parkourIs()
                && now - last >= DEBOUNCE && Actor.airTime > 0.1) {
            accepted = true;
            last = now;

            Actor.landed = true;
            Actor.lastLandedTick = now;

            boolean prepared = Actor.preparing >= 0;
            boolean wasMoving = Actor.inputVector.length() > Actor.INPUT_ZERO_THRESHOLD;
            boolean didDropdown = Dropdown.did;

            double prepMs = prepared
                    ? Math.max(0, (now - Actor.preparing - delta) * 1000 - Settings.landingLeniencyMs)
                    : Double.POSITIVE_INFINITY;

            Vec3 air = Actor.airVelocity;
            double angleAlpha = air.length() > 0 ? -air.normalize().y : 1;
            double movementAngleAlpha = Actor.rootLook(p).dot(Actor.inputVector);
            double fallSpeed = angleAlpha * Math.abs(air.y) / S;
            double studsFallen = 0.5 * GRAVITY_STUDS * Math.pow(fallSpeed / GRAVITY_STUDS, 2);

            double damageMult = prepared ? damageMultiplier(prepMs) : 1;
            double critical = criticalDistance(prepMs, prepared);
            damage = damage(studsFallen, critical, didDropdown);
            double rawDamage = damage;

            if (studsFallen > MIN_LANDING_HEIGHT) {
                if (prepared) {
                    if (movementAngleAlpha < 0.45 && prepMs >= MS_ROLL) type = "straight";
                    else if (wasMoving && angleAlpha < MAX_SLIDE_SLOPE / 90) type = "slide";
                    else if (wasMoving && prepMs < MS_PRECISE && studsFallen > MIN_DAMAGE_HEIGHT - 4) type = "roll";
                    else if (wasMoving) type = "fours";
                    else type = "straight";
                }

                if (studsFallen < MIN_DAMAGE_HEIGHT + (didDropdown ? 10 : 0)) {
                    damageMult = 1;
                    damage = 0;

                    if (!prepared) {
                        Actor.speedBoost();
                        type = "stumble";
                    }
                } else if (!prepared) {
                    type = "hard";
                }
            } else {
                damageMult = 1;
                damage = 0;
            }

            damage *= damageMult;
            if (rawDamage >= 100) damage = rawDamage;
            if (p.isInFluidType()) damage = Math.min(damage, 100) * 0.25;

            if (studsFallen > 2) {
                Sounds.play("land");
                if (studsFallen > 40) Sounds.play("hard");
            }
            if ("roll".equals(type)) Sounds.play("roll");
            if ("fours".equals(type)) Sounds.play("cloth", 2, Sounds.vary(1, 0.1));
            if ("hard".equals(type) || damage >= health) Sounds.play("land_hard");
            else if (prepMs < MS_PRECISE && studsFallen > MIN_LANDING_HEIGHT)
                Sounds.play(prepMs < MS_PERFECT ? "perfect_landing" : "precise_landing");

            if (damage > 0) Actor.incMomentum(-3 * S);

            if ("hard".equals(type)) Actor.setMomentum(Actor.BASE_MOMENTUM);

            if ("slide".equals(type)
                    || (Actor.coiling && Binds.isDown(Binds.Bind.DOWNMOVE) && utmClientConfig.COIL_LAND_POWERSLIDE.get()
                    && Actor.flat(Actor.velocity).length() > 0.25 * S)) {
                powerslide.start(p);
            }

            if (prepMs < MS_PRECISE && studsFallen > MIN_LANDING_HEIGHT && !"hard".equals(type)) {
                if (prepMs < MS_PERFECT) Actor.incMomentum(Math.pow((fallSpeed / 110) * 1.25, 5) * S);
            }

            Actor.spoofAirborneLast = now;

            AnimationList.safeStopType(AnimationDef.AnimType.AIR);

            double animSpeed = Actor.speed() / Actor.SCALE / 24;
            if ("stumble".equals(type)) {
                AnimationList.LAND.play(0.25f);
            } else if ("roll".equals(type)) {
                AnimationList.ROLL.play(0.1f, 1, (float) Math.max(1, animSpeed));
            } else if ("straight".equals(type)) {
                AnimationList.LANDSTRAIGHT.play();
            } else if ("fours".equals(type)) {
                float fourSpeed = (float) (animSpeed * 1.25);
                AnimationList.LAND4S.play(0.05f, 1, fourSpeed);

                float length = AnimationList.LAND4S.length();
                if (length > 0 && fourSpeed > 0) AnimationList.LAND4S.stopAfter(length * 0.75 / fourSpeed, 0.1f, now);
                dropkick.cancel();
            } else if ("hard".equals(type)) {
                Actor.freeze("land", false);

                boolean forward = Actor.velocity.dot(Actor.rootLook(p)) >= 0;
                (forward ? AnimationList.LANDHARD : AnimationList.LANDHARD_BACKWARDS).play(0.1f);
                dropkick.cancel();
            }


            if (damage > 0)
                PacketDistributor.sendToServer(new ParkourDamagePayload(damage));

            onLand.accept(new Result(type, damage, rawDamage, studsFallen, prepMs));
            if (damage <= 0 && (type == null || type.equals("stumble")))
                if (Sim.now() - Powerslide.lastTry <= .3 && Actor.velocity.length() > Powerslide.MIN_SPEED)
                    powerslide.start(Actor.bound);
        }

        double bufferTime = Binds.isDown(Binds.Bind.UPMOVE) ? Jump.HELD_BUFFER_TIME : Jump.JUMP_BUFFER_TIME;
        if (accepted
                && !"hard".equals(type)
                && damage < health
                && Actor.velocity.y <= 1.25 * S
                && now - Actor.lastJumpBuffer <= Math.max(bufferTime, delta)) {
            Actor.lastJumpBuffer = 0;
            Jump.jump(p);
        }
    }
}
