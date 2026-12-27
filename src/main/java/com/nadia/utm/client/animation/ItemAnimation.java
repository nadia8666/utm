package com.nadia.utm.client.animation;

import com.nadia.utm.registry.item.tool.utmTools;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.LanternBlock;

public final class ItemAnimation {
    private record UseState(Item item, InteractionHand hand, UseAnim animation, AnimHandle start, AnimHandle hold,
                            AnimHandle release, AnimHandle cancel) {
    }

    private static UseState activeUse;
    private static boolean startPlayed;
    private static boolean attackContext;
    private static boolean attackAnimationPlayed;
    private static boolean attackStrong;
    private static boolean useContext;
    public static boolean releasingUse;
    private static ItemStack pendingMainUse = ItemStack.EMPTY;
    private static ItemStack pendingOffhandUse = ItemStack.EMPTY;

    public static void reset() {
        stopUse(activeUse);
        activeUse = null;
        startPlayed = false;
        endAttack();
        endUse();
    }

    public static void beginAttack(LocalPlayer player) {
        attackContext = true;
        attackAnimationPlayed = false;
        attackStrong = player.getAttackStrengthScale(0f) >= 1f;
    }

    public static void endAttack() {
        attackContext = false;
        attackAnimationPlayed = false;
        attackStrong = false;
    }

    public static void beginUse(LocalPlayer player) {
        pendingMainUse = player.getMainHandItem().copy();
        pendingOffhandUse = player.getOffhandItem().copy();
        useContext = true;
    }

    public static void endUse() {
        pendingMainUse = ItemStack.EMPTY;
        pendingOffhandUse = ItemStack.EMPTY;
        useContext = false;
    }

    public static void updateUse(LocalPlayer player) {
        UseState next = useState(player);
        if (!sameUse(activeUse, next)) {
            stopUse(activeUse);
            activeUse = next;
            startPlayed = false;

            if (next != null && next.start() != null && hasKeyframes(next.start())) {
                next.start().play(0);
                startPlayed = true;
            }
        }

        if (activeUse == null || activeUse.hold() == null) return;
        if (!startPlayed || activeUse.start() == null || (activeUse.start().track().isFinished() || activeUse.start().track().isStopping()))
            playIfAvailable(activeUse.hold(), 0f);
    }

    public static void finishUse(LocalPlayer player) {
        if (activeUse != null) {
            AnimHandle animation = releasingUse ? activeUse.release() : activeUse.cancel();

            if (animation != null) playIfAvailable(animation, 0f);
            stopUse(activeUse);
        }

        activeUse = null;
        startPlayed = false;
        releasingUse = false;
    }

    public static void onAttack(ItemStack stack, boolean strong) {
        attackAnimationPlayed = true;
        AnimHandle animation;
        if (stack.is(ItemTags.SWORDS))
            animation = strong ? AnimationList.SWEEP_SWORD : availableOr(AnimationList.SWORD_SWING, AnimationList.SWEEP_SWORD);
        else if (stack.is(ItemTags.AXES))
            animation = strong ? AnimationList.SWEEP_AXE : availableOr(AnimationList.AXE_SWING, AnimationList.SWEEP_AXE);
        else if (stack.is(utmTools.BRASS_SCYTHE.get()))
            animation = strong ? AnimationList.SWEEP_SCYTHE : AnimationList.SWEEP_SWORD;
        else animation = AnimationList.ATTACK_GENERIC;

        playIfAvailable(animation, 0);
    }

    public static void onSwing(LocalPlayer player, InteractionHand hand) {
        ItemStack stack = useContext ? hand == InteractionHand.MAIN_HAND ? pendingMainUse : pendingOffhandUse : player.getItemInHand(hand);
        if (attackContext) {
            if (!attackAnimationPlayed) onAttack(stack, attackStrong);
            return;
        }
        if (player.isUsingItem()) return;

        AnimHandle animation = actionAnimation(stack);
        if (animation == null || !hasKeyframes(animation))
            animation = hand == InteractionHand.MAIN_HAND ? AnimationList.PLACE_RIGHT : AnimationList.PLACE_LEFT;
        playIfAvailable(animation, 0.08f);
    }

    //TODO: bows, crossbows, tridents, throwing spears, spears, swords, axes, shovels, hoes?, pixaxes
    private static UseState useState(LocalPlayer player) {
        if (!player.isUsingItem()) return null;

        ItemStack stack = player.getUseItem();
        InteractionHand hand = player.getUsedItemHand();
        UseAnim useAnim = stack.getUseAnimation();
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();

        return switch (useAnim) {
            case EAT ->
                    new UseState(stack.getItem(), hand, useAnim, null, arm == HumanoidArm.RIGHT ? AnimationList.EAT_RIGHT : AnimationList.EAT_LEFT, null, null);
            case DRINK ->
                    new UseState(stack.getItem(), hand, useAnim, null, arm == HumanoidArm.RIGHT ? AnimationList.DRINK_RIGHT : AnimationList.DRINK_LEFT, null, null);
            case BOW ->
                    new UseState(stack.getItem(), hand, useAnim, AnimationList.BOW_PULL_START, AnimationList.BOW_PULL, null, null);
            case CROSSBOW ->
                    new UseState(stack.getItem(), hand, useAnim, AnimationList.CROSSBOW_CHARGE_START, AnimationList.CROSSBOW_CHARGE, null, null);
            case SPEAR ->
                    new UseState(stack.getItem(), hand, useAnim, AnimationList.THROWING_SPEAR_CHARGE_START, AnimationList.THROWING_SPEAR_CHARGE, AnimationList.THROWING_SPEAR_THROW, null);
            case BLOCK -> new UseState(stack.getItem(), hand, useAnim, null, AnimationList.WEAPON_BLOCK, null, null);
            default -> null;
        };
    }

    private static AnimHandle actionAnimation(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof FireworkRocketItem) return AnimationList.FIREWORK_USE;
        if (item instanceof FlintAndSteelItem) return AnimationList.FLINT_AND_STEEL_USE;
        if (stack.is(utmTools.BRASS_SCYTHE.get()))
            return AnimationList.USE_SCYTHE;
        if (item instanceof BlockItem blockItem && blockItem.getBlock() instanceof LanternBlock)
            return AnimationList.LANTERN_PLACE;
        if (stack.is(ItemTags.SWORDS)) return AnimationList.SWORD_SWING;
        if (stack.is(ItemTags.AXES)) return AnimationList.AXE_SWING;

        return null;
    }

    private static AnimHandle availableOr(AnimHandle animation, AnimHandle fallback) {
        return hasKeyframes(animation) ? animation : fallback;
    }

    private static boolean hasKeyframes(AnimHandle animation) {
        return AnimationRegistry.keyframes(animation.def.keyframes(0)) != null;
    }

    private static void playIfAvailable(AnimHandle animation, float fade) {
        if (hasKeyframes(animation)) animation.safePlay(fade);
    }

    private static boolean sameUse(UseState a, UseState b) {
        return a == b || a != null && b != null && a.item() == b.item() && a.hand() == b.hand() && a.animation() == b.animation();
    }

    private static void stopUse(UseState state) {
        if (state == null) return;
        if (state.start() != null) state.start().safeStop(0f);
        if (state.hold() != null) state.hold().safeStop();
    }

    public static void tryReleaseUse(LivingEntity entity) {
        if (entity instanceof LocalPlayer player)
            releasingUse = true;
    }
}
