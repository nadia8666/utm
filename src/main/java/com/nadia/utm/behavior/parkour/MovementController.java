package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.client.animation.AnimationSystem;
import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

// TODO: same deal with merging this
@ForceLoad(dist = Dist.CLIENT)
public class MovementController {
    public static LocalPlayer bound;
    public static boolean lastEnabled = false;
    private static boolean lastRiding = false;

    private static void bind(LocalPlayer player) {
        bound = player;
        FixedSim.reset();
        HumanoidPhysics.reset(player);
        HumanoidVisual.reset(player);
        ParkourMovement.reset();
        Binds.reset();
        Actor.reset();
        Dash.reset();
        Powerslide.reset();
        Dropdown.reset();
        Climb.reset();
        Wallrun.reset();
        Landing.reset();
        Queries.reset();
        Coil.reset();
        Sounds.reset();
        ActorAnimation.reset();
    }

    private static void step() {
        Minecraft mc = Minecraft.getInstance();

        HumanoidVisual.beginStep(bound);
        HumanoidPhysics.adoptExternalVelocity(bound);
        Binds.drain(mc, bound);
        HumanoidInput.sample(mc, bound);
        Actor.update(mc, bound);
        AnimationList.step();
        ActorAnimation.step(mc, bound);

        Queries.step(bound);
        Dash.step();
        Powerslide.step(bound);
        Dropdown.step(bound);
        Climb.step(bound);
        Wallrun.step(bound);
        Coil.step(bound);
        Sounds.step(bound);

        ParkourMovement.prePhysics(mc, bound);
        HumanoidPhysics.step(bound);
        ParkourMovement.postPhysics(mc);
        HumanoidVisual.endStep(bound);
    }

    public static void onRender(RenderFrameEvent.Pre event) {
        if (!enabled()) {
            if (lastEnabled && Powerslide.active) Powerslide.reset();
            if (lastRiding) {
                AnimationList.SIT.stop(0);
                AnimationSystem.onFrame(event);
                lastRiding = false;
            }
            if (lastEnabled) lastEnabled = false;
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null || mc.level == null || !lastEnabled) {
            lastEnabled = true;
            bound = null;
            FixedSim.reset();
            return;
        }

        if (player != bound) bind(player);

        if (player.isPassenger()) {
            if (Powerslide.active) Powerslide.reset();
            if (!lastRiding) {
                HumanoidVisual.restoreSim(player);
                HumanoidVisual.reset(player);
                HumanoidPhysics.reset(player);
                FixedSim.reset();
                AnimationList.safeStopAll();
                lastRiding = true;
            }

            AnimationList.SIT.safePlay();
            AnimationSystem.onFrame(event);
            return;
        }

        if (lastRiding) {
            AnimationList.SIT.stop();
            bind(player);
            lastRiding = false;
        }

        FixedSim.update(mc.isPaused(), MovementController::step);
        AnimationSystem.onFrame(event);
    }

    public static boolean enabled() {
        return utmServerConfig.SPEC.isLoaded() && utmServerConfig.PARKOUR_ENABLED.get();
    }

    static {
        FixedSim.addHook(FixedSim.Hook.BEFORE_STEP, () -> {
            if (enabled()) HumanoidVisual.restoreSim(bound);
        });
        FixedSim.addHook(FixedSim.Hook.AFTER_STEP, () -> {
            if (enabled()) HumanoidVisual.applyVisual(bound);
        });

        utmEventHost.register(RenderFrameEvent.Pre.class, MovementController::onRender);
    }
}
