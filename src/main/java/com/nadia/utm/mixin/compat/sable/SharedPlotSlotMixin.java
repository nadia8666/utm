package com.nadia.utm.mixin.compat.sable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.BitSet;

@Mixin(value = SubLevelContainer.class, remap = false)
public class SharedPlotSlotMixin {
    @WrapOperation(method = "getFirstEmptyPlot", at = @At(value = "INVOKE", target = "Ljava/util/BitSet;get(I)Z"))
    private boolean utm$uniqueAcrossDimensions(BitSet occupancy, int bitIndex, Operation<Boolean> original) {
        if (original.call(occupancy, bitIndex)) return true;
        if (!((Object) this instanceof ServerSubLevelContainer container)) return false;

        for (ServerLevel level : container.getLevel().getServer().getAllLevels()) {
            ServerSubLevelContainer other = SubLevelContainer.getContainer(level);
            if (other != null && other.getOccupancy().get(bitIndex)) return true;
        }
        return false;
    }
}
