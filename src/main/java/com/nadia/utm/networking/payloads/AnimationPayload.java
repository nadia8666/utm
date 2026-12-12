package com.nadia.utm.networking.payloads;

import com.nadia.utm.networking.PacketDef;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public record AnimationPayload(UUID player, List<Operator> operators) implements CustomPacketPayload {
    public static final Type<AnimationPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("utm", "animation"));
    public static final int MAX_OPS = 32;

    public enum OpType {PLAY, STOP, WEIGHT, SPEED}

    public record Operator(OpType type, int track, ResourceLocation animation, float weight, float speed, float fade,
                           float time) {
        public static Operator play(int track, ResourceLocation animation, float weight, float speed, float fade, float time) {
            return new Operator(OpType.PLAY, track, animation, weight, speed, fade, time);
        }

        public static Operator stop(int track, float fade) {
            return new Operator(OpType.STOP, track, null, 0, 0, fade, 0);
        }

        public static Operator weight(int track, float weight, float fade) {
            return new Operator(OpType.WEIGHT, track, null, weight, 0, fade, 0);
        }

        public static Operator speed(int track, float speed) {
            return new Operator(OpType.SPEED, track, null, 0, speed, 0, 0);
        }
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, Operator> OP_CODEC = new StreamCodec<>() {
        @Override
        public void encode(@NotNull RegistryFriendlyByteBuf buf, Operator operator) {
            buf.writeByte(operator.type().ordinal());
            ByteBufCodecs.VAR_INT.encode(buf, operator.track());

            switch (operator.type()) {
                case PLAY -> {
                    ResourceLocation.STREAM_CODEC.encode(buf, operator.animation());
                    buf.writeFloat(operator.weight());
                    buf.writeFloat(operator.speed());
                    buf.writeFloat(operator.fade());
                    buf.writeFloat(operator.time());
                }
                case STOP -> buf.writeFloat(operator.fade());
                case WEIGHT -> {
                    buf.writeFloat(operator.weight());
                    buf.writeFloat(operator.fade());
                }
                case SPEED -> buf.writeFloat(operator.speed());
            }
        }

        @Override
        public @NotNull AnimationPayload.Operator decode(@NotNull RegistryFriendlyByteBuf buf) {
            OpType type = OpType.values()[Math.floorMod(buf.readByte(), OpType.values().length)];
            int track = ByteBufCodecs.VAR_INT.decode(buf);

            return switch (type) {
                case PLAY ->
                        Operator.play(track, ResourceLocation.STREAM_CODEC.decode(buf), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
                case STOP -> Operator.stop(track, buf.readFloat());
                case WEIGHT -> Operator.weight(track, buf.readFloat(), buf.readFloat());
                case SPEED -> Operator.speed(track, buf.readFloat());
            };
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, AnimationPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, AnimationPayload::player,
            OP_CODEC.apply(ByteBufCodecs.list(MAX_OPS)), AnimationPayload::operators,
            AnimationPayload::new
    );

    public static final PacketDef<AnimationPayload> DEF = new PacketDef<>(TYPE, STREAM_CODEC);

    @Override
    public @NotNull Type<AnimationPayload> type() {
        return TYPE;
    }
}
