package com.nadia.utm.event.events;

import com.nadia.utm.behavior.parkour.gear.GearItem;
import net.neoforged.bus.api.Event;

public class GearItemRegisteredEvent extends Event {
    public final GearItem ITEM;

    public GearItemRegisteredEvent(GearItem item) {
        this.ITEM = item;
    }
}
