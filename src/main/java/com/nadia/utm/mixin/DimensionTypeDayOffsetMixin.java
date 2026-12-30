package com.nadia.utm.mixin;

import com.nadia.utm.registry.planets.utmPlanets;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = DimensionType.class, remap = false)
public class DimensionTypeDayOffsetMixin {
    @ModifyVariable(method = "timeOfDay", at = @At("HEAD"), argsOnly = true)
    private long utm$planetDayOffset(long dayTime) {
        for (utmPlanets.Planet planet : utmPlanets.ALL_PLANETS)
            if (planet.dayOffset() != 0 && planet.key().location().equals(((DimensionType) (Object) this).effectsLocation()))
                return dayTime + (long) planet.dayOffset();

        return dayTime;
    }
}