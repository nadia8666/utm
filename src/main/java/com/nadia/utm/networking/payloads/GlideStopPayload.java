package com.nadia.utm.networking.payloads;

import com.nadia.utm.utm;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

public record GlideStopPayload() implements CustomPacketPayload {
    public static final Type<GlideStopPayload> TYPE = new Type<>(utm.key("glide_stop"));
    public static final StreamCodec<ByteBuf, GlideStopPayload> STREAM_CODEC = StreamCodec.unit(new GlideStopPayload());

    @Override
    public @NotNull Type<GlideStopPayload> type() {
        return TYPE;
    }
}
