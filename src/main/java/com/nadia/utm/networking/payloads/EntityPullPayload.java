package com.nadia.utm.networking.payloads;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

public record EntityPullPayload(int entity, float force) implements CustomPacketPayload {
    public static final Type<EntityPullPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("utm", "entity_pull"));

    public static final StreamCodec<ByteBuf, EntityPullPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EntityPullPayload::entity,
            ByteBufCodecs.FLOAT, EntityPullPayload::force,
            EntityPullPayload::new);

    @Override
    public @NotNull Type<EntityPullPayload> type() {
        return TYPE;
    }
}
