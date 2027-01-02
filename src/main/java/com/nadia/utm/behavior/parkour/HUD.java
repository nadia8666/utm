package com.nadia.utm.behavior.parkour;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.behavior.parkour.gear.grappler.Grappler;
import com.nadia.utm.behavior.parkour.gear.mag.ElasticRail;
import com.nadia.utm.client.renderer.NestedRender;
import com.nadia.utm.config.utmClientConfig;
import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.utmNetworking;
import com.nadia.utm.utm;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.util.Easing;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.providers.score.ScoreboardNameProvider;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import static com.nadia.utm.behavior.parkour.States.*;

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

    public static final Graphic WATER_DASH_BAR = new Graphic(utm.key("textures/gui/hud/dash_bar_water.png"), 30, 5);
    public static final Graphic WATER_DASH_GLOW = new Graphic(utm.key("textures/gui/hud/dash_glow_water.png"), 32, 9);
    public static final Graphic WATER_DASH_FILL = new Graphic(utm.key("textures/gui/hud/dash_fill_water.png"), 1, 3);
    public static final Graphic WATER_DASH_CAP = new Graphic(utm.key("textures/gui/hud/dash_cap_water.png"), 2, 3);

    public static final Graphic AFTERBOOST_DASH_BAR = new Graphic(utm.key("textures/gui/hud/after_dash_bar.png"), 32, 9);
    public static final Graphic AFTERBOOST_DASH_FILL = new Graphic(utm.key("textures/gui/hud/after_dash_fill.png"), 1, 3);
    public static final Graphic AFTERBOOST_DASH_CAP = new Graphic(utm.key("textures/gui/hud/after_dash_cap.png"), 2, 3);

    public static final Graphic CURSOR = new Graphic(utm.key("textures/gui/hud/cursor.png"), 1, 1);
    public static final Graphic GRAPPLER_CURSOR = new Graphic(utm.key("textures/gui/hud/grappler_cursor.png"), 1, 4);
    public static final Graphic GRAPPLER_CURSOR_SMALL = new Graphic(utm.key("textures/gui/hud/grappler_cursor_small.png"), 1, 2);

    public static final Graphic ELASTIC_CURSOR_FULL = new Graphic(utm.key("textures/gui/hud/elastic_rail_full.png"), 13, 9);
    public static final Graphic ELASTIC_CURSOR_AMMO = new Graphic(utm.key("textures/gui/hud/elastic_rail_ammo.png"), 4, 4);
    public static final Graphic ELASTIC_CURSOR_THREE = new Graphic(utm.key("textures/gui/hud/elastic_cursor_three.png"), 27, 3);
    public static final Graphic ELASTIC_CURSOR_TWO = new Graphic(utm.key("textures/gui/hud/elastic_cursor_two.png"), 21, 5);
    public static final Graphic ELASTIC_CURSOR_ONE = new Graphic(utm.key("textures/gui/hud/elastic_cursor_one.png"), 17, 7);
    public static final Graphic ELASTIC_CURSOR_ZERO = new Graphic(utm.key("textures/gui/hud/elastic_cursor_zero.png"), 15, 9);
    public static final Graphic ELASTIC_CURSOR_SNAP = new Graphic(utm.key("textures/gui/hud/elastic_cursor_slam2.png"), 23, 11);
    public static final Graphic ELASTIC_CURSOR_ONESLAM = new Graphic(utm.key("textures/gui/hud/elastic_cursor_oneslam.png"), 7, 9);
    public record Arrow(Graphic arrow, Graphic flash) {
        private static final ResourceLocation SHADER = utm.key("gui/wall_ammo");

        public void draw(GuiGraphics guiGraphics, boolean consumed, boolean flashing, float flashAlpha, int x, int y, boolean mX, boolean mY) {
            guiGraphics.setColor(0.8f, 0.8f, 0.8f, 0.35f);
            drawEvil(guiGraphics, arrow, x - arrow.width / 2, y - arrow.height / 2, mX, mY);
            guiGraphics.setColor(1, 1, 1, 1);

            if (consumed)
                drawEvil(guiGraphics, arrow, x - arrow.width / 2, y - arrow.height / 2, mX, mY);

            if (flashing) {
                guiGraphics.setColor(1, 1, 1, flashAlpha);
                drawEvil(guiGraphics, flash, x - arrow.width / 2, y - arrow.height / 2, mX, mY);
                guiGraphics.setColor(1, 1, 1, 1);
            }
        }

        private static void drawEvil(GuiGraphics guiGraphics, Graphic graphic, int x, int y, boolean mirrorX, boolean mirrorY) {
            if (VeilRenderSystem.setShader(SHADER) == null) return;

            float left = mirrorX ? 1 : 0;
            float top = mirrorY ? 1 : 0;
            float right = 1 - left;
            float bottom = 1 - top;
            Matrix4f pose = guiGraphics.pose().last().pose();

            RenderSystem.setShaderTexture(0, graphic.key());
            RenderSystem.enableBlend();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buffer.addVertex(pose, x, y, 0).setUv(left, top);
            buffer.addVertex(pose, x, y + graphic.height(), 0).setUv(left, bottom);
            buffer.addVertex(pose, x + graphic.width(), y + graphic.height(), 0).setUv(right, bottom);
            buffer.addVertex(pose, x + graphic.width(), y, 0).setUv(right, top);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
            RenderSystem.disableBlend();
        }
    }


    public static final Arrow WC_ARROW_1 = new Arrow(
            new Graphic(utm.key("textures/gui/hud/wc_ammo_1_arrow.png"), 17, 12),
            new Graphic(utm.key("textures/gui/hud/wc_ammo_1_flash.png"), 17, 12)
    );

    public static final Arrow WC_ARROW_2 = new Arrow(
            new Graphic(utm.key("textures/gui/hud/wc_ammo_2_arrow.png"), 21, 14),
            new Graphic(utm.key("textures/gui/hud/wc_ammo_2_flash.png"), 21, 14)
    );

    public static final Arrow WR_ARROW_1 = new Arrow(
            new Graphic(utm.key("textures/gui/hud/wr_ammo_1_arrow.png"), 12, 17),
            new Graphic(utm.key("textures/gui/hud/wr_ammo_1_flash.png"), 12, 17)
    );

    public static final Arrow WR_ARROW_2 = new Arrow(
            new Graphic(utm.key("textures/gui/hud/wr_ammo_2_arrow.png"), 14, 21),
            new Graphic(utm.key("textures/gui/hud/wr_ammo_2_flash.png"), 14, 21)
    );

    public static void layeredAmmo(GuiGraphics guiGraphics) {
        if (!utmClientConfig.ammoEnabled()) return;

        int centerX = guiGraphics.guiWidth() / 2;
        int centerY = guiGraphics.guiHeight() / 2;
        int momentumBarHeight = guiGraphics.guiHeight() - 22 - (35 + 9 + 3) + 3;

        if (Actor.ammoWallrun < 2) {
            float flashPhase = (float) (
                    ((0.5 - ((Wallrun.lateral ? Wallrun.horizontalDuration : Wallrun.verticalDuration) - (Sim.now() - Wallrun.start))) / 0.5 * 2) % 1
            );

            float flashTransparency = flashPhase < 0.5f
                    ? 1.0f - flashPhase * 2.0f
                    : (flashPhase - 0.5f) * 2.0f;

            float flashAlpha = 1 - flashTransparency;

            WR_ARROW_1.draw(guiGraphics, true, wallrun.active(), flashAlpha, centerX + 57, momentumBarHeight, false, false);
            WR_ARROW_1.draw(guiGraphics, true, wallrun.active(), flashAlpha, centerX - 57, momentumBarHeight, true, false);

            WR_ARROW_2.draw(guiGraphics, Actor.ammoWallrun <= 0, wallrun.active(), flashAlpha, centerX + 65, momentumBarHeight, false, false);
            WR_ARROW_2.draw(guiGraphics, Actor.ammoWallrun <= 0, wallrun.active(), flashAlpha, centerX - 65, momentumBarHeight, true, false);
        }

        if (Actor.ammoWallclimb < 1) {
            WC_ARROW_1.draw(guiGraphics, true, false, 1, centerX, momentumBarHeight - 18, false, false);
            //WC_ARROW_2.draw(guiGraphics, false, false, 1, centerX, momentumBarHeight - 29, false, false);
        }

        if (Actor.ammoWallkick < 1)
            WC_ARROW_1.draw(guiGraphics, true, false, 1, centerX, momentumBarHeight + 21, false, true);
    }

    public static void renderOverlay(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gameMode == null || mc.options.hideGui || mc.gameMode.getPlayerMode() == GameType.SPECTATOR || !utmServerConfig.parkourEnabled())
            return;

        int centerX = guiGraphics.guiWidth() / 2;
        int centerY = guiGraphics.guiHeight() / 2;

        // momentum
        double momentum = Actor.momentum;
        double bonus = Actor.bonusMomentum;

        double range = Actor.MAX_MOMENTUM - Actor.BASE_MOMENTUM;
        double momentumAlpha = (momentum - Actor.BASE_MOMENTUM) / range;
        double bonusAlpha = (Actor.speed() - Actor.BASE_MOMENTUM) / range;
        int momentumWidth = Math.max(0, (int) (48 * Easing.EASE_IN_CIRC.ease((float) momentumAlpha)) - MOMENTUM_CAP.width);
        int bonusWidth = Math.max(0, (int) (48 * Easing.EASE_IN_CIRC.ease((float) bonusAlpha)) - BONUS_CAP.width);

        int momentumBarHeight = guiGraphics.guiHeight() - 22 - (35 + 9 + 3) + 3;

        if (momentumWidth >= 1 || bonusWidth >= 1) {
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
        double dashRefillTime = (!Dash.active && !swim.active()) ? Sim.time - Dash.lastRelease : 0;
        boolean drawDashFill = Dash.active || Dash.afterboostTrying;
        boolean drawDash = drawDashFill || (dashRefillTime > 0 && dashRefillTime < Dash.cooldown());

        int dashBarHeight = guiGraphics.guiHeight() - 22 - 35;

        if (Dash.afterboostTrying || (Dash.afterboosted && Dash.active)) {
            int afterboostScale = (int) ((!Dash.active ? 1f : 1 - Math.clamp((Sim.now() - Dash.lastUse) / 0.2, 0, 1f)) * 27f);
            drawHalf(guiGraphics, AFTERBOOST_DASH_BAR, centerX, dashBarHeight, false);
            drawHalfScaled(guiGraphics, AFTERBOOST_DASH_FILL, centerX, dashBarHeight, false, afterboostScale);

            if (afterboostScale > 0) {
                draw(guiGraphics, AFTERBOOST_DASH_CAP, centerX + afterboostScale, dashBarHeight - 1, false, false, 1, 1);
                draw(guiGraphics, AFTERBOOST_DASH_CAP, centerX - afterboostScale - AFTERBOOST_DASH_CAP.width, dashBarHeight - 1, true, false, 1, 1);
            }
        } else if (drawDash) {
            int dashWidth = (int) (30f * Dash.alpha()) - 3;
            int dashRechargeWidth = swim.active() ? 0 : (int) (30f * Math.clamp(dashRefillTime / Dash.cooldown(), 0, 1)) - 3;
            boolean dashRefilling = dashRechargeWidth > 0;
            boolean swimming = swim.active();
            drawHalf(guiGraphics, swimming ? WATER_DASH_BAR : DASH_BAR, centerX, dashBarHeight, false);

            if (dashRefilling) dashWidth = dashRechargeWidth;

            if (dashWidth > 0) {
                if (dashRefilling) guiGraphics.setColor(1, 1, 1, 0.75f);

                drawHalfScaled(guiGraphics, swimming ? WATER_DASH_FILL : DASH_FILL, centerX, dashBarHeight, false, dashRefilling ? dashRechargeWidth : dashWidth);
                draw(guiGraphics, swimming ? WATER_DASH_CAP : DASH_CAP, centerX + dashWidth, dashBarHeight - 1, false, false, 1, 1);
                draw(guiGraphics, swimming ? WATER_DASH_CAP : DASH_CAP, centerX - dashWidth - DASH_CAP.width, dashBarHeight - 1, true, false, 1, 1);

                if (dashRefilling) guiGraphics.setColor(1, 1, 1, 1);
            }

            if (!dashRefilling && Dash.alpha() >= 1) {
                guiGraphics.setColor(1, 1, 1, (float) Math.clamp(1 - (Sim.time - Dash.lastUse) / Dash.LENGTH, 0, 1));
                drawHalf(guiGraphics, swimming ? WATER_DASH_GLOW : DASH_GLOW, centerX, dashBarHeight, false);
                guiGraphics.setColor(1, 1, 1, 1f);
            }
        }

        // airdahsh
        double airdashRefillTime = !Dash.airActive ? Sim.time - Dash.lastAirUse : 0;
        boolean airdashRefilling = airdashRefillTime > 0 && airdashRefillTime <= Dash.currentAirCooldown;
        boolean drawAirdash = airdashRefilling || Dash.airActive;
        int airdashBarHeight = guiGraphics.guiHeight() - 22 - (35 + 9 + 3) + 3 - 8;

        if (drawAirdash) {
            drawHalf(guiGraphics, AIRDASH_BAR, centerX, airdashBarHeight, false);

            int airdashWidth = (int) (24f * Dash.airAlpha()) - 3;

            drawHalfScaled(guiGraphics, airdashRefilling ? AIRDASH_REFILL_FILL : AIRDASH_FILL, centerX, airdashBarHeight, false, airdashWidth);
            draw(guiGraphics, airdashRefilling ? AIRDASH_REFILL_CAP : AIRDASH_CAP, centerX + airdashWidth, airdashBarHeight - 1, false, false, 1, 1);
            draw(guiGraphics, airdashRefilling ? AIRDASH_REFILL_CAP : AIRDASH_CAP, centerX - airdashWidth - DASH_CAP.width, airdashBarHeight - 1, true, false, 1, 1);

            if (Dash.airActive && Sim.time - Dash.lastAirUse <= Dash.WALLKICK_WINDOW) {
                guiGraphics.setColor(1, 1, 1, (float) Math.clamp(1 - (Sim.time - Dash.lastAirUse) / Dash.WALLKICK_WINDOW, 0, 1));
                drawHalf(guiGraphics, AIRDASH_GLOW, centerX, airdashBarHeight, false);
                guiGraphics.setColor(1, 1, 1, 1f);
            }
        }

        if (Gear.GRAPPLER.isEquipped()) drawGrapplerCursor(guiGraphics, deltaTracker);
        if (Gear.ELASTIC.isEquipped()) drawElasticCursor(guiGraphics,deltaTracker);
        layeredAmmo(guiGraphics);
    }

    public static void drawCursor(GuiGraphics guiGraphics) {
        boolean grayOut = (Actor.timeFalling > Actor.MAX_TIME_FALLING_TO_WALLCLIMB || Actor.ammoWallclimb == 0)
                && !(wallrun.active() && !Wallrun.lateral);
        if (grayOut) guiGraphics.setColor(0.35f, 0.35f, 0.35f, 1);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(guiGraphics.guiWidth() / 2f, guiGraphics.guiHeight() / 2f, 0);
        guiGraphics.pose().translate(-0.5f, -0.5f, 0);
        RenderSystem.defaultBlendFunc();
        draw(guiGraphics, CURSOR, 0, 0, false, false, 1, 1);
        guiGraphics.pose().popPose();
        guiGraphics.setColor(1, 1, 1, 1);
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.enableBlend();
    }

    private static final Matrix4f viewProjection = new Matrix4f();
    private static Vec3 cameraPosition = Vec3.ZERO;

    private static void captureView(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || !NestedRender.isMain(event.getCamera()))
            return;

        viewProjection.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        cameraPosition = event.getCamera().getPosition();

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        boolean mirrored = mc.options.getCameraType().isMirrored();
        Vec3 look = mirrored ? mc.player.getViewVector(event.getPartialTick().getGameTimeDeltaPartialTick(true))
                : new Vec3(event.getCamera().getLookVector());
        Gear.GRAPPLER.updateAim(mc.player, cameraPosition, look);
    }

    private static float grapplerOffset = 0f;

    private static void drawGrapplerCursor(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Vec3 target = Gear.GRAPPLER.crosshair();
        if (target == null) {
            grapplerOffset = 0f;
            return;
        }

        Vec3 relative = target.subtract(cameraPosition);
        Vector4f clip = viewProjection.transform(new Vector4f((float) relative.x, (float) relative.y, (float) relative.z, 1));
        if (clip.w <= 0) {
            grapplerOffset = 0f;
            return;
        }

        float x = (clip.x / clip.w + 1) / 2 * guiGraphics.guiWidth();
        float y = (1 - clip.y / clip.w) / 2 * guiGraphics.guiHeight();

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0);
        guiGraphics.pose().mulPose(Axis.ZP.rotationDegrees(Gear.GRAPPLER.crosshairRotation() + 180));
        RenderSystem.enableBlend();

        if (Gear.GRAPPLER.crosshairSwingable()) guiGraphics.setColor(0.5f, 1f, 0.5f, 1);

        double windupProgress = Math.clamp((Sim.now() - Gear.GRAPPLER.throwStart) / Grappler.WINDUP, 0, 1);
        float recoveryProgress = (float) Math.clamp((Sim.now() - Gear.GRAPPLER.throwStart - Grappler.WINDUP) / (Gear.GRAPPLER.phaseEnd - Grappler.WINDUP - Gear.GRAPPLER.throwStart), 0, 1);
        float delta = deltaTracker.getRealtimeDeltaTicks() / 20f;
        if (Gear.GRAPPLER.phase == Grappler.Phase.THROWING)
            if (windupProgress < 1)
                grapplerOffset = Mth.lerp(delta * 8, grapplerOffset, (float) Gear.GRAPPLER.offsetScale);
            else
                grapplerOffset = Mth.lerp(recoveryProgress, grapplerOffset, -5f);
        else
            grapplerOffset = Mth.lerp(delta * 8, grapplerOffset, 0);

        if (Gear.GRAPPLER.phase == Grappler.Phase.IDLE || recoveryProgress < 1) {
            boolean ammoFull = Gear.GRAPPLER.renderAmmo == Gear.GRAPPLER.maxAmmo[Gear.GRAPPLER.level];
            for (float i = 0; i < 3; i++) {
                float rot = (360f / 3f) * (i);
                guiGraphics.pose().pushPose();
                guiGraphics.pose().mulPose(Axis.ZP.rotationDegrees(rot + 180));
                guiGraphics.pose().translate(-0.5f, (ammoFull ? -9 : -7) - grapplerOffset, 0);
                draw(guiGraphics, ammoFull ? GRAPPLER_CURSOR : GRAPPLER_CURSOR_SMALL, 0, 0, false, false, 1, 1);
                guiGraphics.pose().popPose();
            }
        }

        guiGraphics.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        guiGraphics.pose().popPose();
    }
    private static double lastSimBounceCheck = 0;
    private static ElasticRail.MagContact econtact = null;
    private static int ctdeobunce = 0;
    private static boolean darkenEC = false;
    private static void drawElasticCursor(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        ElasticRail rail = Gear.ELASTIC;
        int width = guiGraphics.guiWidth() / 2; //maybe move these outside
        int height = guiGraphics.guiHeight() / 2;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(guiGraphics.guiWidth() / 2f, guiGraphics.guiHeight() / 2f, 0);
        guiGraphics.pose().translate(-0.75f, -0.25f, 0);
        RenderSystem.enableBlend();
        if (Sim.now() > lastSimBounceCheck+0.1) {
            lastSimBounceCheck = Sim.now(); // sim .now spam maybe do One sim.now
            econtact = rail.contact();
        }
        darkenEC = (econtact==null && !powerslide.active() || Actor.velocity.y<rail.maxFallSpeed || Actor.frozen() || Actor.ground && !powerslide.active());
        if (darkenEC && rail.active) { //todo soemthing is wrong with this coloring idk why.
            guiGraphics.setColor(0.25f, 0.5f, 0.25f, 1);
        } else if (rail.active) {
            guiGraphics.setColor(0.5f, 1f, 0.5f, 1);
        } else if (darkenEC) {
            guiGraphics.setColor(0.5f, 0.5f, 0.5f, 1);
        }

        if (!rail.active && ctdeobunce!=0) {
            if (ctdeobunce>=4) {
                ctdeobunce-=3;
                lastSimBounceCheck = Sim.now();

            }
            if (ctdeobunce<=3 && Sim.now() > lastSimBounceCheck+0.05) {
                ctdeobunce=0;
            }
        }
        if (!rail.active) {

            if (ctdeobunce==0 && rail.ammo>0) {
                draw(guiGraphics, ELASTIC_CURSOR_ZERO, -7, -4, false,false, 1,1);
            } else if (ctdeobunce==1) {
                draw(guiGraphics, ELASTIC_CURSOR_ONESLAM, -3, -4, false,false, 1,1);
            } else if (ctdeobunce==2) {
                draw(guiGraphics, ELASTIC_CURSOR_SNAP, -11, -5, false,false, 1,1);
            }
            for (int i = 1; i <= rail.ammo; i++) {
                draw(guiGraphics, ELASTIC_CURSOR_AMMO, 10+(i-1)*4, -2,false,false,1,1);
                draw(guiGraphics, ELASTIC_CURSOR_AMMO, -13-(i-1)*4, -2,true,false,1,1);
            }

        } else if (rail.ammo > 0 ) {

            double ct = rail.getChargeTime();
            if (ct < rail.strongThreshold) {
                ctdeobunce=4;
                draw(guiGraphics, ELASTIC_CURSOR_ONE, -8, -3, false,false, 1,1);
            } else if (ct < rail.launchThreshold) {
                ctdeobunce=5;
                draw(guiGraphics, ELASTIC_CURSOR_TWO, -10, -2, false,false, 1,1);
            } else if (ct >= rail.launchThreshold){
                ctdeobunce=5;
                draw(guiGraphics, ELASTIC_CURSOR_THREE, -13, -1, false,false, 1,1);
            }
        }
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        guiGraphics.pose().popPose();

    }

    static {
        utmEventHost.register(RegisterGuiLayersEvent.class, event -> event.registerAbove(VanillaGuiLayers.CROSSHAIR, utm.key("parkour_hud"), HUD::renderOverlay));
        utmEventHost.register(RenderLevelStageEvent.class, HUD::captureView);
    }
}
