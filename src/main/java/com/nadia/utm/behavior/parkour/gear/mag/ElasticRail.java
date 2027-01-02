package com.nadia.utm.behavior.parkour.gear.mag;

import com.nadia.utm.behavior.parkour.*;
import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.behavior.parkour.gear.GearItem;
import com.nadia.utm.behavior.parkour.gear.GearModel;
import com.nadia.utm.behavior.parkour.gear.grappler.Grappler;
import com.nadia.utm.behavior.parkour.gear.swordhax.SwordHax;
import com.nadia.utm.networking.payloads.PowerslideStatePayload;
import com.nadia.utm.registry.item.utmItems;
import com.nadia.utm.registry.model.utmModels;
import com.nadia.utm.utm;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

import static com.nadia.utm.behavior.parkour.States.powerslide;

public class ElasticRail extends Gear {
    public enum BounceType {WEAK, STRONG, LAUNCH}
    public double heldTime = 0;
    public final double strongThreshold  = 0.2;
    public final double launchThreshold = 3;
    public final double maxFallSpeed = -90*Actor.SCALE;
    public static final double pitch = 60;
    public static boolean active =false;
    public static double chargeStart = 0;



    public Vec3 Vec3Divide(Vec3 vector,double by) {
        return new Vec3(vector.x/by, vector.y/by, vector.z/by);
    }

    public Vec3 Vec3Unit(Vec3 vector) {
        return Vec3Divide(vector,vector.length());
    }

    public Vec3 Vec3Flat(Vec3 vector) {
        return new Vec3(vector.x,0,vector.z);
    }

    public static Vec3 Vec3DistroMult(Vec3 v,double distro) {
        return new Vec3(v.x*distro,v.y*distro,v.z*distro);
    }

    public double Vec3Flatmag(Vec3 v) {
        return Vec3Flat(v).length();
    }

    public Vec3 Vec3Flatun(Vec3 v) {
        return Vec3Flat(v).normalize();
    }

    public Vec3 Vec3Conversion(Vector3f v) {return new Vec3(v.x,v.y,v.z);}

    public Vec3 augmentVelocity(Vec3 velocity, Vec3 add) {
        Vec3 combined = Vec3DistroMult(Vec3Unit(velocity),(Math.max((double)0.0F, velocity.length() - add.length()))).add(add);
        return Vec3DistroMult(Vec3Unit(combined),(Math.max(add.length(), velocity.length())));
    }
    private double boost(double speed, double boost, double halfSpeed) {
        return boost / (1.0D + speed / halfSpeed * (speed / halfSpeed));
    }
    public static double ss = Actor.SCALE;
    public Vec3 tapVelocity(Vec3 velocity, Vec3 look) {
        double flat = Vec3Flat(velocity).length();
        double up = Math.max(40.0D*Actor.SCALE, velocity.y());
        if (flat == (double)0.0F) {
            return new Vec3((double)0.0F, up, (double)0.0F);
        } else {
            Vec3 turned = augmentVelocity(velocity, Vec3DistroMult(Vec3Unit(look),flat).scale(Actor.SCALE));
            double speed = Vec3Flat(turned).length();
            double scale = flat >= speed ? (double)1.0F : (flat + boost(flat, speed - flat, (double)75.0F*ss)) / speed;
            return new Vec3(turned.x() * scale, up, turned.z() * scale);
        }
    }
    public Vec3 chargedVelocity(Vec3 velocity, Vec3 look, Vec3 normal, double maxPitch) {
        Vec3 out = Vec3Flatmag(normal) > 1.0E-5 ? Vec3Flatun(normal) : new Vec3((double)0.0F, (double)0.0F, (double)1.0F);
        Vec3 direction = Vec3Flatmag(look)> 1.0E-5 ? Vec3Flatun(look) : out;
        double pitch = Math.clamp(Math.asin(Math.clamp(look.y(), (double)-1.0F, (double)1.0F)), -Math.toRadians(maxPitch), Math.toRadians(maxPitch));
        double flat = Vec3Flatmag(velocity);
        return Vec3DistroMult(direction,((flat + boost(flat, (double)30.0F*ss, (double)75.0F*ss)) * Math.cos(pitch)))
                .add(new Vec3((double)0.0F, (flat + (double)30.0F*ss) * Math.sin(pitch), (double)0.0F));

    }

    public Vec3 slideVelocity(double entry, boolean charged, Vec3 towards, Vec3 facing) {
        Vec3 direction = Vec3Flatmag(towards) > 1.0E-5 ? Vec3Flatun(towards) : Vec3Flatun(facing);
        double flat = entry + boost(entry, charged ? 8.0*ss : (double)4.0F*ss, (double)50.0F*ss);
        return Vec3DistroMult(direction,flat).add(new Vec3((double)0.0F, (charged ? (double)10.0F*ss : (double)35.0F*ss) + entry * (double)0.5F, (double)0.0F));
    }
    private static final List<Vec3> DIRECTIONS = List.of(new Vec3((double)1.0F, (double)0.0F, (double)0.0F), new Vec3((double)-1.0F, (double)0.0F, (double)0.0F), new Vec3((double)0.0F, (double)0.0F, (double)1.0F), new Vec3((double)0.0F, (double)0.0F, (double)-1.0F), new Vec3(0.70710677, (double)0.0F, 0.70710677), new Vec3(-0.70710677, (double)0.0F, 0.70710677), new Vec3(0.70710677, (double)0.0F, -0.70710677), new Vec3(-0.70710677, (double)0.0F, -0.70710677));
    private static final Vec3 HITBOX = new Vec3((double)7.0F, (double)5.0F, (double)7.0F);
    public static record MagContact(Vec3 position, Vec3 normal) { }
    public static MagContact contact() {
        Vec3 root = Actor.rootPos(Actor.bound);
        MagContact nearest = null;
        double distance = Double.POSITIVE_INFINITY;

        for(Vec3 direction : DIRECTIONS) {
            Cast.Hit hit = Cast.sphere(root, Vec3DistroMult(direction,4.5),1.6);
            if (hit.hit()  && Math.abs(hit.normal().y()) < 0.65 && hit.length() + 1.6 < distance) {
                nearest = new MagContact(hit.pos(), hit.normal());
                distance = hit.length() + 1.6;
            }
        }

        if (nearest == null || distance > 1.6) {
            for(Vec3 direction : DIRECTIONS) {
                Cast.Hit hit = Cast.ray(root, Vec3DistroMult(direction,1.6));
                if (hit.hit()  && Math.abs(hit.normal().y()) < 0.65 && hit.length() < distance) {
                    nearest = new MagContact(hit.pos(), hit.normal());
                    distance = hit.length();
                }
            }
        }

        if (nearest == null && Actor.bound.level().getBlockCollisions(null, new AABB(root, HITBOX) ).iterator().hasNext()) {
            nearest = new MagContact(root.add(Actor.rootLook(Actor.bound)), Vec3DistroMult(Actor.rootLook(Actor.bound),-1));
        }

        return nearest;
    }

    public double getChargeTime() {
        return (!active ? 0 : Math.clamp(Sim.now() - chargeStart, 0,4));
    }

    public Vec3 launchVelocity() {

        return new Vec3(1,1,1);
    }
    private void decide() {
        active = false;
        MagContact contact = contact();
        if (Actor.frozen() || Actor.velocity.y < maxFallSpeed || Actor.ground && !powerslide.active() || contact==null) {
            return;
        }

        //todo fix bounce from anywhere
        //todo look ate claudeslaop implementation of bounce rail to see if velocity is Manipulated anywhere before its set
        //todo becuase reborns bounce Increases bounce power based on level yet none of such code appears in Your code.
        //todo perhaps that part is the finnicky one
        Vec3 Finalvel = null;
        BounceType going = null;
        if (powerslide.active()) {
            Finalvel = slideVelocity(Powerslide.entrySpeed, (heldTime >= strongThreshold), (heldTime >= strongThreshold) ? Vec3Conversion(Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector()) : Actor.velocity, Actor.rootLook(Actor.bound));
            powerslide.end(); // just cancel it entirely
            Actor.ground=false;
            Actor.inFalseCoyote=false;

            // no ammo loss
        } else if (heldTime > launchThreshold && ammo>=3) {
            decrementAmmo(); decrementAmmo(); decrementAmmo();
            Finalvel = launchVelocity();
        } else if (heldTime >= strongThreshold) {
            decrementAmmo();

           Finalvel = chargedVelocity(Actor.velocity, Vec3Conversion(Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector()), contact.normal, pitch);
        } else {
            decrementAmmo();
            Finalvel = tapVelocity(Actor.velocity, Vec3Conversion(Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector()));
        }

        Actor.setVelocity(Finalvel);
    }

    @Override
    public boolean use(LivingEntity player) {
        if (active || !canActivate() || Actor.frozen()) return false;
        active=true;
        chargeStart = Sim.now();

        return  true;
    }

    @Override
    public void step(LivingEntity bound, double delta) {
        if (active) {
            heldTime = getChargeTime();
            if (!Binds.isDown(Binds.Bind.GEAR)) {
                active=false;
                decide();
            }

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
        super(2, new int[]{1, 2, 3}, Slot.GEAR, new GearModel(new SwordHax.Part(utmModels.BOUNCE_RAIL, GearModel.Limb.LEFT_ARM)));
    }
}
