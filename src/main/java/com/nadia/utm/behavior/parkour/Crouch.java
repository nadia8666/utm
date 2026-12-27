package com.nadia.utm.behavior.parkour;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.nadia.utm.behavior.parkour.States.powerslide;
import static com.nadia.utm.behavior.parkour.States.swim;

public final class Crouch {
    public static final double LOW_CEILING_CRAWL_TIME = .85;
    private static final double FALL_EPSILON = 1.0E-7;
    private static final double GAP_LOOKAHEAD = 0.4;
    private static final double FLOOR_CLEARANCE = 0.05;
    private static final double INPUT_THRESHOLD = 0.1;

    public static boolean active = false;
    public static boolean crawling = false;

    private static boolean autoCrawl = false;
    private static double lowCeilingTime = 0;

    public static void update(LocalPlayer player) {
        boolean down = Binds.isDown(Binds.Bind.CROUCH);
        boolean blocked = swim.active()
                || Actor.physicsDisabled()
                || Actor.frozen()
                || player.isPassenger();
        boolean cramped = !canStand(player);

        lowCeilingTime = powerslide.active() && cramped ? lowCeilingTime + Sim.TICK_DELTA : 0;

        boolean gapAhead = gapAhead(player);
        boolean slideCrawl = powerslide.active() && (down || lowCeilingTime > LOW_CEILING_CRAWL_TIME);
        boolean gapCrawl = active && !crawling && gapAhead;
        boolean starting = !blocked && (slideCrawl || gapCrawl);

        if (starting) {
            if (powerslide.active()) powerslide.end();
            autoCrawl = gapCrawl && !slideCrawl;
        }

        boolean returnToCrouch = autoCrawl && !gapAhead && fits(player, player.position(), Stance.CROUCH_HEIGHT);
        boolean keep = crawling && (down || cramped) && !returnToCrouch;
        crawling = !blocked && (starting || keep);
        active = !blocked && !crawling && !powerslide.active() && (down || active && cramped);

        player.input.shiftKeyDown = edgeProtected();
        player.setShiftKeyDown(edgeProtected());
    }

    public static double speedLimit() {
        return crawling ? .35 : active ? 0.6 : 1;
    }

    public static boolean edgeProtected() {
        return active;
    }

    public static Vec3 backOffFromEdge(LocalPlayer player, Vec3 intended) {
        if (canFall(player, 0, 0)) return intended;

        double x = intended.x;
        double z = intended.z;

        if (x != 0 && canFall(player, x, 0)) x = 0;
        if (z != 0 && canFall(player, 0, z)) z = 0;
        if (x != 0 && z != 0 && canFall(player, x, z)) {
            x = 0;
            z = 0;
        }

        return new Vec3(x, intended.y, z);
    }

    private static boolean canFall(LocalPlayer player, double x, double z) {
        AABB box = player.getBoundingBox();
        double drop = player.maxUpStep();
        return Cast.boxFree(player, new AABB(box.minX + x, box.minY - drop - FALL_EPSILON, box.minZ + z,
                box.maxX + x, box.minY, box.maxZ + z).deflate(FALL_EPSILON, 0, FALL_EPSILON));
    }

    private static boolean gapAhead(LocalPlayer player) {
        Vec3 direction = Actor.moveInput;
        if (direction.lengthSqr() < INPUT_THRESHOLD * INPUT_THRESHOLD) return false;

        Vec3 probe = player.position().add(direction.normalize().scale(GAP_LOOKAHEAD));
        return !fits(player, probe, Stance.CROUCH_HEIGHT) && fits(player, probe, Stance.LOW_HEIGHT);
    }

    private static boolean fits(LocalPlayer player, Vec3 position, double height) {
        double half = player.getBbWidth() / 2;
        return Cast.boxFree(player, new AABB(position.x - half, position.y + FLOOR_CLEARANCE, position.z - half,
                position.x + half, position.y + height, position.z + half));
    }

    private static boolean canStand(LocalPlayer player) {
        return !Powerslide.blockedAbove(player);
    }
}
