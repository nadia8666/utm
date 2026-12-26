package com.nadia.utm.mixin.compat.veil;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.nadia.utm.client.renderer.NestedRender;
import foundry.veil.impl.client.render.dynamicbuffer.DynamicBufferManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DynamicBufferManager.class, remap = false)
public abstract class DynamicBufferManagerMixin {
    @ModifyReturnValue(method = "isEnabled", at = @At("RETURN"))
    private boolean utm$disableInFeeds(boolean enabled) {
        return enabled && !NestedRender.active();
    }

    @Inject(method = "setEnabled", at = @At("HEAD"), cancellable = true)
    private void utm$keepMainState(boolean enabled, CallbackInfo ci) {
        if (NestedRender.active()) ci.cancel();
    }

    @Inject(method = "endFrame", at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;info(Ljava/lang/String;)V"), cancellable = true)
    private void utm$shutUP(CallbackInfo ci) {
        ci.cancel(); // please stop flooding the logs.
    }
}
