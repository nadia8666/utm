package com.nadia.utm.mixin;

import com.nadia.utm.behavior.parkour.MovementController;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockItem.class, remap = false)
public abstract class BlockItemMixin {
    @Inject(method = "canPlace", at = @At("RETURN"), cancellable = true)
    private void utm$place(BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (!MovementController.enabled()) return;

        Player player = context.getPlayer();
        if (player == null) return;
        BlockPos pos = context.getClickedPos();
        if (utm$isOverlap(player, context.getLevel(), pos, state)) {
            cir.setReturnValue(utm$canPush(player, context.getLevel(), pos, state));
        }
    }

    @Unique
    private static boolean utm$isOverlap(Player player, Level level, BlockPos pos, BlockState state) {
        AABB playerBox = player.getBoundingBox();
        VoxelShape shape = state.getCollisionShape(level, pos, CollisionContext.of(player));
        for (AABB local : shape.toAabbs()) {
            if (local.move(pos).intersects(playerBox)) return true;
        }
        return false;
    }

    @Unique
    private static boolean utm$canPush(Player player, Level level, BlockPos pos, BlockState state) {
        AABB playerBox = player.getBoundingBox();
        VoxelShape shape = state.getCollisionShape(level, pos, CollisionContext.of(player));
        double top = Double.NEGATIVE_INFINITY;
        for (AABB local : shape.toAabbs()) {
            AABB blockBox = local.move(pos);
            if (blockBox.intersects(playerBox)) top = Math.max(top, blockBox.maxY);
        }

        if (!Double.isFinite(top)) return false;
        double lift = Math.max(0, top - playerBox.minY) + 0.01;
        return level.noCollision(player, playerBox.move(0, lift, 0));
    }
}
