package com.nadia.utm.behavior.parkour.gear;

import net.minecraft.world.item.Item;

public class GearItem<I extends Gear> extends Item {
    public I gear;

    public GearItem(Properties properties, I gear) {
        super(properties);
        this.gear = gear;

        gear.item = this;
    }
}
