package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationDef;
import com.nadia.utm.client.animation.AnimationList;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class Wallkick {
    public static final double SCALE = Actor.SCALE;
    public static final double MIN_SPEED = 12 * SCALE;
    public static final double MAX_SPEED = 24 * SCALE;
    public static final double MIN_MOMENTUM = 18 * SCALE;
    public static final double MAX_MOMENTUM = 32 * SCALE;
    public static final double UP_MOMENTUM = 28 * SCALE;

    public static boolean canKick(LocalPlayer p, Vec3 root, Vec3 dir) {
        if (!Actor.air || Actor.ammoWallkick <= 0 || !Dash.airActive) return false;
        if (Actor.velocity.y <= -75 * SCALE || Sim.time - Dash.lastAirUse >= Dash.WALLKICK_WINDOW) return false;
        Vec3 look = Actor.rootLook(Actor.bound);
        Vec3 rootRight = new Vec3(look.z, 0, -look.x);
        return Cast.ray(root.add(0, -Actor.scaledHeight(p, 2 * SCALE), 0), dir.scale(-6 * SCALE)).hit() || Cast.ray(root.add(0, -Actor.scaledHeight(p, 2 * SCALE), 0).add(rootRight), dir.scale(-6 * SCALE)).hit() || Cast.ray(root.add(0, -Actor.scaledHeight(p, 2 * SCALE), 0).add(rootRight.scale(-1)), dir.scale(-6 * SCALE)).hit();
    }

    public static void perform(Vec3 dir) {
        double now = Sim.time;

        Actor.ammoWallkick -= 1;
        Actor.wallkickDid = true;

        Dash.lastRelease = 0;
        Dash.lastAirUse = now;
        Dash.currentAirCooldown = Dash.AIR_COOLDOWN;
        Dash.airActive = false;
        if (Actor.ammoWallkick == 0) Dash.wallkickExhausted = true;

        double speed = Actor.alphaFromRange(Actor.speed(), MIN_SPEED, MAX_SPEED, MIN_MOMENTUM, MAX_MOMENTUM);
        Vec3 velocity = dir.scale(speed);

        Vec3 add = Actor.velocity.normalize().scale(Math.max(0, Actor.velocity.length() - velocity.length())).add(velocity);
        Vec3 target = add.normalize().scale(Math.max(Actor.velocity.length(), velocity.length()));

        Actor.setVelocity(target.with(Direction.Axis.Y, UP_MOMENTUM));
        Actor.speedBoost();
        Sounds.cloth(0.05, 0.75f);

        AnimationList.safeStopType(AnimationDef.AnimType.AIR);
        AnimationList.WALLKICK_BACK.play(0.1f);
    }
}
