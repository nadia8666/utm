package com.nadia.utm.behavior.parkour;

import com.nadia.utm.config.utmClientConfig;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import static com.nadia.utm.behavior.parkour.States.*;

public final class Queries {
    public static final double S = Actor.SCALE;

    public enum Kind {JUMP, WALLCLIMB, WALLRUN, WALLKICK, CLIMB, MANTLE, VAULT, POWERSLIDE, COIL}

    public record Response(Kind kind, Cast.Hit hit, boolean flag, Climb.Args args, Vec3 dir, double speed) {
        static Response of(Kind kind) {
            return new Response(kind, null, false, null, Vec3.ZERO, 0);
        }
    }

    public static double lastMoveTick = 0;

    // auto parkour!!
    private static boolean autoActive = false;
    private static double autoElapsed = 0;
    private static double autoFlukes = 0;
    private static double autoDelta = 0;
    private static double autoNext = 0;
    private static Response autoResponse = null;
    private static boolean pending = false;

    public static boolean autoParkouring() {
        return autoActive;
    }

    public static void reset() {
        autoActive = false;
        autoResponse = null;
        lastMoveTick = 0;
    }

    // idk waht to title this one
    private static final class Deps {
        final LocalPlayer p;
        final Vec3 dir;
        final Vec3 root;
        final Vec3 leftDir;
        Cast.Hit hips;
        Cast.Hit head;
        Cast.Hit shortHead;
        Cast.Hit front;

        Deps(LocalPlayer p, Vec3 dir) {
            this.p = p;
            this.dir = dir;
            this.root = Actor.rootPos(p);
            this.leftDir = new Vec3(dir.z, 0, -dir.x);
        }

        Vec3 rotated(double degrees) {
            double r = Math.toRadians(degrees);
            return dir.scale(Math.cos(r)).add(leftDir.scale(Math.sin(r)));
        }

        double intentDot() {
            if (!autoActive) return 1;

            Vec3 input = Actor.inputVector.length() > Actor.INPUT_ZERO_THRESHOLD ? Actor.inputVector : dir;
            return dir.dot(input);
        }

        Vec3 hipsVec() {
            double extra = Math.max(0, (Actor.flat(Actor.velocity).length() / S - 64) / 64) * S;
            return dir.scale(6 * S + extra);
        }

        Vec3 headPos() {
            return root.add(0, p.getBbHeight() - Cast.SPHERE_RADIUS - Actor.rootHeight(p), 0);
        }

        Cast.Hit hips() {
            if (hips == null) hips = Cast.sphere(root.add(0, -Actor.scaledHeight(p, 1.2 * S), 0), hipsVec());
            return hips;
        }

        Cast.Hit hipsWithCollisionRadius() {
            double radius = p.getBbWidth() / 2;
            Vec3 probe = hipsVec();
            Vec3 offset = Actor.unit(dir).scale(radius);
            Cast.Hit hit = Cast.sphere(root.add(0, -Actor.scaledHeight(p, 1.2 * S), 0).subtract(offset), probe.add(offset));
            double length = Math.max(0, hit.length() - radius);
            double alpha = probe.length() == 0 ? 1 : Math.clamp(length / probe.length(), 0, 1);
            return new Cast.Hit(hit.hit(), hit.pos(), hit.normal(), length, alpha);
        }

        Cast.Hit head() {
            if (head == null)
                head = Cast.sphere(headPos(), dir.scale(Math.max(5 * S, hips().length() + 3 * S)));
            return head;
        }

        Cast.Hit shortHead() {
            if (shortHead == null) shortHead = Cast.sphere(headPos(), dir.scale(hips().length() + 1 * S));
            return shortHead;
        }

        Cast.Hit front() {
            if (front == null) front = Cast.sphere(root, dir.scale(5 * S));
            return front;
        }

        Cast.Hit side(double degrees) {
            return Cast.ray(root, rotated(degrees).scale(5 * S));
        }
    }

    private static boolean climbRayCheck(Cast.Hit hit) {
        return hit.hit();
    }

    // conditions
    private static Response wallrunBase(Deps d, String disableType, boolean allowPrecisionClimb) {
        Cast.Hit front = d.front();
        double dotAngle = front.normal().dot(d.dir);
        double intentDot = d.intentDot();

        Cast.Hit sideWall = null;
        boolean isLeft = false;

        if (!"wallrun".equals(disableType)) {
            Cast.Hit left = d.side(45);
            Cast.Hit right = d.side(-45);

            if (right.pos().distanceTo(d.root) < left.pos().distanceTo(d.root)) {
                sideWall = right;
            } else {
                sideWall = left;
                isLeft = true;
            }
        }

        Boolean prioritizeClimb = null;
        if (disableType == null) {
            boolean ignoreClimb = !front.hit()
                    || (sideWall != null && sideWall.hit()
                    && sideWall.normal().distanceTo(front.normal()) < 0.1
                    && dotAngle > -Wallrun.ANGLE_CUTOFF);
            prioritizeClimb = !ignoreClimb;
        }

        if (Climb.ENABLED && intentDot > -0.1) {
            if (climbRayCheck(front)) {
                Climb.Args args = Climb.attemptClimb(d.p, front.pos(), d.dir.scale(-1), null, d.dir);
                if (args != null) return new Response(Kind.CLIMB, null, false, args, d.dir, 0);
            } else if (allowPrecisionClimb) {
                double height = Actor.scaledHeight(d.p, 5 * S);
                double resolution = 20;
                double current = 0;

                for (int i = 1; i <= (int) (5 * resolution); i++) {
                    Cast.Hit pFront = Cast.ray(d.root.add(0, current, 0), d.dir.scale(5 * S));
                    if (climbRayCheck(pFront)) {
                        Climb.Args args = Climb.attemptClimb(d.p, pFront.pos().subtract(0, current, 0),
                                d.dir.scale(-1), "Wide", d.dir);
                        if (args != null) return new Response(Kind.CLIMB, null, false, args, d.dir, 0);
                    }
                    current += height / (5 * resolution);
                }
            }
        }

        boolean allowWallClimb = prioritizeClimb == null || prioritizeClimb;
        boolean autoCont = !autoActive
                || (lastMoveTick > 0 && Sim.time - lastMoveTick > 0.5)
                || Actor.velocity.y < 20 * S;

        if (Wallrun.ENABLED && intentDot > 0.35 && allowWallClimb && autoCont && Wallrun.canWallclimb(front)) {
            return new Response(Kind.WALLCLIMB, front, false, null, d.dir, 0);
        }

        if (Wallrun.ENABLED
                && Math.abs(intentDot) > 0.35
                && sideWall != null
                && sideWall.hit()
                && Actor.ammoWallrun > 0
                && Actor.velocity.y > Actor.PARKOUR_FALLING_THRESHOLD) {
            if (Math.abs(dotAngle) >= 0.75) {
                Cast.Hit left = d.side(90);
                Cast.Hit right = d.side(-90);

                if (right.pos().distanceTo(d.root) < left.pos().distanceTo(d.root)) {
                    sideWall = right;
                    isLeft = false;
                } else {
                    sideWall = left;
                    isLeft = true;
                }

                if (!sideWall.hit()) return null;
            }

            double dot2 = sideWall.normal().dot(d.dir);
            if (Math.abs(sideWall.normal().y) < Wallrun.MAX_RUN_TILT
                    && Math.abs(dot2) < 0.75
                    && (sideWall.normal().dot(Wallrun.lastRunNormal) < Wallrun.MIN_ANGLE_CHANGE || Wallrun.lastRunNormal.length() == 0)) {
                return new Response(Kind.WALLRUN, sideWall, isLeft, null, d.dir, 0);
            }
        }

        return null;
    }

    private static Response mantleVault(Deps d) {
        double intentDot = d.intentDot();
        Cast.Hit hips = d.hips();
        if (!hips.hit()) hips = d.hipsWithCollisionRadius();
        Cast.Hit head = d.head();
        Cast.Hit shortHead = d.shortHead();
        Vec3 up = new Vec3(0, 1, 0);

        if (intentDot > -0.1 && hips.hit() && hips.normal().y < 0.3) {
            if (Climb.findHole(d.p, hips.pos(), d.dir, up) != null) {
                Climb.Args args = new Climb.Args(hips.pos(), d.dir, "Vault", d.dir);
                if (Climb.viable(args)) return new Response(Kind.CLIMB, null, false, args, d.dir, 0);
            }
        }

        double minVaultSpeed = Climb.VAULT_MIN_SPEED;
        if (intentDot > -0.1
                && hips.hit()
                && (Actor.speed() >= minVaultSpeed || hips.length() < 4 * S)
                && (!head.hit() || !shortHead.hit())
                && hips.normal().y < 0.3
                && Actor.velocity.y > -210 * S + 100 * S) {
            double floorProbeHeight = Actor.scaledHeight(d.p, 2.7 * S);
            Cast.Hit floor = Cast.ray(hips.pos().add(0, floorProbeHeight, 0).add(d.dir.scale(5 * S)),
                    new Vec3(0, -floorProbeHeight, 0));
            Cast.Hit backside = Cast.ray(hips.pos().add(d.dir.scale(5 * S)), d.dir.scale(-5 * S));
            double vaultSpeed = Math.max(Actor.BASE_MOMENTUM, Math.max(
                    new Vec3(Actor.velocity.x, Math.max(0, Actor.velocity.y), Actor.velocity.z).length(),
                    Math.max(Actor.speed(), 24 * S)));

            boolean thick = Climb.thick(hips.pos(), hips.normal().scale(-1));

            if ((thick || floor.hit() || !backside.hit() || (Actor.speed() < minVaultSpeed && hips.length() < 4 * S)) && !shortHead.hit()) {
                String climbType = Actor.speed() > 20 * S ? "FastMantle" : "Mantle";
                if (head.hit()) climbType = "Mantle";

                Climb.Args args = Climb.attemptClimb(d.p, hips.pos(), d.dir.scale(-1), climbType, d.dir);
                if (args != null) return new Response(Kind.MANTLE, hips, false, args, d.dir, vaultSpeed);
            } else if (!head.hit() && Actor.speed() >= minVaultSpeed
                    && Cast.passableAhead(d.root.subtract(0, Actor.rootHeight(d.p), 0).add(d.dir.scale(hips.length())), d.dir)
                    && Cast.openOver(d.p, d.dir, hips.length() + d.p.getBbWidth() / 2)) {
                return new Response(Kind.VAULT, hips, false, null, d.dir, vaultSpeed);
            }
        }

        return null;
    }

    private static Response jump() {
        return Jump.canJump() ? Response.of(Kind.JUMP) : null;
    }

    public static Response queryUp(LocalPlayer p, Vec3 dirOverride, boolean allowPrecisionClimb) {
        if (!Actor.alive()) return null;

        Vec3 dir = dirOverride != null ? dirOverride : Actor.rootLook(p);
        Deps d = new Deps(p, dir);
        Response r;

        if (Dash.airActive) {
            if ((r = wallrunBase(d, "wallrun", allowPrecisionClimb)) != null) return r;
            if (Wallkick.canKick(p, d.root, d.dir)) return new Response(Kind.WALLKICK, null, false, null, d.dir, 0);
            if ((r = wallrunBase(d, "wallclimb", allowPrecisionClimb)) != null) return r;
            if ((r = mantleVault(d)) != null) return r;
            return jump();
        }

        if (Actor.air) {
            if ((r = mantleVault(d)) != null) return r;
            if ((r = jump()) != null) return r;
            return wallrunBase(d, null, allowPrecisionClimb);
        }

        if ((r = mantleVault(d)) != null) return r;
        return jump();
    }

    public static Response queryDown() {
        if (Actor.frozen()) return null;

        Powerslide.lastTry = Sim.now();

        if (!Actor.ground) {
            Actor.preparing = Sim.time;

            if (!Actor.isJumping()
                    && Actor.withinCoyote()
                    && Actor.velocity.length() > Powerslide.MIN_SPEED
                    && Actor.velocity.y > 30 * S) {
                return new Response(Kind.POWERSLIDE, null, true, null, Vec3.ZERO, 0);
            }

            if (!(!Actor.parkourIs() && Actor.velocity.y <= -15 * S)
                    && !Actor.coiling
                    && !Actor.parkourIs() && !swim.active()) {
                return Response.of(Kind.COIL);
            }
        } else if (Actor.velocity.length() > Powerslide.MIN_SPEED) {
            return Response.of(Kind.POWERSLIDE);
        }

        return null;
    }

    // responses
    public static void execute(LocalPlayer p, Response r) {
        if (r == null) return;

        lastMoveTick = Sim.time;

        switch (r.kind()) {
            case JUMP -> Jump.jump(p);
            case WALLCLIMB -> wallrun.start(p, false, r.hit().pos(), r.hit().normal(), false);
            case WALLRUN -> wallrun.start(p, true, r.hit().pos(), r.hit().normal(), r.flag());
            case CLIMB -> climb.start(p, r.args(), null, null);
            case MANTLE -> climb.startMantle(p, r.dir(), r.speed(), r.args(), r.hit());
            case VAULT -> vault.start(r.speed(), r.hit(), r.dir());
            case POWERSLIDE -> {
                boolean started = powerslide.start(p);
                if (!started && r.flag() && !powerslide.active() && !Actor.coiling && !Actor.parkourIs()) coil.start();
            }
            case COIL -> coil.start();
            case WALLKICK -> Wallkick.perform(r.dir());
        }
    }

    // binds
    public static void onDownPressed(LocalPlayer p) {
        if (Actor.frozen()) return;

        execute(p, queryDown());
    }

    public static void onUpPressed(LocalPlayer p) {
        if (Actor.parkourIs()) return;

        if (!utmClientConfig.AUTO_PARKOUR.get()) {
            Response r = queryUp(p, null, true);
            if (r != null && Binds.isDown(Binds.Bind.UPMOVE)) execute(p, r);
            return;
        }

        autoActive = true;
        autoElapsed = 0;
        autoFlukes = 0;
        autoDelta = 0;
        autoResponse = null;
        iterate(p);
    }

    // Auto Parkour. we all love auto parkour
    private static void iterate(LocalPlayer p) {
        if (climb.active() || vault.active()) {
            autoActive = false;
            autoResponse = null;
            return;
        }

        double now = Sim.time;
        Response last = autoResponse;

        Response response = queryUp(p, null, autoElapsed == 0);
        autoResponse = response;

        if (response != null && last != null && response.kind() == last.kind()) autoFlukes += autoDelta;
        else autoFlukes = 0;

        if (response != null) {
            if (response.kind() == Kind.JUMP) {
                if (autoElapsed == 0) execute(p, response);
                autoResponse = null;
            } else if (response.kind() == Kind.MANTLE || response.kind() == Kind.VAULT) {
                execute(p, response);
                autoResponse = null;
            }
        }

        boolean notFluke = autoFlukes >= Math.min(autoDelta, 1.0 / 30.0);
        boolean holding = Binds.isDown(Binds.Bind.UPMOVE);
        boolean outsideJumpBuffer = !Actor.isJumping() || now - Actor.jumpingTime > 0.12;
        boolean insideVaultBuffer = now - Actor.lastVaultJump < 0.4 && Binds.downTime(Binds.Bind.UPMOVE) <= Actor.lastVaultJump;

        if ((autoResponse != null && notFluke && outsideJumpBuffer && !insideVaultBuffer)
                || !holding
                || (Actor.ground && outsideJumpBuffer)
                || autoElapsed >= 3
                || Dash.airActive) {
            autoActive = false;

            if (autoResponse != null && Binds.isDown(Binds.Bind.UPMOVE)) execute(p, autoResponse);
            autoResponse = null;
        } else {
            autoDelta = 1.0 / 60.0;
            autoElapsed += autoDelta;
            autoNext = now + autoDelta;
        }
    }

    public static void step(LocalPlayer p) {
        if (autoActive && Sim.time >= autoNext) iterate(p);
    }
}
