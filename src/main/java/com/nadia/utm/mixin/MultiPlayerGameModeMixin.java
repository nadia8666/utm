package com.nadia.utm.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MultiPlayerGameMode.class, remap = false)
public class MultiPlayerGameModeMixin {
    @Shadow
    private int destroyDelay;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "continueDestroyBlock", at = @At("RETURN"))
    private void utm$noBreakDelay(BlockPos pos, Direction side, CallbackInfoReturnable<Boolean> cir) {
        if (!minecraft.player.getAbilities().instabuild) destroyDelay = 0;
    }
}
