package com.nadia.utm.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.nadia.utm.behavior.parkour.Actor;
import com.nadia.utm.client.animation.ItemAnimation;
import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.networking.payloads.LesserAtkCooldownPayload;
import com.nadia.utm.networking.payloads.MyAwesomeKarkParticlePayload;
import com.nadia.utm.networking.payloads.Sword2AttackPayload;
import com.nadia.utm.networking.payloads.jumbo_josh;
import com.nadia.utm.registry.item.tool.utmTools;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;


@Mixin(value = Minecraft.class, remap = false)
public class MinecraftMixin {
    @Shadow
    @Nullable
    public HitResult hitResult;

    @Shadow
    @Nullable
    public LocalPlayer player;

    @Shadow
    @Nullable
    public ClientLevel level;

    @Shadow
    private int rightClickDelay;

    @Unique
    private int utm$useHeld;

    @Inject(method = "tick", at = @At("HEAD"))
    private void utm$fastPlace(CallbackInfo ci) {
        utm$useHeld = ((Minecraft) (Object) this).options.keyUse.isDown() ? utm$useHeld + 1 : 0;
        if (utm$useHeld > 10 && utmServerConfig.parkourEnabled() && player != null
                && (player.getMainHandItem().getItem() instanceof BlockItem || player.getOffhandItem().getItem() instanceof BlockItem))
            rightClickDelay = 0;
    }

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void utm$beginAttack(CallbackInfoReturnable<Boolean> cir) {
        if (utmServerConfig.parkourEnabled() && player != null) ItemAnimation.beginAttack(player);
    }

    @Inject(method = "startAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"))
    public void utm$parkourAttack(CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer localPlayer = Actor.bound;
        if (utmServerConfig.parkourEnabled() && localPlayer != null)
            ItemAnimation.onAttack(localPlayer.getMainHandItem(), localPlayer.getAttackStrengthScale(0f) >= 1f);
    }

    @Inject(method = "startAttack", at = @At("RETURN"))
    private void utm$endAttack(CallbackInfoReturnable<Boolean> cir) {
        ItemAnimation.endAttack();
    }

    @Inject(method = "startUseItem", at = @At("HEAD"))
    private void utm$beginItemUse(CallbackInfo ci) {
        if (utmServerConfig.parkourEnabled() && player != null) ItemAnimation.beginUse(player);
    }

    @Inject(method = "startUseItem", at = @At("RETURN"))
    private void utm$endItemUse(CallbackInfo ci) {
        ItemAnimation.endUse();
    }


    @Inject(method = "startAttack", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/event/InputEvent$InteractionKeyMappingTriggered;isCanceled()Z", shift = At.Shift.AFTER), cancellable = true)
    private void utm$postClick(CallbackInfoReturnable<Boolean> cir, @Local InputEvent.InteractionKeyMappingTriggered inputEvent, @Local ItemStack itemStack) {
        if (player == null) return;

        if (!inputEvent.isCanceled() && hitResult != null) {
            if (itemStack.is(utmTools.SWORD_OF_KIRK.get()) && player.getAttackStrengthScale(0f) >= 1f && (hitResult.getType().equals(HitResult.Type.BLOCK) || hitResult.getType().equals(HitResult.Type.MISS))) {
                double xOff = -Mth.sin(player.getYRot() * ((float) Math.PI / 180F));
                double yOff = Mth.cos(player.getYRot() * ((float) Math.PI / 180F));
                PacketDistributor.sendToServer(new MyAwesomeKarkParticlePayload(player.position().toVector3f(), (player.getLookAngle()).toVector3f(), xOff, yOff));

                if (inputEvent.shouldSwingHand()) player.swing(InteractionHand.MAIN_HAND);
                player.resetAttackStrengthTicker();

                cir.setReturnValue(false);
            } else if ((itemStack.is(utmTools.SWORD2.get()) || (itemStack.is(utmTools.GLOOMSWORD8.get()))) && player.getAttackStrengthScale(0f) >= 1) {
                PacketDistributor.sendToServer(new Sword2AttackPayload(player.position().toVector3f()));
                if (inputEvent.shouldSwingHand()) player.swing(InteractionHand.MAIN_HAND);
                player.resetAttackStrengthTicker();


                //cir.setReturnValue(false);
            } else if (itemStack.is(utmTools.SABEL3.get()) && player.getAttackStrengthScale(0f) >= 1 && hitResult.getType().equals(HitResult.Type.ENTITY)) {
                if (hitResult instanceof EntityHitResult result) {
                    String targetUUID = result.getEntity().getUUID().toString();

                    PacketDistributor.sendToServer(new jumbo_josh(player.position().toVector3f(), targetUUID));
                    if (inputEvent.shouldSwingHand()) player.swing(InteractionHand.MAIN_HAND);
                    player.resetAttackStrengthTicker();

                    // for some reason on these special conditions it doesn't actually hit the mob.. which is somethign that is NOt good. i think removing this--
                    //fixes that.
                    //cir.setReturnValue(false);
                }
            }
            /*
            *  else if (itemStack.is(utmTools.ARID_SWORD.get()) && hitResult.getType().equals(HitResult.Type.ENTITY) && 1 == 2) {
                if (hitResult instanceof EntityHitResult result) {
                    String targetUUID = result.getEntity().getUUID().toString();

                    if (inputEvent.shouldSwingHand())
                        player.swing(InteractionHand.MAIN_HAND);
                    player.resetAttackStrengthTicker();

                    // for some reason on these special conditions it doesn't actually hit the mob.. which is somethign that is NOt good. i think removing this--
                    //fixes that.
                    //  cir.setReturnValue(false);
                }
            }
            * */
            else if (itemStack.is(utmTools.GLOVE.get()) && hitResult.getType().equals(HitResult.Type.ENTITY)) {
                if (hitResult instanceof EntityHitResult result) {
                    String targetUUID = result.getEntity().getUUID().toString();

                    //     PacketDistributor.sendToServer(new LesserAtkCooldownPayload(player.position().toVector3f(), targetUUID, 1));
                    player.resetAttackStrengthTicker();
                    PacketDistributor.sendToServer(new LesserAtkCooldownPayload(player.position().toVector3f(), targetUUID, 1));

                    // for some reason on these special conditions it doesn't actually hit the mob.. which is somethign that is NOt good. i think removing this--
                    //fixes that.
                    //  cir.setReturnValue(false);
                }
            }
        }
    }
}
