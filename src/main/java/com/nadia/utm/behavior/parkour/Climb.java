package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimHandle;
import com.nadia.utm.client.animation.AnimationDef;
import com.nadia.utm.client.animation.AnimationList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Climb {
    public static final double S = Actor.SCALE;
    public static final double STEP = 0.25 * S;
    public static final double MAX_CEILING = 5 * S;
    public static final double MIN_CEILING = 4 * S;
    public static final double MAX_HOLE_DEPTH = 64 * S;
    public static final double HIP_HEIGHT = 3 * S;
    public static final double VAULT_STALLING = 0.75;
    public static final double MAX_VAULT_GRACE = 1.5;
    public static final double VAULT_SNAP = 0.05 * S;
    private static final double VAULT_MAX_THICKNESS = 0.3;
    private static final int LANDING_LIFTS = 4;
    private static final double LANDING_LIFT = 0.1;
    public static final double VAULT_MIN_SPEED = 16 * S;
    public static final boolean ENABLED = true;
    public static final double PATH_SPEED = 30 * S;
    public static final double PATH_SPLIT = 0.6;
    public static final double SINGLE_BLOCK_RISE = 1.05;

    public record Args(Vec3 pos, Vec3 normal, String type, Vec3 originDir) {
    }

    private enum Phase {NONE, TWEEN, WAIT}

    public static boolean active = false;
    public static boolean barrierVault = false;
    public static boolean vaultActive = false;

    private static Phase phase = Phase.NONE;
    private static Humanoid.State endState = Humanoid.State.RUNNING;
    private static Vec3 exitVelocity = Vec3.ZERO;
    private static Vec3 tweenFrom = Vec3.ZERO;
    private static Vec3 tweenTo = Vec3.ZERO;
    private static String climbType = "Wide";
    private static Runnable followup = null;
    private static AnimHandle pendingAnim = null;
    private static boolean animFinished = false;
    private static boolean stopOnlyOnLand = false;
    private static float pendingFadeOut = 0.1f;
    private static float minAnimTime = 0;
    private static boolean sweepPath = false;
    private static double startTime = 0;
    private static double tweenStart = 0;
    private static double tweenDuration = 0;
    private static double animEndAt = 0;
    private static double waitStart = 0;

    private static Vec3 vaultDir = Vec3.ZERO;
    private static double vaultSpeed = 0;
    private static Cast.Hit vaultHips = null;
    private static double vaultStart = 0;
    private static double vaultBest = Double.NEGATIVE_INFINITY;
    private static double vaultLastProgress = 0;
    private static boolean vaultPassed = false;

    public static void reset() {
        active = false;
        barrierVault = false;
        vaultActive = false;
        phase = Phase.NONE;
        followup = null;
    }

    private static Vec3 feet(LocalPlayer p, Vec3 root) {
        return root.subtract(0, Actor.rootHeight(p), 0);
    }

    static boolean thick(Vec3 near, Vec3 into) {
        Vec3 flat = new Vec3(into.x, 0, into.z).normalize();
        Vec3 probe = near.add(flat.scale(VAULT_MAX_THICKNESS));
        return Cast.ray(probe.add(0, 0.05, 0), new Vec3(0, -0.1, 0)).hit();
    }

    // holes
    public static Vec3 findHole(LocalPlayer p, Vec3 pos, Vec3 forward, Vec3 up) {
        double heightScale = Actor.heightScale(p);
        double verticalStep = STEP * heightScale;
        double minCeiling = MIN_CEILING * heightScale;
        double maxCeiling = MAX_CEILING * heightScale;
        Double minHeight = null;
        for (double sampleHeight = 0; sampleHeight <= minCeiling; sampleHeight += verticalStep) {
            if (!Cast.ray(pos.add(up.scale(sampleHeight)).subtract(forward.scale(STEP)), forward.scale(STEP * 2)).hit()) {
                minHeight = sampleHeight;
                break;
            }
        }
        if (minHeight == null) return null;

        Vec3 entryPos = pos.add(up.scale(minHeight + verticalStep));
        if (!Cast.ray(entryPos, up.scale(maxCeiling)).hit()) return null;

        double depth = 0;
        while (depth < MAX_HOLE_DEPTH) {
            if (!Cast.ray(entryPos.add(forward.scale(depth)), up.scale(maxCeiling)).hit()) break;
            depth += STEP;
        }

        if (depth >= MAX_HOLE_DEPTH || Cast.ray(entryPos, forward.scale(depth)).hit()) return null;

        double radius = 0.3;
        Vec3 exit = entryPos.add(forward.scale(depth + radius + STEP));
        Cast.Hit floor = Cast.ray(exit, up.scale(-(minCeiling + maxCeiling)));
        if (!floor.hit()) return exit;

        return floor.pos().add(up.scale(HIP_HEIGHT * heightScale));
    }

    // find THe free spot i should rename this function
    public static Vec3 getClimb(LocalPlayer p, Vec3 origin, Vec3 forward, Vec3 targetPos, double heightAboveFloor) {
        double along = targetPos.subtract(origin).dot(forward);
        Vec3 base = targetPos.subtract(forward.scale(along));
        double targetHeight = heightAboveFloor > 0
                ? Math.max(0, HIP_HEIGHT * Actor.heightScale(p) - heightAboveFloor)
                : 0;

        Double best = null;
        double dist = Math.min(along, 0);
        while (true) {
            Vec3 probe = base.add(forward.scale(dist)).add(0, targetHeight, 0);
            if (Cast.spaceFree(feet(p, probe))) best = dist;
            else if (best != null) break;

            if (dist >= along) break;
            dist = Math.min(dist + STEP, along);
        }

        return best != null ? base.add(forward.scale(best)).add(0, targetHeight, 0) : null;
    }

    private record Plan(String type, Vec3 hole, Vec3 landing, boolean sweep) {
    }

    private static Vec3 targetFor(LocalPlayer p, String resolved, Vec3 pos, Vec3 normal) {
        Vec3 up = new Vec3(0, 1, 0);
        double ledgeHeight = Actor.scaledHeight(p, 2.5 * S);
        return switch (resolved) {
            case "Wide", "Narrow" -> pos.subtract(normal.scale(0.25 * S)).add(up.scale(ledgeHeight));
            case "Vault" -> pos.add(normal.scale(3.5 * S));
            case "Mantle" -> pos.add(normal.scale(1.5 * S)).add(up.scale(ledgeHeight));
            default -> pos.add(normal.scale(3 * S)).add(up.scale(ledgeHeight));
        };
    }

    private static Plan plan(LocalPlayer p, Vec3 pos, Vec3 normal, String type) {
        Vec3 up = new Vec3(0, 1, 0);
        double heightScale = Actor.heightScale(p);

        Cast.Hit floor = Cast.ray(pos.add(up.scale(2.5 * S * heightScale)).add(normal.scale(0.75 * S)),
                up.scale(-5 * S * heightScale));
        boolean isVault = !floor.hit() && !thick(pos, normal);
        Vec3 hole = findHole(p, pos, normal, up);

        String resolved = (isVault || hole != null) ? "Vault" : (type != null ? type : "Wide");

        if ("Vault".equals(resolved) && hole == null && Actor.localInputVector.lengthSqr() == 0) {
            Cast.Hit ceiling = Cast.ray(pos.add(up.scale(heightScale)).add(normal.scale(0.25 * S)),
                    up.scale(4 * S * heightScale));
            if (!ceiling.hit()) resolved = "Wide";
        }

        Vec3 landing;
        if (hole != null) {
            landing = hole;
        } else {
            Vec3 target = targetFor(p, resolved, pos, normal);
            double height = target.subtract(pos).dot(up);
            landing = getClimb(p, pos, normal, target, height > 0 ? height : 0);
        }

        if (landing == null) return null;

        boolean sweep = hole == null && !"Vault".equals(resolved);
        boolean ledge = "Wide".equals(resolved) || "Narrow".equals(resolved);
        if (ledge && landing.y - Actor.rootHeight(p) - p.getY() <= Actor.scaledHeight(p, SINGLE_BLOCK_RISE))
            return null;
        if (sweep) {
            int lift = 0;
            while (!Cast.pathFree(p, Actor.rootPos(p), landing)) {
                if (++lift > LANDING_LIFTS) return null;
                landing = landing.add(0, LANDING_LIFT, 0);
            }
        }

        return new Plan(resolved, hole, landing, sweep);
    }

    public static boolean viable(Args args) {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && plan(p, args.pos(), args.normal(), args.type()) != null;
    }

    public static Args attemptClimb(LocalPlayer p, Vec3 pos, Vec3 normal, String type, Vec3 originDir) {
        if (Actor.velocity.y <= Actor.PARKOUR_FALLING_THRESHOLD) return null;

        double heightScale = Actor.heightScale(p);
        double marginBack = 1.5 * S;
        double marginFront = 0.6 * S;
        double minThickness = 0.025 * S;
        double resolution = 0.025 * S;
        double height = 5 * S * heightScale;
        Vec3 up = new Vec3(0, 1, 0);

        if ("Mantle".equals(type)) marginFront = 1.5 * S;
        else if ("FastMantle".equals(type)) marginFront = 3 * S;

        pos = pos.add(normal.scale(marginBack));

        double boxHeight = height + 0.5 * S * heightScale;
        Vec3 boxPos = pos.add(up.scale(boxHeight / 2));
        double half = 0.025 * S;
        AABB column = new AABB(boxPos.x - half, boxPos.y - boxHeight / 2, boxPos.z - half,
                boxPos.x + half, boxPos.y + boxHeight / 2, boxPos.z + half);

        Cast.Hit front = Cast.ray(pos.add(up.scale(height)), normal.scale(-(marginBack + minThickness)));
        if (!Cast.columnFree(column) || front.hit()) return null;

        Cast.Hit down = null;
        Cast.Hit floorSpace = null;
        int steps = (int) (marginFront / resolution);

        for (int i = 0; i <= steps; i++) {
            double offset = i * resolution;
            down = Cast.ray(pos.add(up.scale(height)).subtract(normal.scale(marginBack + minThickness + offset)),
                    up.scale(-(height + 0.5 * S * heightScale)));

            if (down.hit() && down.normal().y >= Cast.MIN_FLOOR_NORMAL) {
                floorSpace = Cast.ray(down.pos().add(0, 0.5 * S * heightScale, 0).add(normal.scale(offset)),
                        normal.scale(-marginFront));
                if (!floorSpace.hit() || floorSpace.normal().y >= Cast.MIN_FLOOR_NORMAL) break;
            }
        }

        if (down != null && down.hit() && down.normal().y >= Cast.MIN_FLOOR_NORMAL && floorSpace != null
                && (!floorSpace.hit() || floorSpace.normal().y >= Cast.MIN_FLOOR_NORMAL)) {
            String resolved = type != null ? type : (Actor.velocity.y > 0 ? "Narrow" : "Wide");
            Args args = new Args(down.pos().add(normal.scale(minThickness)), normal.scale(-1), resolved, originDir);
            return viable(args) ? args : null;
        }

        return null;
    }

    public static void start(LocalPlayer p, Args args, Cast.Hit result, Runnable after) {
        start(p, args.pos(), args.normal(), args.type(), args.originDir(), result, after);
    }

    public static void start(LocalPlayer p, Vec3 pos, Vec3 normal, String type, Vec3 originDir, Cast.Hit result, Runnable after) {
        if (active || vaultActive) return;

        Plan plan = plan(p, pos, normal, type);
        if (plan == null) return;

        double now = FixedSim.time;

        if (Wallrun.active) Wallrun.end(p);

        active = true;
        startTime = now;
        followup = after;
        Actor.freeze("climb", false);

        Vec3 up = new Vec3(0, 1, 0);
        String resolved = plan.type();
        Vec3 hole = plan.hole();
        Vec3 landing = plan.landing();

        double climbSpeedAlpha = Actor.alphaFromRange(Actor.speed(), Actor.BASE_SPEED, Actor.MAX_SPEED, 0, 1);
        double climbSpeed = 1 - Math.cos(climbSpeedAlpha * Math.PI / 2);

        double length = 0;
        double animSpeed = 1;
        double fadeIn = 0.1;
        double skipTime = 0;

        switch (resolved) {
            case "Wide", "Narrow" -> {
                exitVelocity = normal.scale(Actor.speed());
                length = 19.0 / 30.0;
                animSpeed = 1.25 + climbSpeed * 0.75;
                endState = Humanoid.State.RUNNING;
            }
            case "Vault" -> {
                exitVelocity = Actor.unit(normal.subtract(up.scale(0.25))).scale(Actor.speed());
                length = 16.0 / 30.0;
                animSpeed = 1.1 + climbSpeed * 0.35;
                endState = Humanoid.State.FALLING;
                barrierVault = true;
            }
            case "Mantle" -> {
                exitVelocity = normal.scale(Actor.speed());
                length = 8.0 / 30.0;
                animSpeed = 1 + climbSpeed * 0.3;
                endState = Humanoid.State.RUNNING;
            }
            default -> {
                exitVelocity = normal.scale(Actor.speed());
                length = 12.0 / 30.0;
                animSpeed = 1 + climbSpeed * 0.6;
                endState = Humanoid.State.RUNNING;
                if (result != null) skipTime = (1 - result.alpha()) * 0.2;
            }
        }

        Vec3 rootNow = Actor.rootPos(p);
        tweenDuration = fadeIn;
        sweepPath = plan.sweep();

        if (sweepPath) {
            double pathLength = Math.abs(landing.y - rootNow.y) + Math.hypot(landing.x - rootNow.x, landing.z - rootNow.z);
            tweenDuration = Math.max(fadeIn, pathLength / PATH_SPEED);
        } else if (hole != null) {
            double travel = landing.distanceTo(rootNow);
            tweenDuration = Math.max(fadeIn, travel / Math.max(Actor.speed(), Actor.BASE_SPEED));
        }

        climbType = resolved;
        tweenFrom = rootNow;
        tweenTo = landing;
        tweenStart = now;
        animEndAt = now + Math.max(0, length - skipTime) / animSpeed;
        if (sweepPath && ("Mantle".equals(resolved) || "FastMantle".equals(resolved)))
            tweenDuration = Math.min(tweenDuration, Math.max(fadeIn, animEndAt - now));
        phase = Phase.TWEEN;

        AnimHandle anim = switch (resolved) {
            case "Wide" -> AnimationList.LEDGECLIMB;
            case "Narrow" -> AnimationList.LEDGECLIMB2;
            case "Vault" -> AnimationList.BARRIERVAULT;
            case "Mantle" -> AnimationList.MANTLE;
            default -> AnimationList.FASTMANTLE;
        };

        float fadeOut = switch (resolved) {
            case "Wide", "Narrow" -> 0.2f;
            case "Vault" -> 0.15f;
            default -> 0.1f;
        };

        if (pendingAnim != null && pendingAnim != anim) pendingAnim.stop(pendingFadeOut);
        AnimationList.safeStopType(AnimationDef.AnimType.AIR);
        anim.safeStop();
        anim.play(anim == AnimationList.FASTMANTLE ? 0.05f : 0.1f, 1, (float) animSpeed, (float) skipTime);

        Sounds.play("grab1", 0.5f, Sounds.vary(1, 0.05));
        Sounds.play("grab2", 0.75f, Sounds.vary(1.1, 0.05));
        Sounds.cloth(0.075, 0.5f);

        pendingAnim = anim;
        pendingFadeOut = fadeOut;
        animFinished = false;
        stopOnlyOnLand = "Vault".equals(resolved);
        minAnimTime = "Vault".equals(resolved) ? 20f / 30f : 0f;

        Actor.speedBoost();
        Actor.resetAmmo();
    }

    // for now only for climb ends
    private static void stepAnimation() {
        if (pendingAnim == null || !animFinished || active) return;
        if (stopOnlyOnLand && Actor.air && !Actor.parkourIs()) return;
        if (pendingAnim.time() < minAnimTime) return;

        pendingAnim.stop(pendingFadeOut);
        pendingAnim = null;
    }

    public static void step(LocalPlayer p) {
        stepAnimation();
        stepVault(p);
        if (!active) return;

        double now = FixedSim.time;

        if (phase == Phase.TWEEN) {
            double alpha = Math.min(1, (now - tweenStart) / tweenDuration);
            Actor.setVelocity(Vec3.ZERO);

            if (sweepPath && ("Mantle".equals(climbType) || "FastMantle".equals(climbType))) {
                double rise = Math.min(1, alpha / PATH_SPLIT);
                double slide = alpha * alpha;
                Actor.setRootPos(p, new Vec3(tweenFrom.x + (tweenTo.x - tweenFrom.x) * slide,
                        tweenFrom.y + (tweenTo.y - tweenFrom.y) * rise,
                        tweenFrom.z + (tweenTo.z - tweenFrom.z) * slide));
            } else if (sweepPath) {
                Vec3 target;
                if (alpha < PATH_SPLIT) {
                    double rise = alpha / PATH_SPLIT;
                    target = new Vec3(tweenFrom.x, tweenFrom.y + (tweenTo.y - tweenFrom.y) * rise, tweenFrom.z);
                } else {
                    double slide = (alpha - PATH_SPLIT) / (1 - PATH_SPLIT);
                    target = new Vec3(tweenFrom.x + (tweenTo.x - tweenFrom.x) * slide, tweenTo.y,
                            tweenFrom.z + (tweenTo.z - tweenFrom.z) * slide);
                }
                Actor.setRootPos(p, target);
            } else {
                Actor.setRootPos(p, tweenFrom.lerp(tweenTo, alpha));
            }

            if (now - tweenStart >= tweenDuration) {
                Actor.setRootPos(p, tweenTo);
                phase = Phase.WAIT;
                waitStart = now;
            }
            return;
        }

        Actor.setVelocity(Vec3.ZERO);

        boolean mantle = "Mantle".equals(climbType) || "FastMantle".equals(climbType);
        boolean toSpringboard = mantle
                && Binds.isDown(Binds.Bind.UPMOVE)
                && now - startTime > 0.175
                && Actor.localInputVector.lengthSqr() == 0;

        if (toSpringboard || now >= animEndAt || now - waitStart > 2) finish(p);
    }

    private static void finish(LocalPlayer p) {
        phase = Phase.NONE;
        animFinished = true;
        barrierVault = false;
        active = false;

        Actor.unfreeze("climb", true);
        Humanoid.state = endState;
        if (endState == Humanoid.State.RUNNING) p.setOnGround(true);

        if (Actor.localInputVector.length() > Actor.INPUT_ZERO_THRESHOLD) Actor.setVelocity(exitVelocity);

        Binds.clearSticky(Binds.Bind.UPMOVE);

        Runnable after = followup;
        followup = null;
        if (after != null) after.run();
    }

    // springboard
    public static void vaultJump(LocalPlayer p, Vec3 dir, double speed) {
        Vec3 longVel = dir.scale(Math.max(Actor.speed() * Jump.LEAP_MULTIPLIER, speed)).add(0, 32 * S, 0);
        Vec3 upVel = dir.scale(Math.max(10 * S, speed / 3.2)).add(0, 45 * S, 0);

        Actor.setVelocity(Actor.inputVector.length() > Actor.INPUT_ZERO_THRESHOLD ? longVel : upVel);

        Humanoid.state = Humanoid.State.JUMPING;
        HumanoidPhysics.grounded = false;
        p.setOnGround(false);
        Actor.jumpingTime = FixedSim.time;
        Actor.lastVaultJump = FixedSim.time;
        Sounds.jump(Actor.velocity.y);
        AnimationList.MONKEYVAULT.stop(0.35f);
        AnimationList.SPRINGBOARD.play(0.2f);
        Actor.speedBoost();
        Actor.lastLandedTick = 0;
    }

    public static void startMantle(LocalPlayer p, Vec3 dir, double speed, Args args, Cast.Hit hips) {
        start(p, args, hips, () -> {
            if (Binds.isDown(Binds.Bind.UPMOVE) && Actor.inputVector.length() <= Actor.INPUT_ZERO_THRESHOLD) {
                vaultJump(p, dir, speed);
            } else {
                Binds.forceUp(Binds.Bind.UPMOVE);
            }
        });
    }

    // monkey vault (why is it called that?). wait. i just ifgured it out.
    public static void startVault(LocalPlayer p, double speed, Cast.Hit hips, Vec3 dir) {
        if (active || vaultActive) return;

        vaultActive = true;
        AnimationList.MONKEYVAULT.play(0.1f, 1, 2);
        vaultDir = dir;
        vaultSpeed = speed;
        vaultHips = hips;
        vaultStart = FixedSim.time;
        vaultBest = Double.NEGATIVE_INFINITY;
        vaultLastProgress = vaultStart;
        vaultPassed = false;

        Humanoid.state = Humanoid.State.JUMPING;
        Actor.ammoJump = false;
        Actor.speedBoost();
        Actor.resetAmmo();
        Sounds.play("grab2");
        Sounds.play("cloth", 0.5f, Sounds.vary(1, 0.1));
    }

    private static void stepVault(LocalPlayer p) {
        if (!vaultActive) return;

        double now = FixedSim.time;
        boolean going = (now - vaultStart < 0.175 || !vaultPassed)
                && now - vaultLastProgress < VAULT_STALLING
                && now - vaultStart < MAX_VAULT_GRACE;

        if (!going) {
            if (!vaultPassed) Actor.setVelocity(Vec3.ZERO);

            vaultActive = false;
            Actor.jumpingTime = -1;
            Sounds.play("cloth", 0.5f, Sounds.vary(1, 0.1));

            if (Binds.isDown(Binds.Bind.UPMOVE) && vaultHips != null && vaultHips.hit())
                vaultJump(p, vaultDir, vaultSpeed);
            else AnimationList.MONKEYVAULT.stop(0.2f);
            return;
        }

        Humanoid.state = Humanoid.State.JUMPING;
        Actor.setVelocity(new Vec3(0, 7 * S, 0).add(vaultDir.scale(vaultSpeed)));

        double offset = Actor.rootPos(p).subtract(vaultHips.pos()).dot(vaultDir);
        vaultPassed = offset > 0.5 * S && Cast.spaceFree(p.position());

        if (offset > vaultBest + VAULT_SNAP) {
            vaultBest = offset;
            vaultLastProgress = now;
        }
    }
}
