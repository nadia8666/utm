package com.nadia.utm.behavior.parkour;

import com.nadia.utm.networking.payloads.PowerslideStatePayload;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.nadia.utm.behavior.parkour.States.powerslide;
import static com.nadia.utm.behavior.parkour.States.wallrun;

public final class Visual {
    private static final float BOB_LERP = 0.5f;

    private static Vec3 previousPos = null;
    private static Vec3 simPos = null;
    private static ClientSubLevel deck = null;
    private static Vec3 previousDeckPos = null;
    private static Vec3 simDeckPos = null;
    private static Vec3 appliedPos = null;
    private static double previousOffset = 0;
    private static double simOffset = 0;
    private static float previousBodyYaw = 0;
    private static float simBodyYaw = 0;
    private static double previousDuck = 0;
    private static double simDuck = 0;

    private static final double DUCK_LOOKAHEAD = 1.5;
    private static final double DUCK_PROBE_STEP = 0.25;
    private static final double DUCK_BLEND_TIME = 0.15;

    public static void reset(LocalPlayer player) {
        previousPos = player.position();
        simPos = previousPos;
        appliedPos = previousPos;
        previousOffset = 0;
        simOffset = 0;
        deck = null;
        previousBodyYaw = player.yBodyRot;
        simBodyYaw = previousBodyYaw;
        previousDuck = 0;
        simDuck = 0;
    }

    // triggers before frame
    public static void restoreSim(LocalPlayer player) {
        if (simPos == null) return;

        if (!player.position().equals(appliedPos)) {
            reset(player);
            Physics.stepOffset = 0;
            Physics.adoptExternalVelocity(player);
            return;
        }
        if (!player.position().equals(simPos)) player.setPos(simPos);
    }

    public static void beginStep(LocalPlayer player) {
        previousPos = player.position();
        previousOffset = Physics.stepOffset;
        previousBodyYaw = simBodyYaw;
        previousDuck = simDuck;
    }

    public static void endStep(LocalPlayer player) {
        simPos = player.position();
        deck = Sable.HELPER.getTrackingSubLevel(player) instanceof ClientSubLevel ship ? ship : null;
        if (deck != null) {
            previousDeckPos = Cast.previousPose(deck).transformPositionInverse(previousPos);
            simDeckPos = Cast.pose(deck).transformPositionInverse(simPos);
        }
        simOffset = Physics.stepOffset;
        double blend = Sim.TICK_DELTA / DUCK_BLEND_TIME;
        boolean duck = lowGapAhead(player) || Powerslide.blockedAbove(player) || Crouch.crawling;
        simDuck = Math.clamp(simDuck + (duck ? blend : -blend), 0, 1);
        simBodyYaw = Mth.approachDegrees(simBodyYaw, targetBodyYaw(player), 900 * (float) Sim.TICK_DELTA);
        if (bodyLocked()) simBodyYaw = player.getYRot();
    }

    // triggers after frame
    public static void applyVisual(LocalPlayer player) {
        if (simPos == null || previousPos == null) return;

        float alpha = Sim.alpha();
        Vec3 blended = deck == null
                ? previousPos.lerp(simPos, alpha)
                : deck.renderPose().transformPosition(previousDeckPos.lerp(simDeckPos, alpha));
        appliedPos = blended.subtract(0, stepOffset(), 0);
        player.setPos(appliedPos);
        player.setOldPosAndRot();

        float yaw = bodyLocked() ? player.getYRot() : Mth.rotLerp(alpha, previousBodyYaw, simBodyYaw);
        if (powerslide.active()) {
            player.setYHeadRot(yaw);
            player.yRotO = yaw;
        } else {
            player.setYHeadRot(player.getYRot());
        }
        player.setYBodyRot(yaw);
        player.yBodyRotO = yaw;
        player.yBodyRot = yaw;
    }

    public static double cameraDuck() {
        return previousDuck + (simDuck - previousDuck) * Sim.alpha();
    }

    private static double stepOffset() {
        return previousOffset + (simOffset - previousOffset) * Sim.alpha();
    }

    private static boolean bodyLocked() {
        return Minecraft.getInstance().options.getCameraType().isFirstPerson()
                && !powerslide.active()
                && !wallrun.active();
    }

    private static boolean lowGapAhead(LocalPlayer player) {
        if (!powerslide.active()) return false;

        Vec3 direction = Actor.flat(Powerslide.velocity);
        if (direction.lengthSqr() <= 1.0E-6) return false;
        direction = direction.normalize();

        AABB box = player.getBoundingBox();
        double heightScale = PowerslideStatePayload.standingHeightScale(player);
        for (double distance = 0; distance <= DUCK_LOOKAHEAD; distance += DUCK_PROBE_STEP) {
            AABB ahead = box.move(direction.scale(distance));
            AABB low = new AABB(ahead.minX, ahead.minY + 0.05 * heightScale, ahead.minZ,
                    ahead.maxX, ahead.minY + 0.95 * heightScale, ahead.maxZ);
            AABB high = new AABB(ahead.minX, ahead.minY + 1.01 * heightScale, ahead.minZ,
                    ahead.maxX, ahead.minY + 1.7 * heightScale, ahead.maxZ);
            if (Cast.boxFree(player, low) && !Cast.boxFree(player, high)) return true;
        }
        return false;
    }

    private static float targetBodyYaw(LocalPlayer player) {
        Vec3 direction = null;
        if (powerslide.active()) direction = Powerslide.velocity;
        else if (wallrun.active()) direction = Wallrun.facing();

        if (direction == null) return player.getYRot();
        direction = Actor.flat(direction);
        if (direction.lengthSqr() <= 1.0E-6) return player.getYRot();
        direction = Actor.unit(direction);
        if (!Double.isFinite(direction.x) || !Double.isFinite(direction.z)) return player.getYRot();
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }
}
