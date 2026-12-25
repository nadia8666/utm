package com.nadia.utm.behavior.parkour;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.function.UnaryOperator;

public abstract class MovementState implements ActorFunction {
    private static MovementState current = null;

    public final boolean active() {
        return current == this;
    }

    protected final boolean claim() {
        if (active()) return true;
        if (current != null && !current.stop()) return false;

        current = this;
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

    protected abstract void update(LocalPlayer player);

    protected void carry(UnaryOperator<Vec3> point, UnaryOperator<Vec3> direction) {
    }

    protected abstract void exit();

    protected boolean canExit() {
        return true;
    }

    protected void idle(LocalPlayer player) {
    }
}
