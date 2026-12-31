package com.nadia.utm.behavior.parkour;

import com.nadia.utm.networking.payloads.GlideStopPayload;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Glide extends MovementState {
    Glide() {
    }

    @Override
    public void reset() {
        discard();
    }

    @Override
    protected void idle(LocalPlayer player) {
        if (Binds.downTime(Binds.Bind.UPMOVE) != Sim.time || !Actor.air || Physics.grounded
                || Actor.jumpingTime == Sim.time || Actor.canCoyoteJump() || Actor.frozen() || Actor.parkourIs()
                || player.isInWater() || !player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(player) || !claim())
            return;

        player.startFallFlying();
        player.connection.send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
    }

    @Override
    protected void update(LocalPlayer player) {
        if (Physics.grounded || Actor.parkourIs() || player.isInWater() || !player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(player))
            end();
        else player.resetFallDistance();
    }

    @Override
    protected void exit() {
        Actor.bound.stopFallFlying();
        PacketDistributor.sendToServer(new GlideStopPayload());
    }

    static Vec3 modifyVelocity(LocalPlayer player, Vec3 velocity, double delta) {
        Vec3 fallen = velocity.subtract(0, Actor.gravity * 0.8 * delta, 0);
        double speed = fallen.length();
        if (speed < 1.0E-6) return fallen;

        Vec3 aim = player.getLookAngle().add(0, -0.12, 0).normalize();
        double steer = (1 - Math.exp(-4 * delta)) * Math.min(1, speed / 8);
        Vec3 direction = fallen.normalize().lerp(aim, steer).normalize();
        return direction.scale(speed * Math.pow(0.88, delta) / (1 + 0.004 * speed * delta));
    }
}
