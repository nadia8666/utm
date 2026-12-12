package com.nadia.utm.behavior.parkour;

import com.mojang.blaze3d.systems.RenderSystem;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.utmNetworking;
import com.nadia.utm.utm;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@ForceLoad(dist = Dist.CLIENT, deps = {utmNetworking.class})
public class HUD {
    public record Graphic(ResourceLocation key, int width, int height) {
    }

    public static void draw(GuiGraphics guiGraphics, Graphic graphic, int x, int y, boolean mirrorX, boolean mirrorY, float xScale, float yScale) {
        int u = mirrorX ? graphic.width() : 0;
        int v = mirrorY ? graphic.height() : 0;
        int uWidth = mirrorX ? -graphic.width() : graphic.width();
        int vHeight = mirrorY ? -graphic.height() : graphic.height();

        RenderSystem.enableBlend();
        guiGraphics.blit(graphic.key(), x, y, (int) (graphic.width() * xScale), (int) (graphic.height() * yScale), u, v, uWidth, vHeight, graphic.width(), graphic.height());
        RenderSystem.disableBlend();
    }

    public static void drawHalf(GuiGraphics guiGraphics, Graphic graphic, int x, int y, boolean mirrorY) {
        y = y - graphic.height() / 2;

        draw(guiGraphics, graphic, x - graphic.width(), y, true, mirrorY, 1, 1);
        draw(guiGraphics, graphic, x, y, false, mirrorY, 1, 1);
    }

    public static void drawHalfScaled(GuiGraphics guiGraphics, Graphic graphic, int x, int y, boolean mirrorY, float xScale) {
        y = y - graphic.height() / 2;

        draw(guiGraphics, graphic, x - (int) (graphic.width() * xScale), y, true, mirrorY, xScale, 1);
        draw(guiGraphics, graphic, x, y, false, mirrorY, xScale, 1);
    }

    public static final Graphic MOMENTUM_BAR = new Graphic(utm.key("textures/gui/hud/momentum_bar.png"), 48, 7);
    public static final Graphic MOMENTUM_FILL = new Graphic(utm.key("textures/gui/hud/momentum_fill.png"), 1, 7);
    public static final Graphic MOMENTUM_CAP = new Graphic(utm.key("textures/gui/hud/momentum_cap.png"), 3, 7);

    public static final Graphic OVERCHARGE = new Graphic(utm.key("textures/gui/hud/overcharge.png"), 17, 13);
    public static final Graphic BONUS_FILL = new Graphic(utm.key("textures/gui/hud/bonus_fill.png"), 1, 7);
    public static final Graphic BONUS_CAP = new Graphic(utm.key("textures/gui/hud/bonus_cap.png"), 3, 7);

    public static final Graphic AIRDASH_BAR = new Graphic(utm.key("textures/gui/hud/airdash_bar.png"), 24, 5);
    public static final Graphic AIRDASH_FILL = new Graphic(utm.key("textures/gui/hud/airdash_fill.png"), 1, 3);
    public static final Graphic AIRDASH_CAP = new Graphic(utm.key("textures/gui/hud/airdash_cap.png"), 2, 3);
    public static final Graphic AIRDASH_GLOW = new Graphic(utm.key("textures/gui/hud/airdash_glow.png"), 11, 3);
    public static final Graphic AIRDASH_REFILL_CAP = new Graphic(utm.key("textures/gui/hud/airdash_refill_cap.png"), 2, 3);
    public static final Graphic AIRDASH_REFILL_FILL = new Graphic(utm.key("textures/gui/hud/airdash_refill_fill.png"), 1, 3);

    public static final Graphic DASH_BAR = new Graphic(utm.key("textures/gui/hud/dash_bar.png"), 30, 5);
    public static final Graphic DASH_GLOW = new Graphic(utm.key("textures/gui/hud/dash_glow.png"), 32, 9);
    public static final Graphic DASH_FILL = new Graphic(utm.key("textures/gui/hud/dash_fill.png"), 1, 3);
    public static final Graphic DASH_CAP = new Graphic(utm.key("textures/gui/hud/dash_cap.png"), 2, 3);

    public static final Graphic AFTERBOOST_DASH_BAR = new Graphic(utm.key("textures/gui/hud/after_dash_bar.png"), 32, 9);
    public static final Graphic AFTERBOOST_DASH_FILL = new Graphic(utm.key("textures/gui/hud/after_dash_fill.png"), 1, 3);
    public static final Graphic AFTERBOOST_DASH_CAP = new Graphic(utm.key("textures/gui/hud/after_dash_cap.png"), 2, 3);

    public static void renderOverlay(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gameMode == null || mc.options.hideGui || mc.gameMode.getPlayerMode() == GameType.SPECTATOR)
            return;

        int centerX = guiGraphics.guiWidth() / 2;
        int centerY = guiGraphics.guiHeight() / 2;

        // momentum
        double momentum = ParkourMovement.momentum;
        double bonus = Actor.bonusMomentum;

        int momentumWidth = (int) ((48f * ((momentum - ParkourMovement.BASE_MOMENTUM) / (ParkourMovement.MAX_MOMENTUM - ParkourMovement.BASE_MOMENTUM)))) - 3;
        int bonusWidth = (int) ((48f * (((momentum + bonus) - ParkourMovement.BASE_MOMENTUM) / (ParkourMovement.MAX_MOMENTUM - ParkourMovement.BASE_MOMENTUM)))) - 3;

        int momentumBarHeight = guiGraphics.guiHeight() - 22 - (35 + 9 + 3) + 3;

        if (momentumWidth > 0) {
            drawHalf(guiGraphics, MOMENTUM_BAR, centerX, momentumBarHeight, false);

            drawHalfScaled(guiGraphics, BONUS_FILL, centerX, momentumBarHeight, false, bonusWidth);
            draw(guiGraphics, BONUS_CAP, centerX + bonusWidth, momentumBarHeight - BONUS_CAP.height / 2, false, false, bonusWidth >= 2 ? 1 : 0, 1);
            draw(guiGraphics, BONUS_CAP, centerX - bonusWidth - BONUS_CAP.width, momentumBarHeight - BONUS_CAP.height / 2, true, false, bonusWidth >= 2 ? 1 : 0, 1);

            drawHalfScaled(guiGraphics, MOMENTUM_FILL, centerX, momentumBarHeight, false, momentumWidth);
            draw(guiGraphics, MOMENTUM_CAP, centerX + momentumWidth, momentumBarHeight - MOMENTUM_CAP.height / 2, false, false, momentumWidth >= 2 ? 1 : 0, 1);
            draw(guiGraphics, MOMENTUM_CAP, centerX - momentumWidth - MOMENTUM_CAP.width, momentumBarHeight - MOMENTUM_CAP.height / 2, true, false, momentumWidth >= 2 ? 1 : 0, 1);

            if (Dash.overcharge) {
                draw(guiGraphics, OVERCHARGE, centerX + 34, momentumBarHeight - 6, false, false, 1, 1);
                draw(guiGraphics, OVERCHARGE, centerX - 34 - OVERCHARGE.width, momentumBarHeight - 6, true, false, 1, 1);
            }
        }

        // dash
        double dashRefillTime = !Dash.active ? FixedSim.time - Dash.lastRelease : 0;
        boolean drawDashFill = Dash.active || Dash.afterboostTrying;
        boolean drawDash = drawDashFill || (dashRefillTime > 0 && dashRefillTime < Dash.COOLDOWN);

        int dashBarHeight = guiGraphics.guiHeight() - 22 - 35;

        if (Dash.afterboostTrying || (Dash.afterboosted && Dash.active)) {
            drawHalf(guiGraphics, AFTERBOOST_DASH_BAR, centerX, dashBarHeight, false);
            drawHalfScaled(guiGraphics, AFTERBOOST_DASH_FILL, centerX, dashBarHeight, false, 27);
            draw(guiGraphics, AFTERBOOST_DASH_CAP, centerX + 27, dashBarHeight - 1, false, false, 1, 1);
            draw(guiGraphics, AFTERBOOST_DASH_CAP, centerX - 27 - AFTERBOOST_DASH_CAP.width, dashBarHeight - 1, true, false, 1, 1);
        } else if (drawDash) {
            int dashWidth = (int) (30f * Dash.alpha()) - 3;
            int dashRechargeWidth = (int) (30f * Math.clamp(dashRefillTime / Dash.COOLDOWN, 0, 1)) - 3;
            boolean dashRefilling = dashRechargeWidth > 0;
            drawHalf(guiGraphics, DASH_BAR, centerX, dashBarHeight, false);

            if (dashRefilling) dashWidth = dashRechargeWidth;

            if (dashWidth > 0) {
                if (dashRefilling) guiGraphics.setColor(1, 1, 1, 0.75f);

                drawHalfScaled(guiGraphics, DASH_FILL, centerX, dashBarHeight, false, dashRefilling ? dashRechargeWidth : dashWidth);
                draw(guiGraphics, DASH_CAP, centerX + dashWidth, dashBarHeight - 1, false, false, 1, 1);
                draw(guiGraphics, DASH_CAP, centerX - dashWidth - DASH_CAP.width, dashBarHeight - 1, true, false, 1, 1);

                if (dashRefilling) guiGraphics.setColor(1, 1, 1, 1);
            }

            if (!dashRefilling && Dash.alpha() >= 1) {
                guiGraphics.setColor(1, 1, 1, (float) Math.clamp(1 - (FixedSim.time - Dash.lastUse) / Dash.LENGTH, 0, 1));
                drawHalf(guiGraphics, DASH_GLOW, centerX, dashBarHeight, false);
                guiGraphics.setColor(1, 1, 1, 1f);
            }
        }

        // airdahsh
        double airdashRefillTime = !Dash.airActive ? FixedSim.time - Dash.lastAirUse : 0;
        boolean airdashRefilling = airdashRefillTime > 0 && airdashRefillTime <= Dash.currentAirCooldown;
        boolean drawAirdash = airdashRefilling || Dash.airActive;
        int airdashBarHeight = guiGraphics.guiHeight() - 22 - (35 + 9 + 3) + 3 - 8;

        if (drawAirdash) {
            drawHalf(guiGraphics, AIRDASH_BAR, centerX, airdashBarHeight, false);

            int airdashWidth = (int) (24f * Dash.airAlpha()) - 3;

            drawHalfScaled(guiGraphics, airdashRefilling ? AIRDASH_REFILL_FILL : AIRDASH_FILL, centerX, airdashBarHeight, false, airdashWidth);
            draw(guiGraphics, airdashRefilling ? AIRDASH_REFILL_CAP : AIRDASH_CAP, centerX + airdashWidth, airdashBarHeight - 1, false, false, 1, 1);
            draw(guiGraphics, airdashRefilling ? AIRDASH_REFILL_CAP : AIRDASH_CAP, centerX - airdashWidth - DASH_CAP.width, airdashBarHeight - 1, true, false, 1, 1);

            if (Dash.airActive && FixedSim.time - Dash.lastAirUse <= Dash.WALLKICK_WINDOW) {
                guiGraphics.setColor(1, 1, 1, (float) Math.clamp(1 - (FixedSim.time - Dash.lastAirUse) / Dash.WALLKICK_WINDOW, 0, 1));
                drawHalf(guiGraphics, AIRDASH_GLOW, centerX, airdashBarHeight, false);
                guiGraphics.setColor(1, 1, 1, 1f);
            }
        }
    }

    static {
        utmEventHost.register(RegisterGuiLayersEvent.class, event -> event.registerAbove(VanillaGuiLayers.CROSSHAIR, utm.key("parkour_hud"), HUD::renderOverlay));
    }
}
