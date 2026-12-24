package com.nadia.utm.behavior.parkour.gear.swordhax;

import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.behavior.parkour.gear.GearItem;
import com.nadia.utm.behavior.parkour.gear.GearModel;
import com.nadia.utm.registry.item.utmItems;
import com.nadia.utm.registry.model.utmModels;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.world.phys.Vec3;

public class Sword_Hax extends Gear {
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
        return utmItems.SWORD_HAX.get();
    }

    public Sword_Hax() {
        super(0, new int[]{0}, Slot.UTILITY, new GearModel(new Part(utmModels.BOUNCE_RAIL, GearModel.Limb.HEAD)));
    }
}
