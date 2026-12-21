package com.nadia.utm.block;

import com.nadia.utm.block.base.HorizontalBlock;
import com.nadia.utm.registry.buffs.utmBuffs;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;


public class InterdictorBlock extends HorizontalBlock {
    public InterdictorBlock(Properties properties) {
        super(properties);
    }

    protected void neighborChanged(@NotNull BlockState state, Level level, @NotNull BlockPos pos, @NotNull Block block, @NotNull BlockPos fromPos, boolean isMoving) {
        if (!level.isClientSide && level.hasNeighborSignal(pos))  {
            for (LivingEntity entity : level.getNearbyEntities(LivingEntity.class, TargetingConditions.DEFAULT, null, AABB.ofSize(pos.getCenter(), 512, 512, 512)))
                entity.addEffect(new MobEffectInstance(utmBuffs.INTERDICTED, 30 * 20, 1));
        }
    }
}
