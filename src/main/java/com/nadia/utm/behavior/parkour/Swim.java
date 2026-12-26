package com.nadia.utm.behavior.parkour;

import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.client.animation.AnimationList;
import com.simibubi.create.AllItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;

import static com.nadia.utm.behavior.parkour.States.powerslide;

public final class Swim extends MovementState {
    public static final double SPEED = 24 * Actor.SCALE;
    private static final double RESPONSE = 2;
    private static final double SINK_SPEED = 5 * Actor.SCALE;
    private static final double REFERENCE_VISCOSITY = 1000;
    private static final double MIN_VISCOSITY = 0.1;
    private static final double PUSH = 28 * Actor.SCALE;
    private static final double INPUT_THRESHOLD = 1.0E-4;

    public static double viscosity = 1;

    Swim() {
    }

    @Override
    public void reset() {
        discard();
    }

    @Override
    protected void update(LocalPlayer player) {
    }

    @Override
    protected void exit() {
    }

    public void refresh(LocalPlayer player) {
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);

        FluidType fluid = player.getEyeInFluidType();
        boolean submerged = !fluid.isAir()
                && !player.isPassenger()
                && !Actor.physicsDisabled()
                && !powerslide.active()
                && !Actor.parkourIs()
                && !Gear.GRAPPLER.swinging()
                && !(boots.is(AllItems.NETHERITE_DIVING_BOOTS) || boots.is(AllItems.COPPER_DIVING_BOOTS));

        if (!submerged || !claim()) {
            end();
            return;
        }

        viscosity = Math.max(fluid.getViscosity() / REFERENCE_VISCOSITY, MIN_VISCOSITY);
        Gear.GRAPPLER.refillAmmo();
        Actor.resetAmmo();
    }

    public static Vec3 modifyVelocity(LocalPlayer player, Vec3 velocity, double delta) {
        Vec3 look = player.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90);
        Vec3 up = right.cross(look).normalize();

        Vec3 goal = Vec3.ZERO;
        if (!Actor.frozen()) {
            goal = look.scale(Actor.localInputVector.z).add(right.scale(Actor.localInputVector.x));
            if (Binds.isDown(Binds.Bind.UPMOVE)) goal = goal.add(up);
            if (Binds.isDown(Binds.Bind.DOWNMOVE)) goal = goal.subtract(up);
        }

        Vec3 target = goal.lengthSqr() > INPUT_THRESHOLD ? goal.normalize().scale(SPEED) : new Vec3(0, -SINK_SPEED / viscosity, 0);
        return velocity.lerp(target, 1 - Math.exp(-RESPONSE * delta));
    }

    public static void push(LocalPlayer player) {
        Vec3 direction = player.getLookAngle();
        Actor.setVelocity(Actor.bodyVelocity.add(direction.scale(PUSH)));
        AnimationList.SWIM_AFTERBOOST.play(0f);
    }
}
