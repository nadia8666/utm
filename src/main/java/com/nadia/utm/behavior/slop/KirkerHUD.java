package com.nadia.utm.behavior.slop;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.nadia.utm.registry.item.tool.utmTools;
import com.nadia.utm.utm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

public class KirkerHUD {
    public static boolean lastFull = false;
    public static final ResourceLocation CROSSHAIR_ATTACK_INDICATOR_G = utm.key("textures/gui/hud/crosshair_attack_indicator_projectile.png");

    public static void kirk(GuiGraphics guiGraphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;

        float strength = minecraft.player.getAttackStrengthScale(0.0F);

        // this doesnt work in your offhand lol
        ///why would it? Kirker is lmb item
        if (minecraft.crosshairPickEntity == null && minecraft.player.getInventory().getSelected().is(utmTools.SWORD_OF_KIRK.ITEM()) && strength >= 1f) {
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);

            guiGraphics.blitSprite(CROSSHAIR_ATTACK_INDICATOR_G, guiGraphics.guiWidth() / 2 - 8, guiGraphics.guiHeight() / 2 - 7 + 16, 16, 16);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();

            if (!lastFull) {
                lastFull = true;

                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CROSSBOW_LOADING_END.value(), 1f, .8f));
            }
        } else if (strength < 1) lastFull = false;
    }
}
