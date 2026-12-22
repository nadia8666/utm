package com.nadia.utm.behavior.parkour;

import net.minecraft.client.player.LocalPlayer;

public abstract class MovementState implements ActorFunction {
    private static MovementState current = null;

    public final boolean active() {
        return current == this;
    }

    public final boolean start(LocalPlayer player) {
        if (active() || !canEnter(player)) return false;
        if (current != null && !current.stop()) return false;

        current = this;
        enter(player);
        return true;
    }

    public final boolean stop() {
        if (!active()) return true;
        if (!canExit()) return false;

        end();
        return true;
    }

    public final void end() {
        if (!active()) return;

        current = null;
        exit();
    }

    protected final void discard() {
        if (active()) current = null;
    }

    @Override
    public final void step(LocalPlayer player) {
        if (active()) update(player);
        else idle(player);
    }

    protected abstract boolean canEnter(LocalPlayer player);

    protected abstract void enter(LocalPlayer player);

    protected abstract void update(LocalPlayer player);

    protected abstract void exit();

    protected boolean canExit() {
        return true;
    }

    protected void idle(LocalPlayer player) {
    }
}
