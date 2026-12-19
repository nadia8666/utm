package com.nadia.utm.networking.payloads;

import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.networking.PacketDef;
import com.nadia.utm.registry.attribute.utmAttributes;
import com.nadia.utm.utm;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.jetbrains.annotations.NotNull;

public record StanceHeightPayload(float height) implements CustomPacketPayload {
    public static final ResourceLocation MODIFIER = utm.key("stance_height");
    public static final Type<StanceHeightPayload> TYPE = new Type<>(utm.key("stance_height"));
    public static final StreamCodec<ByteBuf, StanceHeightPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, StanceHeightPayload::height,
            StanceHeightPayload::new
    );
    public static final PacketDef<StanceHeightPayload> DEF = new PacketDef<>(TYPE, STREAM_CODEC);

    @Override
    public @NotNull Type<StanceHeightPayload> type() {
        return TYPE;
    }

    public void apply(ServerPlayer player) {
        AttributeInstance attribute = player.getAttribute(utmAttributes.CHARACTER_HEIGHT);
        if (attribute == null) return;

        attribute.removeModifier(MODIFIER);
        if (height > 0 && height <= 1000 && utmServerConfig.PARKOUR_ENABLED.get()) {
            double current = player.getDimensions(player.getPose()).height();
            attribute.addTransientModifier(new AttributeModifier(
                    MODIFIER, height / current - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ));
        }
        player.refreshDimensions();
    }
}
