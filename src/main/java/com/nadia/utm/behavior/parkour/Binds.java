package com.nadia.utm.behavior.parkour;

import com.getitemfromblock.create_tweaked_controllers.controller.TweakedLinkedControllerClientHandler;
import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.client.renderer.gear.LanternLights;
import com.nadia.utm.registry.input.utmKeyMappings;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerClientHandler;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.EnumSet;

import static com.nadia.utm.behavior.parkour.States.pipeClimb;
import static com.nadia.utm.behavior.parkour.States.wallrun;

public final class Binds {
    public enum Bind {UPMOVE, DOWNMOVE, DASH, GEAR, CROUCH, TOGGLE_LANTERN}

    private static final EnumMap<Bind, Double> down = new EnumMap<>(Bind.class);
    private static final EnumMap<Bind, Double> sticky = new EnumMap<>(Bind.class);
    private static final EnumSet<Bind> suppressed = EnumSet.noneOf(Bind.class);

    public static boolean isDown(Bind bind) {
        return down.containsKey(bind);
    }

    public static double downTime(Bind bind) {
        return down.getOrDefault(bind, -1.0);
    }

    public static boolean sticky(Bind bind) {
        return sticky.containsKey(bind);
    }

    public static double stickyTime(Bind bind) {
        return sticky.getOrDefault(bind, -1.0);
    }

    public static void clearSticky(Bind bind) {
        sticky.remove(bind);
    }

    public static void forceUp(Bind bind) {
        down.remove(bind);
        suppressed.add(bind);
    }

    public static void reset() {
        down.clear();
        sticky.clear();
        suppressed.clear();
    }

    private static KeyMapping key(Minecraft mc, Bind bind) {
        return switch (bind) {
            case UPMOVE -> mc.options.keyJump;
            case DOWNMOVE -> utmKeyMappings.DOWNMOVE;
            case DASH -> utmKeyMappings.DASH;
            case GEAR -> utmKeyMappings.GEAR;
            case CROUCH -> utmKeyMappings.CROUCH;
            case TOGGLE_LANTERN -> utmKeyMappings.TOGGLE_LANTERN;
        };
    }

    static boolean captured(Minecraft mc) {
        return mc.screen != null
                || LinkedControllerClientHandler.MODE != LinkedControllerClientHandler.Mode.IDLE
                || TweakedLinkedControllerClientHandler.MODE != TweakedLinkedControllerClientHandler.Mode.IDLE;
    }

    public static void drain(Minecraft mc, LocalPlayer p) {
        for (Bind bind : Bind.values()) {
            if (captured(mc)) {
                if (isDown(bind)) release(bind, p);
                continue;
            }

            KeyMapping key = key(mc, bind);

            boolean nowDown = key.isDown();

            if (!nowDown) suppressed.remove(bind);
            if (nowDown && !isDown(bind) && !suppressed.contains(bind)) {
                press(bind, p);
                down.put(bind, Sim.time);
            }
            if (!nowDown && isDown(bind)) release(bind, p);
        }
    }

    private static void press(Bind bind, LocalPlayer p) {
        double now = Sim.time;

        down.put(bind, now);
        sticky.put(bind, now);
        suppressed.remove(bind);

        switch (bind) {
            case UPMOVE -> {
                Actor.lastJumpBuffer = now;
                if (!Actor.frozenInputsDisabled() && !Gear.GRAPPLER.swinging()) Queries.onUpPressed(p);
            }
            case DOWNMOVE -> Queries.onDownPressed(p);
            case DASH -> {
                if (!Actor.frozenInputsDisabled()) Dash.press();
            }
            case GEAR -> {
                if (!Actor.frozenInputsDisabled() && !pipeClimb.active()) Gear.useEquipped(p);
            }
            case TOGGLE_LANTERN -> LanternLights.enabled = !LanternLights.enabled;
        }
    }

    private static void release(Bind bind, LocalPlayer p) {
        double now = Sim.time;

        down.remove(bind);

        switch (bind) {
            case DOWNMOVE -> {
                Actor.lastPreparing = now;
                Actor.preparingClearAt = now + 0.1;
            }
            case DASH -> {
                if (!(wallrun.active() && Wallrun.wallboostAttempt)) Dash.release(false);
            }
            default -> {
            }
        }
    }

    private static double map(boolean down) {
        return down ? 1 : 0;
    }

    public static void sample(Minecraft mc, LocalPlayer player) {
        if (captured(mc)) {
            Actor.moveInput = Vec3.ZERO;
            Actor.localInputVector = Vec3.ZERO;
            Actor.inputScale = 1;
            return;
        }

        Actor.inputScale = (player.isUsingItem() ? 0.75 : 1) * (player.onGround() ? Physics.surfaceFactor(player, Block::getSpeedFactor) : 1);
        Vec3 goal = new Vec3(
                Math.clamp(map(mc.options.keyRight.isDown()) - map(mc.options.keyLeft.isDown()), -1, 1),
                0,
                Math.clamp(map(mc.options.keyUp.isDown()) - map(mc.options.keyDown.isDown()), -1, 1)
        );

        if (goal.lengthSqr() > 0) {
            double yaw = Math.toRadians(player.getYRot());
            Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3 right = new Vec3(-forward.z, 0, forward.x);

            Actor.moveInput = right.scale(goal.x).add(forward.scale(goal.z)).normalize();
            Actor.localInputVector = goal;
        } else {
            Actor.moveInput = Vec3.ZERO;
            Actor.localInputVector = Vec3.ZERO;
        }
    }
}
