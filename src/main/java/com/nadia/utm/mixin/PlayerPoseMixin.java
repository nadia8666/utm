package com.nadia.utm.mixin;

import com.nadia.utm.config.utmServerConfig;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = Player.class, remap = false)
public class PlayerPoseMixin {
    @ModifyArg(method = "updatePlayerPose", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setPose(Lnet/minecraft/world/entity/Pose;)V"))
    private Pose utm$STOPCRAWLINGME(Pose pose) {
        Player player = (Player) (Object) this;
        if (utmServerConfig.parkourEnabled()) {
            if (pose == Pose.SWIMMING || pose == Pose.CROUCHING) return Pose.STANDING;
        }

        return pose;
    }
}
