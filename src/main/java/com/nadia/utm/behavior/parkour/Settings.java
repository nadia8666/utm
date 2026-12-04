package com.nadia.utm.behavior.parkour;

public final class Settings {
    // player settings
    public static boolean autoParkour = false;
    public static boolean autoWallClimb = false;
    public static boolean holdToWallClimb = true;
    public static boolean holdToWallRun = false;
    public static boolean dashToSlide = false;
    public static boolean coilLandPowerslide = true;

    // flags
    public static boolean flailForceBreaksChain = true;
    public static boolean autoPogoEnabled = true;
    public static boolean clutchAirdashHold = true;
    public static boolean wallboostNoConcession = true;
    public static boolean newGrounding = true;
    public static boolean newGroundingKeepChain = true;
    public static boolean powerslideDashEnabled = true;
    public static double landingLeniencyMs = 20;
    public static double landingLateGraceMs = 10;
    public static double afterboostMultiplier = 1.15;
    public static double wallboostMinPitch = -0.15;
}
