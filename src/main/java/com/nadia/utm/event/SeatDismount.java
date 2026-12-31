package com.nadia.utm.event;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

@ForceLoad
public final class SeatDismount {
    static {
        utmEventHost.register(EntityMountEvent.class, event -> {
            if (!event.isDismounting() || !(event.getEntityMounting() instanceof ServerPlayer player)) return;

            Entity seat = event.getEntityBeingMounted();
            Vec3 spot = seat.position();
            SubLevel ship = Sable.HELPER.getContaining(seat.level(), spot);
            if (ship == null) ship = Sable.HELPER.getTrackingSubLevel(seat);
            if (ship == null) return;

            SubLevel seated = ship;
            Vec3 local = Sable.HELPER.getContaining(seat.level(), spot) != null ? spot : seated.logicalPose().transformPositionInverse(spot);
            player.server.tell(new TickTask(player.server.getTickCount(), () -> {
                if (seated.isRemoved() || player.isPassenger() || player.level() != seated.getLevel()) return;

                Vec3 world = seated.logicalPose().transformPosition(local);
                if (player.position().distanceTo(world) > 4) player.teleportTo(world.x, world.y + 1, world.z);
            }));
        });
    }
}
