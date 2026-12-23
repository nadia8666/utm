package com.nadia.utm.mixin;

import com.nadia.utm.block.misc.large_basin.LargeBasinBlockEntity;
import com.nadia.utm.registry.fluid.utmFluids;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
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
        if (Math.floorMod(level.getGameTime() + pos.asLong(), 20) != 0) return;
        if (blockEntity instanceof IMultiBlockEntityContainer multi && !multi.isController()) return;

        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        for (Direction side : Direction.values()) {
            if (handler != null) break;
            handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
        }
        if (handler == null) return;

        int antiwater = 0;
        int water = 0;
        int coolant = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack stack = handler.getFluidInTank(tank);
            if (stack.is(utmFluids.ANTIWATER)) antiwater += stack.getAmount();
            else if (stack.is(Fluids.WATER)) water += stack.getAmount();
            else if (stack.is(utmFluids.MUNDANEWATER)) coolant += stack.getAmount();
        }
        if (antiwater == 0) return;

        boolean large = blockEntity instanceof LargeBasinBlockEntity;
        double coolantAlpha = Math.clamp(coolant / antiwater, 0, 1);
        boolean wet = water > 0;
        boolean chaos = coolantAlpha > 0 && wet;
        int chance = Mth.floor(100 * (large ? 10 : 1) * (49 * coolantAlpha + 1) * (wet ? 0.25 : 1) * (chaos ? 0.01 : 1));
        if (level.getRandom().nextIntBetweenInclusive(1, Math.max(chance, 1)) != 1) return;

        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                10F + antiwater / 1000F, true, Level.ExplosionInteraction.BLOCK);
    }
}
