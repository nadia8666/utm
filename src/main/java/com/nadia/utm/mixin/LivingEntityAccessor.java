package com.nadia.utm.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = LivingEntity.class, remap = false)
public interface LivingEntityAccessor {

    @Accessor("attackStrengthTicker")
    void utm$setAttackStrengthTicker(int value);

}
