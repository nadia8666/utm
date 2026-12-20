package com.nadia.utm.behavior.parkour.gear;

import net.minecraft.world.item.Item;

public class GearItem extends Item {
    public GearTypes gearID;

    public GearItem(Properties properties, GearTypes gear) {
        super(properties);
        this.gearID = gear;
    }
}
