package com.nadia.utm.networking.payloads;

import com.nadia.utm.networking.PacketDef;
import com.nadia.utm.utm;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

public record AbandonConfirmPayload() implements CustomPacketPayload {
    public static final Type<AbandonConfirmPayload> TYPE = new Type<>(utm.key("abandon_confirm"));

    public static final StreamCodec<ByteBuf, AbandonConfirmPayload> CODEC = StreamCodec.unit(new AbandonConfirmPayload());

    public static final PacketDef<AbandonConfirmPayload> DEF = new PacketDef<>(TYPE, CODEC);

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}