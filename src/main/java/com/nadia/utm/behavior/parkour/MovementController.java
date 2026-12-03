package com.nadia.utm.behavior.parkour;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

@ForceLoad(dist = Dist.CLIENT)
public class MovementController {
    private static LocalPlayer bound;

    private static void bind(LocalPlayer player) {
        bound = player;
        FixedSim.reset();
        HumanoidPhysics.reset(player);
        HumanoidVisual.reset(player);
        ParkourMovement.reset();
    }

    private static void step() {
        Minecraft mc = Minecraft.getInstance();

        HumanoidVisual.beginStep(bound);
        HumanoidPhysics.adoptExternalVelocity(bound);
        HumanoidInput.sample(mc, bound);
        ParkourMovement.prePhysics(mc, bound);
        HumanoidPhysics.step(bound);
        ParkourMovement.postPhysics(mc);
        HumanoidVisual.endStep(bound);
    }

    public static void onRender(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null || mc.level == null) {
            bound = null;
            FixedSim.reset();
            return;
        }

        if (player != bound) bind(player);

        FixedSim.update(mc.isPaused(), MovementController::step);
    }

    static {
        FixedSim.addHook(FixedSim.Hook.BEFORE_STEP, () -> HumanoidVisual.restoreSim(bound));
        FixedSim.addHook(FixedSim.Hook.AFTER_STEP, () -> HumanoidVisual.applyVisual(bound));

        utmEventHost.register(RenderFrameEvent.Pre.class, MovementController::onRender);
        utmEventHost.register(ClientTickEvent.Pre.class, event -> HumanoidVisual.tickBob(Minecraft.getInstance()));
    }
}
