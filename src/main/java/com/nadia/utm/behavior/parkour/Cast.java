package com.nadia.utm.behavior.parkour;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.*;
import java.util.function.UnaryOperator;

public final class Cast {
    public static final double SPHERE_RADIUS = 0.125;
    private static final double SEAM_EPSILON = 0.002;
    private static final double PASS_MIN = 0.3;
    private static final double PASS_MAX = 2.0;
    private static final double PASS_STEP = 0.1;
    private static final double OVER_LOW = 1.55;
    private static final double OVER_HIGH = 1.8;
    private static final double CONTACT_SKIN = 1.0E-4;
    private static final double CONTACT_TOLERANCE = 1.0E-2;
    private static final double SHIP_MARGIN = 0.5;
    private static final double SHIP_STICK_DEPTH = 0.15;
    private static final double MAX_LIFT = 0.5;
    private static final double LEAN_ALLOWANCE = 0.25;
    private static final double SLOPE_ALLOWANCE = 0.4;
    private static final double ALLOWANCE_STEP = 0.1;
    public static final double MIN_FLOOR_NORMAL = Math.cos(Math.toRadians(60));
    private static final Map<Object, Stepped> STEPPED = new WeakHashMap<>();

    private record Stepped(long tick, Pose3d previous, Pose3d current) {
    }

    public record Hit(boolean hit, Vec3 pos, Vec3 normal, double length, double alpha) {
    }

    public static Hit ray(Vec3 from, Vec3 vec) {
        Hit exact = rayOnce(from, vec);
        if (exact.hit() || vec.lengthSqr() == 0) return exact;

        Vec3 direction = vec.normalize();
        Vec3 reference = Math.abs(direction.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 sideA = direction.cross(reference).normalize().scale(SEAM_EPSILON);
        Vec3 sideB = direction.cross(sideA).normalize().scale(SEAM_EPSILON);

        Hit best = exact;
        for (Vec3 shift : new Vec3[]{sideA, sideA.reverse(), sideB, sideB.reverse()}) {
            Hit hit = rayOnce(from.add(shift), vec);
            if (hit.hit() && (!best.hit() || hit.length() < best.length())) best = hit;
        }
        return best;
    }

    private static Hit rayOnce(Vec3 from, Vec3 vec) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        double length = vec.length();
        Vec3 to = from.add(vec);

        if (player == null || mc.level == null || length == 0) return new Hit(false, to, Vec3.ZERO, length, 1);

        BlockHitResult result = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        BlockHitResult tall = clipTall(mc.level, player, from, to);
        if (tall != null && (result.getType() == HitResult.Type.MISS || from.distanceToSqr(tall.getLocation()) < from.distanceToSqr(result.getLocation())))
            result = tall;
        Direction face = result.getDirection();
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        Vec3 pos = result.getLocation();
        SubLevel hitFrame = Sable.HELPER.getContaining(mc.level, result.getBlockPos());
        SubLevel rayFrame = Sable.HELPER.getContaining(mc.level, from);
        if (hitFrame != null) {
            pos = hitFrame.logicalPose().transformPosition(pos);
            normal = hitFrame.logicalPose().transformNormal(normal);
        }
        if (rayFrame != null) {
            pos = rayFrame.logicalPose().transformPositionInverse(pos);
            normal = rayFrame.logicalPose().transformNormalInverse(normal);
        }
        normal = normal.normalize();
        double distance = from.distanceTo(pos);

        List<Obb> moving = shipBoxes(player, new AABB(from, from).expandTowards(vec));
        moving.removeIf(obb -> !(obb.owner() instanceof AbstractContraptionEntity));
        Contact contact = sweep(new AABB(from, from), vec, moving);
        if (contact.time() < 1 && (result.getType() == HitResult.Type.MISS || contact.time() * length < distance))
            return new Hit(true, from.add(vec.scale(contact.time())), contact.normal(), contact.time() * length, contact.time());
        if (result.getType() == HitResult.Type.MISS) return new Hit(false, to, Vec3.ZERO, length, 1);

        return new Hit(true, pos, normal, distance, distance / length);
    }

    private static BlockHitResult clipTall(Level world, LocalPlayer player, Vec3 from, Vec3 to) {
        return BlockGetter.traverseBlocks(from, to, world, (level, pos) -> {
            BlockPos below = pos.below();
            VoxelShape shape = level.getBlockState(below).getCollisionShape(level, below, CollisionContext.of(player));
            if (shape.isEmpty() || shape.max(Direction.Axis.Y) <= 1) return null;

            return shape.clip(from, to, below);
        }, level -> null);
    }

    public static Hit sphere(Vec3 from, Vec3 vec, double sr) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        double length = vec.length();
        Vec3 to = from.add(vec);

        if (player == null || mc.level == null || length == 0) return new Hit(false, to, Vec3.ZERO, length, 1);

        double r = sr;
        AABB box = new AABB(from.x - r, from.y - r, from.z - r, from.x + r, from.y + r, from.z + r);
        Vec3 worldAllowed = Entity.collideBoundingBox(player, vec, box, mc.level, List.of());
        Hit world = worldContact(from, vec, worldAllowed, to);

        Contact ship = sweep(box, vec, shipBoxes(player, box.expandTowards(vec)));
        if (ship.time() >= 1) return world;

        Vec3 pos = from.add(vec.scale(ship.time())).subtract(ship.normal().scale(r));
        double distance = from.distanceTo(pos);
        if (world.hit() && world.length() <= distance) return world;

        return new Hit(true, pos, ship.normal(), distance, Math.min(1, distance / length));
    }

    public static Hit sphere(Vec3 from, Vec3 vec) {
        return sphere(from,vec,SPHERE_RADIUS);
    }

    private static Hit worldContact(Vec3 from, Vec3 vec, Vec3 allowed, Vec3 to) {
        double r = SPHERE_RADIUS;
        double length = vec.length();
        if (vec.subtract(allowed).lengthSqr() <= 1.0E-12) return new Hit(false, to, Vec3.ZERO, length, 1);

        double blockedX = Math.abs(vec.x) - Math.abs(allowed.x);
        double blockedY = Math.abs(vec.y) - Math.abs(allowed.y);
        double blockedZ = Math.abs(vec.z) - Math.abs(allowed.z);
        double maxBlocked = Math.max(blockedX, Math.max(blockedY, blockedZ));
        Vec3 center = from.add(allowed);
        Vec3 normal;
        Vec3 pos;

        if (maxBlocked == blockedX) {
            double sign = Math.signum(vec.x);
            normal = new Vec3(-sign, 0, 0);
            pos = center.add(sign * r, 0, 0);
        } else if (maxBlocked == blockedY) {
            double sign = Math.signum(vec.y);
            normal = new Vec3(0, -sign, 0);
            pos = center.add(0, sign * r, 0);
        } else {
            double sign = Math.signum(vec.z);
            normal = new Vec3(0, 0, -sign);
            pos = center.add(0, 0, sign * r);
        }

        double distance = from.distanceTo(pos);
        return new Hit(true, pos, normal, distance, Math.min(1, distance / length));
    }

    static Vec3 withPlotCollisions(LocalPlayer player, AABB box, Vec3 move, Vec3 allowed) {
        if (allowed.lengthSqr() == 0) return allowed;

        List<Obb> boxes = shipBoxes(player, box.expandTowards(allowed));
        if (boxes.isEmpty()) return allowed;

        Vec3[] parts = {new Vec3(0, allowed.y, 0), new Vec3(allowed.x, 0, 0), new Vec3(0, 0, allowed.z)};
        if (Math.abs(allowed.x) < Math.abs(allowed.z)) parts = new Vec3[]{parts[0], parts[2], parts[1]};

        Vec3 result = Vec3.ZERO;
        for (Vec3 part : parts) {
            Contact contact = sweep(box.move(result), part, boxes);
            Vec3 moved = part.scale(contact.time());
            result = result.add(moved);

            Vec3 normal = contact.normal();
            if (contact.time() < 1 && part.y == 0 && normal.y >= MIN_FLOOR_NORMAL) {
                Vec3 left = part.subtract(moved);
                Vec3 climb = new Vec3(left.x, -(normal.x * left.x + normal.z * left.z) / normal.y, left.z);
                result = result.add(climb.scale(sweep(box.move(result), climb, boxes).time()));
            } else if (contact.time() < 1 && slidable(part, normal)) {
                Vec3 left = part.subtract(moved);
                Vec3 slide = left.subtract(normal.scale(left.dot(normal)));
                if (part.y == 0) slide = new Vec3(slide.x, 0, slide.z);
                result = result.add(slide.scale(sweep(box.move(result), slide, boxes).time()));
            }
        }
        return result;
    }

    private static boolean slidable(Vec3 part, Vec3 normal) {
        if (part.y > 0) return true;
        return normal.y < MIN_FLOOR_NORMAL;
    }

    static Vec3 shipNormal(LocalPlayer player, AABB box, Vec3 move) {
        Contact contact = sweep(box, move, shipBoxes(player, box.expandTowards(move)));
        return contact.time() < 1 ? contact.normal() : null;
    }

    static Object shipUnder(LocalPlayer player) {
        AABB box = player.getBoundingBox();
        AABB feet = new AABB(box.minX, box.minY - SHIP_STICK_DEPTH, box.minZ, box.maxX, box.minY + SHIP_STICK_DEPTH, box.maxZ);
        for (Obb obb : shipBoxes(player, feet)) {
            if (overlaps(feet, obb)) return obb.owner();
        }
        return null;
    }

    public static void dropShip(Object frame) {
        STEPPED.remove(frame);
    }

    static boolean near(LocalPlayer player, Object frame, double reach) {
        return shipBoxes(player, player.getBoundingBox().inflate(reach)).stream().anyMatch(obb -> obb.owner() == frame);
    }

    static Vec3 shipPush(LocalPlayer player, Object carrier) {
        AABB start = player.getBoundingBox();
        Vec3 total = Vec3.ZERO;

        for (Obb obb : shipBoxes(player, start)) {
            if (obb.owner() == carrier) continue;

            AABB box = start.move(total);
            Vec3 center = box.getCenter();
            Vec3 drag = pose(obb.owner()).transformPosition(previousPose(obb.owner()).transformPositionInverse(center)).subtract(center);
            Contact contact = sweep(box.move(drag), drag.reverse(), List.of(obb));
            if (contact.time() >= 1) continue;

            double into = drag.reverse().scale(1 - contact.time()).dot(contact.normal());
            if (into < 0) total = total.add(contact.normal().scale(-into));
        }
        return total;
    }

    static Vec3 depenetration(LocalPlayer player) {
        AABB box = player.getBoundingBox();
        Vec3 total = Vec3.ZERO;

        for (Obb obb : shipBoxes(player, box)) {
            AABB moved = box.move(total);
            Vec3 offset = obb.center().subtract(moved.getCenter());
            double depth = Double.POSITIVE_INFINITY;
            Vec3 out = Vec3.ZERO;
            double lift = Double.POSITIVE_INFINITY;

            for (Vec3 axis : separatingAxes(obb)) {
                double distance = offset.dot(axis);
                double overlap = reach(moved, obb, axis) - Math.abs(distance);
                if (overlap < depth) {
                    depth = overlap;
                    out = axis.scale(distance > 0 ? -1 : 1);
                }
                if (Math.abs(axis.y) >= MIN_FLOOR_NORMAL && distance * axis.y < 0)
                    lift = Math.min(lift, overlap / Math.abs(axis.y));
            }

            if (depth > CONTACT_SKIN) total = total.add(lift <= MAX_LIFT ? new Vec3(0, lift, 0) : out.scale(depth));
        }
        return total;
    }

    static boolean walkableBelow(LocalPlayer player, AABB box, double depth) {
        Vec3 down = new Vec3(0, -depth, 0);
        if (Entity.collideBoundingBox(player, down, box, player.level(), List.of()).y > -depth + 1.0E-9) return true;

        for (Obb obb : shipBoxes(player, box.expandTowards(down))) {
            Contact contact = sweep(box, down, List.of(obb));
            if (contact.time() < 1 && contact.normal().y >= MIN_FLOOR_NORMAL) return true;
        }
        return false;
    }

    public static Pose3d pose(Object frame) {
        return stepped(frame).current();
    }

    public static Pose3d previousPose(Object frame) {
        return stepped(frame).previous();
    }

    static boolean removed(Object frame) {
        return frame instanceof SubLevel subLevel ? subLevel.isRemoved() : ((Entity) frame).isRemoved();
    }

    static Vec3 renderPose(Object frame, Vec3 local) {
        if (frame instanceof ClientSubLevel subLevel) return subLevel.renderPose().transformPosition(local);

        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        return interpolated(frame, partial).transformPosition(local);
    }

    private static Pose3d interpolated(Object frame, double partial) {
        if (frame instanceof SubLevel subLevel)
            return new Pose3d(subLevel.lastPose()).lerp(subLevel.logicalPose(), partial, new Pose3d());

        AbstractContraptionEntity contraption = (AbstractContraptionEntity) frame;
        Pose3d[] ends = new Pose3d[2];
        for (int end = 0; end < 2; end++) {
            Vec3 origin = contraption.toGlobalVector(Vec3.ZERO, end, end == 0);
            Vec3 x = contraption.toGlobalVector(new Vec3(1, 0, 0), end, end == 0).subtract(origin);
            Vec3 y = contraption.toGlobalVector(new Vec3(0, 1, 0), end, end == 0).subtract(origin);
            Vec3 z = contraption.toGlobalVector(new Vec3(0, 0, 1), end, end == 0).subtract(origin);
            Quaterniond rotation = new Quaterniond().setFromNormalized(new Matrix3d(x.x, x.y, x.z, y.x, y.y, y.z, z.x, z.y, z.z));
            ends[end] = new Pose3d(new Vector3d(origin.x, origin.y, origin.z), rotation, new Vector3d(), new Vector3d(1, 1, 1));
        }
        return ends[0].lerp(ends[1], partial, new Pose3d());
    }

    private static Stepped stepped(Object frame) {
        Stepped last = STEPPED.get(frame);
        if (last != null && last.tick() == Sim.tick) return last;

        double partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        double now = partial - Sim.accumulator * Physics.TPS;
        Pose3d previous = last != null && last.tick() == Sim.tick - 1
                ? last.current()
                : interpolated(frame, Math.clamp(now - Sim.TICK_DELTA * Physics.TPS, -1, 1));
        Pose3d current = interpolated(frame, Math.clamp(now, -1, 1));

        Stepped next = new Stepped(Sim.tick, previous, current);
        STEPPED.put(frame, next);
        return next;
    }

    public static boolean boxFree(LocalPlayer player, AABB box) {
        if (!player.level().noCollision(player, box)) return false;

        for (Obb obb : shipBoxes(player, box)) {
            if (overlaps(box, obb)) return false;
        }
        return true;
    }

    private record Obb(Vec3 center, Vec3[] axes, double[] half, Object owner) {
    }

    static Vec3 placementLift(LocalPlayer player, BlockPos pos, SubLevel placed, Direction face) {
        Pose3dc pose = pose(placed);
        Vec3 up = pose.transformNormal(Vec3.atLowerCornerOf(face.getNormal())).normalize();
        List<Obb> boxes = new ArrayList<>();
        VoxelShape shape = player.level().getBlockState(pos).getCollisionShape(player.level(), pos, CollisionContext.of(player));
        addBoxes(boxes, placed, pose, movementFrame(player), shape.move(pos.getX(), pos.getY(), pos.getZ()));

        AABB box = player.getBoundingBox();
        Vec3 total = Vec3.ZERO;
        for (Obb obb : boxes) {
            AABB moved = box.move(total);
            if (!overlaps(moved, obb)) continue;

            Vec3 offset = obb.center().subtract(moved.getCenter());
            double exit = Double.POSITIVE_INFINITY;
            for (Vec3 axis : separatingAxes(obb)) {
                double speed = up.dot(axis);
                if (Math.abs(speed) > 1.0E-6)
                    exit = Math.min(exit, (offset.dot(axis) + Math.copySign(reach(moved, obb, axis), speed)) / speed);
            }
            total = total.add(up.scale(exit + CONTACT_SKIN));
        }
        return boxFree(player, box.move(total)) ? total : Vec3.ZERO;
    }

    private record Contact(double time, Vec3 normal, Object owner) {
    }

    private static List<Obb> shipBoxes(LocalPlayer player, AABB bounds) {
        Level level = player.level();
        SubLevel frame = movementFrame(player);
        AABB worldBounds = frame == null ? bounds : transformBounds(bounds, frame.logicalPose()::transformPosition);
        AABB search = worldBounds.inflate(SHIP_MARGIN);
        List<Obb> boxes = new ArrayList<>();

        for (SubLevel subLevel : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(search))) {
            Pose3dc pose = pose(subLevel);
            AABB localBounds = transformBounds(search, pose::transformPositionInverse);

            for (VoxelShape shape : level.getBlockCollisions(player, localBounds)) {
                addBoxes(boxes, subLevel, pose, frame, shape);
            }
        }

        for (AbstractContraptionEntity contraption : level.getEntitiesOfClass(AbstractContraptionEntity.class, search)) {
            var body = contraption.getContraption();
            if (body == null) continue;

            Pose3dc pose = pose(contraption);
            BlockPos.betweenClosedStream(transformBounds(search, pose::transformPositionInverse)).forEach(at -> {
                var info = body.getBlocks().get(at);
                if (info == null) return;

                VoxelShape shape = info.state().getCollisionShape(body.getContraptionWorld(), at, CollisionContext.of(player));
                addBoxes(boxes, contraption, pose, frame, shape.move(at.getX(), at.getY(), at.getZ()));
            });
        }
        return boxes;
    }

    private static void addBoxes(List<Obb> boxes, Object owner, Pose3dc pose, SubLevel frame, VoxelShape shape) {
        for (AABB local : shape.toAabbs()) {
            Vec3 center = pose.transformPosition(local.getCenter());
            Vec3[] axes = {
                    pose.transformNormal(new Vec3(1, 0, 0)),
                    pose.transformNormal(new Vec3(0, 1, 0)),
                    pose.transformNormal(new Vec3(0, 0, 1))
            };

            if (frame != null) {
                center = frame.logicalPose().transformPositionInverse(center);
                for (int i = 0; i < 3; i++) axes[i] = frame.logicalPose().transformNormalInverse(axes[i]);
            }

            boxes.add(new Obb(center, axes,
                    new double[]{local.getXsize() / 2, local.getYsize() / 2, local.getZsize() / 2}, owner));
        }
    }

    private static List<Vec3> separatingAxes(Obb obb) {
        Vec3[] world = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};
        List<Vec3> axes = new ArrayList<>(15);
        Collections.addAll(axes, obb.axes());
        Collections.addAll(axes, world);

        for (Vec3 a : world) {
            for (Vec3 b : obb.axes()) {
                Vec3 cross = a.cross(b);
                if (cross.lengthSqr() > 1.0E-6) axes.add(cross.normalize());
            }
        }
        return axes;
    }

    private static double reach(AABB box, Obb obb, Vec3 axis) {
        double reach = box.getXsize() / 2 * Math.abs(axis.x)
                + box.getYsize() / 2 * Math.abs(axis.y)
                + box.getZsize() / 2 * Math.abs(axis.z);

        for (int i = 0; i < 3; i++) reach += obb.half()[i] * Math.abs(axis.dot(obb.axes()[i]));
        return reach;
    }

    public static boolean overlaps(AABB box, Obb obb) {
        Vec3 offset = obb.center().subtract(box.getCenter());

        for (Vec3 axis : separatingAxes(obb)) {
            if (Math.abs(offset.dot(axis)) >= reach(box, obb, axis) - CONTACT_SKIN) return false;
        }
        return true;
    }

    private static Contact sweep(AABB box, Vec3 move, List<Obb> boxes) {
        Contact best = new Contact(1, Vec3.ZERO, null);
        double length = move.length();
        if (length == 0) return best;

        for (Obb obb : boxes) {
            Vec3 offset = obb.center().subtract(box.getCenter());
            double entry = Double.NEGATIVE_INFINITY;
            double exit = Double.POSITIVE_INFINITY;
            Vec3 normal = Vec3.ZERO;

            for (Vec3 axis : separatingAxes(obb)) {
                double reach = reach(box, obb, axis);
                double distance = offset.dot(axis);
                double speed = move.dot(axis);

                if (Math.abs(speed) < 1.0E-12) {
                    if (Math.abs(distance) >= reach - 1.0E-7) entry = Double.POSITIVE_INFINITY;
                    continue;
                }

                double first = (distance - reach) / speed;
                double second = (distance + reach) / speed;
                if (Math.min(first, second) > entry) {
                    entry = Math.min(first, second);
                    normal = axis.scale(-Math.signum(speed));
                }
                exit = Math.min(exit, Math.max(first, second));
            }

            if (entry >= exit || entry > 1 || entry * length < -CONTACT_TOLERANCE) continue;

            double time = Math.max(0, entry - CONTACT_SKIN / length);
            if (time < best.time()) best = new Contact(time, normal, obb.owner());
        }
        return best;
    }

    private static SubLevel movementFrame(LocalPlayer player) {
        return Sable.HELPER.getContaining(player.level(), player.position());
    }

    public static AABB transformBounds(AABB box, UnaryOperator<Vec3> transform) {
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;

        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    Vec3 point = transform.apply(new Vec3(
                            x == 0 ? box.minX : box.maxX,
                            y == 0 ? box.minY : box.maxY,
                            z == 0 ? box.minZ : box.maxZ
                    ));
                    minX = Math.min(minX, point.x);
                    minY = Math.min(minY, point.y);
                    minZ = Math.min(minZ, point.z);
                    maxX = Math.max(maxX, point.x);
                    maxY = Math.max(maxY, point.y);
                    maxZ = Math.max(maxZ, point.z);
                }
            }
        }

        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static boolean spaceFree(Vec3 feet) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;

        AABB box = player.getDimensions(player.getPose()).makeBoundingBox(feet);
        return boxFree(player, box);
    }

    public static boolean passableAhead(Vec3 feet, Vec3 dir) {
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 1.0E-9) return false;
        flat = flat.normalize();

        for (double distance = PASS_MIN; distance <= PASS_MAX + 1.0E-9; distance += PASS_STEP) {
            if (slopedSpaceFree(feet.add(flat.scale(distance)))) return true;
        }
        return false;
    }

    static boolean corridorFree(LocalPlayer player, Vec3 from, Vec3 dir, double distance, double floor, double height) {
        Vec3 flat = new Vec3(dir.x, 0, dir.z).normalize();
        double half = player.getBbWidth() / 2;
        for (double travelled = 0; travelled < distance + half; travelled += half) {
            Vec3 at = from.add(flat.scale(Math.min(travelled, distance)));
            if (!boxFree(player, new AABB(at.x - half, floor, at.z - half, at.x + half, floor + height, at.z + half)))
                return false;
        }
        return true;
    }

    public static boolean openOver(LocalPlayer player, Vec3 dir, double reach) {
        Vec3 flat = new Vec3(dir.x, 0, dir.z).normalize();
        double half = player.getBbWidth() / 2;
        double scale = Actor.heightScale(player);
        for (double distance = 0; distance <= reach; distance += PASS_STEP) {
            Vec3 at = player.position().add(flat.scale(distance));
            if (!boxFree(player, new AABB(at.x - half, at.y + OVER_LOW * scale, at.z - half,
                    at.x + half, at.y + OVER_HIGH * scale, at.z + half))) return false;
        }
        return true;
    }

    public static boolean leaningBoxFree(LocalPlayer player, AABB box) {
        if (boxFree(player, box)) return true;
        if (!player.level().noCollision(player, box)) return false;

        for (double shift = ALLOWANCE_STEP; shift <= LEAN_ALLOWANCE + ALLOWANCE_STEP / 2; shift += ALLOWANCE_STEP) {
            double nudge = Math.min(shift, LEAN_ALLOWANCE);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (boxFree(player, box.move(side.getStepX() * nudge, 0, side.getStepZ() * nudge))) return true;
            }
        }
        return false;
    }

    private static boolean slopedSpaceFree(Vec3 feet) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;

        AABB box = player.getDimensions(player.getPose()).makeBoundingBox(feet);
        if (boxFree(player, box)) return true;
        if (!player.level().noCollision(player, box)) return false;

        for (double lift = ALLOWANCE_STEP; lift <= SLOPE_ALLOWANCE + 1.0E-9; lift += ALLOWANCE_STEP) {
            if (boxFree(player, box.move(0, lift, 0))) return true;
        }
        return false;
    }

    public static boolean columnFree(AABB box) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && boxFree(player, box);
    }

    public static boolean pathFree(LocalPlayer player, Vec3 rootFrom, Vec3 rootTo) {
        double rootHeight = Actor.rootHeight(player);
        Vec3 from = rootFrom.subtract(0, rootHeight, 0);
        Vec3 corner = new Vec3(from.x, rootTo.y - rootHeight, from.z);
        Vec3 to = rootTo.subtract(0, rootHeight, 0);

        var dimensions = player.getDimensions(player.getPose());
        AABB rise = dimensions.makeBoundingBox(from).expandTowards(corner.subtract(from));
        AABB slide = dimensions.makeBoundingBox(corner).expandTowards(to.subtract(corner));

        return leaningBoxFree(player, rise) && leaningBoxFree(player, slide);
    }

    static Object shipNear(LocalPlayer player, Vec3 point) {
        List<Obb> boxes = shipBoxes(player, new AABB(point, point).inflate(SPHERE_RADIUS));
        return boxes.isEmpty() ? null : boxes.getFirst().owner();
    }
}
