package com.nadia.utm.client.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nadia.utm.behavior.parkour.MovementController;
import com.nadia.utm.config.utmClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class FirstPersonBody {
    public static boolean rendering = false;
    public static boolean hideLegs = false;

    public static boolean enabled(Minecraft mc) {
        if (mc.player == null || !MovementController.enabled()) return false;
        if (!utmClientConfig.ANIMATION_SYSTEM.getAsBoolean() || !utmClientConfig.FIRST_PERSON_BODY.getAsBoolean())
            return false;
        if (!mc.options.getCameraType().isFirstPerson()) return false;

        Animator local = AnimationController.localOrNull();
        return local != null && local.hasActive();
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        if (!enabled(mc) || mc.level == null) return;

        LocalPlayer player = mc.player;
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(player.getEyePosition(partialTick)));

        hideLegs = (AnimationList.POWERSLIDE.isPlaying() || AnimationList.POWERSLIDE_IN.isPlaying() || AnimationList.POWERSLIDE_SLOW.isPlaying()) && cam.y - player.getY() < 0.3;
        rendering = true;
        try {
            Vec3 at = player.getPosition(partialTick);
            dispatcher.render(player, at.x - cam.x, at.y - cam.y, at.z - cam.z,
                    player.getViewYRot(partialTick), partialTick, new PoseStack(), buffer, light);
            buffer.endBatch();
        } finally {
            rendering = false;
            hideLegs = false;
        }
    }
}
