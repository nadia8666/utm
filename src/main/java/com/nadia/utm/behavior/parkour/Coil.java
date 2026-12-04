package com.nadia.utm.behavior.parkour;

//TODO: tween
public final class Coil {
    public static void coil() {
        Actor.coiling = true;
    }

    public static void step() {
        if (Actor.coiling && (!Actor.air || Actor.parkourIs())) Actor.coiling = false;
    }

    public static void reset() {
        Actor.coiling = false;
    }
}
