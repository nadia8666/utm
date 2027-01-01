package com.nadia.utm.behavior.parkour.gear.mag;

import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.behavior.parkour.gear.GearItem;
import com.nadia.utm.behavior.parkour.gear.GearModel;
import com.nadia.utm.behavior.parkour.gear.grappler.Grappler;
import com.nadia.utm.behavior.parkour.gear.swordhax.SwordHax;
import com.nadia.utm.registry.item.utmItems;
import com.nadia.utm.registry.model.utmModels;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.world.phys.Vec3;

public class ElasticRail extends Gear {
    public record Part(PartialModel model, GearModel.Limb limb) implements GearModel.PartBase {
        @Override
        public Vec3 offset() {
            return new Vec3(-4, -14.5, 12);
        }

        @Override
        public Vec3 rotation() {
            return Vec3.ZERO;
        }
    }

    @Override
    public GearItem item() {
        return utmItems.ELASTIC_RAIL.get();
    }

    public ElasticRail() {
        super(2, new int[]{1, 2}, Slot.GEAR, new GearModel(new SwordHax.Part(utmModels.BOUNCE_RAIL, GearModel.Limb.LEFT_ARM)));
    }
}
