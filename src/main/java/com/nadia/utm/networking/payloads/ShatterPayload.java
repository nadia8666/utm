package com.nadia.utm.networking.payloads;

import com.nadia.utm.utm;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

public record ShatterPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<ShatterPayload> TYPE = new Type<>(utm.key("shatter"));
    public static final StreamCodec<ByteBuf, ShatterPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ShatterPayload::pos,
            ShatterPayload::new
    );

    @Override
    public @NotNull Type<ShatterPayload> type() {
        return TYPE;
    }

    public void apply(ServerPlayer player) {
        if (player.serverLevel().isLoaded(pos))
            PacketDistributor.sendToPlayersTrackingChunk(player.serverLevel(), new ChunkPos(pos), this);
    }
}
