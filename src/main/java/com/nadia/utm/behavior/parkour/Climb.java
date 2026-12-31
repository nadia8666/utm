package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimHandle;
import com.nadia.utm.client.animation.AnimationDef;
import com.nadia.utm.client.animation.AnimationList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import static com.nadia.utm.behavior.parkour.States.dropkick;
import static com.nadia.utm.behavior.parkour.States.vault;

public final class Climb extends MovementState {
    public static final double S = Actor.SCALE;
    public static final double STEP = 0.25 * S;
    public static final double MAX_CEILING = 5 * S;
    public static final double MIN_CEILING = 4 * S;
    public static final double MAX_HOLE_DEPTH = 64 * S;
    public static final double HIP_HEIGHT = 3 * S;
    private static final double VAULT_MAX_THICKNESS = 0.2;
    private static final double MIN_BARRIER_HEIGHT = 0.75;
    private static final double BARRIER_TOP_PROBE = 0.05;
    private static final double BARRIER_PROBE_BACK = 0.3;
    private static final double VAULT_CLEARANCE = 0.02;
    private static final int[] FACE_PROBE_ANGLES = {0, 30, -30, 60, -60};
    private static final double FACE_PROBE_REACH = 4.5 * S;
    private static final double MIN_FACE_FACING = 0.25;
    private static final double HOLE_EXIT_MARGIN = 0.3;
    private static final int LANDING_LIFTS = 4;
    private static final double LANDING_LIFT = 0.1;
    private static final double[] NUDGES = {0, 0.25, -0.25, 0.45, -0.45};
    public static final double VAULT_MIN_SPEED = 16 * S;
    public static final boolean ENABLED = true;
    public static final double PATH_SPEED = 30 * S;
    public static final double PATH_SPLIT = 0.6;
    public static final double SINGLE_BLOCK_RISE = 1.05;

    public record Args(Vec3 pos, Vec3 normal, String type, Vec3 originDir) {
    }

    private enum Phase {NONE, TWEEN, WAIT}

    public static boolean barrierVault = false;
    public static boolean low = false;
    public static boolean wet = false;

    private record Attempt(boolean search, BlockPos ledge, BlockPos normal, BlockPos root, String type, boolean still,
                           boolean crouched) {
    }

    private static final Map<Attempt, Double> FAILED = new HashMap<>();

    private static Phase phase = Phase.NONE;
    private static Actor.State endState = Actor.State.RUNNING;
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

    Climb() {
    }

    @Override
    protected void carry(UnaryOperator<Vec3> point, UnaryOperator<Vec3> direction) {
        tweenFrom = point.apply(tweenFrom);
        tweenTo = point.apply(tweenTo);
        exitVelocity = direction.apply(exitVelocity);
    }

    @Override
    public void reset() {
        discard();
        barrierVault = false;
        low = false;
        wet = false;
        FAILED.clear();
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

    private static boolean barrier(Vec3 pos, Vec3 into) {
        Vec3 flat = Actor.flat(into).normalize();
        for (double depth : new double[]{BARRIER_TOP_PROBE, MIN_BARRIER_HEIGHT}) {
            Vec3 from = pos.subtract(0, depth, 0).subtract(flat.scale(BARRIER_PROBE_BACK));
            Cast.Hit face = Cast.ray(from, flat.scale(BARRIER_PROBE_BACK * 2));
            if (!face.hit() || thick(new Vec3(face.pos().x, pos.y - depth, face.pos().z), flat)) return false;
        }
        return true;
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

        if (depth >= MAX_HOLE_DEPTH || Cast.ray(entryPos, forward.scale(depth + HOLE_EXIT_MARGIN + STEP)).hit())
            return null;

        double through = depth + HOLE_EXIT_MARGIN + STEP;
        if (!Cast.corridorFree(p, pos, forward, through, pos.y + minHeight + VAULT_CLEARANCE, p.getBbHeight()))
            return null;

        Vec3 exit = entryPos.add(forward.scale(through));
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
        double bestLift = 0;
        double dist = Math.min(along, 0);
        while (true) {
            Vec3 probe = base.add(forward.scale(dist)).add(0, targetHeight, 0);
            // sable fix (tilted surfaces)
            boolean free = false;
            for (int lift = 0; !free && lift <= (heightAboveFloor > 0 ? LANDING_LIFTS : 0); lift++) {
                free = Cast.spaceFree(feet(p, probe.add(0, lift * LANDING_LIFT, 0)));
                if (free) bestLift = lift * LANDING_LIFT;
            }
            if (free) best = dist;
            else if (best != null) break;

            if (dist >= along) break;
            dist = Math.min(dist + STEP, along);
        }

        return best != null ? base.add(forward.scale(best)).add(0, targetHeight + bestLift, 0) : null;
    }

    private record Plan(String type, Vec3 hole, Vec3 start, Vec3 landing, boolean sweep) {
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
        Attempt attempt = attempt(false, p, pos, normal, type);
        if (FAILED.getOrDefault(attempt, 0.0) > Sim.time) return null;

        Vec3[][] faces = {{pos, normal}, aligned(p, pos, normal)};
        for (double nudge : NUDGES) {
            for (Vec3[] face : faces) {
                Vec3 side = new Vec3(-face[1].z, 0, face[1].x).normalize();
                Plan plan = crouched(() -> planAt(p, face[0].add(side.scale(nudge)), face[1], type));
                if (plan != null) return plan;
            }
        }
        fail(attempt);
        return null;
    }

    private static Attempt attempt(boolean search, LocalPlayer p, Vec3 pos, Vec3 normal, String type) {
        var ship = Cast.shipNear(p, pos);
        var pose = ship == null ? null : Cast.pose(ship);
        return new Attempt(search,
                BlockPos.containing((pose == null ? pos : pose.transformPositionInverse(pos)).scale(8)),
                BlockPos.containing((pose == null ? normal : pose.transformNormalInverse(normal)).scale(8)),
                BlockPos.containing((pose == null ? p.position() : pose.transformPositionInverse(p.position())).scale(4)),
                type, Actor.localInputVector.lengthSqr() == 0, Binds.isDown(Binds.Bind.CROUCH));
    }

    private static void fail(Attempt attempt) {
        FAILED.values().removeIf(expiry -> expiry <= Sim.time);
        FAILED.put(attempt, Sim.time + 0.5);
    }

    private static <T> T crouched(Supplier<T> query) {
        boolean previous = low;
        low = previous || Binds.isDown(Binds.Bind.CROUCH);
        try {
            return query.get();
        } finally {
            low = previous;
        }
    }

    private static Vec3[] aligned(LocalPlayer p, Vec3 pos, Vec3 normal) {
        var ship = Cast.shipNear(p, pos);
        var pose = ship == null ? null : Cast.pose(ship);
        Vec3 local = pose == null ? pos : pose.transformPositionInverse(pos);
        Vec3 facing = pose == null ? normal : pose.transformNormalInverse(normal);

        Direction direction = Direction.getNearest(facing.x, 0, facing.z);
        Vec3 cardinal = new Vec3(direction.getStepX(), 0, direction.getStepZ());
        Vec3 centered = direction.getAxis() == Direction.Axis.X
                ? new Vec3(local.x, local.y, Math.floor(local.z) + 0.5)
                : new Vec3(Math.floor(local.x) + 0.5, local.y, local.z);

        return pose == null
                ? new Vec3[]{centered, cardinal}
                : new Vec3[]{pose.transformPosition(centered), pose.transformNormal(cardinal)};
    }

    private static Plan planAt(LocalPlayer p, Vec3 pos, Vec3 normal, String type) {
        Vec3 up = new Vec3(0, 1, 0);
        double heightScale = Actor.heightScale(p);

        Cast.Hit floor = Cast.ray(pos.add(up.scale(2.5 * S * heightScale)).add(normal.scale(0.75 * S)),
                up.scale(-5 * S * heightScale));
        boolean isVault = !floor.hit() && barrier(pos, normal);
        Vec3 hole = findHole(p, pos, normal, up);

        if ("Vault".equals(type) && !isVault && hole == null) return null;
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

        // you're clipped in a wall.
        if ("Vault".equals(resolved)) {
            Vec3 foot = feet(p, landing);
            double half = p.getBbWidth() / 2;
            boolean clear = hole != null
                    ? Cast.boxFree(p, new AABB(foot.x - half, foot.y + 0.05, foot.z - half, foot.x + half, foot.y + Stance.LOW_HEIGHT, foot.z + half))
                    : landing.subtract(pos).dot(normal) >= half
                    && Cast.corridorFree(p, pos, normal, landing.subtract(pos).dot(normal), pos.y + VAULT_CLEARANCE, Stance.LOW_HEIGHT * heightScale);
            if (!clear) return null;
        }

        boolean sweep = hole == null && !"Vault".equals(resolved);
        boolean ledge = "Wide".equals(resolved) || "Narrow".equals(resolved);
        if (ledge && landing.y - Actor.rootHeight(p) - p.getY() <= Actor.scaledHeight(p, SINGLE_BLOCK_RISE))
            return null;
        Vec3 root = Actor.rootPos(p);
        if (!sweep) return new Plan(resolved, hole, root, landing, false);

        Vec3 into = Actor.flat(normal).normalize();
        Vec3 side = new Vec3(-into.z, 0, into.x);
        AABB body = p.getBoundingBox();
        for (double nudge : NUDGES) {
            Vec3[] shifts = {side.scale(nudge), into.scale(-Math.abs(nudge))};
            for (Vec3 shift : shifts) {
                if (nudge != 0 && !Cast.boxFree(p, body.expandTowards(shift))) continue;

                for (int lift = 0; lift <= LANDING_LIFTS; lift++) {
                    Vec3 raised = landing.add(0, lift * LANDING_LIFT, 0);
                    if (Cast.pathFree(p, root.add(shift), raised))
                        return new Plan(resolved, hole, root.add(shift), raised, true);
                }
            }
        }
        return null;
    }

    public static boolean viable(Args args) {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && plan(p, args.pos(), args.normal(), args.type()) != null;
    }

    public static Args attemptClimb(LocalPlayer p, Vec3 pos, Vec3 normal, String type, Vec3 originDir) {
        if (Actor.velocity.y <= Actor.PARKOUR_FALLING_THRESHOLD) return null;

        Attempt attempt = attempt(true, p, pos, normal, type);
        if (FAILED.getOrDefault(attempt, 0.0) > Sim.time) return null;

        double heightScale = Actor.heightScale(p);
        double marginBack = 1.5 * S;
        double marginFront = 0.6 * S;
        double minThickness = 0.025 * S;
        double resolution = 0.025 * S;
        double height = 5 * S * heightScale;
        Vec3 up = new Vec3(0, 1, 0);

        if ("Mantle".equals(type)) marginFront = 1.5 * S;
        else if ("FastMantle".equals(type)) marginFront = 3 * S;

        // check nearby walls for safe keeping :)
        List<Vec3[]> faces = new ArrayList<>();
        faces.add(new Vec3[]{pos, normal});
        faces.add(aligned(p, pos, normal));
        for (int degrees : FACE_PROBE_ANGLES) {
            Vec3 probe = normal.yRot((float) Math.toRadians(degrees));
            Cast.Hit wall = Cast.ray(pos.add(probe.scale(marginBack)), probe.scale(-FACE_PROBE_REACH));
            if (!wall.hit() || Math.abs(wall.normal().y) >= Cast.MIN_FLOOR_NORMAL) continue;

            Vec3 face = Actor.flat(wall.normal()).normalize();
            if (face.dot(normal) >= MIN_FACE_FACING) faces.add(new Vec3[]{wall.pos(), face});
        }

        // filter faces
        Args best = null;
        double bestDistance = Double.MAX_VALUE;
        Args assisted = null;
        double assistedDistance = Double.MAX_VALUE;
        for (Vec3[] face : faces) {
            Vec3 out = face[1];
            Vec3 back = face[0].add(out.scale(marginBack));

            double boxHeight = height + 0.5 * S * heightScale;
            Vec3 boxPos = back.add(up.scale(boxHeight / 2));
            double half = 0.025 * S;
            AABB column = new AABB(boxPos.x - half, boxPos.y - boxHeight / 2, boxPos.z - half,
                    boxPos.x + half, boxPos.y + boxHeight / 2, boxPos.z + half);

            Cast.Hit front = Cast.ray(back.add(up.scale(height)), out.scale(-(marginBack + minThickness)));
            if (!Cast.columnFree(column) || front.hit()) continue;

            Cast.Hit down = null;
            Cast.Hit floorSpace = null;
            int steps = (int) (marginFront / resolution);

            for (int i = 0; i <= steps; i++) {
                double offset = i * resolution;
                down = Cast.ray(back.add(up.scale(height)).subtract(out.scale(marginBack + minThickness + offset)),
                        up.scale(-(height + 0.5 * S * heightScale)));

                if (down.hit() && down.normal().y >= Cast.MIN_FLOOR_NORMAL) {
                    floorSpace = Cast.ray(down.pos().add(0, 0.5 * S * heightScale, 0).add(out.scale(offset)),
                            out.scale(-marginFront));
                    if (!floorSpace.hit() || floorSpace.normal().y >= Cast.MIN_FLOOR_NORMAL) break;
                }
            }

            if (down == null || !down.hit() || down.normal().y < Cast.MIN_FLOOR_NORMAL || floorSpace == null
                    || (floorSpace.hit() && floorSpace.normal().y < Cast.MIN_FLOOR_NORMAL)) continue;

            String resolved = type != null ? type : (Actor.velocity.y > 0 ? "Narrow" : "Wide");
            Args args = new Args(down.pos().add(out.scale(minThickness)), out.scale(-1), resolved, originDir);
            double distance = args.pos().distanceToSqr(Actor.rootPos(p));
            if (distance < bestDistance && crouched(() -> planAt(p, args.pos(), args.normal(), args.type())) != null) {
                best = args;
                bestDistance = distance;
            } else if (best == null && distance < assistedDistance && viable(args)) {
                assisted = args;
                assistedDistance = distance;
            }
        }

        if (best == null && assisted == null) fail(attempt);
        return best != null ? best : assisted;
    }

    public void start(LocalPlayer p, Args args, Cast.Hit result, Runnable after) {
        start(p, args.pos(), args.normal(), args.type(), args.originDir(), result, after);
    }

    public void start(LocalPlayer p, Vec3 pos, Vec3 normal, String type, Vec3 originDir, Cast.Hit result, Runnable after) {
        if (active() || vault.active()) return;

        Plan plan = plan(p, pos, normal, type);
        boolean swimming = States.swim.active();
        if (plan == null || !claim()) return;
        wet = swimming;
        low = swimming || Binds.isDown(Binds.Bind.CROUCH);
        p.refreshDimensions();

        double now = Sim.time;

        dropkick.cancel();

        startTime = now;
        Physics.ship = Cast.shipNear(p, pos);
        followup = after;
        Actor.freeze("climb", false);

        Vec3 up = new Vec3(0, 1, 0);
        String resolved = plan.type();
        Vec3 hole = plan.hole();
        Vec3 landing = plan.landing();

        double climbSpeedAlpha = Actor.alphaFromRange(Actor.speed(), Actor.BASE_MOMENTUM, Actor.MAX_MOMENTUM, 0, 1);
        double climbSpeed = 1 - Math.cos(climbSpeedAlpha * Math.PI / 2);

        double length;
        double animSpeed;
        double fadeIn = 0.1;
        double skipTime = 0;

        switch (resolved) {
            case "Wide", "Narrow" -> {
                exitVelocity = normal.scale(Actor.speed());
                length = 19.0 / 30.0;
                animSpeed = 1.25 + climbSpeed * 0.75;
                endState = Actor.State.RUNNING;
            }
            case "Vault" -> {
                exitVelocity = Actor.unit(normal.subtract(up.scale(0.25))).scale(Actor.speed());
                length = 16.0 / 30.0;
                animSpeed = 1.1 + climbSpeed * 0.35;
                endState = Actor.State.FALLING;
                barrierVault = true;
            }
            case "Mantle" -> {
                exitVelocity = normal.scale(Actor.speed());
                length = 8.0 / 30.0;
                animSpeed = 1 + climbSpeed * 0.3;
                endState = Actor.State.RUNNING;
            }
            default -> {
                exitVelocity = normal.scale(Actor.speed());
                length = 12.0 / 30.0;
                animSpeed = 1 + climbSpeed * 0.6;
                endState = Actor.State.RUNNING;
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
            tweenDuration = Math.max(fadeIn, travel / Math.max(Actor.speed(), Actor.BASE_MOMENTUM));
        }

        climbType = resolved;
        tweenFrom = plan.start();
        tweenTo = landing;
        tweenStart = now;
        animEndAt = now + Math.max(0, length - skipTime) / animSpeed;
        if (sweepPath && ("Mantle".equals(resolved) || "FastMantle".equals(resolved)))
            tweenDuration = Math.clamp(animEndAt - now, fadeIn, tweenDuration);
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

        if (barrierVault)
            Sounds.play("fencevault", 0.9f, Sounds.vary(1, 0.05));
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

    @Override
    protected boolean canExit() {
        return false;
    }

    @Override
    protected void exit() {
        phase = Phase.NONE;
        animFinished = true;
        barrierVault = false;
        low = false;
        wet = false;
    }

    // for now only for climb ends
    @Override
    protected void idle(LocalPlayer p) {
        if (pendingAnim == null || !animFinished) return;
        if (stopOnlyOnLand && Actor.air && !Actor.parkourIs()) return;
        if (pendingAnim.time() < minAnimTime) return;

        pendingAnim.stop(pendingFadeOut);
        pendingAnim = null;
    }

    @Override
    protected void update(LocalPlayer p) {
        double now = Sim.time;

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
                Vec3 target = getTarget(alpha);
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

        if (!toSpringboard && now < animEndAt && now - waitStart <= 2) return;

        // move on to whatever else There is to do.
        boolean crawl = low && !wet && Binds.isDown(Binds.Bind.CROUCH);
        if (wet) States.swim.resume();
        end();
        if (crawl) Crouch.crawling = true;

        Actor.unfreeze("climb", true);
        Actor.state = endState;
        if (endState == Actor.State.RUNNING) p.setOnGround(true);

        if (Actor.localInputVector.length() > Actor.INPUT_ZERO_THRESHOLD) Actor.setVelocity(exitVelocity);

        Binds.clearSticky(Binds.Bind.UPMOVE);

        Runnable after = followup;
        followup = null;
        if (after != null) after.run();
    }

    private static Vec3 getTarget(double alpha) {
        Vec3 target;
        if (alpha < PATH_SPLIT) {
            double rise = alpha / PATH_SPLIT;
            target = new Vec3(tweenFrom.x, tweenFrom.y + (tweenTo.y - tweenFrom.y) * rise, tweenFrom.z);
        } else {
            double slide = (alpha - PATH_SPLIT) / (1 - PATH_SPLIT);
            target = new Vec3(tweenFrom.x + (tweenTo.x - tweenFrom.x) * slide, tweenTo.y,
                    tweenFrom.z + (tweenTo.z - tweenFrom.z) * slide);
        }
        return target;
    }

    public void startMantle(LocalPlayer p, Vec3 dir, double speed, Args args, Cast.Hit hips) {
        start(p, args, hips, () -> {
            if (Binds.isDown(Binds.Bind.UPMOVE) && Actor.inputVector.length() <= Actor.INPUT_ZERO_THRESHOLD) {
                Vault.vaultJump(p, dir, speed);
            } else {
                Binds.forceUp(Binds.Bind.UPMOVE);
            }
        });
    }
}
