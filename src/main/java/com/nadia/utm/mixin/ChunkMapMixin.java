package com.nadia.utm.mixin;

import com.nadia.utm.server.DeferredTerrain;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChunkMap.class, remap = false)
public class ChunkMapMixin {
    @Shadow
    @Final
    ServerLevel level;

    @Shadow
    @Final
    private Long2ObjectLinkedOpenHashMap<ChunkHolder> updatingChunkMap;

    @Shadow
    @Final
    private Long2ObjectLinkedOpenHashMap<ChunkHolder> pendingUnloads;

    @Inject(method = "createEmptyChunk", at = @At("RETURN"))
    private void utm$deferTerrain(ChunkPos pos, CallbackInfoReturnable<ChunkAccess> cir) {
        if (DeferredTerrain.defer(level, pos) && cir.getReturnValue() instanceof ProtoChunk chunk)
            chunk.setPersistedStatus(ChunkStatus.FULL);
    }

    @Inject(method = "save", at = @At("HEAD"), cancellable = true)
    private void utm$skipUngenerated(ChunkAccess chunk, CallbackInfoReturnable<Boolean> cir) {
        if (DeferredTerrain.hollow(level, chunk.getPos())) cir.setReturnValue(false);
    }

    @Inject(method = "skipPlayer", at = @At("HEAD"), cancellable = true)
    private void utm$releaseForReload(ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if (DeferredTerrain.reloading(level, player, pos -> updatingChunkMap.containsKey(pos) || pendingUnloads.containsKey(pos)))
            cir.setReturnValue(true);
    }
}
