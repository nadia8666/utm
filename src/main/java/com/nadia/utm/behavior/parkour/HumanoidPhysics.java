package com.nadia.utm.behavior.parkour;

import dev.ryanhcode.sable.Sable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

public final class HumanoidPhysics {
    public interface BounceListener {
        void bounced(Vec3 previous, Vec3 normal, Vec3 current);
    }

    private static final double BIAS = 0.01;
    private static final double DRAG_REFERENCE_DELTA = 1.0 / 120.0;
    private static final double RAW_INFLUENCE_FACTOR = 20;
    private static final double BUNNY_HOP_WINDOW = 0.1;
    private static final double MIN_FALL_TIME = 0.2;
    private static final double WALL_NORMAL_LIMIT = 0.5;
    private static final double WALL_CONTACT_DAMPING_RATE = 2;
    private static final double WALL_CONTACT_MAX_DAMPING = 4;
    private static final double BOUNCE_SCALE = 0.25;
    private static final double BOUNCE_INPUT_LIMIT = 0.5;
    private static final double TERMINAL_HORIZONTAL = 5000 * Humanoid.SCALE;
    private static final double TERMINAL_FALL = -210 * Humanoid.SCALE;
    private static final double TERMINAL_RISE = 500 * Humanoid.SCALE;
    private static final double COLLISION_EPSILON = 1.0E-6;
    private static final double GROUNDED_STEP_HEIGHT = 0.85;
    private static final double POWERSLIDE_STEP_HEIGHT = 1.5;
    private static final double AIRBORNE_STEP_HEIGHT = 0.85;
    private static final double GROUND_SNAP_SPEED = 1 * Humanoid.SCALE;
    private static final double GROUNDED_MARGIN = 1 * Humanoid.SCALE;
    private static final double STAIR_SNAP_MARGIN = 0.6;
    private static final double GROUND_PROBE = 1.0E-3;
    private static final double STAIR_INFLUENCE = 20;
    private static final double TPS = 20;
    private static final double STICK_PROBE = 0.01;

    private record MoveResult(Vec3 displacement, Vec3 collided, boolean onGround, double rise) {
    }

    public static boolean ownCollision = false;
    public static Vec3 ownMove = Vec3.ZERO;
    public static boolean moveGrounded = false;
    public static boolean disableGrounding = false;
    public static double stepOffset = 0;

    public static boolean grounded = false;
    public static double lastGroundedTime = 0;
    public static double lastUngroundedTime = 0;
    public static double wallContactTime = 0;

    private static boolean headBlocked = false;
    private static Vec3 published = Vec3.ZERO;
    private static Vec3 velocityOverride = null;
    private static Vec3 velocityOverride2 = null;
    private static final List<Vec3> nudges = new ArrayList<>();
    private static final List<BounceListener> bounceListeners = new ArrayList<>();
    private static BlockPos placementPushOut = null;

    // api
    public static void nudge(Vec3 impulse) {
        nudges.add(impulse);
    }

    public static void queuePushFromPlace(BlockPos pos) { // i named this function good
        placementPushOut = pos.immutable();
    }

    public static void setVelocity(Vec3 velocity) {
        velocityOverride = velocity;
    }

    public static void setVelocity2(Vec3 velocity) {
        velocityOverride2 = velocity;
    }

    public static void onBounce(BounceListener listener) {
        bounceListeners.add(listener);
    }

    public static boolean isGrounded(LocalPlayer player) {
        return player.onGround() && Humanoid.state != Humanoid.State.JUMPING && !disableGrounding;
    }

    public static boolean hasGroundSupport(LocalPlayer player) {
        return standing(player, player.getBoundingBox());
    }

    public static void reset(LocalPlayer player) {
        Humanoid.reset();
        published = player.getDeltaMovement();
        Humanoid.velocity = published;
        nudges.clear();
        velocityOverride = null;
        velocityOverride2 = null;
        placementPushOut = null;
        headBlocked = false;
        grounded = player.onGround();
        lastGroundedTime = FixedSim.time;
        lastUngroundedTime = FixedSim.time;
        wallContactTime = 0;
        stepOffset = 0;
    }

    public static void adoptExternalVelocity(LocalPlayer player) {
        Vec3 current = player.getDeltaMovement();
        if (current.equals(published)) return;

        Humanoid.velocity = current.lengthSqr() == 0
                ? Vec3.ZERO
                : Humanoid.velocity.add(current.subtract(published).scale(TPS));
        publish(player, Humanoid.velocity);
    }

    public static void adoptPacketVelocity(LocalPlayer player, Vec3 perTick) {
        Humanoid.velocity = perTick.scale(TPS);
        publish(player, Humanoid.velocity);
    }

    // helpers
    private static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0, v.z);
    }

    private static void publish(LocalPlayer player, Vec3 velocity) {
        player.setDeltaMovement(velocity);
        published = velocity;
    }

    private static Vec3 applyDrag(Vec3 v, double drag, double delta) {
        double factor = Math.pow(Math.max(0, 1 - drag * DRAG_REFERENCE_DELTA), delta / DRAG_REFERENCE_DELTA);
        return new Vec3(v.x * factor, v.y, v.z * factor);
    }

    private static Vec3 reflect(Vec3 v, Vec3 normal, double elasticity) {
        if (elasticity <= 0) return v;

        Vec3 n = normal.normalize();
        Vec3 ref = v.subtract(n.scale(2 * v.dot(n)));
        if (elasticity != 1) ref = ref.scale(elasticity).add(v.scale(1 - elasticity));
        if (ref.length() <= BIAS) return Vec3.ZERO;

        return ref.normalize().scale(Math.min(v.length(), ref.length()));
    }

    private static Vec3 collisionNormal(Vec3 intended, Vec3 actual) {
        double blockedX = Math.abs(intended.x) - Math.abs(actual.x);
        double blockedZ = Math.abs(intended.z) - Math.abs(actual.z);

        if (blockedX > COLLISION_EPSILON || blockedZ > COLLISION_EPSILON)
            return blockedX >= blockedZ
                    ? new Vec3(-Math.signum(intended.x), 0, 0)
                    : new Vec3(0, 0, -Math.signum(intended.z));

        double blockedY = Math.abs(intended.y) - Math.abs(actual.y);
        if (blockedY > COLLISION_EPSILON) return new Vec3(0, -Math.signum(intended.y), 0);

        return null;
    }

    // collision
    public static Vec3 sweep(LocalPlayer player, Vec3 move) {
        return collide(player, player.getBoundingBox(), move);
    }

    private static Vec3 collide(LocalPlayer player, AABB box, Vec3 move) {
        if (move.lengthSqr() == 0) return move;

        List<VoxelShape> entityShapes = player.level().getEntityCollisions(player, box.expandTowards(move));
        Vec3 allowed = Entity.collideBoundingBox(player, move, box, player.level(), entityShapes);
        return Cast.withPlotCollisions(player, box, move, allowed);
    }

    private static double horizontalDistanceSqr(Vec3 v) {
        return v.x * v.x + v.z * v.z;
    }

    private static boolean blockedHorizontally(Vec3 intended, Vec3 collided) {
        return Math.abs(intended.x) - Math.abs(collided.x) > COLLISION_EPSILON
                || Math.abs(intended.z) - Math.abs(collided.z) > COLLISION_EPSILON;
    }

    private static boolean standing(LocalPlayer player, AABB box) {
        return Cast.walkableBelow(player, box, GROUND_PROBE);
    }

    private static Vec3 stepUp(LocalPlayer player, AABB box, Vec3 intended, Vec3 collided, double stepHeight) {
        Vec3 lift = collide(player, box, new Vec3(0, stepHeight, 0));
        if (lift.y <= COLLISION_EPSILON) return null;

        AABB raised = box.move(lift);
        Vec3 horizontal = collide(player, raised, new Vec3(intended.x, 0, intended.z));
        if (horizontalDistanceSqr(horizontal) <= horizontalDistanceSqr(collided) + COLLISION_EPSILON) return null;

        Vec3 drop = collide(player, raised.move(horizontal), new Vec3(0, -lift.y, 0));
        if (!standing(player, raised.move(horizontal).move(drop))) return null;
        return new Vec3(horizontal.x, lift.y + drop.y, horizontal.z);
    }

    private static MoveResult moveBody(LocalPlayer player, Vec3 intended, double verticalSpeed, boolean wasGrounded, boolean jumping, boolean sliding, boolean fast) {
        if (player.noPhysics) return new MoveResult(intended, intended, wasGrounded, 0);

        AABB box = player.getBoundingBox();
        Vec3 collided = collide(player, box, intended);
        if (Climb.vaultActive && Cast.passableAhead(player.position(), intended)) {
            collided = new Vec3(intended.x, collided.y, intended.z);
        }
        double rise = 0;
        boolean canSnap = !disableGrounding && !jumping && (sliding || verticalSpeed <= GROUND_SNAP_SPEED);

        if (canSnap && blockedHorizontally(intended, collided)) {
            Vec3 stepped = stepUp(player, box, intended, collided, Powerslide.active ? POWERSLIDE_STEP_HEIGHT : wasGrounded ? GROUNDED_STEP_HEIGHT : AIRBORNE_STEP_HEIGHT);
            if (stepped != null) {
                collided = stepped;
                rise = wasGrounded && (!fast || Powerslide.active) ? stepped.y : 0;
            }
        }

        Vec3 displacement = collided;
        boolean onGround = !disableGrounding && standing(player, box.move(displacement));

        if (!onGround && canSnap && verticalSpeed <= 0) {
            double snapMargin = wasGrounded ? STAIR_SNAP_MARGIN : GROUNDED_MARGIN;
            Vec3 snap = collide(player, box.move(displacement), new Vec3(0, -snapMargin, 0));
            if (snap.y > -snapMargin + 1.0E-9 && standing(player, box.move(displacement).move(snap))) {
                displacement = displacement.add(0, snap.y, 0);
                rise += snap.y;
                onGround = true;
            }
        }

        return new MoveResult(displacement, collided, onGround, rise);
    }

    // step
    public static void step(LocalPlayer player) {
        double delta = FixedSim.TICK_DELTA;
        stepOffset -= stepOffset * Math.min(delta * STAIR_INFLUENCE, 1);

        var chunk = player.chunkPosition();
        if (!player.level().getChunkSource().hasChunk(chunk.x, chunk.z)
                || Minecraft.getInstance().screen instanceof ReceivingLevelScreen) {
            Humanoid.velocity = Vec3.ZERO;
            publish(player, Vec3.ZERO);
            return;
        }

        if (Humanoid.disabled || Humanoid.state == Humanoid.State.NO_PHYSICS) {
            if (Humanoid.disabled) {
                if (velocityOverride2 != null) {
                    Humanoid.velocity = velocityOverride2;
                    velocityOverride2 = null;
                } else if (velocityOverride != null) {
                    Humanoid.velocity = velocityOverride;
                    velocityOverride = null;
                }
                publish(player, Humanoid.velocity);
            }
            return;
        }

        if (Humanoid.frozen) {
            Humanoid.velocity = Vec3.ZERO;
            publish(player, Vec3.ZERO);
            return;
        }

        Vec3 last = Humanoid.velocity;
        Vec3 working = last;

        if (velocityOverride2 != null) {
            working = velocityOverride2;
            velocityOverride2 = null;
        }

        // gravity
        boolean jumping = Humanoid.state == Humanoid.State.JUMPING;
        boolean sliding = Humanoid.sliding;

        if (placementPushOut != null) {
            BlockPos pos = placementPushOut;
            placementPushOut = null;
            AABB playerBox = player.getBoundingBox();
            BlockState state = player.level().getBlockState(pos);
            double top = Double.NEGATIVE_INFINITY;
            for (AABB blockBox : PlacedBoxes.of(player.level(), pos, state, player)) {
                if (blockBox.intersects(playerBox)) top = Math.max(top, blockBox.maxY);
            }

            if (Double.isFinite(top)) {
                double lift = Math.max(0, top - playerBox.minY) + 0.01;
                AABB target = playerBox.move(0, lift, 0);
                if (Cast.boxFree(player, target)) {
                    player.setPos(player.getX(), player.getY() + lift, player.getZ());
                    player.setOnGround(false);
                    grounded = false;
                    stepOffset += lift;
                }
            }
        }

        BlockState column = player.level().getBlockState(player.blockPosition());
        boolean bubbled = column.is(Blocks.BUBBLE_COLUMN);

        if (!Humanoid.gravityCancelled && !bubbled) working = working.subtract(0, Humanoid.gravity * delta, 0);

        // ground
        grounded = isGrounded(player);
        if (grounded) {
            lastGroundedTime = FixedSim.time;
            if (working.y <= 0 && !sliding && !bubbled) working = working.with(Axis.Y, -Humanoid.gravity * delta);
        } else {
            lastUngroundedTime = FixedSim.time;
        }

        if (headBlocked) working = working.with(Axis.Y, Math.min(0, working.y));

        if (bubbled) {
            boolean dragDown = column.getValue(BubbleColumnBlock.DRAG_DOWN);
            boolean surface = player.level().getBlockState(player.blockPosition().above()).isAir();
            double y = dragDown
                    ? Math.max(surface ? -18 : -6, working.y - 12 * delta)
                    : Math.min(surface ? 36 : 14, working.y + (surface ? 40 : 24) * delta);
            working = working.with(Axis.Y, y);
        }

        // drag
        if (working.length() > 0 && (!grounded || FixedSim.time - lastUngroundedTime > BUNNY_HOP_WINDOW)) {
            double drag = grounded && !Humanoid.falseAirborne ? Humanoid.groundedDrag : Humanoid.airDrag;

            if (!sliding) working = applyDrag(working, drag, delta);
        }

        // movement influence
        Vec3 goal = Humanoid.inputVector;
        double influence = sliding ? Humanoid.slideMoveInfluence
                : grounded ? Humanoid.groundedMoveInfluence
                  : Humanoid.moveInfluence;
        double angledInfluence = 1;
        Vec3 horizontal = flat(working);

        if (horizontal.length() > Humanoid.walkSpeed)
            angledInfluence = Math.min(1 - horizontal.normalize().dot(goal), 1);

        if (goal.lengthSqr() > 0) {
            Vec3 dir = goal.normalize().scale(Humanoid.walkSpeed * Humanoid.inputScale);
            double speed = Math.min(delta * RAW_INFLUENCE_FACTOR * influence * angledInfluence, 1);

            if (!sliding) {
                Vec3 blended = working.lerp(last, angledInfluence).lerp(dir, speed);
                working = new Vec3(blended.x, working.y, blended.z);
            } else {
                working = working.add(dir.scale(speed));
            }
        }

        Humanoid.goalDirection = goal;

        // terminal velocity
        if (working.lengthSqr() > 0) {
            Vec3 clampedFlat = flat(working);
            if (clampedFlat.length() > BIAS)
                clampedFlat = clampedFlat.normalize().scale(Math.min(TERMINAL_HORIZONTAL, clampedFlat.length()));

            working = new Vec3(clampedFlat.x, Math.clamp(working.y, TERMINAL_FALL, TERMINAL_RISE), clampedFlat.z);
        }

        // move
        Vec3 target = working;
        Vec3 intended = working.scale(delta);

        MoveResult moved = moveBody(player, intended, working.y, grounded, jumping || bubbled, sliding, working.length() > Humanoid.walkSpeed * 2);

        var trackedSubLevel = Sable.HELPER.getTrackingSubLevel(player);
        Vec3 positionBeforeMove = player.position();
        AABB boxBeforeMove = player.getBoundingBox();
        player.setDeltaMovement(working);
        ownCollision = true;
        ownMove = moved.displacement();
        boolean wasNoPhysics = player.noPhysics;
        moveGrounded = moved.onGround();
        Vec3 request = moved.onGround() && moved.displacement().y <= 0 ? moved.displacement().add(0, -STICK_PROBE, 0) : moved.displacement();
        try {
            player.noPhysics = wasNoPhysics || Climb.vaultActive && Cast.passableAhead(player.position(), intended);
            player.move(MoverType.SELF, request);
        } finally {
            player.noPhysics = wasNoPhysics;
            ownCollision = false;
        }
        Vec3 actualMovement = player.position().subtract(positionBeforeMove);
        boolean plotKicked = trackedSubLevel != null && Sable.HELPER.getTrackingSubLevel(player) == null;
        if (plotKicked) {
            working = player.getDeltaMovement();
            target = working;
        }

        boolean onGround = !disableGrounding && (moved.onGround() || player.onGround());
        player.setOnGround(onGround);
        stepOffset += moved.rise();

        Vec3 actual = moved.collided();
        if (!plotKicked
                && (player.horizontalCollision || player.verticalCollision)
                && actualMovement.distanceToSqr(moved.displacement()) > COLLISION_EPSILON * COLLISION_EPSILON)
            actual = actualMovement;
        Vec3 shipNormal = plotKicked ? null : Cast.shipNormal(player, boxBeforeMove, intended);
        boolean shipSlide = shipNormal != null && Math.abs(shipNormal.y) < 1 - BIAS;
        headBlocked = !plotKicked && !shipSlide && intended.y > 0 && intended.y - actual.y > COLLISION_EPSILON;

        // collision response
        Vec3 normal = plotKicked || shipSlide ? null : collisionNormal(intended, actual);
        boolean wallContact = false;

        if (normal != null) {
            boolean bounce = !sliding;
            boolean bouncePossible = !sliding && goal.length() <= BOUNCE_INPUT_LIMIT;

            if (normal.y > 1 - BIAS && !Humanoid.bounceOnFlatGround) {
                bounce = false;
                bouncePossible = false;
            }

            Vec3 wallNormal = flat(normal);
            wallContact = !bouncePossible
                    && goal.length() > BOUNCE_INPUT_LIMIT
                    && Math.abs(normal.y) < WALL_NORMAL_LIMIT
                    && wallNormal.length() > BIAS
                    && working.dot(normal) < 0;

            Vec3 previous = working;
            Vec3 reflected = reflect(working, normal, bouncePossible ? Humanoid.elasticity : 0);
            double scale = bouncePossible ? BOUNCE_SCALE : 1;
            Vec3 bounced = reflected.length() > BIAS
                    ? reflected.normalize().scale(Math.min(working.length(), reflected.length()) * scale)
                    : Vec3.ZERO;

            Vec3 bouncedFlat = flat(bounced);
            double wallNormalSpeed = wallContact ? bouncedFlat.dot(wallNormal.normalize()) : 0;

            if (wallContact && wallNormalSpeed <= -Humanoid.maxSpeed) {
                double damping = Math.clamp(wallContactTime * WALL_CONTACT_DAMPING_RATE, 0, WALL_CONTACT_MAX_DAMPING);
                Vec3 normalPart = wallNormal.normalize().scale(wallNormalSpeed);
                Vec3 tangentPart = bouncedFlat.subtract(normalPart);
                Vec3 damped = tangentPart.add(normalPart.scale(Math.exp(-damping * delta)));

                bounced = new Vec3(damped.x, bounced.y, damped.z);
                wallContactTime += delta;
            } else {
                wallContactTime = 0;
            }

            boolean keepVertical = !bouncePossible || Math.abs(normal.y) < WALL_NORMAL_LIMIT;
            working = new Vec3(bounced.x, keepVertical ? working.y : bounced.y, bounced.z);

            if (bouncePossible || wallContact) target = working;
            if (grounded && working.y < 0) working = flat(working);

            if (bounce) {
                for (BounceListener listener : bounceListeners) listener.bounced(previous, normal, working);
            }
        }

        if (!wallContact) wallContactTime = 0;

        if (shipSlide && working.dot(shipNormal) < 0) {
            working = working.subtract(shipNormal.scale(working.dot(shipNormal)));
            target = target.subtract(shipNormal.scale(Math.min(0, target.dot(shipNormal))));
        }

        // late override
        if (velocityOverride != null) {
            working = velocityOverride;
            target = velocityOverride;
            velocityOverride = null;
        }

        for (Vec3 nudge : nudges) {
            working = working.add(nudge);
            target = target.add(nudge);
        }
        nudges.clear();

        if (Double.isNaN(target.x + target.y + target.z)) target = last;
        if (onGround && target.y < 0) target = target.with(Axis.Y, 0);

        Humanoid.velocity = target;
        publish(player, target);
        grounded = onGround;

        // state
        if (sliding) {
            Humanoid.state = Humanoid.State.SLIDING;
        } else if (working.y <= 0 && FixedSim.time - lastGroundedTime >= MIN_FALL_TIME && !onGround) {
            Humanoid.state = Humanoid.State.FALLING;
        } else if (onGround) {
            double horizontalSpeed = goal.scale(Humanoid.walkThreshold * 2).length();

            if (horizontalSpeed >= Humanoid.walkThreshold) Humanoid.state = Humanoid.State.RUNNING;
            else if (horizontalSpeed >= 1) Humanoid.state = Humanoid.State.WALKING;
            else Humanoid.state = Humanoid.State.IDLE;
        }
    }
}
