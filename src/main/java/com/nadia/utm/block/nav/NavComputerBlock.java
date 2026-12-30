package com.nadia.utm.block.nav;

import com.nadia.utm.block.base.HorizontalBlock;
import com.nadia.utm.client.ui.nav.NavScreen;
import com.nadia.utm.registry.block.utmBlockEntities;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class NavComputerBlock extends HorizontalBlock implements IBE<NavComputerBlockEntity> {
    public NavComputerBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hit) {
        if (level.isClientSide && level.getBlockEntity(pos) instanceof NavComputerBlockEntity computer) {
            if (computer.isSecondary()) player.displayClientMessage(Component.translatable("utm.nav.secondary"), true);
            NavScreen.open(computer.primaryPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Class<NavComputerBlockEntity> getBlockEntityClass() {
        return NavComputerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends NavComputerBlockEntity> getBlockEntityType() {
        return utmBlockEntities.NAV_COMPUTER.get();
    }
}