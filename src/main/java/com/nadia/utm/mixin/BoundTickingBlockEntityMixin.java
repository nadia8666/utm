package com.nadia.utm.mixin;

import com.nadia.utm.block.misc.large_basin.LargeBasinBlockEntity;
import com.nadia.utm.server.AntiwaterInstability;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LevelChunk.BoundTickingBlockEntity.class, remap = false)
public class BoundTickingBlockEntityMixin {
    @Shadow
    @Final
    private BlockEntity blockEntity;

    @Inject(method = "tick", at = @At("TAIL"))
    private void utm$antiwaterInstability(CallbackInfo ci) {
        Level level = blockEntity.getLevel();
        if (level == null || level.isClientSide || blockEntity.isRemoved()) return;

        BlockPos pos = blockEntity.getBlockPos();
        if (Math.floorMod(level.getGameTime() + pos.asLong(), AntiwaterInstability.INTERVAL) != 0) return;
        if (blockEntity instanceof IMultiBlockEntityContainer multi && !multi.isController()) return;

        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        for (Direction side : Direction.values()) {
            if (handler != null) break;
            handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
        }
        if (handler == null) return;

        AntiwaterInstability.roll(level, handler, blockEntity instanceof LargeBasinBlockEntity,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }
}
