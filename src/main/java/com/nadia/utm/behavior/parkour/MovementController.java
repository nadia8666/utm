package com.nadia.utm.behavior.parkour;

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
    private static LocalPlayer bound;
    public static boolean lastEnabled = false;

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
    }

    private static void step() {
        Minecraft mc = Minecraft.getInstance();

        HumanoidVisual.beginStep(bound);
        HumanoidPhysics.adoptExternalVelocity(bound);
        Binds.drain(mc, bound);
        HumanoidInput.sample(mc, bound);
        Actor.update(mc, bound);

        Queries.step(bound);
        Dash.step();
        Powerslide.step(bound);
        Dropdown.step(bound);
        Climb.step(bound);
        Wallrun.step(bound);
        Coil.step();

        ParkourMovement.prePhysics(mc, bound);
        HumanoidPhysics.step(bound);
        ParkourMovement.postPhysics(mc);
        HumanoidVisual.endStep(bound);
    }

    public static void onRender(RenderFrameEvent.Pre event) {
        if (!enabled()) {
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

        FixedSim.update(mc.isPaused(), MovementController::step);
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
        utmEventHost.register(RenderFrameEvent.Pre.class, event -> {
            if (enabled()) HumanoidVisual.tickBob(Minecraft.getInstance());
        });
    }
}
