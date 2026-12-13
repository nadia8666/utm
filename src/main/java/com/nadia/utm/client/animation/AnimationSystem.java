package com.nadia.utm.client.animation;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@ForceLoad(dist = Dist.CLIENT)
public final class AnimationSystem {
    private static final float MAX_FRAME_DELTA = 0.1f;

    private static long lastNanos = 0;

    public static void onFrame(RenderFrameEvent.Pre event) {
        long now = System.nanoTime();
        float delta = lastNanos == 0 ? 0 : Math.min(MAX_FRAME_DELTA, (now - lastNanos) / 1.0E9f);
        lastNanos = now; // ipod

        Minecraft mc = Minecraft.getInstance();
        boolean paused = mc.isPaused();
        if (paused) delta = 0;
        if (!paused && mc.player != null) ItemAnimationSystem.updateUse(mc.player);

        AnimationController.update(delta);
    }

    static {
        AnimationList.init();
        utmEventHost.register(RegisterClientReloadListenersEvent.class, event -> event.registerReloadListener(AnimationRegistry.INSTANCE));
        utmEventHost.register(RenderLevelStageEvent.class, FirstPersonBody::render);
        utmEventHost.register(ClientPlayerNetworkEvent.LoggingOut.class, event -> AnimationController.clear());
    }
}
