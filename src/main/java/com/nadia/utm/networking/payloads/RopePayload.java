package com.nadia.utm.networking.payloads;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public record RopePayload(UUID player, State state, Vec3 anchor, float duration,
                          int entity) implements CustomPacketPayload {
    public enum State {NONE, THROW, SWING, YANK}

    public static final Type<RopePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("utm", "rope"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RopePayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                UUIDUtil.STREAM_CODEC.encode(buf, payload.player());
                buf.writeEnum(payload.state());
                buf.writeVec3(payload.anchor());
                buf.writeFloat(payload.duration());
                buf.writeVarInt(payload.entity());
            },
            buf -> new RopePayload(UUIDUtil.STREAM_CODEC.decode(buf), buf.readEnum(State.class), buf.readVec3(), buf.readFloat(), buf.readVarInt()));

    @Override
    public @NotNull Type<RopePayload> type() {
        return TYPE;
    }
}
