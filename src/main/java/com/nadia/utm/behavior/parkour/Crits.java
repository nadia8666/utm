package com.nadia.utm.behavior.parkour;

//import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.PowerslideStatePayload;
import com.nadia.utm.utm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;



@ForceLoad
public final class Crits {
    private static void onCrit(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (!(event.getTarget() instanceof LivingEntity)) return;

        boolean fallingChargedHit = !player.onGround()
                && player.fallDistance > 0
                && player.getAttackStrengthScale(0.5f) > 0.9f;
     //   boolean coilingHaxHit = !player.onGround() && player.getAttackStrengthScale(0.5f) > 0.9f
     //           && Actor.coiling
    //            && Gear.SWORD_HAX.isEquipped();
    //    if (coilingHaxHit) {
    //        double power = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
    //        if (power<2) return; //no punchy
    //        utm.LOGGER.info("yes");
     //      // player.setPos(event.getTarget().position().add(new Vec3(0,0.5+event.getTarget().getEyeHeight(),0))  );
     //       Actor.speedBoost();
     //       Actor.inFalseCoyote=true;
      //      Vec3 flatvel = Actor.velocity.multiply(1,0,1);
     //       flatvel.add( (player.position().multiply(1,0,1).subtract(event.getTarget().position().multiply(1,0,1)).normalize().multiply(4+power,1,4+power)));
       //     Physics.setVelocity(flatvel.add(0,6+ Math.pow(power,0.8),0));
//
     //       event.setCriticalHit(true);
      //      event.setDamageMultiplier(1.5f);

   //         return;
    //    }
        if ((fallingChargedHit || PowerslideStatePayload.isActive(player)) && !event.isCriticalHit()) {
            event.setCriticalHit(true);
            event.setDamageMultiplier(1.5f);
        }

    }

    static {
        utmEventHost.register(CriticalHitEvent.class, Crits::onCrit);
    }
}
