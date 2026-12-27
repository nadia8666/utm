package com.nadia.utm.networking.payloads;

import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.networking.PacketDef;
import com.nadia.utm.utm;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public record DropkickPayload(int target, float speed) implements CustomPacketPayload {
    private static final double MAX_DISTANCE = 6;
    private static final float MAX_SPEED = 60;
    private static final double SPEED_SCALE = 1.5;
    private static final double BASE_PUSH = 7 * 0.28;
    private static final double LIFT = 15 * 0.28;
    private static final double TICKS = 20;

    public static final Type<DropkickPayload> TYPE = new Type<>(utm.key("dropkick"));

    public static final StreamCodec<ByteBuf, DropkickPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DropkickPayload::target,
            ByteBufCodecs.FLOAT, DropkickPayload::speed,
            DropkickPayload::new
    );

    public static final PacketDef<DropkickPayload> DEF = new PacketDef<>(TYPE, CODEC);

    public void apply(ServerPlayer player) {
        if (!utmServerConfig.parkourEnabled() || !(player.level().getEntity(target) instanceof LivingEntity victim))
            return;
        if (victim == player || victim.distanceTo(player) > MAX_DISTANCE) return;

        Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
        double push = Mth.clamp(speed, 0, MAX_SPEED) * SPEED_SCALE + BASE_PUSH;
        victim.setDeltaMovement(victim.getDeltaMovement().add(look.scale(push / TICKS)).add(0, LIFT / TICKS, 0));
        victim.hurtMarked = true;
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
