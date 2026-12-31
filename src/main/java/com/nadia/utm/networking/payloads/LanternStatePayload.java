package com.nadia.utm.networking.payloads;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.utm;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@ForceLoad
public record LanternStatePayload(UUID id, boolean on) implements CustomPacketPayload {
    public static final Type<LanternStatePayload> TYPE = new Type<>(utm.key("lantern_state"));
    public static final StreamCodec<ByteBuf, LanternStatePayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, LanternStatePayload::id,
            ByteBufCodecs.BOOL, LanternStatePayload::on,
            LanternStatePayload::new
    );
    public static final Set<UUID> CLIENT_OFF = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> SERVER_OFF = ConcurrentHashMap.newKeySet();

    @Override
    public @NotNull Type<LanternStatePayload> type() {
        return TYPE;
    }

    public void receive() {
        if (on) CLIENT_OFF.remove(id);
        else CLIENT_OFF.add(id);
    }

    public void apply(ServerPlayer player) {
        if (on) SERVER_OFF.remove(player.getUUID());
        else SERVER_OFF.add(player.getUUID());
        PacketDistributor.sendToPlayersTrackingEntity(player, new LanternStatePayload(player.getUUID(), on));
    }

    static {
        utmEventHost.register(PlayerEvent.StartTracking.class, event -> {
            if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer)
                PacketDistributor.sendToPlayer(viewer, new LanternStatePayload(target.getUUID(), !SERVER_OFF.contains(target.getUUID())));
        });
    }
}
