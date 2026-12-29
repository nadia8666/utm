package com.nadia.utm.networking.payloads;

import com.nadia.utm.networking.PacketDef;
import com.nadia.utm.utm;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

public record AbandonPromptPayload() implements CustomPacketPayload {
    public static final Type<AbandonPromptPayload> TYPE = new Type<>(utm.key("abandon_prompt"));

    public static final StreamCodec<ByteBuf, AbandonPromptPayload> CODEC = StreamCodec.unit(new AbandonPromptPayload());

    public static final PacketDef<AbandonPromptPayload> DEF = new PacketDef<>(TYPE, CODEC);

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}