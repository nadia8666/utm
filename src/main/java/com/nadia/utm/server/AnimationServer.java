package com.nadia.utm.server;

import com.nadia.utm.client.animation.AnimationController;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.AnimationPayload;
import com.nadia.utm.networking.utmNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

@ForceLoad
public final class AnimationServer {
    private record Cached(ResourceLocation animation, float weight, float speed, long startMillis, float startTime) {
    }

    private static final Map<UUID, Map<Integer, Cached>> ACTIVE = new HashMap<>();

    public static void relay(AnimationPayload payload, Player sender) {
        if (!(sender instanceof ServerPlayer player)) return;

        List<AnimationPayload.Operator> operators = payload.operators();
        if (operators.isEmpty() || operators.size() > AnimationPayload.MAX_OPS) return;

        Map<Integer, Cached> cache = ACTIVE.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        long now = System.currentTimeMillis();

        for (AnimationPayload.Operator operator : operators) {
            switch (operator.type()) {
                case PLAY ->
                        cache.put(operator.track(), new Cached(operator.animation(), operator.weight(), operator.speed(), now, operator.time()));
                case STOP -> cache.remove(operator.track());
                case WEIGHT ->
                        cache.computeIfPresent(operator.track(), (id, c) -> new Cached(c.animation, operator.weight(), c.speed, c.startMillis, c.startTime));
                case SPEED -> cache.computeIfPresent(operator.track(), (id, c) -> {
                    float elapsed = (now - c.startMillis) / 1000f * c.speed;
                    return new Cached(c.animation, c.weight, operator.speed(), now, c.startTime + elapsed);
                });
            }
        }

        PacketDistributor.sendToPlayersTrackingEntity(player, new AnimationPayload(player.getUUID(), operators));
    }

    private static void sendSnapshot(ServerPlayer target, ServerPlayer viewer) {
        Map<Integer, Cached> cache = ACTIVE.get(target.getUUID());
        if (cache == null || cache.isEmpty()) return;

        long now = System.currentTimeMillis();
        List<AnimationPayload.Operator> operators = new ArrayList<>();

        for (Map.Entry<Integer, Cached> entry : cache.entrySet()) {
            Cached c = entry.getValue();
            float time = c.startTime + (now - c.startMillis) / 1000f * c.speed;
            operators.add(AnimationPayload.Operator.play(entry.getKey(), c.animation, c.weight, c.speed, 0, time));
            if (operators.size() >= AnimationPayload.MAX_OPS) break;
        }

        PacketDistributor.sendToPlayer(viewer, new AnimationPayload(target.getUUID(), operators));
    }

    static {
        utmNetworking.addCallback(() -> utmNetworking.REGISTRAR.playBidirectional(
                AnimationPayload.TYPE, AnimationPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.flow().isServerbound())
                        context.enqueueWork(() -> relay(payload, context.player()));
                    else
                        context.enqueueWork(() -> AnimationController.applyRemote(payload.player(), payload.operators()));
                }
        ));

        utmEventHost.register(PlayerEvent.StartTracking.class, event -> {
            if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer) {
                sendSnapshot(target, viewer);
            }
        });

        utmEventHost.register(PlayerEvent.PlayerLoggedOutEvent.class, event -> ACTIVE.remove(event.getEntity().getUUID()));
    }
}
