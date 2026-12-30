package com.nadia.utm.mixin;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerChunkSender.class, remap = false)
public class PlotChunkDropMixin {
    @Inject(method = "dropChunk", at = @At("HEAD"), cancellable = true)
    private void utm$sableIsStealingMyPlot(ServerPlayer player, ChunkPos pos, CallbackInfo ci) {
        SubLevelContainer container = SubLevelContainer.getContainer(player.serverLevel());
        if (container != null && container.inBounds(pos)) ci.cancel();
    }
}