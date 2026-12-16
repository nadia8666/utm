package com.nadia.utm.registry.sound;

import com.nadia.utm.behavior.parkour.Humanoid;
import com.nadia.utm.utm;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.LinkedHashMap;
import java.util.Map;

public record ParkourSound(String name, DeferredHolder<SoundEvent, SoundEvent> event, int variants, float volume,
                           float speed, int range) {
    public static final Map<String, ParkourSound> ALL = new LinkedHashMap<>();
    private static final double MAX_RANGE = 48;

    static {
        add("roll", 1, 0.7f, 1.5f, 100);
        add("land_hard", 1, 0.6f, 0.9f, 150);
        add("perfect_landing", 1, 0.3f, 1.1f, 100);
        add("precise_landing", 1, 0.3f, 1.1f, 100);
        add("grab1", 1, 0.5f, 1, 50);
        add("grab2", 1, 0.75f, 1.1f, 50);
        add("slow_wind", 1, 0.3f, 1, 100);
        add("fast_wind", 1, 0.3f, 2, 100);
        add("cloth", 15, 2, 1, 100);
        add("slide", 14, 3, 1, 75);
        add("land", 12, 1.5f, 0.75f, 75);
        add("hard", 4, 1, 1, 75);
        add("jump", 24, 0.7f, 1, 75);
    }

    private static void add(String name, int variants, float volume, float speed, int studs) {
        int range = (int) Math.min(MAX_RANGE, Math.round(studs * Humanoid.SCALE));
        String id = "parkour." + name;
        ALL.put(name, new ParkourSound(name, utmSounds.SOUNDS.register(id,
                () -> SoundEvent.createFixedRangeEvent(utm.key(id), range)), variants, volume, speed, range));
    }

    public static void register() {
    }
}
