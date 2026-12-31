package com.nadia.utm.behavior.parkour;

import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.behavior.parkour.gear.grappler.Grappler;
import com.nadia.utm.config.utmServerConfig;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.function.UnaryOperator;

import static com.nadia.utm.behavior.parkour.States.*;

public final class Physics {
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
    private static final double TERMINAL_HORIZONTAL = 5000 * Actor.SCALE;
    private static final double TERMINAL_FALL = -210 * Actor.SCALE;
    private static final double TERMINAL_RISE = 500 * Actor.SCALE;
    private static final double COLLISION_EPSILON = 1.0E-6;
    private static final double GROUNDED_STEP_HEIGHT = 0.85;
    private static final double POWERSLIDE_STEP_HEIGHT = 1.5;
    private static final double AIRBORNE_STEP_HEIGHT = 0.85;
    private static final double GROUND_SNAP_SPEED = 1 * Actor.SCALE;
    private static final double GROUNDED_MARGIN = 1 * Actor.SCALE;
    private static final double STAIR_SNAP_MARGIN = 0.6;
    private static final double GROUND_PROBE = 1.0E-3;
    private static final double STAIR_INFLUENCE = 20;
    static final double TPS = 20;
    private static final double STICK_PROBE = 0.01;
    private static final double VANILLA_GRAVITY = 32;
    private static final double FAN_CATCH_UP = 8;
    private static final double WIND_HOLD = 0.15;
    private static final double PLATFORM_HOLD = 0.075;
    private static final double DEFAULT_FRICTION = 0.6;
    private static final double WORLD_PROBE = 0.15;
    private static final double SHIP_REACH = 3;
    private static final double FLOOR_PROBE = 0.5000001;
    private static final double HONEY_REACH = 0.01;
    private static final double HONEY_SLIDE_SPEED = 1;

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
    public static Object ship = null;
    static SubLevel pinShip = null;
    static Vec3 pinSpot = Vec3.ZERO;
    static SubLevel standShip = null;
    static Vec3 standSpot = Vec3.ZERO;
    static double pinUntil = -1;
    private static int lostSteps = 0;
    private static Object anchorOwner = null;
    private static Pose3d anchor = null;

    private static boolean headBlocked = false;
    private static Vec3 published = Vec3.ZERO;
    private static Vec3 velocityOverride = null;
    private static Vec3 velocityOverride2 = null;
    private static final List<Vec3> nudges = new ArrayList<>();
    private static final List<BounceListener> bounceListeners = new ArrayList<>();
    private static BlockPos placementPushOut = null;
    private static Direction placementFace = Direction.UP;
    private static Vec3 wind = Vec3.ZERO;
    private static double windUntil = -1;
    private static Vec3 platform = Vec3.ZERO;
    private static double platformUntil = -1;
    private static Vec3 carryMotion = Vec3.ZERO;
    private static long carryTick = -1;
    private static Vec3 shipVelocity = Vec3.ZERO;

    // api
    static double surfaceFactor(LocalPlayer player, ToDoubleFunction<Block> factor) {
        Vec3 position = ship instanceof SubLevel subLevel ? Cast.pose(subLevel).transformPositionInverse(player.position()) : player.position();
        double inside = factor.applyAsDouble(player.level().getBlockState(BlockPos.containing(position)).getBlock());
        return inside != 1 ? inside : factor.applyAsDouble(player.level().getBlockState(BlockPos.containing(position.subtract(0, FLOOR_PROBE, 0))).getBlock());
    }

    static void follow(LocalPlayer player) {
        if (Sim.time < pinUntil && pinShip != null && !pinShip.isRemoved()) {
            SubLevel pinned = pinShip;
            ship = pinned;
            player.setPos(Cast.pose(pinned).transformPosition(pinSpot));
            Actor.bodyVelocity = Vec3.ZERO;
            publish(player, Actor.bodyVelocity);
            anchorOwner = null;
            return;
        }

        SubLevel plot = Sable.HELPER.getContaining(player.level(), player.position());
        if (plot != null) {
            ship = plot;
            player.setPos(Cast.pose(plot).transformPosition(player.position()));
            return;
        }
        if (ship != null && Cast.removed(ship)) {
            SubLevel lost = ship instanceof SubLevel subLevel && subLevel.getLevel() == player.level() && lostSteps++ < 600 ? subLevel : null;
            SubLevelContainer container = SubLevelContainer.getContainer(player.level());
            SubLevel found = lost == null || container == null ? null : container.getSubLevel(lost.getUniqueId());

            if (lost == null) ship = null;
            else if (found == null || found.isRemoved()) {
                Actor.bodyVelocity = Vec3.ZERO;
                publish(player, Actor.bodyVelocity);
                return;
            } else {
                player.setPos(Cast.pose(found).transformPosition(lost.logicalPose().transformPositionInverse(player.position())));
                ship = found;
                anchorOwner = null;
            }
        }
        lostSteps = 0;
        if (ship != null) ride(player);

        SubLevel placed = placementPushOut == null ? null : Sable.HELPER.getContaining(player.level(), placementPushOut);
        if (placed != null) {
            Vec3 lift = Cast.placementLift(player, placementPushOut, placed, placementFace);
            placementPushOut = null;
            if (lift.lengthSqr() > 0) {
                player.setPos(player.position().add(lift));
                Vec3 up = lift.normalize();
                Actor.bodyVelocity = Actor.bodyVelocity.subtract(up.scale(Math.min(0, Actor.bodyVelocity.dot(up))));
                publish(player, Actor.bodyVelocity);
            }
        }

        Vec3 push = Cast.shipPush(player, ship);
        player.setPos(player.position().add(Entity.collideBoundingBox(player, push, player.getBoundingBox(), player.level(), List.of())));
        Vec3 overlap = Cast.depenetration(player);
        player.setPos(player.position().add(Entity.collideBoundingBox(player, overlap, player.getBoundingBox(), player.level(), List.of())));

        if (push.lengthSqr() == 0) return;
        Vec3 away = push.normalize();
        Actor.bodyVelocity = Actor.bodyVelocity.subtract(away.scale(Math.min(0, Actor.bodyVelocity.dot(away))));
        publish(player, Actor.bodyVelocity);
    }

    private static void ride(LocalPlayer player) {
        Pose3d from = anchorOwner == ship ? anchor : Cast.previousPose(ship);
        Pose3d to = new Pose3d(Cast.pose(ship));
        anchorOwner = ship;
        anchor = to;
        UnaryOperator<Vec3> point = v -> to.transformPosition(from.transformPositionInverse(v));
        UnaryOperator<Vec3> direction = v -> to.transformNormal(from.transformNormalInverse(v));

        shipVelocity = motion(ship, player.position());
        Vec3 carried = point.apply(player.position()).subtract(player.position());
        player.setPos(player.position().add(Entity.collideBoundingBox(player, carried, player.getBoundingBox(), player.level(), List.of())));

        Vec3 look = Actor.rootLook(player);
        Vec3 turned = direction.apply(look);
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-turned.x, turned.z) - Math.atan2(-look.x, look.z)));
        player.setYRot(player.getYRot() + yaw);
        player.yRotO += yaw;

        Actor.carry(point, direction);
        for (ActorFunction function : ActorFunction.ALL) {
            if (function instanceof MovementState state) state.carry(point, direction);
        }
    }

    static void attach(LocalPlayer player) {
        standShip = ship instanceof SubLevel standing ? standing : null;
        if (standShip != null) standSpot = Cast.pose(standShip).transformPositionInverse(player.position());
        if (lostSteps > 0 || climb.active() || States.pipeClimb.active()) return;

        Object next;
        if (wallrun.active()) next = Cast.shipNear(player, Wallrun.pos);
        else {
            Object under = Actor.bodyVelocity.y <= 0 ? Cast.shipUnder(player) : null;
            boolean landed = grounded && Entity.collideBoundingBox(player, new Vec3(0, -WORLD_PROBE, 0), player.getBoundingBox(), player.level(), List.of()).y > -WORLD_PROBE;
            boolean kept = ship != null && !landed && Cast.near(player, ship, SHIP_REACH);
            next = under != null ? under : kept ? ship : null;
        }
        if (next instanceof AbstractContraptionEntity contraption) contraption.registerColliding(player);
        if (next == ship) return;

        Vec3 gained = next == null ? shipVelocity : flat(motion(next, player.position())).reverse();
        shipVelocity = next == null ? Vec3.ZERO : motion(next, player.position());

        //noinspection ConstantValue because ship is dynamic
        if (next == null && ship != null) dropShip();

        ship = next;
        Actor.bodyVelocity = Actor.bodyVelocity.add(gained);
        if (next != null && !wallrun.active())
            Actor.bodyVelocity = Actor.bodyVelocity.with(Axis.Y, Math.min(0, Actor.bodyVelocity.y));
        publish(player, Actor.bodyVelocity);
    }

    public static void dropShip() { // this seems to work ok. note to me: if we start falling off of ships again when unsitting check Here
        anchorOwner = null;
        anchor = null;
        shipVelocity = Vec3.ZERO;

        if (ship == null) return;

        Cast.dropShip(ship);
    }

    public static void nudge(Vec3 impulse) {
        nudges.add(impulse);
    }

    public static void queuePushFromPlace(BlockPos pos, Direction face) {
        placementFace = face;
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

    public static boolean controls(Entity entity) {
        return entity != null && entity == Actor.bound && utmServerConfig.parkourEnabled() && !Actor.vanillaDriven(Actor.bound);
    }

    public static Vec3 perTickVelocity() {
        return Actor.bodyVelocity.scale(1 / TPS);
    }

    public static void airflow(Vec3 previous, Vec3 next) {
        Vec3 push = next.subtract(previous);
        nudges.add(push.scale(TPS * Actor.gravity / VANILLA_GRAVITY));
        wind = flat(previous.add(push.scale(FAN_CATCH_UP)).scale(TPS));
        windUntil = Sim.time + WIND_HOLD;
    }

    public static boolean controlsAt(Vec3 position) {
        return controls(Actor.bound) && Actor.bound.position().equals(position);
    }

    public static void carry(Vec3 perTick) {
        if (!grounded) return;
        long tick = Actor.bound.level().getGameTime();
        if (tick != carryTick) {
            carryTick = tick;
            carryMotion = Vec3.ZERO;
        }
        carryMotion = carryMotion.add(perTick);
        platform = carryMotion.scale(TPS);
        platformUntil = Sim.time + PLATFORM_HOLD;
    }

    public static boolean isGrounded(LocalPlayer player) {
        return player.onGround() && Actor.state != Actor.State.JUMPING && !disableGrounding && !Actor.vaultLaunching();
    }

    public static boolean hasGroundSupport(LocalPlayer player) {
        return standing(player, player.getBoundingBox());
    }

    public static void reset(LocalPlayer player) {
        Actor.resetBody();
        published = player.getDeltaMovement();
        Actor.bodyVelocity = published.scale(TPS);
        nudges.clear();
        velocityOverride = null;
        velocityOverride2 = null;
        placementPushOut = null;
        headBlocked = false;
        grounded = player.onGround();
        lastGroundedTime = Sim.time;
        lastUngroundedTime = Sim.time;
        wallContactTime = 0;
        stepOffset = 0;
        wind = Vec3.ZERO;
        windUntil = -1;
        platform = Vec3.ZERO;
        platformUntil = -1;
        shipVelocity = Vec3.ZERO;
        anchorOwner = null;
    }

    public static void adoptExternalVelocity(LocalPlayer player) {
        Vec3 current = player.getDeltaMovement();
        if (current.equals(published)) return;

        Actor.bodyVelocity = current.lengthSqr() == 0 ? Vec3.ZERO : Actor.bodyVelocity.add(current.subtract(published).scale(TPS));
        publish(player, Actor.bodyVelocity);
    }

    public static void adoptPacketVelocity(LocalPlayer player, Vec3 perTick) {
        Vec3 velocity = perTick.scale(TPS);
        // server velocity is Stale its annoying
        if (velocity.y < 0) velocity = velocity.with(Axis.Y, Math.clamp(Actor.bodyVelocity.y, velocity.y, 0));
        Actor.bodyVelocity = velocity;
        publish(player, velocity);
    }

    // helpers
    private static Vec3 motion(Object frame, Vec3 at) {
        Vec3 local = Cast.previousPose(frame).transformPositionInverse(at);
        return Cast.pose(frame).transformPosition(local).subtract(at).scale(1 / Sim.TICK_DELTA);
    }

    private static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0, v.z);
    }

    private static void publish(LocalPlayer player, Vec3 velocity) {
        published = velocity.scale(1 / TPS);
        player.setDeltaMovement(published);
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
            return blockedX >= blockedZ ? new Vec3(-Math.signum(intended.x), 0, 0) : new Vec3(0, 0, -Math.signum(intended.z));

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
        return Math.abs(intended.x) - Math.abs(collided.x) > COLLISION_EPSILON || Math.abs(intended.z) - Math.abs(collided.z) > COLLISION_EPSILON;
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

    private static MoveResult moveBody(LocalPlayer player, Vec3 intended, double verticalSpeed, boolean wasGrounded, boolean jumping, boolean fast) {
        if (player.noPhysics) return new MoveResult(intended, intended, wasGrounded, 0);

        AABB box = player.getBoundingBox();
        Vec3 collided = collide(player, box, intended);
        if (vault.active() && Cast.passableAhead(player.position(), intended)) {
            collided = new Vec3(intended.x, collided.y, intended.z);
        }
        double rise = 0;
        boolean canSnap = !disableGrounding && !jumping && verticalSpeed <= GROUND_SNAP_SPEED;

        if (canSnap && blockedHorizontally(intended, collided)) {
            Vec3 stepped = stepUp(player, box, intended, collided, powerslide.active() ? POWERSLIDE_STEP_HEIGHT : wasGrounded ? GROUNDED_STEP_HEIGHT : AIRBORNE_STEP_HEIGHT);
            if (stepped != null) {
                collided = stepped;
                rise = wasGrounded && (!fast || powerslide.active()) ? stepped.y : 0;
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
        if (lostSteps > 0) return;
        double delta = Sim.TICK_DELTA;
        stepOffset -= stepOffset * Math.min(delta * STAIR_INFLUENCE, 1);

        var chunk = player.chunkPosition();
        if (!player.level().getChunkSource().hasChunk(chunk.x, chunk.z) || Minecraft.getInstance().screen instanceof ReceivingLevelScreen) {
            return;
        }

        if (Actor.physicsPaused || Actor.state == Actor.State.NO_PHYSICS) {
            if (Actor.physicsPaused) {
                if (velocityOverride2 != null) {
                    Actor.bodyVelocity = velocityOverride2;
                    velocityOverride2 = null;
                } else if (velocityOverride != null) {
                    Actor.bodyVelocity = velocityOverride;
                    velocityOverride = null;
                }
                publish(player, Actor.bodyVelocity);
            }
            return;
        }

        Vec3 last = Actor.bodyVelocity;
        Vec3 working = last;

        if (velocityOverride2 != null) {
            working = velocityOverride2;
            velocityOverride2 = null;
        }

        // gravity
        boolean jumping = Actor.state == Actor.State.JUMPING;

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

        boolean swinging = Gear.GRAPPLER.swinging();
        boolean gliding = States.glide.active();
        if (!bubbled && !swim.active() && !gliding)
            working = working.subtract(0, Actor.gravity * (swinging ? (Gear.GRAPPLER.getSwingGravity()) : 1) * delta, 0);

        // ground
        grounded = isGrounded(player);
        if (grounded) {
            lastGroundedTime = Sim.time;
            if (working.y <= 0 && !bubbled && !swim.active()) working = working.with(Axis.Y, -Actor.gravity * delta);
        } else {
            lastUngroundedTime = Sim.time;
        }

        if (headBlocked) working = working.with(Axis.Y, Math.min(0, working.y));

        if (!grounded && player.horizontalCollision && BlockPos.betweenClosedStream(player.getBoundingBox().inflate(HONEY_REACH))
                .anyMatch(at -> player.level().getBlockState(at).is(Blocks.HONEY_BLOCK)))
            working = working.with(Axis.Y, Math.max(working.y, -HONEY_SLIDE_SPEED));

        double grip = 1;
        if (grounded) {
            Vec3 below = player.position().subtract(0, FLOOR_PROBE, 0);
            if (ship != null) below = Cast.pose(ship).transformPositionInverse(below);
            BlockPos floor = BlockPos.containing(below);
            double friction = player.level().getBlockState(floor).getFriction(player.level(), floor, player);
            grip = Math.min(1, (1 - friction) / (1 - DEFAULT_FRICTION));
        }

        if (bubbled) {
            boolean dragDown = column.getValue(BubbleColumnBlock.DRAG_DOWN);
            boolean surface = player.level().getBlockState(player.blockPosition().above()).isAir();
            double y = dragDown ? Math.max(surface ? -18 : -6, working.y - 12 * delta) : Math.min(surface ? 36 : 14, working.y + (surface ? 40 : 24) * delta);
            working = working.with(Axis.Y, y);
        }

        if (swim.active()) working = Swim.modifyVelocity(player, working, delta);
        if (gliding) working = Glide.modifyVelocity(player, working, delta);

        // drag
        if (!swim.active() && !gliding && working.length() > 0 && (!grounded || Sim.time - lastUngroundedTime > BUNNY_HOP_WINDOW)) {
            double drag = grounded ? Actor.groundedDrag * grip : Actor.airDrag;
            if (swinging) drag *= Grappler.SWING_DRAG;

            Vec3 flow = Sim.time < windUntil ? wind : Vec3.ZERO;
            working = flow.add(applyDrag(working.subtract(flow), drag, delta));
        }

        // movement influence
        Vec3 goal = Actor.moveInput;
        double influence = grounded ? Actor.groundedMoveInfluence * grip : Actor.moveInfluence;
        double angledInfluence = 1;
        Vec3 horizontal = flat(working);

        if (horizontal.length() > Actor.walkSpeed) angledInfluence = Math.min(1 - horizontal.normalize().dot(goal), 1);

        if (goal.lengthSqr() > 0 && !swinging && !swim.active() && !gliding) {
            Vec3 dir = goal.normalize().scale(Actor.walkSpeed * Actor.inputScale);
            double speed = Math.min(delta * RAW_INFLUENCE_FACTOR * influence * angledInfluence, 1);

            Vec3 blended = working.lerp(last, angledInfluence).lerp(dir, speed);
            working = new Vec3(blended.x, working.y, blended.z);
        }

        working = Gear.GRAPPLER.constrain(player, working, delta);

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

        if (Sim.time < platformUntil) intended = intended.add(platform.scale(delta));
        if (!jumping && working.y <= 0 && Crouch.edgeProtected()) intended = Crouch.backOffFromEdge(player, intended);

        MoveResult moved = moveBody(player, intended, working.y, grounded, jumping || bubbled, working.length() > Actor.walkSpeed * 2);

        Vec3 positionBeforeMove = player.position();
        AABB boxBeforeMove = player.getBoundingBox();
        player.setDeltaMovement(working.scale(1 / TPS));
        ownCollision = true;
        ownMove = moved.displacement();
        boolean wasNoPhysics = player.noPhysics;
        moveGrounded = moved.onGround();
        Vec3 request = ship == null && moved.onGround() && moved.displacement().y <= 0 ? moved.displacement().add(0, -STICK_PROBE, 0) : moved.displacement();
        try {
            player.noPhysics = wasNoPhysics || vault.active() && Cast.passableAhead(player.position(), intended);
            player.move(MoverType.SELF, request);
        } finally {
            player.noPhysics = wasNoPhysics;
            ownCollision = false;
        }
        Vec3 actualMovement = player.position().subtract(positionBeforeMove);

        boolean onGround = !disableGrounding && !Actor.vaultLaunching() && (moved.onGround() || player.onGround());

        player.setOnGround(onGround);
        stepOffset += moved.rise();

        Vec3 actual = moved.collided();
        if ((player.horizontalCollision || player.verticalCollision) && actualMovement.distanceToSqr(moved.displacement()) > COLLISION_EPSILON * COLLISION_EPSILON)
            actual = actualMovement;
        Vec3 shipNormal = Cast.shipNormal(player, boxBeforeMove, intended);
        boolean shipWall = shipNormal != null && Math.abs(shipNormal.y) < WALL_NORMAL_LIMIT;
        boolean shipFloor = shipNormal != null && shipNormal.y >= Cast.MIN_FLOOR_NORMAL;
        boolean shipSlide = shipNormal != null && !shipWall && !shipFloor && Math.abs(shipNormal.y) < 1 - BIAS;
        headBlocked = !shipWall && !shipSlide && intended.y > 0 && intended.y - actual.y > COLLISION_EPSILON;

        // collision response
        Vec3 normal = shipSlide || shipFloor ? null : shipWall ? shipNormal : collisionNormal(intended, actual);
        boolean wallContact = false;

        if (normal != null) {
            boolean bounce = true;
            boolean bouncePossible = goal.length() <= BOUNCE_INPUT_LIMIT;

            if (normal.y > 1 - BIAS) {
                bounce = false;
                bouncePossible = false;
            }

            Vec3 wallNormal = flat(normal);
            wallContact = !bouncePossible && goal.length() > BOUNCE_INPUT_LIMIT && Math.abs(normal.y) < WALL_NORMAL_LIMIT && wallNormal.length() > BIAS && working.dot(normal) < 0;

            Vec3 previous = working;
            Vec3 reflected = reflect(working, normal, bouncePossible ? Actor.elasticity : 0);
            double scale = bouncePossible ? BOUNCE_SCALE : 1;
            Vec3 bounced = reflected.length() > BIAS ? reflected.normalize().scale(Math.min(working.length(), reflected.length()) * scale) : Vec3.ZERO;

            Vec3 bouncedFlat = flat(bounced);
            double wallNormalSpeed = wallContact ? bouncedFlat.dot(wallNormal.normalize()) : 0;

            if (wallContact && wallNormalSpeed <= -Actor.MAX_MOMENTUM) {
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

        if (Sim.time < platformUntil && (jumping || !grounded)) {
            working = working.add(platform);
            target = target.add(platform);
            platformUntil = -1;
        }

        if (Double.isNaN(target.x + target.y + target.z)) target = last;

        if (!grounded && moved.onGround() && last.y < -6 && !Binds.isDown(Binds.Bind.CROUCH)) {
            Vec3 below = player.position().subtract(0, 0.2, 0);
            if (ship != null) below = Cast.pose(ship).transformPositionInverse(below);
            BlockState landing = player.level().getBlockState(BlockPos.containing(below));
            double restitution = landing.is(Blocks.SLIME_BLOCK) ? 1 : landing.getBlock() instanceof BedBlock ? 0.5 : 0;
            if (restitution > 0) {
                target = target.with(Axis.Y, -last.y * restitution);
                working = working.with(Axis.Y, target.y);
                onGround = false;
                player.setOnGround(false);
                Actor.state = Actor.State.FALLING;
            }
        }

        if (onGround && target.y < 0) target = target.with(Axis.Y, 0);

        if (Crouch.holdEdge(player, jumping)) {
            target = Vec3.ZERO;
            working = Vec3.ZERO;
            onGround = true;
            player.setOnGround(true);
        }

        Actor.bodyVelocity = target;
        publish(player, target);
        grounded = onGround;

        // state
        if (working.y <= 0 && Sim.time - lastGroundedTime >= MIN_FALL_TIME && !onGround) {
            Actor.state = Actor.State.FALLING;
        } else if (onGround) {
            double horizontalSpeed = goal.scale(Actor.walkThreshold * 2).length();

            if (horizontalSpeed >= Actor.walkThreshold) Actor.state = Actor.State.RUNNING;
            else if (horizontalSpeed >= 1) Actor.state = Actor.State.WALKING;
            else Actor.state = Actor.State.IDLE;
        }
    }
}
