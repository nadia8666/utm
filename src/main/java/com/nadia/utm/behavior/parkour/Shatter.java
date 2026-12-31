package com.nadia.utm.behavior.parkour;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nadia.utm.block.misc.aerowall.AerowallBlock;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.ShatterPayload;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ForceLoad(dist = Dist.CLIENT)
public final class Shatter {
    private record Broken(ClientLevel level, BlockState state, long restoreAt) {
    }

    private static final Map<BlockPos, Broken> BROKEN = new HashMap<>();

    private record Shard(Vec3[] corners, float[][] uv, Vec3 center, Vec3 velocity, Vector3f spinAxis, float spin,
                         Direction face) {
    }

    private record Burst(ClientLevel level, BlockPos pos, double start, List<Shard> shards) {
    }

    private static final List<Burst> BURSTS = new ArrayList<>();

    public static boolean broken(BlockPos pos) {
        return BROKEN.containsKey(pos);
    }

    static void touch(LocalPlayer player) {
        boolean smashing = !Physics.grounded && Actor.momentum >= 4 || Dash.active;
        if (!smashing) return;

        AABB box = player.getBoundingBox().expandTowards(Actor.bodyVelocity.scale(Sim.TICK_DELTA * 3)).inflate(0.05);
        if (Physics.ship instanceof SubLevel subLevel && Sable.HELPER.getContaining(player.level(), player.position()) == null)
            box = Cast.transformBounds(box, Cast.pose(subLevel)::transformPositionInverse);

        AABB reach = box;
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = player.level().getBlockState(at);
            boolean breakable = state.getBlock() instanceof AerowallBlock || state.is(Tags.Blocks.GLASS_PANES);
            if (!breakable || broken(at) || state.getShape(player.level(), at).toAabbs().stream().noneMatch(part -> part.move(at).intersects(reach)))
                continue;

            BlockPos pos = at.immutable();
            shatter(pos);
            PacketDistributor.sendToServer(new ShatterPayload(pos));
        }
    }

    public static void shatter(BlockPos pos) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || broken(pos)) return;

        BlockState state = level.getBlockState(pos);
        boolean pane = state.is(Tags.Blocks.GLASS_PANES);
        if (!pane && !(state.getBlock() instanceof AerowallBlock)) return;

        BROKEN.put(pos, new Broken(level, state, level.getGameTime() + 600));
        burst(level, pos, state);
        level.playLocalSound(pos, state.getBlock() instanceof AerowallBlock ? SoundEvents.SLIME_BLOCK_BREAK : SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1, 1, false);
        if (pane) level.setBlock(pos, state.getFluidState().createLegacyBlock(), 18);
    }

    private static void burst(ClientLevel level, BlockPos pos, BlockState state) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state);
        RandomSource random = level.getRandom();
        List<Shard> shards = new ArrayList<>();

        for (AABB part : state.getShape(level, pos).toAabbs()) {
            for (Direction face : Direction.values()) {
                Direction.Axis normal = face.getAxis();
                Direction.Axis first = normal == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X;
                Direction.Axis second = normal == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z;
                double depth = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? part.max(normal) : part.min(normal);

                for (int cell = 0; cell < 4; cell++) {
                    Vec3[] points = new Vec3[4];
                    float[][] uvs = new float[4][];
                    for (int i = 0; i < 4; i++) {
                        double u = (cell % 2 + (i == 1 || i == 2 ? 1 : 0)) / 2.0;
                        double v = (cell / 2 + (i > 1 ? 1 : 0)) / 2.0;
                        double[] point = new double[3];
                        point[normal.ordinal()] = depth;
                        point[first.ordinal()] = Mth.lerp(u, part.min(first), part.max(first));
                        point[second.ordinal()] = Mth.lerp(v, part.min(second), part.max(second));
                        points[i] = new Vec3(point[0], point[1], point[2]);
                        uvs[i] = new float[]{sprite.getU((float) u), sprite.getV((float) v)};
                    }

                    for (int[] triangle : new int[][]{{0, 1, 2}, {0, 2, 3}}) {
                        Vec3[] corners = {points[triangle[0]], points[triangle[1]], points[triangle[2]]};
                        Vec3 center = corners[0].add(corners[1]).add(corners[2]).scale(1.0 / 3);
                        Vec3 outward = center.subtract(0.5, 0.5, 0.5).normalize().add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5));
                        shards.add(new Shard(corners, new float[][]{uvs[triangle[0]], uvs[triangle[1]], uvs[triangle[2]]}, center,
                                outward.scale(0.6 + random.nextDouble()),
                                new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).normalize(),
                                random.nextFloat() * 10 - 5, face));
                    }
                }
            }
        }
        BURSTS.add(new Burst(level, pos, level.getGameTime(), shards));
    }

    private static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || BURSTS.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        double now = mc.level == null ? 0 : mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        BURSTS.removeIf(burst -> burst.level() != mc.level || now - burst.start() > 20);

        Vec3 camera = event.getCamera().getPosition();
        PoseStack.Pose matrix = event.getPoseStack().last();
        RenderType type = RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer buffer = mc.renderBuffers().bufferSource().getBuffer(type);

        for (Burst burst : BURSTS) {
            float age = (float) Math.max(0, (now - burst.start()) / 20);
            int light = LevelRenderer.getLightColor(burst.level(), burst.pos());
            ClientSubLevel ship = Sable.HELPER.getContaining(burst.level(), burst.pos()) instanceof ClientSubLevel found ? found : null;

            for (Shard shard : burst.shards()) {
                Quaternionf spin = new Quaternionf().rotationAxis(shard.spin() * age, shard.spinAxis());
                Vec3 moved = shard.center().add(shard.velocity().scale(age)).add(Vec3.atLowerCornerOf(burst.pos()));

                for (int i = 0; i < 4; i++) {
                    int corner = Math.min(i, 2);
                    Vector3f turned = spin.transform(shard.corners()[corner].subtract(shard.center()).toVector3f());
                    Vec3 point = moved.add(turned.x, turned.y, turned.z);
                    if (ship != null) point = ship.renderPose().transformPosition(point);
                    point = point.subtract(camera).subtract(0, 4.5 * age * age, 0);

                    buffer.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                            .setColor(1f, 1f, 1f, Math.max(0, 1 - age * age))
                            .setUv(shard.uv()[corner][0], shard.uv()[corner][1])
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light)
                            .setNormal(matrix, shard.face().getStepX(), shard.face().getStepY(), shard.face().getStepZ());
                }
            }
        }
        mc.renderBuffers().bufferSource().endBatch(type);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        BROKEN.entrySet().removeIf(entry -> {
            Broken broken = entry.getValue();
            if (broken.level() != mc.level) return true;
            if (mc.level.getGameTime() < broken.restoreAt()) return false;
            if (mc.player != null && mc.player.getBoundingBox().intersects(new AABB(entry.getKey()))) return false;

            if (broken.state().is(Tags.Blocks.GLASS_PANES)) mc.level.setBlock(entry.getKey(), broken.state(), 18);
            return true;
        });
    }

    static {
        utmEventHost.register(ClientTickEvent.Post.class, Shatter::tick);
        utmEventHost.register(RenderLevelStageEvent.class, Shatter::render);
    }
}
