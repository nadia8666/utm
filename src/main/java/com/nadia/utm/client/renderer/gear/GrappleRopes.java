package com.nadia.utm.client.renderer.gear;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.RopePayload;
import dev.ryanhcode.sable.Sable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@ForceLoad(dist = Dist.CLIENT)
public final class GrappleRopes {
    private record Rope(RopePayload payload, long start) {
    }

    private static final int SEGMENTS = 48; // maybe more?
    private static final double WINDUP = 0.2;
    private static final double YANK_TIME = 0.25;
    private static final ResourceLocation CHAIN_TEXTURE = ResourceLocation.withDefaultNamespace("block/chain");
    private static final double CHAIN_SCALE = 0.5;
    private static final double CHAIN_HALF_WIDTH = 1.5 / 16 * CHAIN_SCALE;
    private static final double CHAIN_TILE = CHAIN_SCALE;
    private static final int TILE_DIVISIONS = 8;
    private static final float PLANE_A_U0 = 0;
    private static final float PLANE_A_U1 = 3 / 16f;
    private static final float PLANE_B_U0 = 3 / 16f;
    private static final float PLANE_B_U1 = 6 / 16f;
    private static final double COIL_RADIUS = 0.22;
    private static final double COILS = 9;
    private static final double BOUNCE_DECAY = 9;
    private static final double BOUNCE_FREQUENCY = 30;
    private static final double HAND_HEIGHT = 1.1; // do not touch i tuned these 2 perfeclty
    private static final double HAND_SIDE = 0.35;

    private static final Map<UUID, Rope> ROPES = new HashMap<>();
    private static final Map<UUID, Tip> TIPS = new HashMap<>();
    private static final long TIP_MAX_AGE = 100;
    private static final double ENTITY_ANCHOR_HEIGHT = 0.6;

    private record Tip(Vec3 view, long time) {
    }

    public static void captureTip(UUID player, Vec3 view) {
        TIPS.put(player, new Tip(view, Util.getMillis()));
    }

    public static void apply(RopePayload payload) {
        if (payload.state() == RopePayload.State.NONE) ROPES.remove(payload.player());
        else ROPES.put(payload.player(), new Rope(payload, Util.getMillis()));
    }

    private static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ROPES.clear();
            return;
        }

        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
        Vec3 camera = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Matrix4f matrix = event.getPoseStack().last().pose();

        ROPES.values().removeIf(rope -> {
            double age = (Util.getMillis() - rope.start) / 1000.0;
            Player player = mc.level.getPlayerByUUID(rope.payload.player());
            if (player == null) return true;
            if (rope.payload.state() == RopePayload.State.YANK && age > YANK_TIME) return true;

            Vec3 anchor = rope.payload.anchor();
            if (rope.payload.entity() >= 0) {
                Entity entity = mc.level.getEntity(rope.payload.entity());
                if (entity == null) return true;
                anchor = entity.getPosition(partialTick).add(0, entity.getBbHeight() * ENTITY_ANCHOR_HEIGHT, 0);
            } else {
                var ship = Sable.HELPER.getContaining(mc.level, BlockPos.containing(anchor));
                if (ship != null) anchor = ship.logicalPose().transformPosition(anchor);
            }

            RenderType chain = RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS);
            draw(buffer.getBuffer(chain), matrix, player, anchor, camera, partialTick, rope.payload, age);
            buffer.endBatch(chain);
            return false;
        });
    }

    private static void draw(VertexConsumer vertices, Matrix4f matrix, Player player, Vec3 anchor, Vec3 camera,
                             float partialTick, RopePayload payload, double age) {
        Vec3 forward = Vec3.directionFromRotation(0, player.getViewYRot(partialTick));
        Vec3 hand = player.getPosition(partialTick)
                .add(0, HAND_HEIGHT, 0)
                .add(forward.cross(new Vec3(0, 1, 0)).scale(-HAND_SIDE));

        Tip tip = TIPS.get(player.getUUID());
        if (tip != null && Util.getMillis() - tip.time <= TIP_MAX_AGE) {
            Vector3f relative = new Matrix4f(matrix).invert().transformPosition((float) tip.view.x, (float) tip.view.y, (float) tip.view.z, new Vector3f());
            hand = camera.add(relative.x, relative.y, relative.z);
        }

        double reach = 1;
        double coil;
        if (payload.state() == RopePayload.State.THROW) {
            reach = Math.clamp((age - WINDUP) / Math.max(payload.duration() - WINDUP, 0.001), 0, 1);
            coil = 1 - 0.5 * reach;
        } else {
            coil = 0.5 * Math.exp(-BOUNCE_DECAY * age) * Math.cos(BOUNCE_FREQUENCY * age);
        }

        Vec3 end = hand.lerp(anchor, reach);
        Vec3 line = end.subtract(hand);
        Vec3 axis = line.normalize();
        Vec3 side = axis.cross(Math.abs(axis.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(axis);

        Vec3[] points = new Vec3[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) {
            double t = (double) i / SEGMENTS;
            double radius = COIL_RADIUS * coil * Math.sin(Math.PI * t);
            double angle = t * COILS * 2 * Math.PI;
            points[i] = hand.add(line.scale(t))
                    .add(side.scale(Math.cos(angle) * radius))
                    .add(up.scale(Math.sin(angle) * radius))
                    .subtract(camera);
        }

        double[] arc = new double[points.length];
        for (int i = 1; i < points.length; i++) arc[i] = arc[i - 1] + points[i].distanceTo(points[i - 1]);
        double total = arc[arc.length - 1];
        if (total < 1.0E-4) return;

        double step = CHAIN_TILE / TILE_DIVISIONS;
        int count = (int) Math.ceil(total / step);
        Vec3[] samples = new Vec3[count + 1];
        Vec3[] tangents = new Vec3[count + 1];
        double[] distances = new double[count + 1];
        int segment = 0;
        for (int k = 0; k <= count; k++) {
            double s = Math.min(k * step, total);
            while (segment < points.length - 2 && arc[segment + 1] < s) segment++;
            double span = Math.max(arc[segment + 1] - arc[segment], 1.0E-9);
            samples[k] = points[segment].lerp(points[segment + 1], Math.clamp((s - arc[segment]) / span, 0, 1));
            tangents[k] = points[segment + 1].subtract(points[segment]).normalize();
            distances[k] = s;
        }

        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(CHAIN_TEXTURE);
        for (int k = 0; k < count; k++) {
            int tile = (int) Math.floor(distances[k] / CHAIN_TILE + 1.0E-6);
            float v0 = sprite.getV0() + (sprite.getV1() - sprite.getV0()) * (float) (distances[k] / CHAIN_TILE - tile);
            float v1 = sprite.getV0() + (sprite.getV1() - sprite.getV0()) * (float) (distances[k + 1] / CHAIN_TILE - tile);
            int light = LevelRenderer.getLightColor(player.level(), BlockPos.containing(samples[k].add(camera)));

            Vec3 wideA0 = plane(tangents[k], up);
            Vec3 wideA1 = plane(tangents[k + 1], up);
            Vec3 wideB0 = tangents[k].cross(wideA0).normalize().scale(CHAIN_HALF_WIDTH);
            Vec3 wideB1 = tangents[k + 1].cross(wideA1).normalize().scale(CHAIN_HALF_WIDTH);

            quad(vertices, matrix, samples[k], samples[k + 1], wideA0, wideA1, tangents[k],
                    sprite.getU0() + (sprite.getU1() - sprite.getU0()) * PLANE_A_U0,
                    sprite.getU0() + (sprite.getU1() - sprite.getU0()) * PLANE_A_U1, v0, v1, light);
            quad(vertices, matrix, samples[k], samples[k + 1], wideB0, wideB1, tangents[k],
                    sprite.getU0() + (sprite.getU1() - sprite.getU0()) * PLANE_B_U0,
                    sprite.getU0() + (sprite.getU1() - sprite.getU0()) * PLANE_B_U1, v0, v1, light);
        }
    }

    private static Vec3 plane(Vec3 tangent, Vec3 reference) {
        Vec3 width = tangent.cross(reference);
        if (width.lengthSqr() < 1.0E-6) width = tangent.cross(new Vec3(1, 0, 0));
        return width.normalize().scale(CHAIN_HALF_WIDTH);
    }

    private static void quad(VertexConsumer vertices, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 widthA, Vec3 widthB,
                             Vec3 tangent, float u0, float u1, float v0, float v1, int light) {
        Vector3f normal = matrix.transformDirection(
                (float) widthA.cross(tangent).x, (float) widthA.cross(tangent).y, (float) widthA.cross(tangent).z, new Vector3f()).normalize();

        vertex(vertices, matrix, a.subtract(widthA), u0, v0, normal, light);
        vertex(vertices, matrix, a.add(widthA), u1, v0, normal, light);
        vertex(vertices, matrix, b.add(widthB), u1, v1, normal, light);
        vertex(vertices, matrix, b.subtract(widthB), u0, v1, normal, light);
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 point, float u, float v, Vector3f normal, int light) {
        vertices.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(normal.x, normal.y, normal.z);
    }

    static {
        utmEventHost.register(RenderLevelStageEvent.class, GrappleRopes::render);
    }
}
