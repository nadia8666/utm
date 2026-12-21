package com.nadia.utm.mixin.compat.veil;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nadia.utm.client.renderer.NestedRender;
import foundry.veil.api.client.render.VeilRenderer;
import foundry.veil.api.client.render.dynamicbuffer.DynamicBufferType;
import foundry.veil.api.client.render.light.renderer.LightRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LightRenderer.class, remap = false)
public abstract class LightRendererMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lfoundry/veil/api/client/render/VeilRenderer;disableBuffers(Lnet/minecraft/resources/ResourceLocation;[Lfoundry/veil/api/client/render/dynamicbuffer/DynamicBufferType;)Z"))
    private boolean utm$keepBuffers(VeilRenderer renderer, ResourceLocation name, DynamicBufferType[] buffers, Operation<Boolean> original) {
        return !NestedRender.available() && original.call(renderer, name, buffers);
    }
}
