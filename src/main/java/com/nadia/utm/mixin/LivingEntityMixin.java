package com.nadia.utm.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.registry.attribute.utmAttributes;
import com.nadia.utm.registry.item.tool.utmTools;
import com.nadia.utm.utm;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LivingEntity.class, remap = false)
public abstract class LivingEntityMixin extends Entity {

    @Shadow
    protected ItemStack useItem;

    public LivingEntityMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @ModifyReturnValue(method = "getDimensions", at = @At("RETURN"))
    private EntityDimensions utm$modifyCharacterHeight(EntityDimensions dimensions, Pose pose) {
        if ((Object) this instanceof Player player) {
            var height = player.getAttribute(utmAttributes.CHARACTER_HEIGHT);
            if (height != null) return dimensions.scale(1, (float) height.getValue());
        }
        return dimensions;
    }

    @ModifyReturnValue(method = "canDisableShield", at = @At("RETURN"))
    private boolean utm$bulwarkShieldInvulnerability(boolean original) {
        if (this.useItem.is(utmTools.BULWARK.get())) {
            utm.LOGGER.info("woaw");
            return false;
        } else {
            return original;
        }
    }


    @Inject(method = "releaseUsingItem", at = @At("HEAD"))
    private void utm$releaseItemUse(CallbackInfo ci) {
        if (utmServerConfig.parkourEnabled() && utm.isClient())
            com.nadia.utm.client.animation.ItemAnimation.tryReleaseUse((LivingEntity) (Object) this);
    }

    @ModifyReturnValue(method = "getAttributeValue", at = @At("RETURN"))
    private double utm$modifyMaxHealth(double value, Holder<Attribute> attribute) {
        if (attribute.is(Attributes.MAX_HEALTH) && (Object) this instanceof Player player) {
            var scale = player.getAttribute(utmAttributes.MAX_HEALTH_SCALE);
            if (scale != null) return value * scale.getValue();
        }
        return value;
    }

    @WrapWithCondition(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;markHurt()V"))
    private boolean utm$dontBreakMyLegs(LivingEntity entity, @Local(argsOnly = true) DamageSource source) {
        return !(entity instanceof Player) || source.getSourcePosition() != null;
    }

    @Inject(method = "onAttributeUpdated", at = @At("HEAD"))
    private void utm$refreshCharacterAttributes(Holder<Attribute> attribute, CallbackInfo ci) {
        if (attribute.is(utmAttributes.CHARACTER_HEIGHT))
            refreshDimensions(); // yes its aweosme its deprecated HWAT DO WE REPLACE THI WITH?
        if (attribute.is(utmAttributes.MAX_HEALTH_SCALE)) {
            LivingEntity livingEntity = (LivingEntity) (Object) this;
            float maxHealth = livingEntity.getMaxHealth();
            if (livingEntity.getHealth() > maxHealth) livingEntity.setHealth(maxHealth);
        }
    }

    //This is a foundational mixin which i think changes literally evyerhting about iframes since its from such a big mode
    //So its affects must be studied please study them since i ltegit dont know what this does

    @Redirect(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/common/damagesource/DamageContainer;getPostAttackInvulnerabilityTicks()I"))
    public int changeIFrames(DamageContainer instance, @Local(ordinal = 0, argsOnly = true) final DamageSource source) {

        Entity entity2 = source.getDirectEntity();
        int invulnerableTime = instance.getPostAttackInvulnerabilityTicks();
        if (source.is(DamageTypes.PLAYER_ATTACK) && entity2 instanceof Player player) {

            boolean canHit = false;

            ItemAttributeModifiers mods = player.getMainHandItem().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            for (ItemAttributeModifiers.Entry entry : mods.modifiers()) {
                if (entry.attribute() == Attributes.ATTACK_DAMAGE) {
                    canHit = true;
                    //what does htis do?
                }
            }

            canHit = true;

            if (canHit) {
                int yeah = 10;
                ItemStack stack = player.getMainHandItem();

                if (stack.is(utmTools.ARID_SWORD.get())) yeah = 5;
                else if (stack.is(utmTools.GLOVE.get())) yeah = 1;

                invulnerableTime = yeah;

            }
        } else if (source.is(DamageTypeTags.IS_FALL)) {
            invulnerableTime = 10;
        } else if (source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
            invulnerableTime = 0;
        } else {
            invulnerableTime = 10;
        }
        return invulnerableTime;
    }



    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void utm$disablePlayerSuffocationDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player && source.is(DamageTypes.IN_WALL)) cir.setReturnValue(false);
    }


    @ModifyExpressionValue(method = "hurt", at = @At(value = "CONSTANT", args = "floatValue=10.0f", ordinal = 0))
    public float changeIFrames(float constant) {
        return constant - 10;
    }
}
