package com.nadia.utm.registry.model;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.utm;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.neoforged.api.distmarker.Dist;

import java.util.HashMap;
import java.util.Map;

@ForceLoad(dist = Dist.CLIENT)
public class utmModels {
    public static final PartialModel OXYGEN_FAN = PartialModel.of(utm.key("block/oxygen_fan"));
    public static final PartialModel OXYGEN_COLLECTOR_GRILL = PartialModel.of(utm.key("block/oxygen_collector_grill"));
    public static final PartialModel OXYGEN_FURNACE_TANKS = PartialModel.of(utm.key("block/oxygen_furnace_tanks"));
    public static final PartialModel BIOME_SEALER_GRILL = PartialModel.of(utm.key("block/biome_sealer_grill"));
    public static final PartialModel AEROWALL = PartialModel.of(utm.key("block/aerowall_mesh"));

    public static final PartialModel ION_JET_BOTTOM_1 = PartialModel.of(utm.key("block/ion_jet_b1"));
    public static final PartialModel ION_JET_BOTTOM_2 = PartialModel.of(utm.key("block/ion_jet_b2"));
    public static final PartialModel ION_JET_COGS = PartialModel.of(utm.key("block/ion_jet_cogs"));
    public static final PartialModel ION_JET_VENT = PartialModel.of(utm.key("block/ion_jet_vent"));

    public static final PartialModel THRUST_ION = PartialModel.of(utm.key("block/thrust_ion"));
    public static final PartialModel THRUST_LARGE_1 = PartialModel.of(utm.key("block/thrust_large1"));
    public static final PartialModel THRUST_LARGE_2 = PartialModel.of(utm.key("block/thrust_large2")); //Put citywalls here methinks // No

    public static final PartialModel ARID_TRIDENT = PartialModel.of(utm.key("item/arid_trident_shaft"));
    public static final PartialModel ARID_TRIDENT_E = PartialModel.of(utm.key("item/arid_trident_glow"));

    public static final Map<String, PartialModel> THROWING_SPEAR_MODELS = new HashMap<>();
    public static final PartialModel WOODEN_THROWING_SPEAR = throwingSpear("wooden_throwing_spear");
    public static final PartialModel COPPER_THROWING_SPEAR = throwingSpear("copper_throwing_spear");
    public static final PartialModel NETHERITE_THROWING_SPEAR = throwingSpear("netherite_throwing_spear");
    public static final PartialModel TNT_THROWING_SPEAR = throwingSpear("tnt_throwing_spear");

    private static PartialModel throwingSpear(String key) {
        PartialModel model = PartialModel.of(utm.key("item/" + key + "_in_hand"));
        THROWING_SPEAR_MODELS.put(key, model);

        return model;
    }

    public static final PartialModel GRAPPLER = gearModel("grappler");
    public static final PartialModel GRAPPLER_ANTENNAE = gearModel("grappler_antennae");
    public static final PartialModel BOUNCE_RAIL = gearModel("bounce_rail");
    public static final PartialModel LANTERN = gearModel("lantern");
    public static final PartialModel FIDDLEHEAD_CHARM = gearModel("fiddlehead_charm");

    private static PartialModel gearModel(String key) {
        return PartialModel.of(utm.key("gear/" + key));
    }
}
