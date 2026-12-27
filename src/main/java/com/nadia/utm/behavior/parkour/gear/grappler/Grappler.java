package com.nadia.utm.behavior.parkour.gear.grappler;

import com.nadia.utm.behavior.parkour.Actor;
import com.nadia.utm.behavior.parkour.Binds;
import com.nadia.utm.behavior.parkour.Cast;
import com.nadia.utm.behavior.parkour.Sim;
import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.behavior.parkour.gear.GearItem;
import com.nadia.utm.behavior.parkour.gear.GearModel;
import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.client.renderer.gear.GrappleRopes;
import com.nadia.utm.config.utmClientConfig;
import com.nadia.utm.networking.payloads.EntityPullPayload;
import com.nadia.utm.networking.payloads.RopePayload;
import com.nadia.utm.registry.item.utmItems;
import com.nadia.utm.registry.model.utmModels;
import com.nadia.utm.registry.tags.utmTags;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.nadia.utm.behavior.parkour.States.swing;

public class Grappler extends Gear {
    public enum Phase {IDLE, THROWING, SWINGING, RECOVERING}

    @Override
    public GearItem item() {
        return utmItems.GRAPPLER.get();
    }

    public record Part(PartialModel model, GearModel.Limb limb) implements GearModel.PartBase {
        @Override
        public Vec3 offset() {
            return new Vec3(-5.5, 0, 12);
        }

        @Override
        public Vec3 rotation() {
            return Vec3.ZERO;
        }

        @Override
        public Vec3 tip() {
            return new Vec3(-0.0407, -0.2515, -0.2487);
        }

        @Override
        public boolean wiggles() {
            return model() == utmModels.GRAPPLER_ANTENNAE;
        }
    }

    private record Anchor(Vec3 local, SubLevel ship, boolean swingable, boolean reelable, LivingEntity entity) {
        Anchor(Vec3 local, SubLevel ship, boolean swingable, boolean reelable) {
            this(local, ship, swingable, reelable, null);
        }

        Vec3 position() {
            if (entity != null) return entity.position().add(0, entity.getBbHeight() * ENTITY_ANCHOR_HEIGHT, 0);
            return ship == null ? local : ship.logicalPose().transformPosition(local);
        }

        Vec3 velocity() {
            if (entity != null) return entity.getDeltaMovement().scale(20);
            if (ship == null) return Vec3.ZERO;
            return position().subtract(ship.lastPose().transformPosition(local)).scale(20);
        }

        boolean removed() {
            if (entity != null) return !entity.isAlive();
            return ship != null && ship.isRemoved();
        }
    }

    public static final double SWING_GRAVITY = 1.6;
    private static final double ENTITY_ANCHOR_HEIGHT = 0.6;
    private static final double ENTITY_AIM_MARGIN = 0.3;
    public static final double SWING_DRAG = 0.25;

    private static final double MAX_DISTANCE = 90 * Actor.SCALE;
    private static final double MIN_DISTANCE = 4 * Actor.SCALE;
    private static final double AIM_EXTRA = 10 * Actor.SCALE;
    private static final double AIM_DOT = 1 - 1.5 / 90;
    private static final double AIM_RETAIN_DOT = 1 - 3.0 / 90; //used to bne 3.5
    private static final double CLEAR_RADIUS = 10 * Actor.SCALE;
    private static final double RESCAN_DISTANCE = 8;
    private static final double RESCAN_INTERVAL = 1;
    private static final double THROW_SPEED = 300 * Actor.SCALE;
    public static final double WINDUP = 0.2;
    private static final double RECOVERY = 0.3;
    private static final double PULL_FORCE = 35 * Actor.SCALE;
    private static final double LEVEL_ONE_PULL = 1.25;
    private static final double SLACK_REMOVED = 2 * Actor.SCALE;
    private static final double REEL_SPEED = 50 * Actor.SCALE;
    private static final double SPEED_LOSS = 0.05;
    private static final double HALF_BLOCK = 0.5;
    private static final double TANGENT_ASSIST = 0.1;
    private static final double ROPE_MARGIN = 0.1 * Actor.SCALE;
    private static final double BIAS = 0.01 * Actor.SCALE;

    private final List<Anchor> points = new ArrayList<>();
    private Level scanLevel;
    private Vec3 scanOrigin = Vec3.ZERO;
    private double scanTime = 0;

    public int renderAmmo = 0;

    public Phase phase = Phase.IDLE;
    private Anchor target;
    public double throwStart = 0;
    public double phaseEnd = 0;
    private double swingTime = 0;
    public double offsetScale = 0;
    private double length = 0;
    private double applied = 0;
    public boolean reeling = false;

    public Grappler() {
        super(2, new int[]{1, 2, 3}, new GearModel(new Part(utmModels.GRAPPLER, GearModel.Limb.LEFT_ARM), new Part(utmModels.GRAPPLER_ANTENNAE, GearModel.Limb.LEFT_ARM)));
    }

    public boolean swinging() {
        return phase == Phase.SWINGING;
    }

    public Vec3 crosshair() {
        if (target == null) return null;
        boolean visible = phase == Phase.THROWING || phase == Phase.IDLE && canActivate();
        return visible ? target.position() : null;
    }

    public boolean crosshairSwingable() {
        return target != null && target.swingable();
    }

    public float crosshairRotation() {
        if (phase == Phase.THROWING) {
            double progress = Math.clamp((Sim.now() - throwStart) / WINDUP, 0, 1);
            return (float) (180 * Math.sin(progress * Math.PI / 2));
        }
        return crosshairSwingable() ? -180 : 0;
    }

    @Override
    public void refillAmmo() {
        if (phase == Phase.IDLE) {
            super.refillAmmo();
            renderAmmo = ammo;
        }
    }

    @Override
    public void reset() {
        if (phase != Phase.IDLE) sync(RopePayload.State.NONE, 0);
        phase = Phase.IDLE;
        target = null;
        points.clear();
        scanLevel = null;
        super.reset();
        renderAmmo = ammo;
    }

    @Override
    public boolean use(LivingEntity player) {
        if (phase != Phase.IDLE || !canActivate() || Actor.frozen() || target == null) return false;

        if (!target.swingable() && level < 2)
            decrementAmmo();

        phase = Phase.THROWING;
        throwStart = Sim.time;
        phaseEnd = throwStart + WINDUP + Actor.rootPos(player).distanceTo(target.position()) / THROW_SPEED;
        offsetScale = (Actor.rootPos(player).distanceTo(target.position()) / (90 * Actor.SCALE)) * (80 * Actor.SCALE);
        AnimationList.GRAPPLE_THROW.safePlay();
        sync(RopePayload.State.THROW, (float) (phaseEnd - throwStart));
        // Sounds.play("grapple_throw");
        return true;
    }

    @Override
    public void step(LivingEntity bound, double delta) {
        switch (phase) {
            case THROWING -> {
                if (target.removed()) {
                    release(bound);
                    return;
                }
                if (Sim.time < phaseEnd) return;

                AnimationList.GRAPPLE_THROW.safeStop();
                // Sounds.play("grapple_impact");
                if ((target.swingable() || level >= 2) && Binds.isDown(Binds.Bind.GEAR) && !Actor.parkourIs())
                    attach(bound);
                else release(bound);
            }
            case SWINGING -> {
                swingTime += delta;
                if (Actor.air) AnimationList.GRAPPLE_SWING.safePlay();
                if (reeling && length > MIN_DISTANCE) length = Math.max(MIN_DISTANCE, length - delta * (4 + swingTime));
                if (target.removed() || !Binds.isDown(Binds.Bind.GEAR) || Binds.sticky(Binds.Bind.UPMOVE) || Actor.parkourIs() || !isEquipped() || !swing.active())
                    release(bound);
            }
            case RECOVERING -> {
                if (Sim.time >= phaseEnd) phase = Phase.IDLE;
            }
        }
    }

    private void attach(LivingEntity player) {
        Binds.clearSticky(Binds.Bind.UPMOVE);
        phase = Phase.SWINGING;
        swingTime = 0;
        length = Actor.rootPos(player).distanceTo(target.position()) - SLACK_REMOVED;
        applied = length;
        ammo = maxAmmo[level];
        renderAmmo = ammo;
        reeling = target.reelable;
        sync(RopePayload.State.SWING, 0);
        AnimationList.GRAPPLE_SWING.safePlay();
        AnimationList.GRAPPLE_PULL_SWING.safePlay();
        if (!swing.start()) release(player);
    }

    private void release(LivingEntity player) {
        boolean yank = !target.removed() && (Binds.isDown(Binds.Bind.UPMOVE) || swingTime <= 0);
        phase = Phase.RECOVERING;
        phaseEnd = Sim.time + (yank ? RECOVERY : 0);
        swingTime = 0;
        reeling = false;
        AnimationList.GRAPPLE_THROW.safeStop();
        AnimationList.GRAPPLE_SWING.safeStop();
        sync(yank ? RopePayload.State.YANK : RopePayload.State.NONE, 0);
        if (!yank) return;

        double force = PULL_FORCE * (level >= 1 ? LEVEL_ONE_PULL : 1);
        Vec3 pull = Actor.unit(target.position().subtract(Actor.rootPos(player))).scale(force);
        Vec3 velocity = Actor.bodyVelocity;
        double kept = Math.max(0, velocity.length() - force);
        Vec3 direction = Actor.unit(Actor.unit(velocity).scale(kept).add(pull));

        launch(direction.scale(Math.max(force, velocity.length())));
        if (target.entity() != null)
            PacketDistributor.sendToServer(new EntityPullPayload(target.entity().getId(), (float) force));
        AnimationList.GRAPPLE_PULL.safePlay();
        // Sounds.play("grapple_pull");
        renderAmmo = ammo;
    }

    public Vec3 constrain(LivingEntity player, Vec3 velocity, double delta) {
        if (phase != Phase.SWINGING) return velocity;

        Vec3 anchor = target.position();
        Vec3 anchorVelocity = target.velocity();
        Vec3 relative = velocity.subtract(anchorVelocity);
        Vec3 root = Actor.rootPos(player);
        Vec3 radial = root.subtract(anchor);
        double distance = radial.length();
        double previous = applied;
        double wanted = Math.clamp(length, previous - REEL_SPEED * delta, previous + REEL_SPEED * delta);

        Vec3 end = !target.swingable() || target.entity() != null ? anchor : new Vec3(
                Math.clamp(root.x, anchor.x - HALF_BLOCK, anchor.x + HALF_BLOCK),
                Math.clamp(root.y, anchor.y - HALF_BLOCK, anchor.y + HALF_BLOCK),
                Math.clamp(root.z, anchor.z - HALF_BLOCK, anchor.z + HALF_BLOCK));
        Cast.Hit obstruction = Cast.ray(root, end.subtract(root));
        if (obstruction.hit() && obstruction.length() < root.distanceTo(end) - ROPE_MARGIN && obstruction.pos().distanceTo(anchor) > 1)
            wanted = Math.max(wanted, distance);
        applied = wanted;

        Vec3 next = radial.add(relative.scale(delta));
        if (next.length() <= wanted) return velocity;

        Vec3 rope = next.normalize();
        double outward = relative.dot(rope);
        double retained = relative.length() * Math.pow(1 - SPEED_LOSS, delta);
        double reel = Math.min(REEL_SPEED, Math.max(previous - wanted, 0) / delta);
        double radialSpeed = Math.min(Math.min(outward, 0), -reel);

        Vec3 tangent = relative.subtract(rope.scale(outward));
        if (outward > 0 && tangent.length() > BIAS)
            tangent = tangent.add(tangent.normalize().scale(Math.min(outward * TANGENT_ASSIST, REEL_SPEED)));

        double swingSpeed = Math.min(outward, 0);
        double maxTangent = Math.sqrt(Math.max(retained * retained - swingSpeed * swingSpeed, 0));
        if (tangent.length() > maxTangent) tangent = Actor.unit(tangent).scale(maxTangent);

        return tangent.add(rope.scale(radialSpeed)).add(anchorVelocity);
    }

    public void updateAim(LivingEntity player, Vec3 camera, Vec3 cameraLook) {
        if (phase != Phase.IDLE) return;
        if (!isEquipped() || !canActivate() || Actor.frozen()) {
            target = null;
            return;
        }

        Vec3 eye = player.getEyePosition(Sim.alpha());
        Vec3 origin = camera.add(cameraLook.scale(Math.max(0, eye.subtract(camera).dot(cameraLook))));
        Anchor newAim = aim(player, origin, cameraLook);
        if (newAim != null) target = newAim;
        else if (target != null) {
            Vec3 look = target.position().subtract(origin).normalize();
            if (look.dot(cameraLook) <= 0.8 || !utmClientConfig.grapplerBabyAimEnabled()) target = null;
        }
    }

    private Anchor aim(LivingEntity player, Vec3 origin, Vec3 look) {
        if (target != null && target.swingable() && !target.removed() && player.level() == scanLevel && dot(target.position(), origin, look) >= AIM_RETAIN_DOT && visible(player, origin, target.position()))
            return target;

        Anchor mob = entityTarget(player, origin, look);
        if (mob != null) return mob;

        Anchor point = swingPoint(player, origin, look);
        if (point != null) return point;

        Cast.Hit hit = Cast.ray(origin, look.scale(MAX_DISTANCE + AIM_EXTRA));
        if (!hit.hit() || !reachable(player, hit.pos())) return null;
        return new Anchor(hit.pos(), null, false, false);
    }

    private void sync(RopePayload.State state, float duration) {
        LivingEntity player = Minecraft.getInstance().player;
        if (player == null) return;

        Vec3 anchor = target == null ? Vec3.ZERO : target.local();
        int entity = target == null || target.entity() == null ? -1 : target.entity().getId();
        RopePayload payload = new RopePayload(player.getUUID(), state, anchor, duration, entity);
        GrappleRopes.apply(payload);
        PacketDistributor.sendToServer(payload);
    }

    private static Anchor entityTarget(LivingEntity player, Vec3 origin, Vec3 look) {
        double range = MAX_DISTANCE + AIM_EXTRA;
        Vec3 end = origin.add(look.scale(range));
        LivingEntity best = null;
        double bestDistance = range * range;

        for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(ENTITY_AIM_MARGIN), candidate -> candidate != player && candidate != player.getVehicle() && candidate.isAlive() && !candidate.isSpectator())) {
            Optional<Vec3> hit = entity.getBoundingBox().inflate(ENTITY_AIM_MARGIN).clip(origin, end);
            if (hit.isEmpty() || origin.distanceToSqr(hit.get()) >= bestDistance) continue;

            best = entity;
            bestDistance = origin.distanceToSqr(hit.get());
        }
        if (best == null) return null;

        Anchor anchor = new Anchor(best.position(), null, true, false, best);
        return visible(player, origin, anchor.position()) ? anchor : null;
    }

    private Anchor swingPoint(LivingEntity player, Vec3 origin, Vec3 look) {
        rescan(player, origin);

        Anchor best = null;
        double bestDot = AIM_DOT;
        for (Anchor point : points) {
            if (point.removed()) continue;

            Vec3 position = point.position();
            double dot = dot(position, origin, look);
            if (dot <= bestDot || !visible(player, origin, position)) continue;

            best = point;
            bestDot = dot;
        }
        return best;
    }

    private static double dot(Vec3 point, Vec3 origin, Vec3 look) {
        return point.subtract(origin).normalize().dot(look);
    }

    private static boolean visible(LivingEntity player, Vec3 origin, Vec3 point) {
        if (!reachable(player, point)) return false;
        Cast.Hit hit = Cast.ray(origin, point.subtract(origin));
        return !hit.hit() || hit.pos().distanceTo(point) <= CLEAR_RADIUS;
    }

    private static boolean reachable(LivingEntity player, Vec3 point) {
        Vec3 root = Actor.rootPos(player);
        double time = root.distanceTo(point) / THROW_SPEED + WINDUP;
        double distance = root.add(Actor.bodyVelocity.scale(time)).distanceTo(point);
        return distance < MAX_DISTANCE && distance > MIN_DISTANCE;
    }

    private void rescan(LivingEntity player, Vec3 origin) {
        Level level = player.level();
        if (level == scanLevel && Sim.time - scanTime < RESCAN_INTERVAL && origin.distanceTo(scanOrigin) < RESCAN_DISTANCE)
            return;

        scanLevel = level;
        scanOrigin = origin;
        scanTime = Sim.time;
        points.clear();

        double range = MAX_DISTANCE + AIM_EXTRA;
        AABB area = AABB.ofSize(origin, range * 2, range * 2, range * 2);
        scan(level, null, area);

        for (SubLevel ship : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(area)))
            scan(level, ship, Cast.transformBounds(area, ship.logicalPose()::transformPositionInverse));
    }

    private void scan(Level world, SubLevel ship, AABB area) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int chunkX = SectionPos.posToSectionCoord(area.minX); chunkX <= SectionPos.posToSectionCoord(area.maxX); chunkX++)
            for (int chunkZ = SectionPos.posToSectionCoord(area.minZ); chunkZ <= SectionPos.posToSectionCoord(area.maxZ); chunkZ++) {
                LevelChunk chunk = world.getChunk(chunkX, chunkZ);

                for (int index = 0; index < chunk.getSectionsCount(); index++) {
                    LevelChunkSection section = chunk.getSection(index);
                    if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(utmTags.BLOCK.SWING_POINT)))
                        continue;

                    int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));

                    for (int i = 0; i < LevelChunkSection.SECTION_SIZE; i++) {
                        int x = i & 15, z = i >> 4 & 15, y = i >> 8;
                        boolean shouldReel = false;
                        if (!section.getBlockState(x, y, z).is(utmTags.BLOCK.SWING_POINT)) continue;
                        if (section.getBlockState(x, y, z).is(utmTags.BLOCK.REELING_ENABLED)) shouldReel = true;

                        pos.set(SectionPos.sectionToBlockCoord(chunkX) + x, baseY + y, SectionPos.sectionToBlockCoord(chunkZ) + z);
                        if (Sable.HELPER.getContaining(world, pos) == ship)
                            points.add(new Anchor(Vec3.atCenterOf(pos), ship, true, shouldReel));
                    }
                }
            }
    }
}
