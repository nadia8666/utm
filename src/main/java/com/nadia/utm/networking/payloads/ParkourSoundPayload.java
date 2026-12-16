package com.nadia.utm.networking.payloads;

import com.nadia.utm.networking.PacketDef;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

public record ParkourSoundPayload(
        String name, float volume, float pitch
) implements CustomPacketPayload {
    public static final Type<ParkourSoundPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("utm", "parkour_sound"));

    public static final StreamCodec<ByteBuf, ParkourSoundPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ParkourSoundPayload::name,
            ByteBufCodecs.FLOAT, ParkourSoundPayload::volume,
            ByteBufCodecs.FLOAT, ParkourSoundPayload::pitch,
            ParkourSoundPayload::new
    );

    @Override
    public @NotNull Type<ParkourSoundPayload> type() {
        return TYPE;
    }

    public static final PacketDef<ParkourSoundPayload> DEF = new PacketDef<>(TYPE, STREAM_CODEC);
}
