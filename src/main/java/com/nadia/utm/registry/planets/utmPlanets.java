package com.nadia.utm.registry.planets;

import com.nadia.utm.registry.dimension.utmDimensions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class utmPlanets {
    public static final Set<Planet> ALL_PLANETS = new HashSet<>();
    public static final Map<ResourceKey<Level>, Planet> KEY_SET = new HashMap<>();

    public record Planet(ResourceKey<Level> key, String identifier, String displayName, double gravity, Orbit orbit,
                         boolean hasOxygen,
                         double exitHeight, float size, float skyMagnification, double dayOffset) {
        public Planet {
        }

        public boolean reachable() {
            return exitHeight > 0;
        }

        public boolean is(@Nullable Planet target) {
            return this.equals(target);
        }
    }

    public static boolean isEarth(ResourceKey<Level> level) {
        return level.equals(Level.OVERWORLD) || level.equals(Level.NETHER) || level.equals(Level.END);
    }

    public static final Planet SUN = register(new Planet(utmDimensions.SUN_KEY, "sun", "The Sun", 0,
            new Orbit.Static(new Vector3d(), Double.POSITIVE_INFINITY), false, 0, 2180, 0.6f, 0));
    public static final Planet EARTH = register(new Planet(Level.OVERWORLD, "earth", "The Earth", 0.08,
            new Orbit.Circular(SUN.orbit(), 25000, 0.00005, new Quaternionf(), 15000), true, 50000, 80, 6, 0));
    public static final Planet MOON = register(new Planet(utmDimensions.MOON_KEY, "moon", "The Moon", 0,
            new Orbit.Circular(EARTH.orbit(), 4000, 0.002, new Quaternionf().rotationXYZ(0.2f, 0, 0.1f), 1500), false, 999999999, 20, 6, 0));
    public static final Planet AG23 = register(new Planet(utmDimensions.AG_KEY, "2313ag", "2313AG", 0.12,
            new Orbit.Geostationary(EARTH.orbit(), SUN.orbit(), 9000, Math.toRadians(32), Math.toRadians(12), 2500), false, 15000, 30, 6, 12000));

    private static Planet register(Planet planet) {
        ALL_PLANETS.add(planet);
        KEY_SET.put(planet.key(), planet);
        return planet;
    }

    @Nullable
    public static Planet of(Level level) {
        return isEarth(level.dimension()) ? EARTH : get(level);
    }

    @Nullable
    public static Planet get(ResourceKey<Level> key) {
        return KEY_SET.get(key);
    }

    @Nullable
    public static Planet get(Level level) {
        return get(level.dimension());
    }

    @Nullable
    public static Planet get(Entity entity) {
        return get(entity.level().dimension());
    }

    @Nullable
    public static Planet get(String identifier) {
        for (Planet planet : ALL_PLANETS)
            if (planet.identifier.equals(identifier))
                return planet;

        return null;
    }
}
