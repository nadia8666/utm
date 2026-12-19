package com.nadia.utm.server;

import com.nadia.utm.client.renderer.gear.GrappleRopes;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.RopePayload;
import com.nadia.utm.networking.utmNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@ForceLoad
public final class RopeServer {
    private static final Map<UUID, RopePayload> SWINGING = new HashMap<>();

    private static void relay(RopePayload payload, ServerPlayer player) {
        RopePayload owned = new RopePayload(player.getUUID(), payload.state(), payload.anchor(), payload.duration(), payload.entity());

        if (owned.state() == RopePayload.State.SWING) SWINGING.put(player.getUUID(), owned);
        else SWINGING.remove(player.getUUID());

        PacketDistributor.sendToPlayersTrackingEntity(player, owned);
    }

    static {
        utmNetworking.addCallback(() -> utmNetworking.REGISTRAR.playBidirectional(
                RopePayload.TYPE, RopePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (!context.flow().isServerbound()) GrappleRopes.apply(payload);
                    else if (context.player() instanceof ServerPlayer player) relay(payload, player);
                })
        ));

        utmEventHost.register(PlayerEvent.StartTracking.class, event -> {
            if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer) {
                RopePayload rope = SWINGING.get(target.getUUID());
                if (rope != null) PacketDistributor.sendToPlayer(viewer, rope);
            }
        });

        utmEventHost.register(PlayerEvent.PlayerLoggedOutEvent.class, event -> SWINGING.remove(event.getEntity().getUUID()));
    }
}
