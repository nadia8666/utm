package com.nadia.utm.behavior.parkour;

import com.mojang.blaze3d.systems.RenderSystem;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.utmNetworking;
import com.nadia.utm.utm;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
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

    public static final Graphic MOMENTUM_BAR = new Graphic(utm.key("textures/gui/hud/momentum_bar.png"), 75, 9);
    public static final Graphic MOMENTUM_FILL = new Graphic(utm.key("textures/gui/hud/momentum_fill.png"), 2, 9);
    public static final Graphic MOMENTUM_CAP = new Graphic(utm.key("textures/gui/hud/momentum_cap.png"), 5, 9);

    public static final Graphic DASH_BAR = new Graphic(utm.key("textures/gui/hud/dash_bar.png"), 53, 9);
    public static final Graphic DASH_FILL = new Graphic(utm.key("textures/gui/hud/dash_fill.png"), 1, 3);
    public static final Graphic DASH_CAP = new Graphic(utm.key("textures/gui/hud/dash_cap.png"), 2, 3);

    public static void renderOverlay(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gameMode == null || mc.options.hideGui || mc.gameMode.getPlayerMode() == GameType.SPECTATOR)
            return;

        int centerX = guiGraphics.guiWidth() / 2;
        int centerY = guiGraphics.guiHeight() / 2;

        // momentum
        int momentumWidth = (int) ((75f * ((ParkourMovement.momentum - ParkourMovement.BASE_MOMENTUM) / (ParkourMovement.MOMENTUM_CAP - ParkourMovement.BASE_MOMENTUM))) / 2) - 2;
        drawHalf(guiGraphics, MOMENTUM_BAR, centerX, guiGraphics.guiHeight() - 22 - (35 + 9 + 3), false);
        drawHalfScaled(guiGraphics, MOMENTUM_FILL, centerX, guiGraphics.guiHeight() - 22 - (35 + 9 + 3), false, momentumWidth);
        draw(guiGraphics, MOMENTUM_CAP, centerX + momentumWidth * 2, guiGraphics.guiHeight() - 22 - (35 + 9 + 3) - MOMENTUM_CAP.height / 2, false, false, ParkourMovement.momentum > ParkourMovement.BASE_MOMENTUM + .35 ? 1 : 0, 1);
        draw(guiGraphics, MOMENTUM_CAP, centerX - momentumWidth * 2 - MOMENTUM_CAP.width, guiGraphics.guiHeight() - 22 - (35 + 9 + 3) - MOMENTUM_CAP.height / 2, true, false, ParkourMovement.momentum > ParkourMovement.BASE_MOMENTUM + .35 ? 1 : 0, 1);

        // dash
        double refillTime = !Dash.active ? FixedSim.time - Dash.lastRelease : 0;
        boolean drawDashFill = Dash.active || Dash.afterboostTrying;
        boolean drawDash = drawDashFill || (refillTime > 0 && refillTime < Dash.COOLDOWN);

        if (drawDash) {
            int dashWidth = (int) (53f * Dash.alpha()) - 4;
            int dashRechargeWidth = (int) (53f * Math.clamp(refillTime / Dash.COOLDOWN, 0, 1)) - 4;
            drawHalf(guiGraphics, DASH_BAR, centerX, guiGraphics.guiHeight() - 22 - 35, false);

            if (dashRechargeWidth > 0) {
                guiGraphics.setColor(1, 1, 1, 0.5f);
                drawHalfScaled(guiGraphics, DASH_FILL, centerX, guiGraphics.guiHeight() - 22 - 35, false, dashRechargeWidth);
                guiGraphics.setColor(1, 1, 1, 1);
            }

            if (dashWidth > 0)
                drawHalfScaled(guiGraphics, DASH_FILL, centerX, guiGraphics.guiHeight() - 22 - 35, false, dashWidth);
        }


        // debug
        guiGraphics.drawString(mc.font, "spd " + Actor.velocity.length(), centerX, centerY, 0xFFFFFFFF, false);
        guiGraphics.drawString(mc.font, "hsp " + Actor.velocity.with(Direction.Axis.Y, 0).length(), centerX, centerY + mc.font.lineHeight, 0xFFFFFFFF, false);
    }

    static {
        utmEventHost.register(RegisterGuiLayersEvent.class, event -> event.registerAbove(VanillaGuiLayers.CROSSHAIR, utm.key("parkour_hud"), HUD::renderOverlay));
    }
}
