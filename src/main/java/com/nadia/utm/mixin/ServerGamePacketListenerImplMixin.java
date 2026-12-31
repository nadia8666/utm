package com.nadia.utm.mixin;

import com.nadia.utm.config.utmServerConfig;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.player.ServerboundMovePlayerPacketExtension;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerGamePacketListenerImpl.class, remap = false)
public class ServerGamePacketListenerImplMixin {
    @Shadow
    private boolean updateAwaitingTeleport() {
        return false;
    }

    @Shadow
    private boolean clientIsFloating;

    @Shadow
    private boolean clientVehicleIsFloating;

    @Inject(method = "tick", at = @At("HEAD"))
    private void utm$noFlyingKick(CallbackInfo ci) {
        if (!utmServerConfig.parkourEnabled()) return;

        clientIsFloating = false;
        clientVehicleIsFloating = false;
    }

    @Unique
    private static double utm$clampH(double value) {
        return Mth.clamp(value, -3.0E7, 3.0E7);
    }

    @Unique
    private static double utm$clampV(double value) {
        return Mth.clamp(value, -2.0E7, 2.0E7);
    }

    @Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
    public void utm$movePlayer(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (!utmServerConfig.parkourEnabled()) return;

        ServerGamePacketListenerImpl sgpl = (ServerGamePacketListenerImpl) (Object) this;
        ServerPlayer player = sgpl.player;
        PacketUtils.ensureRunningOnSameThread(packet, sgpl, player.serverLevel());
        ServerLevel serverlevel = player.serverLevel();
        if (updateAwaitingTeleport()) {
            ci.cancel();
            return;
        }
        ((ServerboundMovePlayerPacketExtension) packet).sable$handle(player);
        if (player.isPassenger()) return;
        double x = utm$clampH(packet.getX(player.getX()));
        double y = utm$clampV(packet.getY(player.getY()));
        double z = utm$clampH(packet.getZ(player.getZ()));
        float yr = Mth.wrapDegrees(packet.getYRot(player.getYRot()));
        float xr = Mth.wrapDegrees(packet.getXRot(player.getXRot()));

        double ox = player.getX();
        double oy = player.getY();
        double oz = player.getZ();

        player.absMoveTo(x, y, z, yr, xr);
        player.setKnownMovement(new Vec3(x - ox, y - oy, z - oz));
        player.setOnGround(packet.isOnGround());
        if (packet.isOnGround() || player.isInWater()) player.resetFallDistance();
        else if (y < oy) player.fallDistance += (float) (oy - y);
        serverlevel.getChunkSource().move(player);
        player.checkMovementStatistics(player.getX() - ox, player.getY() - oy, player.getZ() - oz);

        ci.cancel();
    }
}
