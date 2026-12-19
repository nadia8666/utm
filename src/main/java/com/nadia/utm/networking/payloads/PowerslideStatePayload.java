package com.nadia.utm.networking.payloads;

import com.nadia.utm.behavior.parkour.Actor;
import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.networking.PacketDef;
import com.nadia.utm.registry.attribute.utmAttributes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

public record PowerslideStatePayload(boolean active) implements CustomPacketPayload {
    private static final ResourceLocation HEIGHT_MODIFIER = ResourceLocation.fromNamespaceAndPath("utm", "powerslide_height");
    public static final Type<PowerslideStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("utm", "powerslide_state"));
    public static final StreamCodec<ByteBuf, PowerslideStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PowerslideStatePayload::active,
            PowerslideStatePayload::new
    );
    public static final PacketDef<PowerslideStatePayload> DEF = new PacketDef<>(TYPE, STREAM_CODEC);

    @Override
    public @NotNull Type<PowerslideStatePayload> type() {
        return TYPE;
    }

    public void apply(ServerPlayer player) {
        AttributeInstance height = player.getAttribute(utmAttributes.CHARACTER_HEIGHT);
        if (height == null) return;

        height.removeModifier(HEIGHT_MODIFIER);
        if (active && utmServerConfig.PARKOUR_ENABLED.get()) {
            double currentHeight = player.getDimensions(player.getPose()).height();
            double multiplier = Actor.SCALE / currentHeight - 1;
            height.addTransientModifier(new AttributeModifier(
                    HEIGHT_MODIFIER, multiplier, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ));
        }
        player.refreshDimensions();
    }

    public static double standingHeightScale(Player player) {
        AttributeInstance height = player.getAttribute(utmAttributes.CHARACTER_HEIGHT);
        if (height == null) return 1;

        AttributeModifier slide = height.getModifier(HEIGHT_MODIFIER);
        AttributeModifier stance = height.getModifier(StanceHeightPayload.MODIFIER);
        double value = height.getValue();

        if (slide != null) value /= 1 + slide.amount();
        if (stance != null) value /= 1 + stance.amount();

        return value;
    }

    public static boolean isActive(Player player) {
        AttributeInstance height = player.getAttribute(utmAttributes.CHARACTER_HEIGHT);
        return height != null && height.hasModifier(HEIGHT_MODIFIER);
    }
}
