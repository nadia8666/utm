package com.nadia.utm.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class utmClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue ALTERNATE_TAB_MENU;
    public static final ModConfigSpec.BooleanValue AMMO_HUD_ENABLED;
    public static final ModConfigSpec.BooleanValue NETHERITE_BACKTANK_ARM;
    public static final ModConfigSpec.BooleanValue RENDER_PLANETS;
    public static final ModConfigSpec.BooleanValue ANIMATION_SYSTEM;
    public static final ModConfigSpec.BooleanValue FIRST_PERSON_BODY;
    public static final ModConfigSpec.BooleanValue GEAR_PHYSICS;
    public static final ModConfigSpec.BooleanValue ARMOR_ENABLED;
    public static final ModConfigSpec.BooleanValue AUTO_PARKOUR;
    public static final ModConfigSpec.BooleanValue HOLD_TO_WALL_CLIMB;
    public static final ModConfigSpec.BooleanValue HOLD_TO_WALL_RUN;
    public static final ModConfigSpec.BooleanValue COIL_LAND_POWERSLIDE;
    public static final ModConfigSpec.BooleanValue GRAPPLER_BABY_AIM;
    public static final ModConfigSpec.BooleanValue PARKOUR_ADVANCED_HUD;
    public static final ModConfigSpec SPEC;

    static {
        BUILDER.push("client_parkour");
        AUTO_PARKOUR = BUILDER.define("autoParkour", false);
        HOLD_TO_WALL_CLIMB = BUILDER.define("holdToWallClimb", true);
        HOLD_TO_WALL_RUN = BUILDER.define("holdToWallRun", true);
        COIL_LAND_POWERSLIDE = BUILDER.define("coilLandPowerslide", true);
        GRAPPLER_BABY_AIM = BUILDER.define("grapplerBabyAim", true);
        BUILDER.pop();

        BUILDER.push("client_ui");
        ALTERNATE_TAB_MENU = BUILDER.define("altTabMenu", true);
        AMMO_HUD_ENABLED = BUILDER.define("ammoHudEnabled", true);
        PARKOUR_ADVANCED_HUD = BUILDER.define("parkourAdvancedHud", false);
        BUILDER.pop();

        BUILDER.push("client_visual");
        NETHERITE_BACKTANK_ARM = BUILDER.define("netheriteBacktankArm", true);
        RENDER_PLANETS = BUILDER.define("renderPlanets", true);
        ARMOR_ENABLED = BUILDER.define("armorEnabled", true);
        BUILDER.pop();

        BUILDER.push("client_animation");
        ANIMATION_SYSTEM = BUILDER.define("animationSystem", true);
        FIRST_PERSON_BODY = BUILDER.define("firstPersonBody", true);
        GEAR_PHYSICS = BUILDER.define("gearPhysics", true);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    public static boolean wiggleEnabled() {
        return SPEC.isLoaded() && GEAR_PHYSICS.getAsBoolean();
    }

    public static boolean armorEnabled() {
        return SPEC.isLoaded() && ARMOR_ENABLED.getAsBoolean();
    }

    public static boolean ammoEnabled() {
        return SPEC.isLoaded() && AMMO_HUD_ENABLED.getAsBoolean();
    }

    public static boolean advancedHud() {
        return SPEC.isLoaded() && PARKOUR_ADVANCED_HUD.getAsBoolean();
    }

    public static boolean grapplerBabyAimEnabled() {
        return SPEC.isLoaded() && GRAPPLER_BABY_AIM.getAsBoolean();
    }
}
