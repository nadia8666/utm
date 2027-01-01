package com.nadia.utm.behavior.parkour.gear.mag;

import com.nadia.utm.behavior.parkour.Actor;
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
    public enum BounceType {WEAK, STRONG, LAUNCH}
    public double heldTime = 0;
    public static final double strongThreshold  = 0.2;
    public static final double launchThreshold = 1;
    private  static final double maxFallSpeed = -90;
    private static final double pitch = 60;

    public Vec3 Vec3Divide(Vec3 vector,double by) {
        return new Vec3(vector.x/by, vector.y/by, vector.z/by);
    }

    public Vec3 Vec3Unit(Vec3 vector) {
        return Vec3Divide(vector,vector.length());
    }

    public Vec3 Vec3Flat(Vec3 vector) {
        return new Vec3(vector.x,0,vector.z);
    }

    public Vec3 Vec3DistroMult(Vec3 v,double distro) {
        return new Vec3(v.x*distro,v.y*distro,v.z*distro);
    }

    public double Vec3Flatmag(Vec3 v) {
        return Vec3Flat(v).length();
    }

    public Vec3 Vec3Flatun(Vec3 v) {
        return Vec3Flat(v).normalize();
    }

    public Vec3 augmentVelocity(Vec3 velocity, Vec3 add) {
        Vec3 combined = Vec3DistroMult(Vec3Unit(velocity),(Math.max((double)0.0F, velocity.length() - add.length()))).add(add);
        return Vec3DistroMult(Vec3Unit(combined),(Math.max(add.length(), velocity.length())));
    }
    private double boost(double speed, double boost, double halfSpeed) {
        return boost / (1.0D + speed / halfSpeed * (speed / halfSpeed));
    }
    public Vec3 tapVelocity(Vec3 velocity, Vec3 look) {
        double flat = Vec3Flat(velocity).length();
        double up = Math.max(40.0D, velocity.y());
        if (flat == (double)0.0F) {
            return new Vec3((double)0.0F, up, (double)0.0F);
        } else {
            Vec3 turned = augmentVelocity(velocity, Vec3DistroMult(Vec3Unit(look),flat));
            double speed = Vec3Flat(turned).length();
            double scale = flat >= speed ? (double)1.0F : (flat + boost(flat, speed - flat, (double)75.0F)) / speed;
            return new Vec3(turned.x() * scale, up, turned.z() * scale);
        }
    }
    public Vec3 chargedVelocity(Vec3 velocity, Vec3 look, Vec3 normal, double maxPitch) {
        Vec3 out = Vec3Flatmag(normal) > 1.0E-5 ? Vec3Flatun(normal) : new Vec3((double)0.0F, (double)0.0F, (double)1.0F);
        Vec3 direction = Vec3Flatmag(look)> 1.0E-5 ? Vec3Flatun(look) : out;
        double pitch = Math.clamp(Math.asin(Math.clamp(look.y(), (double)-1.0F, (double)1.0F)), -Math.toRadians(maxPitch), Math.toRadians(maxPitch));
        double flat = Vec3Flatmag(velocity);
        return Vec3DistroMult(direction,((flat + boost(flat, (double)30.0F, (double)75.0F)) * Math.cos(pitch)))
                .add(new Vec3((double)0.0F, (flat + (double)30.0F) * Math.sin(pitch), (double)0.0F));

    }

    public Vec3 slideVelocity(double entry, boolean charged, Vec3 towards, Vec3 facing) {
        Vec3 direction = Vec3Flatmag(towards) > 1.0E-5 ? Vec3Flatun(towards) : Vec3Flatun(facing);
        double flat = entry + boost(entry, charged ? (double)8.0F : (double)4.0F, (double)50.0F);
        return Vec3DistroMult(direction,flat).add(new Vec3((double)0.0F, (charged ? (double)10.0F : (double)35.0F) + entry * (double)0.5F, (double)0.0F));
    }

    public Vec3 launchVelocity() {

        return new Vec3(1,1,1);
    }
    private void decide() {
        if (!Actor.frozen() && Actor.velocity.y>maxFallSpeed) {
            return;
        }

        BounceType going = null;
        if (heldTime > launchThreshold && ammo>=3) {
            launchVelocity();
        } else if (heldTime >= strongThreshold) {
            going =BounceType.STRONG;
        } else {
            going = BounceType.WEAK;
        }



    }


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
