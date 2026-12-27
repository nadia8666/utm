package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimHandle;
import com.nadia.utm.client.animation.AnimationDef;
import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.config.utmClientConfig;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import static com.nadia.utm.behavior.parkour.States.climb;
import static com.nadia.utm.behavior.parkour.States.wallrun;

public final class Wallrun extends MovementState {
    public static final double S = Actor.SCALE;
    public static final double FPS = 120;
    public static final double HORIZONTAL_GRAVITY = 20 * S;
    public static final double VERTICAL_GRAVITY = 90 * S;
    public static final double DEFAULT_HORIZONTAL_DURATION = 1;
    public static final double DEFAULT_VERTICAL_DURATION = 4;
    public static final double DEFAULT_LATERAL_FALL_DISTANCE = 30 * S;
    public static final double DEFAULT_VERTICAL_FALL_DISTANCE = 5 * S;
    public static final double MAX_HANG_TIME = 1;
    public static final double BASE_PUSH = 22.75 * S;
    public static final double MAX_PUSH_TIME = 0.4;
    public static final double MIN_PUSH_TIME = 0.3125;
    public static final double MIN_ANGLE_CHANGE = Math.cos(Math.toRadians(5));
    private static final double WALL_PROBE = 0.05;
    private static final double WALL_REPROBE = 0.5;
    private static final double SAME_FACE = 0.9;
    private static final double THIN_WALL_REACH = 0.3;
    public static final double MAX_CLIMB_TILT = Math.sin(Math.toRadians(10));
    public static final double MAX_RUN_TILT = Math.sin(Math.toRadians(20));
    private static final int BODY_SAMPLES = 4;
    public static final double ANGLE_CUTOFF = Math.cos(Math.toRadians(60));
    public static final double BOUNCE_WINDOW = 0.2;
    public static final double COYOTE_TIME = 0.1f; // originally 0.05f
    public static final double TIME_TO_WALLBOOST_MAX = 0.375; // originally .25
    public static final double GROUND_MAX = 0.1;
    public static final boolean ENABLED = true;
    public static final double HALF_WIDTH = 0.3;
    public static final double WALL_SKIN = 0.03;
    public static final double BLOCK_EPSILON = 1.0E-4;

    public static boolean lateral = false;
    public static boolean vertical = false;
    public static boolean left = false;
    public static boolean wallboostAttempt = false;
    public static boolean pushBoosted = false;
    public static boolean waitingForWallboostClimb = false;
    public static Vec3 normal = Vec3.ZERO;
    public static Vec3 pos = Vec3.ZERO;
    public static Vec3 lastRunNormal = Vec3.ZERO;
    public static Vec3 lastClimbNormal = Vec3.ZERO;
    public static double velX = 0;
    public static double velY = 0;

    private static Vec3 startPos = Vec3.ZERO;
    private static Vec3 entryCharacterVelocity = Vec3.ZERO;
    private static Vec3 targetRoot = Vec3.ZERO;
    private static double startVelX = 0;
    private static double startVelY = 0;
    public static double start = 0;
    private static double speed = 0;
    public static double horizontalDuration = 1;
    public static double verticalDuration = 4;
    private static double maxLateralFall = 0;
    private static double maxVerticalFall = 0;
    private static double timeHanging = 0;
    private static double clutchStart = 0;
    private static double pushFuel = 0;
    private static double pushSpeed = 0;
    private static double pushModifier = 1;
    private static double pushBoostFuel = 1;
    private static double accumulator = 0;
    private static double coyoteBudget = 0;
    private static double timeColliding = 0;
    private static double lastUngroundStart = 0;
    private static double scheduledJumpAt = -1;
    private static boolean blockedLast = false;
    private static boolean stepLeft = false;
    private static int totalSteps = 0;

    Wallrun() {
    }

    @Override
    protected void carry(java.util.function.UnaryOperator<Vec3> point, java.util.function.UnaryOperator<Vec3> direction) {
        pos = point.apply(pos);
        startPos = point.apply(startPos);
        targetRoot = point.apply(targetRoot);
        normal = direction.apply(normal);
        lastRunNormal = direction.apply(lastRunNormal);
        lastClimbNormal = direction.apply(lastClimbNormal);
        entryCharacterVelocity = direction.apply(entryCharacterVelocity);
    }

    @Override
    public void reset() {
        discard();
        pushBoosted = false;
        scheduledJumpAt = -1;
        stepLeft = false;
        totalSteps = 0;
        normal = Vec3.ZERO;
        lastRunNormal = Vec3.ZERO;
        lastClimbNormal = Vec3.ZERO;
    }

    public static void resetNormal() {
        if (wallrun.active()) return;

        normal = Vec3.ZERO;
        lastRunNormal = Vec3.ZERO;
        lastClimbNormal = Vec3.ZERO;
    }

    // cframes!!
    private static Vec3 wallRight(Vec3 n) {
        Vec3 right = Actor.unit(n.cross(new Vec3(0, 1, 0)));
        return right.lengthSqr() == 0 ? new Vec3(1, 0, 0) : right;
    }

    private static Vec3 wallUp(Vec3 n) {
        return wallRight(n).cross(n);
    }

    private static Vec3 fromLocal(Vec3 n, double x, double y) {
        return wallRight(n).scale(x).add(wallUp(n).scale(y));
    }

    public static Vec3 facing() {
        if (!lateral) return normal.scale(-1);
        return wallRight(normal).scale(left ? -1 : 1);
    }

    public static Vec3 visualVelocity() {
        return fromLocal(normal, velX, velY);
    }

    public static boolean isClutching() {
        double duration = Sim.time - start;
        return duration > verticalDuration || velY < 0 || Binds.sticky(Binds.Bind.DOWNMOVE);
    }

    public static boolean canWallclimb(Cast.Hit hit) {
        if (!hit.hit()) return false;

        boolean aboveFall = Actor.velocity.y > Actor.PARKOUR_FALLING_THRESHOLD;
        boolean withinGrace = Actor.timeFalling <= Actor.MAX_TIME_FALLING_TO_WALLCLIMB;
        boolean enoughAmmo = Actor.ammoWallclimb > 0;
        boolean withinAngle = Math.abs(hit.normal().y) < MAX_CLIMB_TILT;
        boolean differentWall = hit.normal().dot(lastClimbNormal) < MIN_ANGLE_CHANGE || lastClimbNormal.length() == 0;

        return enoughAmmo && aboveFall && (Dash.airActive || withinGrace) && withinAngle && differentWall;
    }

    public void start(LocalPlayer p, boolean isLateral, Vec3 wallPos, Vec3 wallNormal, boolean isLeft) {
        if (!claim()) return;

        double now = Sim.time;
        lastUngroundStart = now;

        Vec3 entry = Actor.lastVelocity.length() > Actor.velocity.length() ? Actor.lastVelocity : Actor.velocity;
        double localX = entry.dot(wallRight(wallNormal));
        double localY = entry.dot(wallUp(wallNormal));
        double planar = Math.hypot(localX, localY);
        double wallVelX = planar > 0 ? localX / planar * entry.length() : 0;
        double wallVelY = planar > 0 ? localY / planar * entry.length() : 0;

        lateral = isLateral;
        vertical = !isLateral;
        left = isLeft;
        maxLateralFall = DEFAULT_LATERAL_FALL_DISTANCE;
        maxVerticalFall = DEFAULT_VERTICAL_FALL_DISTANCE;
        horizontalDuration = DEFAULT_HORIZONTAL_DURATION;
        verticalDuration = DEFAULT_VERTICAL_DURATION;
        pushBoosted = false;

        velX = lateral ? wallVelX : wallVelX / 4;
        velY = lateral ? Math.min(0, wallVelY) + 12 * S : Math.min(10 * S, wallVelY / 2 + 40 * S);
        startVelX = wallVelX;
        startVelY = wallVelY;
        entryCharacterVelocity = Actor.velocity;
        startPos = Actor.rootPos(p);
        if (!lateral) {
            Vec3 across = wallRight(wallNormal);
            Vec3 ahead = wallPos.subtract(across.scale(wallPos.subtract(startPos).dot(across)));
            Cast.Hit facing = Cast.ray(ahead.add(wallNormal.scale(WALL_REPROBE)), wallNormal.scale(-2 * WALL_REPROBE));
            if (facing.hit() && facing.normal().dot(wallNormal) > SAME_FACE) wallPos = facing.pos();
        }
        targetRoot = wallPos.add(wallNormal.scale(2 * S));

        pos = wallPos;
        normal = wallNormal;
        start = now;
        timeHanging = 0;
        clutchStart = 0;
        waitingForWallboostClimb = false;
        speed = Actor.speed();
        accumulator = 0;
        coyoteBudget = COYOTE_TIME;
        timeColliding = 0;
        blockedLast = false;
        pushBoostFuel = 1;

        if (!lateral) speed = Math.min(26 * S, speed);

        pushSpeed = MAX_PUSH_TIME - Actor.alphaFromRange(speed, Actor.BASE_MOMENTUM, Actor.MAX_MOMENTUM, 0, 1) * (MAX_PUSH_TIME - MIN_PUSH_TIME);
        pushFuel = pushSpeed * 1.25;
        pushModifier = 1;
        stepLeft = Actor.jumpPhase.equals("left");
        totalSteps = 0;

        wallboostAttempt = !lateral && Dash.airActive;

        if (lateral) Actor.ammoWallrun -= 1;
        else Actor.ammoWallclimb -= 1;

        Binds.clearSticky(Binds.Bind.UPMOVE);
        Binds.clearSticky(Binds.Bind.DOWNMOVE);

        Actor.setVelocity(new Vec3(Actor.velocity.x, 0, Actor.velocity.z));

        Sounds.play("cloth", 0.5f, Sounds.vary(1, 0.1));
        AnimationList.safeStopType(AnimationDef.AnimType.AIR);
        if (lateral) {
            (isLeft ? AnimationList.WALLRUN_L : AnimationList.WALLRUN_R).play(0.2f);
        }
    }

    private static void stopWallclimbAnimations(float fade) {
        for (AnimHandle anim : new AnimHandle[]{
                AnimationList.WALLCLIMB_L, AnimationList.WALLCLIMB_R,
                AnimationList.WALLSTEP_L, AnimationList.WALLSTEP_R,
                AnimationList.WALLCLIMB_LAST_L, AnimationList.WALLCLIMB_LAST_R}) {
            anim.safeStop(fade);
        }
    }

    private static void playLedgeClutch(AnimHandle anim, float weight, float startTime) {
        if (anim.isPlaying() && !anim.track().isStopping()) {
            anim.adjustWeight(weight);
        } else {
            anim.play(0.05f, weight, 1, startTime);
        }
    }

    private static void stopWallrunAnimations() {
        for (AnimHandle anim : new AnimHandle[]{
                AnimationList.WALLRUN_L, AnimationList.WALLRUN_R, AnimationList.WALLRUN_L_END, AnimationList.WALLRUN_R_END,
                AnimationList.WALLCLUTCH, AnimationList.WALLCLIMB_L, AnimationList.WALLCLIMB_R,
                AnimationList.WALLCLIMB_LAST_L, AnimationList.WALLCLIMB_LAST_R, AnimationList.WALLSTEP_L, AnimationList.WALLSTEP_R,
                AnimationList.LEDGE_CLUTCH, AnimationList.LEDGE_CLUTCH_LOW}) {
            anim.safeStop(0.1f);
        }
    }

    private static void restoreGroundedState(LocalPlayer p) {
        p.setOnGround(true);
        Physics.grounded = true;
        Actor.state = Actor.flat(Actor.velocity).lengthSqr() > 1.0E-6
                ? Actor.State.RUNNING
                : Actor.State.IDLE;
    }

    private static void playJumpAnimation(String jumpType, Vec3 dir) {
        if (!lateral || "wallbounce".equals(jumpType)) {
            AnimationList.WALLBOUNCE.play(0.05f);
            return;
        }

        double angle = Math.toDegrees(Math.atan2(-dir.dot(wallRight(normal)), dir.dot(normal)));
        boolean shallow = angle > 45;
        AnimHandle anim = left
                ? (shallow ? AnimationList.WALLRUN_L_JUMP_SHALLOW : AnimationList.WALLRUN_L_JUMP)
                : (shallow ? AnimationList.WALLRUN_R_JUMP_SHALLOW : AnimationList.WALLRUN_R_JUMP);
        anim.play(0.05f);
    }

    @Override
    protected void exit() {
        Vec3 rotated = fromLocal(normal, velX, velY);
        Actor.setVelocity(rotated);
        stopWallrunAnimations();
    }

    public static void wallJump(LocalPlayer p, Vec3 jumpNormal, String jumpType, Double overrideSpeedAlpha, Vec3 toAdd) {
        wallrun.end();
        Sounds.jump(Actor.velocity.y);
        Actor.lastLandedTick = 0;
        Queries.lastMoveTick = Sim.time;

        if ("boost".equals(jumpType)) {
            Dash.lastAirUse = Sim.time - 0.75;

            double speedAlpha = Actor.alphaFromRange(Actor.speed(), Actor.BASE_MOMENTUM, Actor.MAX_MOMENTUM, 0, 1);
            double heightStuds = 11 + 6 * speedAlpha;
            double velocityStuds = Math.sqrt(2 * Landing.GRAVITY_STUDS * heightStuds);

            Actor.setVelocity(new Vec3(0, velocityStuds * S, 0));
            Actor.state = Actor.State.FALLING;
            Dash.lastWallBoost = Sim.time;
            AnimationList.WALLBOOST.play(0.05f);
            return;
        }

        Vec3 look = p.getLookAngle();
        Vec3 right = wallRight(jumpNormal);
        Vec3 up = wallUp(jumpNormal);
        Vec3 back = jumpNormal.scale(-1);

        double x = look.dot(right);
        double y = look.dot(up);
        double z = look.dot(back);
        double jumpZ = Actor.inputVector.length() <= Actor.INPUT_ZERO_THRESHOLD ? -Math.abs(z) : z;

        Vec3 dir = Actor.unit(right.scale(x).add(up.scale(y)).add(back.scale(jumpZ)));

        double speedAlpha = overrideSpeedAlpha != null
                ? overrideSpeedAlpha
                : Actor.alphaFromRange(Actor.speed(), 0, Actor.SPRINT_THRESHOLD, 0, 1);

        Vec3 velocity = new Vec3(dir.x, 0, dir.z).scale(42 * S * speedAlpha).add(0, 26 * S, 0);
        if (toAdd != null)
            velocity = Actor.unit(velocity.add(toAdd)).scale(Math.max(velocity.length(), toAdd.length()));

        Actor.setVelocity(velocity);
        playJumpAnimation(jumpType, dir);
    }

    private static void jumpOut(LocalPlayer p) {
        double currentTick = Sim.time - start;
        Double overrideAlpha = null;
        Vec3 add = null;
        String jumpType = null;

        if (lateral) {
            overrideAlpha = speed / (42 * S);
        } else if (currentTick > BOUNCE_WINDOW) {
            overrideAlpha = 0.35;
        } else {
            add = fromLocal(normal, startVelX, Actor.clamp(startVelY, 0, 100 * S));
            jumpType = "wallbounce";
        }

        wallJump(p, normal, jumpType, overrideAlpha, add);
        Dash.airActive = false;
    }

    private static double bodyClearance(LocalPlayer p, Vec3 rayPos, double marginBack, double fullMargin, double rise) {
        double head = p.getBbHeight() - Actor.rootHeight(p);
        double feet = p.maxUpStep() - Actor.rootHeight(p);
        double halfDepth = HALF_WIDTH * (Math.abs(normal.x) + Math.abs(normal.z));
        double clearance = 0;

        for (int i = 0; i <= BODY_SAMPLES; i++) {
            double height = feet + (head - feet) * i / BODY_SAMPLES + Math.max(0, rise);
            Cast.Hit hit = Cast.ray(rayPos.add(0, height, 0), normal.scale(-fullMargin));
            if (hit.hit() && Math.abs(hit.normal().y) < MAX_RUN_TILT)
                clearance = Math.max(clearance, marginBack - hit.length() + halfDepth + WALL_SKIN);
        }
        return clearance;
    }

    private static void runScheduledJump(LocalPlayer p) {
        if (scheduledJumpAt >= 0 && Sim.time >= scheduledJumpAt) {
            scheduledJumpAt = -1;
            Jump.jump(p);
        }
    }

    @Override
    protected void idle(LocalPlayer p) {
        runScheduledJump(p);
    }

    @Override
    protected void update(LocalPlayer p) {
        double now = Sim.time;
        runScheduledJump(p);

        if (!active() || normal.lengthSqr() == 0) return;

        double delta = Sim.TICK_DELTA;
        double marginBack = 3 * S;
        double marginFront = lateral ? 1.5 * S : 0.6 * S;
        double fullMargin = marginBack + marginFront;
        double heightScale = Actor.heightScale(p);
        double upReach = 4 * S * heightScale;
        Vec3 rayPos = pos.add(normal.scale(marginBack));
        Vec3 rayRight = wallRight(normal).scale(-1);
        Vec3 root = Actor.rootPos(p);

        Cast.Hit casted = Cast.ray(rayPos, normal.scale(-fullMargin));
        Cast.Hit upCast = Cast.ray(rayPos.add(0, upReach, 0), normal.scale(-fullMargin));
        Vec3 collisionBase = rayPos.subtract(normal.scale(0.5 * S));
        Cast.Hit upEx = Cast.ray(collisionBase, new Vec3(0, upReach, 0));
        Cast.Hit up = Cast.ray(collisionBase, new Vec3(0, Math.max(3 * S, 1.1) * heightScale, 0));
        double sideReach = HALF_WIDTH + 0.75 * S;
        Cast.Hit leftHit = Cast.ray(collisionBase, rayRight.scale(-sideReach));
        Cast.Hit rightHit = Cast.ray(collisionBase, rayRight.scale(sideReach));

        double adjustDistance = marginBack - upCast.length();
        double distanceOffWall = lateral ? 1.85 * S : (speed > 26 * S ? 1.5 * S : 1 * S);
        if (!lateral) distanceOffWall += adjustDistance;
        distanceOffWall = Math.max(distanceOffWall, HALF_WIDTH + WALL_SKIN);
        distanceOffWall = Math.max(distanceOffWall, bodyClearance(p, rayPos, marginBack, fullMargin, velY * delta));

        Vec3 physicalPos = root.add(normal.scale(marginBack - distanceOffWall));
        Cast.Hit physicalCast = Cast.ray(physicalPos, normal.scale(-fullMargin));

        double currentTick = now - start;
        double duration = lateral ? horizontalDuration : verticalDuration;

        boolean sideColliding = (left ? rightHit.hit() : leftHit.hit()) || blockedLast;
        timeColliding = sideColliding ? timeColliding + delta : 0;

        boolean isClear = lateral ? timeColliding < 0.2 : (upEx.hit() || upCast.hit());
        boolean notTooTilted = Math.abs(casted.normal().y) < (lateral ? MAX_RUN_TILT : MAX_CLIMB_TILT);
        boolean tooSlow = (!lateral || Math.abs(velX) < 1 * S) && Math.hypot(velX, velY) < 5 * S && currentTick > 0.2;
        boolean withinDuration = currentTick < duration;
        boolean clutching = !lateral && timeHanging < MAX_HANG_TIME;
        boolean notFallenTooFar = pos.y > startPos.y - (lateral ? maxLateralFall : maxVerticalFall);

        boolean castedHit = casted.hit() && notTooTilted;
        boolean usableSurface = (castedHit || physicalCast.hit() || coyoteBudget > 0) && isClear;

        boolean upPressed = Binds.isDown(Binds.Bind.UPMOVE);
        boolean upSticky = Binds.sticky(Binds.Bind.UPMOVE);

        boolean wantsToWallBoost = Settings.clutchAirdashHold ? wallboostAttempt : Dash.airActive;
        if (!lateral && wallboostAttempt && Dash.airActive) Dash.lastAirUse = now;

        boolean desiresToContinue = true;
        boolean toWallboost = false;

        if (!lateral) {
            if (wantsToWallBoost && upSticky) {
                desiresToContinue = false;
                toWallboost = true;
            } else if (!wantsToWallBoost
                    && ((utmClientConfig.HOLD_TO_WALL_CLIMB.get() && !upPressed) || (!utmClientConfig.HOLD_TO_WALL_CLIMB.get() && upSticky))) {
                desiresToContinue = false;
            }
        } else if ((utmClientConfig.HOLD_TO_WALL_RUN.get() && !upPressed) || (!utmClientConfig.HOLD_TO_WALL_RUN.get() && upSticky)) {
            desiresToContinue = false;
        }

        boolean desiresToJumpOut = lateral
                ? ((utmClientConfig.HOLD_TO_WALL_RUN.get() && !upPressed) || (!utmClientConfig.HOLD_TO_WALL_RUN.get() && upSticky))
                : ((utmClientConfig.HOLD_TO_WALL_CLIMB.get() && !upPressed) || (!utmClientConfig.HOLD_TO_WALL_CLIMB.get() && upSticky));

        if (utmClientConfig.AUTO_PARKOUR.get() && currentTick > duration - 0.75) desiresToJumpOut = true;

        double minVx = Double.NEGATIVE_INFINITY;
        double maxVx = Double.POSITIVE_INFINITY;

        double leftClose = Actor.clamp((leftHit.length() - HALF_WIDTH) / (0.75 * S), 0, 1);
        double rightClose = Actor.clamp((rightHit.length() - HALF_WIDTH) / (0.75 * S), 0, 1);

        if (leftHit.hit() && !rightHit.hit()) maxVx = -2 * S * (1 - leftClose);
        else if (rightHit.hit() && !leftHit.hit()) minVx = 2 * S * (1 - rightClose);
        else if (leftHit.hit() && rightHit.hit()) {
            minVx = 0;
            maxVx = 0;
        }

        if (!lateral && !(Physics.ship instanceof AbstractContraptionEntity)) {
            Vec3 inside = pos.subtract(normal.scale(WALL_PROBE));
            Vec3 feet = root;
            Vec3 along = wallRight(normal);
            if (Physics.ship instanceof SubLevel subLevel) {
                Pose3d pose = Cast.pose(subLevel);
                inside = pose.transformPositionInverse(inside);
                feet = pose.transformPositionInverse(feet);
                along = pose.transformNormalInverse(along);
            }

            BlockPos wall = BlockPos.containing(inside);
            Direction side = Direction.getNearest(along.x, 0, along.z);
            if (p.level().getBlockState(wall.relative(side)).getCollisionShape(p.level(), wall.relative(side)).isEmpty()
                    && p.level().getBlockState(wall.relative(side.getOpposite())).getCollisionShape(p.level(), wall.relative(side.getOpposite())).isEmpty()) {
                Vec3 across = Vec3.atLowerCornerOf(side.getNormal());
                double offset = feet.subtract(Vec3.atCenterOf(wall)).dot(across);
                double held = Actor.clamp(offset, -THIN_WALL_REACH, THIN_WALL_REACH);
                if (held != offset) {
                    Vec3 shift = across.scale(held - offset);
                    if (Physics.ship instanceof SubLevel subLevel) shift = Cast.pose(subLevel).transformNormal(shift);
                    Actor.setRootPos(p, Actor.rootPos(p).add(shift));
                    pos = pos.add(shift);
                    targetRoot = targetRoot.add(shift);
                }
                minVx = (-THIN_WALL_REACH - held) / delta;
                maxVx = (THIN_WALL_REACH - held) / delta;
            }
        }

        Cast.Hit downHit = Cast.ray(root, new Vec3(0, -3 * S * heightScale, 0));
        boolean downHitHit = downHit.hit();
        boolean groundContact = Physics.hasGroundSupport(p);
        boolean ground = Actor.ground || downHitHit || groundContact;
        boolean fake = ground;
        boolean autoPogo = false;

        if (lateral) {
            if (ground) {
                if (now - lastUngroundStart <= GROUND_MAX) {
                    ground = false;
                    downHitHit = false;
                    if (!utmClientConfig.HOLD_TO_WALL_RUN.get() && Settings.autoPogoEnabled && upSticky)
                        autoPogo = true;
                }
            } else {
                lastUngroundStart = now;
            }
        }

        boolean continueRun = usableSurface
                && !ground
                && ((!tooSlow && withinDuration) || clutching)
                && notFallenTooFar
                && desiresToContinue
                && !downHitHit
                && !autoPogo;

        if (continueRun) {
            accumulator += delta;

            if (castedHit) {
                coyoteBudget = COYOTE_TIME;
                pos = casted.pos();
                normal = casted.normal();
            } else if (!physicalCast.hit()) {
                coyoteBudget -= delta;
            }

            currentTick = now - start;

            Vec3 inputWall = Actor.inputVector;
            double desired = inputWall.dot(wallRight(normal));

            if (lateral) {
                double localZ = -Actor.localInputVector.z;
                desired = left ? localZ : -localZ;
                if (inputWall.length() == 0) desired = left ? -1 : 1;
            }

            double nextX = 0;
            double nextY = 0;
            boolean stepped = false;
            boolean tangentBlocked = false;
            boolean verticalBlocked = false;

            if (lateral) speed = Math.max(Math.abs(velX), Actor.speed());

            while (accumulator > 0) {
                double wd = Math.min(accumulator, 1.0 / FPS);
                accumulator -= wd;
                currentTick += wd;

                double distanceFromTarget = Actor.rootPos(p).distanceTo(targetRoot);
                double entrySpeed = Math.max(entryCharacterVelocity.length(), 16 * S);

                Vec3 moveTarget = targetRoot;
                if (distanceFromTarget > 0.1 * S && entrySpeed < 64 * S) {
                    double lerpAccel = 1 + Math.min(1, currentTick / 0.25);
                    double stepAlpha = Actor.clamp(entrySpeed * wd * lerpAccel / distanceFromTarget, 0, 1);
                    moveTarget = Actor.rootPos(p).lerp(targetRoot, stepAlpha);
                }

                Vec3 shortfall = Actor.moveRootTo(p, moveTarget);
                if (Math.abs(shortfall.dot(wallRight(normal))) > BLOCK_EPSILON) tangentBlocked = true;
                if (Math.abs(shortfall.y) > BLOCK_EPSILON) verticalBlocked = true;

                double goal = (lateral ? (desired > 0 ? 1 : desired < 0 ? -1 : 0) : desired) * speed * (lateral ? 1 : 0.2);
                double targetVx = Actor.clamp(velX + (goal - velX) * Math.min(wd * 5, 1), minVx, maxVx);
                double targetVy = lateral
                        ? Math.max(-25 * S, velY - HORIZONTAL_GRAVITY * wd)
                        : Math.max(-25 * S, velY - VERTICAL_GRAVITY * wd / ((isClutching() && velY < 0) ? 3 : 1));

                velX = targetVx;
                velY = Math.min(up.hit() ? 0 : Double.POSITIVE_INFINITY, targetVy);

                if (!lateral && !pushBoosted) {
                    pushFuel += wd;

                    boolean nowClutching = isClutching();
                    if (pushFuel >= pushSpeed && !nowClutching) {
                        pushFuel -= pushSpeed / pushModifier;
                        velY += BASE_PUSH;
                        stepped = true;
                    } else if (wallboostAttempt) {
                        pushBoosted = true;
                        stepped = true;
                        velY = BASE_PUSH * 1.5 * pushBoostFuel;
                    }
                }

                nextX += velX * wd;
                nextY += velY * wd;
            }

            boolean clutchNow = !lateral && (isClutching() || waitingForWallboostClimb);

            blockedLast = tangentBlocked;
            if (tangentBlocked) {
                velX = 0;
                nextX = 0;
            }
            if (verticalBlocked) {
                velY = Math.min(0, velY);
                nextY = Math.min(0, nextY);
            }
            if (tangentBlocked || verticalBlocked) pos = Actor.rootPos(p).subtract(normal.scale(distanceOffWall));

            if (!lateral) {
                if (clutchNow) {
                    if (clutchStart == 0) clutchStart = now;
                } else {
                    clutchStart = 0;
                }
            }

            Vec3 charPos = pos.add(normal.scale(distanceOffWall));

            if (lateral) {
                if (duration - currentTick < 2.0 / 3.0)
                    (left ? AnimationList.WALLRUN_L_END : AnimationList.WALLRUN_R_END).safePlay(0.3f);
            } else {
                if (clutchNow) AnimationList.WALLCLUTCH.safePlay(0.35f);
                else AnimationList.WALLCLUTCH.safeStop(0.2f);

                if (stepped) {
                    stopWallclimbAnimations((float) pushSpeed);

                    AnimHandle climb = stepLeft ? AnimationList.WALLCLIMB_L : AnimationList.WALLCLIMB_R;
                    AnimHandle step = stepLeft ? AnimationList.WALLSTEP_L : AnimationList.WALLSTEP_R;
                    AnimHandle last = stepLeft ? AnimationList.WALLCLIMB_LAST_L : AnimationList.WALLCLIMB_LAST_R;

                    if (pushBoosted) {
                        last.play();
                    } else if (speed > 26 * S) {
                        if (totalSteps == 0) {
                            step.play(0.075f, 0.75f, 1.25f);
                            climb.play(0.075f, 0.25f, 1);
                        } else {
                            step.play();
                        }
                    } else {
                        climb.play();
                    }

                    stepLeft = !stepLeft;
                    totalSteps++;
                }
            }

            if (lateral) {
                lastRunNormal = normal;
                targetRoot = charPos;
            } else {
                lastClimbNormal = normal;
                targetRoot = charPos;

                if (Math.hypot(velX, velY) <= 5 * S || currentTick > verticalDuration) timeHanging += delta;

                Climb.Args args = casted.hit()
                        ? Climb.attemptClimb(p, casted.pos(), casted.normal(), null, normal.scale(-1))
                        : null;
                boolean clutchUnder = clutchNow && now - clutchStart >= 0.2;
                boolean canAutoClimb = !wallboostAttempt || clutchUnder;
                waitingForWallboostClimb = wallboostAttempt && args != null && !canAutoClimb;

                if (waitingForWallboostClimb) {
                    float ledgeOffset = (float) (args.pos().y - Actor.rootPos(p).y);
                    float highWeight = (float) Actor.clamp(ledgeOffset / (5 * S), 0, 1);
                    float startTime = (float) (now - clutchStart);
                    playLedgeClutch(AnimationList.LEDGE_CLUTCH, highWeight, startTime);
                    playLedgeClutch(AnimationList.LEDGE_CLUTCH_LOW, 1 - highWeight, startTime);
                    AnimationList.WALLCLUTCH.stop(0.05f);
                    AnimationList.WALLCLIMB_LAST_L.stop(0.05f);
                    AnimationList.WALLCLIMB_LAST_R.stop(0.05f);
                } else {
                    AnimationList.LEDGE_CLUTCH.safeStop(0.1f);
                    AnimationList.LEDGE_CLUTCH_LOW.safeStop(0.1f);
                }

                if (args != null) {
                    if (canAutoClimb) {
                        wallrun.end();
                        climb.start(p, args, null, null);
                        return;
                    }

                    velY = 0;
                    nextY = 0;
                }
            }

            pos = pos.add(fromLocal(normal, nextX, nextY));

            if (Binds.sticky(Binds.Bind.DOWNMOVE) && Binds.isDown(Binds.Bind.DOWNMOVE)) wallrun.end();
        } else if (toWallboost) {
            boolean success = Settings.wallboostNoConcession
                    ? p.getLookAngle().y >= Settings.wallboostMinPitch
                    : p.getLookAngle().y >= Settings.wallboostMinPitch
                    && Actor.rootLook(p).dot(normal) > -(0.2 + Actor.alphaFromRange(currentTick, 0.06, TIME_TO_WALLBOOST_MAX, 0, 1) * 0.5);

            if (success && currentTick <= TIME_TO_WALLBOOST_MAX) {
                wallJump(p, Vec3.ZERO, "boost", null, null);
                Dash.currentAirCooldown = Dash.WALLBOOST_COOLDOWN;

                if (!Binds.isDown(Binds.Bind.DASH)) Dash.release(false);
            } else {
                wallrun.end();
                Dash.release(true);
                AnimationList.BOOSTFAIL.play(0.05f);
                if (groundContact) restoreGroundedState(p);
            }
        } else if (desiresToJumpOut || (utmClientConfig.AUTO_PARKOUR.get() && currentTick >= duration) || autoPogo) {
            jumpOut(p);

            if (ground || fake) resetNormal();

            if (autoPogo || (!utmClientConfig.HOLD_TO_WALL_RUN.get() && Settings.autoPogoEnabled && fake))
                scheduledJumpAt = now + 0.025;
        } else {
            wallrun.end();
            if (groundContact) restoreGroundedState(p);
        }
    }
}
