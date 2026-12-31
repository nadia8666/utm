package com.nadia.utm.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.nadia.utm.behavior.parkour.Actor;
import com.nadia.utm.behavior.parkour.Climb;
import com.nadia.utm.behavior.parkour.Stance;
import com.nadia.utm.behavior.parkour.States;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import static com.nadia.utm.behavior.parkour.States.powerslide;

@Mixin(value = LivingEntity.class, remap = false)
public abstract class PowerslideHitboxMixin {
    @ModifyReturnValue(method = "getDimensions", at = @At("RETURN"))
    private EntityDimensions utm$lowerPowerslideHitbox(EntityDimensions dimensions, Pose pose) {
        double height = powerslide.active() ? Actor.SCALE : Stance.height();
        if ((Object) this instanceof LocalPlayer player && height > 0) {
            float standing = player.getDefaultDimensions(Pose.STANDING).eyeHeight();
            float current = player.getDefaultDimensions(pose).eyeHeight();

            EntityDimensions dim = dimensions.scale(1, (float) (height / dimensions.height()));

            boolean prone = States.swim.active() || Climb.wet;
            return dim.withEyeHeight(dimensions.eyeHeight() * standing / current * (prone ? 0.25f : 1));
        }
        return dimensions;
    }
}
