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
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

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
    private static final double THICKNESS = 0.02;
    private static final double COIL_RADIUS = 0.22;
    private static final double COILS = 9;
    private static final double BOUNCE_DECAY = 9;
    private static final double BOUNCE_FREQUENCY = 30;
    private static final double HAND_HEIGHT = 1.1; // do not touch i tuned these 2 perfeclty
    private static final double HAND_SIDE = 0.35;

    private static final Map<UUID, Rope> ROPES = new HashMap<>();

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
            var ship = Sable.HELPER.getContaining(mc.level, BlockPos.containing(anchor));
            if (ship != null) anchor = ship.logicalPose().transformPosition(anchor);

            draw(buffer.getBuffer(RenderType.leash()), matrix, player, anchor, camera, partialTick, rope.payload, age);
            buffer.endBatch(RenderType.leash());
            return false;
        });
    }

    private static void draw(VertexConsumer vertices, Matrix4f matrix, Player player, Vec3 anchor, Vec3 camera,
                             float partialTick, RopePayload payload, double age) {
        Vec3 forward = Vec3.directionFromRotation(0, player.getViewYRot(partialTick));
        Vec3 hand = player.getPosition(partialTick)
                .add(0, HAND_HEIGHT, 0)
                .add(forward.cross(new Vec3(0, 1, 0)).scale(-HAND_SIDE));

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

        int light = LevelRenderer.getLightColor(player.level(), BlockPos.containing(hand));
        ribbon(vertices, matrix, points, side.scale(THICKNESS), light);
        ribbon(vertices, matrix, points, up.scale(THICKNESS), light);
    }

    private static void ribbon(VertexConsumer vertices, Matrix4f matrix, Vec3[] points, Vec3 width, int light) {
        vertex(vertices, matrix, points[0].subtract(width), light);
        for (Vec3 point : points) {
            vertex(vertices, matrix, point.subtract(width), light);
            vertex(vertices, matrix, point.add(width), light);
        }
        vertex(vertices, matrix, points[points.length - 1].add(width), light);
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 point, int light) {
        vertices.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .setColor(0.05f, 0.05f, 0.075f, 1)
                .setLight(light);
    }

    static {
        utmEventHost.register(RenderLevelStageEvent.class, GrappleRopes::render);
    }
}
