package com.nadia.utm.server;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.networking.payloads.EntityPullPayload;
import com.nadia.utm.networking.utmNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

@ForceLoad
public final class EntityPullServer {
    private static final double MAX_DISTANCE = 130;
    private static final double MAX_FORCE = 20;
    private static final double TICKS_PER_SECOND = 20;

    private static void pull(ServerPlayer player, EntityPullPayload payload) {
        if (!(player.level().getEntity(payload.entity()) instanceof LivingEntity entity) || entity == player) return;
        if (entity.distanceToSqr(player) > MAX_DISTANCE * MAX_DISTANCE) return;

        double force = Math.min(payload.force(), MAX_FORCE);
        Vec3 toward = player.position().add(0, player.getBbHeight() * 0.5, 0)
                .subtract(entity.position().add(0, entity.getBbHeight() * 0.5, 0)).normalize().scale(force);
        Vec3 velocity = entity.getDeltaMovement().scale(TICKS_PER_SECOND);
        double kept = Math.max(0, velocity.length() - force);
        Vec3 direction = velocity.normalize().scale(kept).add(toward).normalize();

        entity.setDeltaMovement(direction.scale(Math.max(force, velocity.length()) / TICKS_PER_SECOND));
        entity.hurtMarked = true;
        entity.hasImpulse = true;
    }

    static {
        utmNetworking.addCallback(() -> utmNetworking.REGISTRAR.playToServer(
                EntityPullPayload.TYPE, EntityPullPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) pull(player, payload);
                })
        ));
    }
}
