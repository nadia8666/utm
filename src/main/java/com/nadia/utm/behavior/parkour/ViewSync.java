package com.nadia.utm.behavior.parkour;

import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.EyeOffsetPayload;
import com.nadia.utm.util.Eyes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@ForceLoad(dist = Dist.CLIENT)
public final class ViewSync {
    private static final double RESEND_DISTANCE_SQR = 1.0E-4;

    private static Vec3 sent = null;

    private ViewSync() {
    }

    public static void record(LocalPlayer player, Vec3 origin, float partialTick) {
        if (!active(player)) return;
        Eyes.set(player.getUUID(), origin.subtract(player.getPosition(partialTick)));
    }

    private static boolean active(LocalPlayer player) {
        return utmServerConfig.parkourEnabled() && !player.isPassenger() && !player.isSleeping();
    }

    private static void tick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            sent = null;
            return;
        }

        if (!active(player)) Eyes.clear(player.getUUID());

        Vec3 offset = Eyes.offset(player);
        if (offset == null && sent == null) return;
        if (offset != null && sent != null && offset.distanceToSqr(sent) < RESEND_DISTANCE_SQR) return;

        PacketDistributor.sendToServer(new EyeOffsetPayload(offset == null ? new Vec3(0, 0, 0).toVector3f() : offset.toVector3f(), offset != null));
        sent = offset;
    }

    static {
        utmEventHost.register(ClientTickEvent.Post.class, ViewSync::tick);
    }
}
