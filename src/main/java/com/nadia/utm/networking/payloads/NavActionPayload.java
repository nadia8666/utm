package com.nadia.utm.networking.payloads;

import com.nadia.utm.block.nav.NavComputerBlockEntity;
import com.nadia.utm.networking.PacketDef;
import com.nadia.utm.utm;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public record NavActionPayload(BlockPos pos, boolean forget, String value) implements CustomPacketPayload {
    public static final Type<NavActionPayload> TYPE = new Type<>(utm.key("nav_action"));

    public static final StreamCodec<ByteBuf, NavActionPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, NavActionPayload::pos,
            ByteBufCodecs.BOOL, NavActionPayload::forget,
            ByteBufCodecs.STRING_UTF8, NavActionPayload::value,
            NavActionPayload::new
    );

    public static final PacketDef<NavActionPayload> DEF = new PacketDef<>(TYPE, CODEC);

    public void apply(ServerPlayer player) {
        if (!player.canInteractWithBlock(pos, 4)) return;
        if (!(player.level().getBlockEntity(pos) instanceof NavComputerBlockEntity computer)) return;

        if (forget) computer.forget(UUID.fromString(value));
        else if (value.startsWith("line:")) computer.toggleLine(value.substring(5));
        else computer.target(value);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}