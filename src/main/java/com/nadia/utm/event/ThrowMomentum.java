package com.nadia.utm.event;

import com.nadia.utm.config.utmServerConfig;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;

@ForceLoad()
public class ThrowMomentum {
    public static void onToss(ItemTossEvent event) {
        if (!utmServerConfig.parkourEnabled()) return;

        ItemEntity item = event.getEntity();
        item.setDeltaMovement(item.getDeltaMovement().add(event.getPlayer().getKnownMovement()));
    }

    static {
        utmEventHost.register(ItemTossEvent.class, ThrowMomentum::onToss);
    }
}
