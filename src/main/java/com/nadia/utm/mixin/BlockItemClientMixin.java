package com.nadia.utm.mixin;

import com.nadia.utm.behavior.parkour.HumanoidPhysics;
import com.nadia.utm.behavior.parkour.MovementController;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockItem.class, remap = false)
public abstract class BlockItemClientMixin {
    @Inject(method = "placeBlock", at = @At("RETURN"))
    private void utm$push(BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || !context.getLevel().isClientSide || !MovementController.enabled()) return;
        if (!(context.getPlayer() instanceof LocalPlayer player) || player != MovementController.bound) return;

        BlockPos pos = context.getClickedPos();
        HumanoidPhysics.queuePushFromPlace(pos);
    }
}
