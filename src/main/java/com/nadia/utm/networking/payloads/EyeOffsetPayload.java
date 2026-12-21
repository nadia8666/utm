package com.nadia.utm.networking.payloads;

import com.nadia.utm.networking.PacketDef;
import com.nadia.utm.utm;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;

public record EyeOffsetPayload(Vector3f offset, boolean active) implements CustomPacketPayload {
    public static final Type<EyeOffsetPayload> TYPE = new Type<>(utm.key("eye_offset"));

    public static final StreamCodec<FriendlyByteBuf, EyeOffsetPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VECTOR3F, EyeOffsetPayload::offset,
            ByteBufCodecs.BOOL, EyeOffsetPayload::active,
            EyeOffsetPayload::new
    );

    public static final PacketDef<EyeOffsetPayload> DEF = new PacketDef<>(TYPE, CODEC);

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
