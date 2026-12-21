package com.nadia.utm.util;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@ForceLoad
public final class Eyes {
    private static final double MAX_OFFSET = 3;
    private static final Map<UUID, Vec3> OFFSETS = new ConcurrentHashMap<>();

    private Eyes() {
    }

    public static Vec3 offset(Entity entity) {
        return entity instanceof Player ? OFFSETS.get(entity.getUUID()) : null;
    }

    public static void set(UUID id, Vec3 offset) {
        double length = offset.length();
        OFFSETS.put(id, length > MAX_OFFSET ? offset.scale(MAX_OFFSET / length) : offset);
    }

    public static void clear(UUID id) {
        OFFSETS.remove(id);
    }

    static {
        utmEventHost.register(PlayerEvent.PlayerLoggedOutEvent.class, event -> clear(event.getEntity().getUUID()));
    }
}
