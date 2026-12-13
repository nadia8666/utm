package com.nadia.utm.behavior.parkour;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.PowerslideStatePayload;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

@ForceLoad
public final class ParkourCrits {
    private static void onCriticalHit(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (!(event.getTarget() instanceof LivingEntity)) return;

        boolean fallingChargedHit = !player.onGround()
                && player.fallDistance > 0
                && player.getAttackStrengthScale(0.5f) > 0.9f;
        if ((fallingChargedHit || PowerslideStatePayload.isActive(player)) && !event.isCriticalHit()) {
            event.setCriticalHit(true);
            event.setDamageMultiplier(1.5f);
        }
    }

    static {
        utmEventHost.register(CriticalHitEvent.class, ParkourCrits::onCriticalHit);
    }
}
