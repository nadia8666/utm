package com.nadia.utm.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.nadia.utm.behavior.parkour.Humanoid;
import com.nadia.utm.behavior.parkour.Powerslide;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LivingEntity.class, remap = false)
public abstract class PowerslideHitboxMixin {
    @ModifyReturnValue(method = "getDimensions", at = @At("RETURN"))
    private EntityDimensions utm$lowerPowerslideHitbox(EntityDimensions dimensions, Pose pose) {
        if ((Object) this instanceof LocalPlayer && Powerslide.active) {
            Player player = (Player) (Object) this;
            float standing = player.getDefaultDimensions(Pose.STANDING).eyeHeight();
            float current = player.getDefaultDimensions(pose).eyeHeight();
            EntityDimensions lowered = dimensions.scale(1, (float) (Humanoid.SCALE / dimensions.height()));
            return lowered.withEyeHeight(dimensions.eyeHeight() * standing / current);
        }
        return dimensions;
    }
}
