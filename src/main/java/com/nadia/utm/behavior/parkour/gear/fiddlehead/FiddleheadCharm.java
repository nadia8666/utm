package com.nadia.utm.behavior.parkour.gear.fiddlehead;

import com.nadia.utm.behavior.parkour.Actor;
import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.behavior.parkour.gear.GearItem;
import com.nadia.utm.behavior.parkour.gear.GearModel;
import com.nadia.utm.item.FiddleheadItem;
import com.nadia.utm.registry.item.tool.utmTools;
import com.nadia.utm.registry.item.utmItems;
import com.nadia.utm.registry.model.utmModels;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class FiddleheadCharm extends Gear {
    public record Part(PartialModel model, GearModel.Limb limb) implements GearModel.PartBase {
        @Override
        public Vec3 offset() {
            return new Vec3(0, 0, 0);
        }

        @Override
        public Vec3 rotation() {
            return new Vec3(0, 180, 0);
        }
    }

    @Override
    public GearItem item() {
        return utmItems.FIDDLEHEAD_CHARM.get();
    }

    public void tryFiddlehead() {
        if (Actor.velocity.with(Direction.Axis.Y, 0).lengthSqr() >= 100 || Actor.velocity.y >= 10) {
            ItemStack main = Actor.bound.getMainHandItem();
            InteractionHand hand = InteractionHand.MAIN_HAND;

            if (!main.is(utmTools.FIDDLEHEAD.get())) {
                main = Actor.bound.getOffhandItem();
                hand = InteractionHand.OFF_HAND;
            }

            if (main.getItem() instanceof FiddleheadItem item && !Actor.bound.getCooldowns().isOnCooldown(item))
                main.use(Actor.bound.level(), Actor.bound, hand);
        }
    }

    @Override
    public void step(LivingEntity bound, double delta) {
        if (isEquipped())
            tryFiddlehead();
    }

    public FiddleheadCharm() {
        super(0, new int[]{0}, Slot.UTILITY, new GearModel(new Part(utmModels.FIDDLEHEAD_CHARM, GearModel.Limb.BODY)));
    }
}
