package com.nadia.utm.behavior.parkour;

import com.nadia.utm.behavior.parkour.gear.Gear;
import net.minecraft.client.player.LocalPlayer;

public final class Swing extends MovementState {
    Swing() {
    }

    public boolean start() {
        return claim();
    }

    @Override
    public void reset() {
        discard();
    }

    @Override
    protected void update(LocalPlayer player) {
        if (!Gear.GRAPPLER.swinging()) end();
    }

    @Override
    protected void exit() {
    }
}
