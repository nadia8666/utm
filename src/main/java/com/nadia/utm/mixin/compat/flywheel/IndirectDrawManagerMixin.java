package com.nadia.utm.mixin.compat.flywheel;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.engine_room.flywheel.backend.engine.indirect.IndirectDrawManager;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.VeilRenderer;
import foundry.veil.api.client.render.dynamicbuffer.DynamicBufferType;
import foundry.veil.impl.client.render.dynamicbuffer.DynamicBufferManager;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL32C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings("UnstableApiUsage")
@Mixin(value = IndirectDrawManager.class, remap = false)
public abstract class IndirectDrawManagerMixin {
    @Unique
    private int utm$drawFramebuffer;

    @Unique
    private boolean utm$active;

    @Inject(method = "render", at = @At("HEAD"))
    private void utm$begin(CallbackInfo ci) {
        VeilRenderer renderer = VeilRenderSystem.renderer();
        DynamicBufferManager manager = renderer != null ? renderer.getDynamicBufferManger() : null;

        if (manager == null || !manager.isEnabled()) return;

        int required = DynamicBufferType.encode(DynamicBufferType.ALBEDO, DynamicBufferType.NORMAL);

        if ((manager.getActiveBuffers() & required) != required) return;

        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        utm$drawFramebuffer = GL30C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);

        GL32C.glFramebufferTexture(GL30C.GL_DRAW_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT1, manager.getBufferTexture(DynamicBufferType.ALBEDO), 0);
        GL32C.glFramebufferTexture(GL30C.GL_DRAW_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT2, manager.getBufferTexture(DynamicBufferType.NORMAL), 0);
        GL20C.glDrawBuffers(new int[]{GL30C.GL_COLOR_ATTACHMENT0, GL30C.GL_COLOR_ATTACHMENT1, GL30C.GL_COLOR_ATTACHMENT2});

        utm$active = true;
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void utm$end(CallbackInfo ci) {
        if (!utm$active) return;

        GL20C.glDrawBuffers(new int[]{GL30C.GL_COLOR_ATTACHMENT0});

        GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, utm$drawFramebuffer);

        utm$active = false;
    }
}