package com.nadia.utm.registry.planets;

import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import javax.annotation.Nullable;

public interface Orbit {
    double DAY_LENGTH = 24000;
    double NOON = 6000;

    double getAreaOfInfluence();

    default double getAreaOfInfluenceSquared() {
        return getAreaOfInfluence() * getAreaOfInfluence();
    }

    Vector3d getPosition(long worldTime, float partialTicks);

    default Vector3d pathPoint(long worldTime, float partialTicks, double fraction) {
        return null;
    }

    static double zenith(Vector3d body, Vector3d star, long worldTime, float partialTicks, double dayOffset) {
        double solar = (worldTime + partialTicks + dayOffset - NOON) / DAY_LENGTH * Math.PI * 2;
        return Math.atan2(star.z - body.z, star.x - body.x) - solar;
    }

    record Static(Vector3d pos, double areaOfInfluence) implements Orbit {
        @Override
        public Vector3d getPosition(long worldTime, float partialTicks) {
            return new Vector3d(pos);
        }

        @Override
        public double getAreaOfInfluence() {
            return areaOfInfluence;
        }
    }

    record Circular(@Nullable Orbit parent, double radius, double speed, Quaternionf planeRotation, double areaOfInfluence) implements Orbit {
        @Override
        public Vector3d getPosition(long worldTime, float partialTicks) {
            return point(worldTime, partialTicks, (worldTime + partialTicks) * speed);
        }

        @Override
        public Vector3d pathPoint(long worldTime, float partialTicks, double fraction) {
            return point(worldTime, partialTicks, fraction * Math.PI * 2);
        }

        private Vector3d point(long worldTime, float partialTicks, double angle) {
            Vector3f local = new Vector3f((float) (Math.cos(angle) * radius), 0, (float) (Math.sin(angle) * radius)).rotate(planeRotation);
            return new Vector3d(local).add(parent != null ? parent.getPosition(worldTime, partialTicks) : new Vector3d());
        }

        @Override
        public double getAreaOfInfluence() {
            return areaOfInfluence;
        }
    }

    record Elliptical(@Nullable Orbit parent, double semiMajor, double eccentricity, double period,
                      Quaternionf planeRotation,
                      double areaOfInfluence) implements Orbit {
        private static final int KEPLER_STEPS = 6;

        @Override
        public Vector3d getPosition(long worldTime, float partialTicks) {
            double mean = ((worldTime + partialTicks) % period) / period * Math.PI * 2;
            double anomaly = mean;
            for (int step = 0; step < KEPLER_STEPS; step++)
                anomaly -= (anomaly - eccentricity * Math.sin(anomaly) - mean) / (1 - eccentricity * Math.cos(anomaly));

            return point(worldTime, partialTicks, anomaly);
        }

        @Override
        public Vector3d pathPoint(long worldTime, float partialTicks, double fraction) {
            return point(worldTime, partialTicks, fraction * Math.PI * 2);
        }

        private Vector3d point(long worldTime, float partialTicks, double anomaly) {
            double x = semiMajor * (Math.cos(anomaly) - eccentricity);
            double z = semiMajor * Math.sqrt(1 - eccentricity * eccentricity) * Math.sin(anomaly);
            Vector3f local = new Vector3f((float) x, 0, (float) z).rotate(planeRotation);
            return new Vector3d(local).add(parent != null ? parent.getPosition(worldTime, partialTicks) : new Vector3d());
        }

        @Override
        public double getAreaOfInfluence() {
            return areaOfInfluence;
        }
    }

    record Geostationary(Orbit parent, Orbit star, double radius, double longitude, double latitude,
                         double areaOfInfluence) implements Orbit {
        @Override
        public Vector3d getPosition(long worldTime, float partialTicks) {
            Vector3d center = parent.getPosition(worldTime, partialTicks);
            return point(center, zenith(center, star.getPosition(worldTime, partialTicks), worldTime, partialTicks, 0) + longitude);
        }

        @Override
        public Vector3d pathPoint(long worldTime, float partialTicks, double fraction) {
            return point(parent.getPosition(worldTime, partialTicks), fraction * Math.PI * 2);
        }

        private Vector3d point(Vector3d center, double angle) {
            double flat = radius * Math.cos(latitude);
            return new Vector3d(Math.cos(angle) * flat, radius * Math.sin(latitude), Math.sin(angle) * flat).add(center);
        }

        @Override
        public double getAreaOfInfluence() {
            return areaOfInfluence;
        }
    }
}