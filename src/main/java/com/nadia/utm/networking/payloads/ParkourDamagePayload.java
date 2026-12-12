package com.nadia.utm.networking.payloads;

import com.nadia.utm.networking.PacketDef;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

public record ParkourDamagePayload(
        double damage
) implements CustomPacketPayload {
    public static final Type<ParkourDamagePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("utm", "parkour_damage"));

    public static final StreamCodec<ByteBuf, ParkourDamagePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, ParkourDamagePayload::damage,
            ParkourDamagePayload::new
    );

    @Override
    public @NotNull Type<ParkourDamagePayload> type() {
        return TYPE;
    }

    public static final PacketDef<ParkourDamagePayload> DEF = new PacketDef<>(TYPE, STREAM_CODEC);
}