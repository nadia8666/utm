package com.nadia.utm.networking.payloads;

import com.nadia.utm.networking.PacketDef;
import com.nadia.utm.utm;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

public record ParkourTogglePayload(boolean enabled) implements CustomPacketPayload {
    public static final Type<ParkourTogglePayload> TYPE = new Type<>(utm.key("parkour_toggle"));

    public static final StreamCodec<ByteBuf, ParkourTogglePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ParkourTogglePayload::enabled,
            ParkourTogglePayload::new
    );

    public static final PacketDef<ParkourTogglePayload> DEF = new PacketDef<>(TYPE, CODEC);

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
