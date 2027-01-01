package com.nadia.utm.event.events;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.ThrowMomentum;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.item.BulwarkItem;
import com.nadia.utm.registry.item.tool.utmTools;
import com.nadia.utm.utm;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

@ForceLoad()
public class BulwarkHitboxEvent {

    @SubscribeEvent
    public static void onShieldBlock(LivingShieldBlockEvent event) {
        utm.LOGGER.info("dides");
        LivingEntity entity = event.getEntity();
        DamageSource source = event.getDamageSource();

        if (entity.level().isClientSide()) return;

        ItemStack usedItem = entity.getUseItem();
        ItemStack offhand = entity.getOffhandItem();

        boolean isRaised = entity.isUsingItem() && usedItem.is(utmTools.BULWARK.get());
        boolean isPassive = !isRaised && offhand.is(utmTools.BULWARK.get());
        if (!isRaised && !isPassive) return;
        if (source.is(DamageTypeTags.BYPASSES_SHIELD)) return;
        // Raised shield blocks from every direction
        if (isRaised) {
            event.setBlocked(true);
            return;
        }

        // Passive shield only blocks attacks coming from the left
        Entity attacker = source.getDirectEntity();

        if (attacker == null) return;

        if (l(entity, attacker.position())) {
            event.setBlocked(true);
        }


    }
    private static boolean l(LivingEntity player, Vec3 sourcePosition) {
        Vec3 direction = sourcePosition.multiply(1,0,1).subtract(player.position().multiply(1,0,1)).normalize();
        Vec3 left = Vec3.directionFromRotation(0, player.getYRot()-90);

        utm.LOGGER.info(String.valueOf(direction.dot((left))));
        return direction.dot(left) > 0.75;

    }
    static {
        utmEventHost.register(LivingShieldBlockEvent.class, BulwarkHitboxEvent::onShieldBlock);
    }

}
