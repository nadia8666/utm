package com.nadia.utm.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ScreenEffectRenderer.class, remap = false)
public abstract class PowerslideCameraOverlayMixin {
    @ModifyExpressionValue(
            method = "renderScreenEffect",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;getOverlayBlock(Lnet/minecraft/world/entity/player/Player;)Lorg/apache/commons/lang3/tuple/Pair;"
            )
    )
    private static Pair<BlockState, BlockPos> utm$hidePowerslideBlockOverlay(Pair<BlockState, BlockPos> overlay) {
        return null;
    }
}
