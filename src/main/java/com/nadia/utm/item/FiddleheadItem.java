package com.nadia.utm.item;

import com.nadia.utm.behavior.parkour.Actor;
import com.nadia.utm.behavior.parkour.Physics;
import com.nadia.utm.utm;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.NotNull;


public class FiddleheadItem extends CaneItem {
    public FiddleheadItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    public FiddleheadItem(Tier p_tier, Properties p_properties, Tool toolComponentData) {
        super(p_tier, p_properties, toolComponentData);
    }

    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.SPEAR;
    }

    public void boost() {
        Vec3 angle = Actor.bound.getLookAngle();
        Vec3 speed = Actor.velocity;
        Vec3 add = new Vec3(angle.x * 2.5f, angle.y * 2.5f, angle.z * 2.5f);
        Vec3 newSpeed = speed.add(add);
        Physics.setVelocity(newSpeed);
    }

    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, Player player, @NotNull InteractionHand hand) {
        ItemStack itemstack = player.getItemInHand(hand);

        if (!isTooDamagedToUse(itemstack)) {
            if (utm.isClient())
                boost();

            itemstack.setDamageValue(itemstack.getDamageValue() + 1); // there is probably a better way to do this with HurtAndBreak...
            player.getCooldowns().addCooldown(this,20); //5 + 3 + 1

            return InteractionResultHolder.consume(itemstack);
        } else {
            return InteractionResultHolder.fail(itemstack);
        }
    }

    private static boolean isTooDamagedToUse(ItemStack stack) {
        return stack.getDamageValue() >= stack.getMaxDamage() - 1;
    }

    public boolean canPerformAction(@NotNull ItemStack stack, @NotNull ItemAbility itemAbility) {
        return true; // yes
    }

}
