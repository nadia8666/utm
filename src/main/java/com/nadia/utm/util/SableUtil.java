package com.nadia.utm.util;

import com.nadia.utm.compat.BlockEntitySubLevelActorExtensions;
import com.nadia.utm.compat.IContraptionNBTAccessor;
import com.nadia.utm.utm;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.sublevel.KinematicContraption;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.joml.Vector3d;

import javax.annotation.Nullable;
import java.util.*;

public class SableUtil {
    /**
     * get sable sublevel chunk via world (global) pos
     *
     * @param level sublevel
     * @param pos   position
     * @return chunk
     */
    public static LevelChunk getChunkWorldPos(SubLevel level, BlockPos pos) {
        LevelPlot plot = level.getPlot();
        return plot.getChunk(plot.toLocal(new ChunkPos(toLocalPos(level.logicalPose(), pos))));
    }

    /**
     * get sable sublevel chunk via sable (local) pos
     *
     * @param level sublevel
     * @param pos   position
     * @return chunk
     */
    public static LevelChunk getChunkLocalPos(SubLevel level, BlockPos pos) {
        LevelPlot plot = level.getPlot();
        return plot.getChunk(plot.toLocal(new ChunkPos(pos)));
    }

    public static BlockPos toBlockPos(Vec3 pos) {
        return BlockPos.containing(pos);
    }

    public static Vec3 toVec(BlockPos pos) {
        return Vec3.atCenterOf(pos);
    }

    /**
     * converts world (global) space pos to sable (local) space pos
     *
     * @param pose sable pose
     * @param pos  position
     * @return sable (local) space pos
     */
    public static BlockPos toLocalPos(Pose3d pose, BlockPos pos) {
        return toBlockPos(pose.transformPositionInverse(toVec(pos)));
    }

    public static Vector3d toVector3d(Vec3 pos) {
        return new Vector3d(pos.x, pos.y, pos.z);
    }

    /**
     * converts sable (local) space pos to world (global) space pos
     *
     * @param pose sable pose
     * @param pos  position
     * @return world (global) space pos
     */
    public static BlockPos toGlobalPos(Pose3d pose, BlockPos pos) {
        return toBlockPos(pose.transformPosition(toVec(pos)));
    }

    /**
     * get blockstate for a block in a sable sublevel
     *
     * @param level sable sublevel
     * @param pos   block position in sable (local) space
     * @return blockstate or null if there is no chunk
     */
    @Nullable
    public static BlockState getState(SubLevel level, BlockPos pos) {
        ChunkAccess chunk = SableUtil.getChunkLocalPos(level, pos);
        if (chunk != null) {
            return chunk.getBlockState(pos);
        }

        return null;
    }

    @Nullable
    public static SubLevel getSublevel(Entity e) {
        SubLevel level = (SubLevel) SableCompanion.INSTANCE.getTrackingOrVehicleSubLevel(e);
        if (level == null)
            level = (SubLevel) SableCompanion.INSTANCE.getContaining(e);

        return level;
    }

    public static class DimensionController {
        public static void changeDimension(ServerSubLevel originLevel, ServerLevel origin, ServerLevel target, double arrivalHeight) {
            ServerSubLevelContainer oContainer = SubLevelContainer.getContainer(origin);
            ServerSubLevelContainer container = SubLevelContainer.getContainer(target);
            if (container == null || oContainer == null) return;

            PhysicsPipeline oPipeline = oContainer.physicsSystem().getPipeline();
            PhysicsPipeline pipeline = container.physicsSystem().getPipeline();

            Map<ServerSubLevel, ServerSubLevel> levelMap = new LinkedHashMap<>();
            Map<ServerSubLevel, SubLevelAssemblyHelper.AssemblyTransform> transforms = new HashMap<>();
            Map<BlockEntity, BlockEntity> moved = new HashMap<>();
            Set<ServerSubLevel> relocated = new HashSet<>();

            for (SubLevel connected : SubLevelHelper.getConnectedChain(originLevel)) {
                if (!(connected instanceof ServerSubLevel level)) continue;

                int x = level.getPlot().plotPos.x - oContainer.getOrigin().x;
                int z = level.getPlot().plotPos.z - oContainer.getOrigin().y;
                if (container.getOccupancy().get(container.getIndex(x, z))) {
                    int slot = container.getOccupancy().nextClearBit(0);
                    x = slot & ((1 << container.getLogSideLength()) - 1);
                    z = slot >> container.getLogSideLength();
                    relocated.add(level);
                }

                ServerSubLevel next = (ServerSubLevel) container.allocateSubLevel(level.getUniqueId(), x, z, new Pose3d(level.logicalPose()));
                next.setName(level.getName());
                if (level.getUserDataTag() != null) next.setUserDataTag(level.getUserDataTag());
                levelMap.put(level, next);

                var at = level.logicalPose().position();
                ChunkPos.rangeClosed(new ChunkPos(BlockPos.containing(at.x(), at.y(), at.z())), CHUNK_RADIUS).forEach(chunk -> {
                    target.setChunkForced(chunk.x, chunk.z, true);
                    TickUtil.runIn(CHUNK_HOLD_TICKS, () -> target.setChunkForced(chunk.x, chunk.z, false), target);
                    target.getChunk(chunk.x, chunk.z, ChunkStatus.FULL, true);
                });
            }

            double climb = arrivalHeight - originLevel.logicalPose().position().y();
            Map<Entity, ServerSubLevel> crew = new LinkedHashMap<>();
            Map<Entity, Vec3> spots = new HashMap<>();
            Map<Entity, Entity> mounts = new HashMap<>();
            Map<Entity, Entity> transferred = new HashMap<>();
            List<Runnable> arrivals = new ArrayList<>();

            for (Entity entity : origin.getAllEntities()) {
                SubLevel tracked = entity instanceof ServerPlayer ? Sable.HELPER.getTrackingOrVehicleSubLevel(entity) : Sable.HELPER.getTrackingSubLevel(entity);
                if (!(tracked instanceof ServerSubLevel aboard) || !levelMap.containsKey(aboard)) continue;

                boolean inPlot = aboard.getPlot().contains(entity.position());
                if (inPlot && !(entity instanceof ServerPlayer)) continue;

                crew.put(entity, aboard);
                spots.put(entity, inPlot ? entity.position() : aboard.logicalPose().transformPositionInverse(entity.position()));
            }

            crew.keySet().forEach(entity -> {
                Entity vehicle = entity.getVehicle();
                if (vehicle != null && !(vehicle instanceof AbstractContraptionEntity)) {
                    mounts.put(entity, vehicle);
                    entity.stopRiding();
                }
                ((EntityMovementExtension) entity).sable$setTrackingSubLevel(null);
            });

            for (Map.Entry<ServerSubLevel, ServerSubLevel> entry : levelMap.entrySet()) {
                ServerSubLevel level = entry.getKey();
                ServerSubLevel next = entry.getValue();

                List<BlockPos> blocks = blocksOf(level);
                if (blocks.isEmpty()) continue;

                BoundingBox3i bounds = new BoundingBox3i(blocks.getFirst(), blocks.getFirst());
                blocks.forEach(pos -> bounds.expandTo(pos.getX(), pos.getY(), pos.getZ()));

                SubLevelAssemblyHelper.AssemblyTransform transform = new SubLevelAssemblyHelper.AssemblyTransform(
                        level.getPlot().getCenterBlock(), next.getPlot().getCenterBlock(), 0, Rotation.NONE, target
                );
                transforms.put(level, transform);
                transforms.put(next, transform);

                Vector3d velocity = new Vector3d(), spin = new Vector3d();
                oPipeline.getLinearVelocity(level, velocity);
                oPipeline.getAngularVelocity(level, spin);
                Pose3d pose = new Pose3d(level.logicalPose());
                pose.position().y += climb;

                for (BlockPos pos : blocks) {
                    ChunkPos chunk = new ChunkPos(transform.apply(pos));
                    if (next.getPlot().getChunkHolder(next.getPlot().toLocal(chunk)) == null)
                        next.getPlot().newEmptyChunk(chunk);
                }

                for (Entity entity : origin.getEntitiesOfClass(Entity.class, bounds.toAABB().inflate(1),
                        entity -> !(entity instanceof Player) && !(entity instanceof AbstractContraptionEntity))) {
                    transferred.put(entity, entity.changeDimension(new DimensionTransition(target, transform.apply(entity.position()),
                            entity.getDeltaMovement(), entity.getYRot(), entity.getXRot(), DimensionTransition.DO_NOTHING)));
                }

                List<Runnable> contraptions = new ArrayList<>();
                for (KinematicContraption contraption : new ArrayList<>(level.getPlot().getContraptions())) {
                    if (contraption instanceof AbstractContraptionEntity previous) {
                        Runnable restore = captureContraption(previous, origin, target, transform, arrivals);
                        if (restore != null) contraptions.add(restore);
                    }
                    level.getPlot().removeContraption(contraption);
                }

                Map<BlockPos, BlockEntity> previousEntities = new HashMap<>();
                for (BlockPos pos : blocks) {
                    BlockEntity be = origin.getBlockEntity(pos);
                    if (be != null) previousEntities.put(pos, be);
                }

                SubLevelAssemblyHelper.moveBlocks(origin, transform, blocks);
                next.getPlot().updateBoundingBox();
                contraptions.forEach(Runnable::run);

                previousEntities.forEach((pos, previous) -> {
                    BlockEntity be = target.getBlockEntity(transform.apply(pos));
                    if (be != null) moved.put(previous, be);
                });

                next.updateBoundingBox();
                pipeline.addLinearAndAngularVelocity(next, velocity, spin);
                pipeline.teleport(next, pose.position(), pose.orientation());
                next.updateLastPose();
                SubLevelAssemblyHelper.moveTrackingPoints(target, bounds, next, transform);

            }

            moved.forEach((previous, be) -> {
                if (relocated.stream().anyMatch(level -> level.getPlot().contains(Vec3.atCenterOf(previous.getBlockPos())))
                        && be instanceof BlockEntitySubLevelActorExtensions<?> actor)
                    migrate(actor, levelMap, previous, transforms);
                if (be instanceof KineticBlockEntity kinetic) kinetic.attachKinetics();
                if (be instanceof SmartBlockEntity smart) smart.sendData();
            });

            levelMap.keySet().forEach(level -> {
                level.markRemoved();
                oContainer.removeSubLevel(level, SubLevelRemovalReason.REMOVED);
            });

            arrivals.forEach(Runnable::run);
            crew.forEach((entity, aboard) -> {
                if (entity.level() != origin || !transforms.containsKey(aboard)) return;

                Vec3 arrival = levelMap.get(aboard).logicalPose().transformPosition(transforms.get(aboard).apply(spots.get(entity)));
                Entity arrived = entity.changeDimension(new DimensionTransition(target, arrival, entity.getDeltaMovement(),
                        entity.getYRot(), entity.getXRot(), DimensionTransition.DO_NOTHING));
                if (arrived == null) return;

                arrived.addTag("utm_reentry_landing");
                Entity vehicle = transferred.get(mounts.get(entity));
                if (vehicle != null) arrived.startRiding(vehicle, true);
            });
        }

        private static final int CHUNK_RADIUS = 2;
        private static final int CHUNK_HOLD_TICKS = 80;

        private static List<BlockPos> blocksOf(ServerSubLevel level) {
            List<BlockPos> blocks = new ArrayList<>();
            for (PlotChunkHolder holder : level.getPlot().getLoadedChunks()) {
                LevelChunk chunk = holder.getChunk();
                for (int i = 0; i < chunk.getSections().length; i++) {
                    LevelChunkSection section = chunk.getSection(i);
                    if (section.hasOnlyAir()) continue;

                    BlockPos corner = SectionPos.of(chunk.getPos(), chunk.getSectionYFromSectionIndex(i)).origin();
                    BlockPos.betweenClosedStream(0, 0, 0, 15, 15, 15).forEach(offset -> {
                        if (!section.getBlockState(offset.getX(), offset.getY(), offset.getZ()).isAir())
                            blocks.add(corner.offset(offset));
                    });
                }
            }
            return blocks;
        }

        @Nullable
        private static Runnable captureContraption(AbstractContraptionEntity previous, ServerLevel origin, ServerLevel target,
                                                   SubLevelAssemblyHelper.AssemblyTransform transform, List<Runnable> arrivals) {
            Vec3 position = transform.apply(previous.position());
            float yRot = previous.getYRot();
            float xRot = previous.getXRot();
            Map<UUID, Integer> seats = new HashMap<>(previous.getContraption().getSeatMapping());

            RegistryFriendlyByteBuf written = new RegistryFriendlyByteBuf(Unpooled.buffer(), target.registryAccess(), ConnectionType.OTHER);
            if (previous instanceof IContraptionNBTAccessor accessor) accessor.utm$writeAllData(written);
            CompoundTag tag = (CompoundTag) written.readNbt(NbtAccounter.unlimitedHeap());
            if (tag == null) {
                utm.LOGGER.warn("[UTM] contraption {} missing all nbt data?", previous);
                return null;
            }

            CompoundTag contraptionTag = (CompoundTag) tag.get("Contraption");
            if (contraptionTag != null)
                NbtUtils.readBlockPos(contraptionTag, "Anchor").ifPresent(anchor ->
                        contraptionTag.put("Anchor", NbtUtils.writeBlockPos(transform.apply(anchor))));

            List<Entity> riders = seats.keySet().stream().map(origin::getEntity).filter(Objects::nonNull).toList();
            var type = previous.getType();
            previous.discard();

            return () -> {
                RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), target.registryAccess(), ConnectionType.OTHER);
                buf.writeNbt(tag);

                if (!(type.create(target) instanceof AbstractContraptionEntity entity)) return;
                entity.setPos(position);
                entity.setYRot(yRot);
                entity.setXRot(xRot);
                entity.readSpawnData(buf);
                if (entity.getContraption() == null) return;
                target.addFreshEntity(entity);

                for (Entity rider : riders) {
                    int seat = seats.get(rider.getUUID());
                    arrivals.add(() -> rider.changeDimension(new DimensionTransition(target, transform.apply(rider.position()), rider.getDeltaMovement(),
                            rider.getYRot(), rider.getXRot(), arrived -> {
                        entity.addSittingPassenger(arrived, seat);
                        arrived.addTag("utm_reentry_landing");
                    })));
                }
            };
        }

        @SuppressWarnings("unchecked")
        public static <T extends BlockEntitySubLevelActor> void migrate(
                BlockEntitySubLevelActorExtensions<T> actor,
                Map<ServerSubLevel, ServerSubLevel> levelMap,
                BlockEntity oldBE,
                Map<ServerSubLevel, SubLevelAssemblyHelper.AssemblyTransform> transforms
        ) {
            actor.sable$migrateData(levelMap, (T) oldBE, transforms);
        }
    }
}
