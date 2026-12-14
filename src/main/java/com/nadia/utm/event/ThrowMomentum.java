package com.nadia.utm.event;

import com.nadia.utm.behavior.parkour.MovementController;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;

@ForceLoad()
public class ThrowMomentum {
    public static void onToss(ItemTossEvent event) {
        if (!MovementController.enabled()) return;

        ItemEntity item = event.getEntity();
        item.setDeltaMovement(item.getDeltaMovement().add(event.getPlayer().getKnownMovement()));
    }

    static {
        utmEventHost.register(ItemTossEvent.class, ThrowMomentum::onToss);
    }
}
