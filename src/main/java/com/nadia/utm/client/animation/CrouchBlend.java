package com.nadia.utm.client.animation;

import com.nadia.utm.behavior.parkour.Stance;
import net.minecraft.Util;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CrouchBlend {
    private static final float RATE = 16;
    private static final double MAX_STEP = 0.1;
    private static final int MAX_STATES = 64;

    private static final class Blend {
        float amount = 0;
        long nanos = 0;
    }

    private static final Map<UUID, Blend> BLENDS = new HashMap<>();

    public static float amount(AbstractClientPlayer player) {
        if (BLENDS.size() > MAX_STATES) BLENDS.clear();
        Blend blend = BLENDS.computeIfAbsent(player.getUUID(), id -> new Blend());

        long now = Util.getNanos();
        double dt = Mth.clamp((now - blend.nanos) / 1.0E9, 0, MAX_STEP);
        blend.nanos = now;

        float target = Stance.kind(player) == Stance.Kind.CROUCH ? 1 : 0;
        float step = (float) (RATE * dt);
        blend.amount += Mth.clamp(target - blend.amount, -step, step);
        return blend.amount;
    }
}
