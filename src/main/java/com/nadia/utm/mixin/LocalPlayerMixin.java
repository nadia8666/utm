package com.nadia.utm.mixin;

import com.google.common.collect.Lists;
import com.mojang.authlib.GameProfile;
import com.nadia.utm.behavior.parkour.Actor;
import com.nadia.utm.behavior.parkour.Physics;
import com.nadia.utm.client.animation.ItemAnimation;
import com.nadia.utm.config.utmServerConfig;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.Util;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@SuppressWarnings("deprecation")
@Mixin(value = LocalPlayer.class, remap = false)
public abstract class LocalPlayerMixin extends Player {
    public LocalPlayerMixin(Level level, BlockPos pos, float yRot, GameProfile gameProfile) {
        super(level, pos, yRot, gameProfile);
    }

    @Inject(method = "aiStep", at = @At("HEAD"), cancellable = true)
    public void utm$parkourStep(CallbackInfo ci) {
        if (!utmServerConfig.parkourEnabled() || Actor.vanillaDriven((LocalPlayer) (Object) this)) return;

        ci.cancel();

        // localplayer - aiStep
        LocalPlayer player = (LocalPlayer) (Object) this;

        if (!(player.minecraft.screen instanceof ReceivingLevelScreen)) {
            player.handleConfusionTransitionEffect(player.getActivePortalLocalTransition() == Portal.Transition.CONFUSION);
            player.processPortalCooldown();
        }

        if (player.isEyeInFluid(FluidTags.WATER)) {
            int i = player.isSpectator() ? 10 : 1;
            player.waterVisionTime = Mth.clamp(player.waterVisionTime + i, 0, 600);
        } else if (player.waterVisionTime > 0) {
            player.isEyeInFluid(FluidTags.WATER);
            player.waterVisionTime = Mth.clamp(player.waterVisionTime - 10, 0, 600);
        }

        // player - aiStep
        if (this.jumpTriggerTime > 0) this.jumpTriggerTime--;

        if (this.level().getDifficulty() == Difficulty.PEACEFUL && this.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION)) {
            if (this.getHealth() < this.getMaxHealth() && this.tickCount % 20 == 0) this.heal(1.0F);

            if (this.foodData.getSaturationLevel() < 20.0F && this.tickCount % 20 == 0)
                this.foodData.setSaturation(this.foodData.getSaturationLevel() + 1.0F);

            if (this.foodData.needsFood() && this.tickCount % 10 == 0)
                this.foodData.setFoodLevel(this.foodData.getFoodLevel() + 1);
        }

        this.inventory.tick();
        //this.oBob = this.bob;

        // livingEntity - aiStep
        this.lerpSteps = 0;
        player.syncPacketPositionCodec(this.getX(), this.getY(), this.getZ());
        player.serverAiStep();
        this.calculateEntityAnimation(this instanceof FlyingAnimal);

        this.removeFrost();
        this.tryAddFrost();
        if (!this.level().isClientSide && this.tickCount % 40 == 0 && this.isFullyFrozen() && this.canFreeze()) {
            this.hurt(this.damageSources().freeze(), 1.0F);
        }

        if (this.autoSpinAttackTicks > 0) {
            this.autoSpinAttackTicks--;
            this.checkAutoSpinAttack(this.getBoundingBox(), this.getBoundingBox());
        }

        this.pushEntities();

        // player - aiStep (continued!)
        this.setSpeed((float) this.getAttributeValue(Attributes.MOVEMENT_SPEED));
        float bobDelta;
        if (this.onGround() && !this.isDeadOrDying() && !this.isSwimming()) {
            bobDelta = Math.min(0.1F, (float) this.getDeltaMovement().horizontalDistance());
        } else {
            bobDelta = 0.0F;
        }

        //this.bob = this.bob + (bobDelta - this.bob) * 0.4F;
        if (this.getHealth() > 0.0F && !this.isSpectator()) {
            AABB bounds;
            if (this.isPassenger() && !this.getVehicle().isRemoved())
                bounds = this.getBoundingBox().minmax(this.getVehicle().getBoundingBox()).inflate(1.0, 0.0, 1.0);
            else bounds = this.getBoundingBox().inflate(1.0, 0.5, 1.0);


            List<Entity> collidingEntities = this.level().getEntities(this, bounds);
            List<Entity> xp = Lists.newArrayList();

            for (Entity entity : collidingEntities)
                if (entity.getType() == EntityType.EXPERIENCE_ORB) xp.add(entity);
                else if (!entity.isRemoved()) this.touch(entity);

            if (!xp.isEmpty()) this.touch(Util.getRandom(xp, this.random));
        }

        this.playShoulderEntityAmbientSound(this.getShoulderEntityLeft());
        this.playShoulderEntityAmbientSound(this.getShoulderEntityRight());
        if (!this.level().isClientSide && (this.fallDistance > 0.5F || this.isInWater()) || this.abilities.flying || this.isSleeping() || this.isInPowderSnow)
            this.removeEntitiesOnShoulder();
    }

    @Inject(method = "sendPosition", at = @At("HEAD"))
    private void utm$sendShipLocal(CallbackInfo ci) {
        if (utmServerConfig.parkourEnabled() && !Actor.vanillaDriven((LocalPlayer) (Object) this))
            ((EntityMovementExtension) this).sable$setTrackingSubLevel(Physics.ship instanceof SubLevel subLevel ? subLevel : null);
    }

    @Inject(method = "sendPosition", at = @At("RETURN"))
    private void utm$clearShipTracking(CallbackInfo ci) {
        if (utmServerConfig.parkourEnabled() && !Actor.vanillaDriven((LocalPlayer) (Object) this))
            ((EntityMovementExtension) this).sable$setTrackingSubLevel(null);
    }

    @Inject(method = "swing", at = @At("HEAD"), cancellable = true)
    public void utm$swing(InteractionHand hand, CallbackInfo ci) {
        if (utmServerConfig.parkourEnabled()) {
            ItemAnimation.onSwing((LocalPlayer) (Object) this, hand);
            ci.cancel();
        }
    }

    @Inject(method = "startUsingItem", at = @At("RETURN"))
    private void utm$startUseAnimation(InteractionHand hand, CallbackInfo ci) {
        if (utmServerConfig.parkourEnabled()) ItemAnimation.updateUse((LocalPlayer) (Object) this);
    }

    @Inject(method = "stopUsingItem", at = @At("RETURN"))
    private void utm$stopUseAnimation(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        if (utmServerConfig.parkourEnabled())
            ItemAnimation.finishUse(player);
    }
}
