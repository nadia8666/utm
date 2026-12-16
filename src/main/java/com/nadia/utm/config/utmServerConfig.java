package com.nadia.utm.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;

public class utmServerConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.IntValue HEAVY_METAL_ANVIL_LEVEL_REQUIREMENT;
    public static final ModConfigSpec.IntValue ION_THRUSTER_FORCE;
    public static final ModConfigSpec.IntValue LIQUID_THRUSTER_FORCE;
    public static final ModConfigSpec.IntValue SOLID_THRUSTER_FORCE;
    public static final ModConfigSpec.IntValue ELYTRA_DECAY_TIME;
    public static final ModConfigSpec.BooleanValue PARKOUR_ENABLED;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CRACKED_USERNAMES;
    public static final ModConfigSpec SPEC;

    static {
        BUILDER.push("server_balance");
        HEAVY_METAL_ANVIL_LEVEL_REQUIREMENT = BUILDER.defineInRange("heavyMetalAnvilLV", 10, 0, 30);
        ELYTRA_DECAY_TIME = BUILDER.defineInRange("elytraDecayTime", 20, 0, 60);
        BUILDER.pop();

        BUILDER.push("server_physics");
        ION_THRUSTER_FORCE = BUILDER.defineInRange("ionThrusterForce", 500, 0, 4000);
        LIQUID_THRUSTER_FORCE = BUILDER.defineInRange("liquidThrusterForce", 2850, 0, 8000);
        SOLID_THRUSTER_FORCE = BUILDER.defineInRange("solidThrusterForce", 4800, 0, 14000);
        PARKOUR_ENABLED = BUILDER.define("parkourEnabled", true);
        BUILDER.pop();

        BUILDER.push("server_login");
        CRACKED_USERNAMES = BUILDER.defineListAllowEmpty("crackedUsernames", new ArrayList<>(), () -> "Notch", (a) -> true);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    public static boolean parkourEnabled() {
        return SPEC.isLoaded() && PARKOUR_ENABLED.get();
    }
}
