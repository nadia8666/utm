package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.networking.payloads.PowerslideStatePayload;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.nadia.utm.behavior.parkour.States.dropdown;
import static com.nadia.utm.behavior.parkour.States.powerslide;

public final class Powerslide extends MovementState {
    public static final double S = Actor.SCALE;
    public static final double COOLDOWN = 1;
    public static final double FRICTION_FACTOR = 2;
    public static final double FRICTIONLESS_WINDOW = 0.2;
    public static final double MIN_SPEED = 8 * S;

    public static Vec3 velocity = Vec3.ZERO;
    public static double last = 0;
    public static double entrySpeed = 0;

    private static double lastPowerslide = 0;

    Powerslide() {
    }

    @Override
    protected void carry(java.util.function.UnaryOperator<Vec3> point, java.util.function.UnaryOperator<Vec3> direction) {
        velocity = direction.apply(velocity);
    }

    @Override
    public void reset() {
        boolean wasActive = active();
        discard();
        velocity = Vec3.ZERO;
        last = 0;
        entrySpeed = 0;
        if (wasActive) syncServerHitbox(false);
        refreshHitbox();
    }

    @Override
    protected boolean canExit() {
        return Actor.bound == null || !blockedAbove(Actor.bound);
    }

    @Override
    protected void exit() {
        last = Sim.time;
        syncServerHitbox(false);
        refreshHitbox();

        AnimationList.POWERSLIDE_IN.safeStop(0.1f);
        AnimationList.POWERSLIDE_SLOW.safeStop(0.15f);
        AnimationList.POWERSLIDE.safeStop(0.15f);
    }

    public boolean start(LocalPlayer p) {
        if (active() || !((Actor.ground || Actor.withinCoyote()) && !Actor.frozen() && !Crouch.crawling && Sim.time - last > COOLDOWN) || !claim())
            return false;

        double now = Sim.time;

        if (Actor.flat(Actor.velocity).length() <= 0) {
            Actor.setVelocity(Actor.velocity.add(Actor.rootLook(p)));
            Actor.velocity = Actor.bodyVelocity;
        }

        double mult = Actor.clamp((now - lastPowerslide - 1.0 / 30.0) * 2, 0, 1) * 0.5 + 1;

        Vec3 vel = Actor.velocity;
        vel = new Vec3(vel.x, Math.max(0, vel.y), vel.z);

        lastPowerslide = now;
        p.refreshDimensions();
        syncServerHitbox(true);
        entrySpeed = vel.length();
        velocity = vel.scale(mult);
        AnimationList.POWERSLIDE_IN.play(0.1f);
        Sounds.play("slide");
        last = now;
        return true;
    }

    static boolean blockedAbove(LocalPlayer player) {
        double characterHeight = PowerslideStatePayload.standingHeightScale(player);
        double standingHeight = player.getType().getDimensions().height() * player.getScale() * characterHeight;
        AABB current = player.getBoundingBox();
        if (standingHeight <= current.getYsize()) return false;

        AABB standing = new AABB(
                current.minX, current.minY, current.minZ,
                current.maxX, current.minY + standingHeight, current.maxZ
        );
        return !Cast.leaningBoxFree(player, standing);
    }

    private static void refreshHitbox() {
        if (Actor.bound != null) Actor.bound.refreshDimensions();
    }

    private static void syncServerHitbox(boolean sliding) {
        if (Actor.bound != null)
            PacketDistributor.sendToServer(new PowerslideStatePayload(sliding));
    }

    private static boolean dropdownCheck(LocalPlayer p) {
        if (!Dropdown.ENABLED || Actor.flat(Actor.velocity).length() > 45 * S) return false;

        Vec3 root = Actor.rootPos(p);
        Vec3 look = Actor.rootLook(p);
        double heightScale = PowerslideStatePayload.standingHeightScale(p);
        double step = 1.0 / 3.0 * S;

        Cast.Hit hit = null;
        double maxLength = 0;
        double steps = Actor.alphaFromRange(Actor.velocity.length(), 0, MIN_SPEED, 4 * S, 8 * S) / step;

        for (int length = 1; length <= steps; length++) {
            Cast.Hit casted = Cast.ray(root.add(look.scale(length * step)), new Vec3(0, -5.5 * S * heightScale, 0));
            if (!casted.hit()) break;

            maxLength = length * step;
            hit = casted;
        }

        Cast.Hit forward = Cast.ray(root.add(0, -2.5 * S * heightScale, 0), look.scale(maxLength + S));
        Cast.Hit farDown = Cast.ray(forward.pos(), new Vec3(0, -4.5 * S * heightScale, 0));

        if (hit != null && !forward.hit() && !farDown.hit() && !Actor.parkourIs() && Actor.velocity.y <= S) {
            Vec3 dropPos = hit.pos().add(look.scale(0.5 * S)).add(0, -1.5 * S * heightScale, 0);

            Dropdown.powerslideEntry = true;
            Dropdown.powerslideSpeed = entrySpeed;
            powerslide.end();
            dropdown.start(p, dropPos, look);
            return true;
        }

        return false;
    }

    @Override
    protected void idle(LocalPlayer p) {
        if (Actor.air && !Actor.withinCoyote()) last = 0;
    }

    @Override
    protected void update(LocalPlayer p) {
        double delta = Sim.TICK_DELTA;
        double now = Sim.time;

        if (Double.isNaN(velocity.x + velocity.y + velocity.z)) velocity = Vec3.ZERO;

        boolean past = now - last > 0.5;
        boolean shouldExpire = !Actor.withinCoyote() && past;

        if (now - last > FRICTIONLESS_WINDOW) velocity = velocity.scale(1 / (1 + FRICTION_FACTOR * delta));

        boolean ending = (!Actor.ground && shouldExpire)
                || (!Binds.isDown(Binds.Bind.DOWNMOVE) && past)
                || Actor.frozen()
                || Actor.parkourIs()
                || velocity.length() < MIN_SPEED;
        if (ending && !blockedAbove(p)) {
            stop();
            return;
        }

        if (velocity.length() < MIN_SPEED)
            velocity = (velocity.lengthSqr() > 1.0E-6 ? velocity.normalize() : Actor.rootLook(p)).scale(MIN_SPEED);

        boolean slow = velocity.length() < MIN_SPEED * 2;
        if (now - last > 0.1) {
            (slow ? AnimationList.POWERSLIDE_SLOW : AnimationList.POWERSLIDE).safePlay(0.15f);
            (slow ? AnimationList.POWERSLIDE : AnimationList.POWERSLIDE_SLOW).safeStop(0.15f);
        }

        dropdownCheck(p);
    }
}
