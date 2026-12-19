//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by Fernflower decompiler)
//

package com.nadia.utm.item;

import com.nadia.utm.mixin.LivingEntityAccessor;
import com.nadia.utm.registry.sound.utmSounds;
import com.nadia.utm.utm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.Tool.Rule;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.List;

public class ScytheItem extends CaneItem {
    public ScytheItem(Tier tier, Properties properties) {
        super(tier, properties.component(DataComponents.TOOL, createToolProperties()));
    }

    public ScytheItem(Tier p_tier, Properties p_properties, Tool toolComponentData) {
        super(p_tier, p_properties.component(DataComponents.TOOL, toolComponentData));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        if (usedHand == InteractionHand.MAIN_HAND) {
            utm.LOGGER.info("g");
        //    if (player instanceof ServerPlayer serverPlayer) {
                utm.LOGGER.info("e");
          //      LivingEntityAccessor accessor = (LivingEntityAccessor) serverPlayer;
                Vec3 pos2 = player.position();
              player.attackStrengthTicker = (int) player.getCurrentItemAttackStrengthDelay();
              utm.LOGGER.info("a");

            if (player.level() instanceof ServerLevel slevel) {
                slevel.playSound(null, pos2.x, pos2.y, pos2.z, SoundEvents.GRINDSTONE_USE, player.getSoundSource(), 0.25F, 0.5F);
                    player.getCooldowns().addCooldown(this, 20 * 6); //5 + 3 + 1

                }
        //        accessor.utm$setAttackStrengthTicker((int) Math.ceil(serverPlayer.getCurrentItemAttackStrengthDelay()));


         //   }
            return InteractionResultHolder.sidedSuccess(
                    player.getItemInHand(usedHand),
                    level.isClientSide
            );

        }
        return super.use(level, player, usedHand);
    }
}
