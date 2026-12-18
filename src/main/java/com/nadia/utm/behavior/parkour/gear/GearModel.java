package com.nadia.utm.behavior.parkour.gear;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.world.phys.Vec3;

public record GearModel(PartBase... parts) {
    public enum Limb {HEAD, BODY, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG}

    public interface PartBase {
        PartialModel model();

        Limb limb();

        Vec3 offset();

        Vec3 rotation();

        default Vec3 tip() {
            return null;
        }

        default boolean wiggles() {
            return false;
        }
    }

    public record Part(PartialModel model, Limb limb, Vec3 offset, Vec3 rotation) implements PartBase {
        public Part(PartialModel model, Limb limb, double x, double y, double z) {
            this(model, limb, new Vec3(x, y, z), Vec3.ZERO);
        }
    }
}
