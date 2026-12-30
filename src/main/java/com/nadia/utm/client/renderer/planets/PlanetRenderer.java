package com.nadia.utm.client.renderer.planets;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.nadia.utm.config.utmClientConfig;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.registry.planets.Orbit;
import com.nadia.utm.registry.planets.utmPlanets;
import com.nadia.utm.utm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.Comparator;
import java.util.List;

@ForceLoad(dist = Dist.CLIENT)
public class PlanetRenderer {
    private static final float SKY_DISTANCE = 100; // TODO: inline these once they feel good
    private static final float DEPTH_STEP = 2;
    private static final float ATMOSPHERE_FADE = 0.7f;
    private static final float GROUND_SIZE = 450;
    private static final float GROUND_DISTANCE = 60;
    private static final double GROUND_FADE_START = 5000;
    private static final double GROUND_FADE_LENGTH = 2250;
    private static final double GROUND_SHRINK_HEIGHT = 125000;

    static {
        utmEventHost.register(RenderLevelStageEvent.class, event -> {
            if (!utmClientConfig.RENDER_PLANETS.getAsBoolean() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY)
                return;

            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            utmPlanets.Planet observer = utmPlanets.of(mc.level);
            if (observer == null) return;

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderColor(1, 1, 1, 1);

            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            pose.mulPose(new Quaternionf(mc.gameRenderer.getMainCamera().rotation()).invert());
            renderSky(pose.last().pose(), mc, observer, event.getPartialTick().getGameTimeDeltaPartialTick(false));
            pose.popPose();

            RenderSystem.disableBlend();
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        });
    }

    public static float atmosphere(ClientLevel level) {
        utmPlanets.Planet planet = utmPlanets.of(level);
        if (planet == null) return 1;
        if (!planet.hasOxygen()) return 0;

        double height = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().y;
        return (float) (1 - Math.clamp((height - GROUND_FADE_START) / GROUND_FADE_LENGTH, 0, 1));
    }

    private static void renderSky(Matrix4f matrix, Minecraft mc, utmPlanets.Planet observer, float partialTick) {
        long time = mc.level.getDayTime();
        boolean vanillaSky = observer.is(utmPlanets.EARTH);
        Vector3d eye = observer.orbit().getPosition(time, partialTick);
        Orbit reference = observer.orbit() instanceof Orbit.Geostationary geostationary ? geostationary.parent() : observer.orbit();
        Vector3d star = utmPlanets.SUN.orbit().getPosition(time, partialTick);
        double zenith = Orbit.zenith(reference.getPosition(time, partialTick), star, time, partialTick, observer.dayOffset());
        float daylight = Math.max(0, local(new Vector3d(star).sub(eye), zenith).y);

        List<utmPlanets.Planet> bodies = utmPlanets.ALL_PLANETS.stream()
                .filter(body -> !body.is(observer))
                .filter(body -> !vanillaSky || !body.is(utmPlanets.SUN) && !body.is(utmPlanets.MOON))
                .sorted(Comparator.comparingDouble((utmPlanets.Planet body) -> body.orbit().getPosition(time, partialTick).distanceSquared(eye)).reversed())
                .toList();
        for (int i = 0; i < bodies.size(); i++) {
            utmPlanets.Planet body = bodies.get(i);
            Vector3d offset = body.orbit().getPosition(time, partialTick).sub(eye);
            float distance = SKY_DISTANCE + (bodies.size() - 1 - i) * DEPTH_STEP;
            float half = (float) (distance * body.size() * body.skyMagnification() / offset.length());
            float alpha = observer.hasOxygen() && !body.is(utmPlanets.SUN) ? 1 - ATMOSPHERE_FADE * daylight : 1;
            quad(matrix, body, local(offset, zenith), distance, half, alpha);
        }

        double height = mc.gameRenderer.getMainCamera().getPosition().y;
        if (height > GROUND_FADE_START) {
            float shrink = (float) Math.max(1 - height / GROUND_SHRINK_HEIGHT, 0);
            float alpha = (float) Math.min((height - GROUND_FADE_START) / GROUND_FADE_LENGTH, 1);
            quad(matrix, observer, new Vector3f(0, -1, 0), GROUND_DISTANCE, GROUND_SIZE * shrink, alpha);
        }
    }

    private static Vector3f local(Vector3d offset, double zenith) {
        Vector3d direction = new Vector3d(offset).normalize();
        double hour = Math.atan2(direction.z, direction.x) - zenith;
        double flat = Math.hypot(direction.x, direction.z);
        return new Vector3f((float) (-Math.sin(hour) * flat), (float) (Math.cos(hour) * flat), (float) direction.y);
    }

    private static void quad(Matrix4f matrix, utmPlanets.Planet body, Vector3f direction, float distance, float half, float alpha) {
        Vector3f side = direction.cross(Math.abs(direction.z) < 0.99f ? new Vector3f(0, 0, 1) : new Vector3f(1, 0, 0), new Vector3f()).normalize(half);
        Vector3f up = side.cross(direction, new Vector3f()).normalize(half);
        Vector3f middle = direction.mul(distance, new Vector3f());

        RenderSystem.setShaderTexture(0, utm.key("textures/misc/" + body.identifier() + ".png"));
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float[][] corners = {{-1, -1, 0, 0}, {1, -1, 1, 0}, {1, 1, 1, 1}, {-1, 1, 0, 1}};
        for (float[] corner : corners) {
            Vector3f at = new Vector3f(middle).add(side.x * corner[0], side.y * corner[0], side.z * corner[0])
                    .add(up.x * corner[1], up.y * corner[1], up.z * corner[1]);
            buffer.addVertex(matrix, at.x, at.y, at.z).setUv(corner[2], corner[3]).setColor(1, 1, 1, alpha);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
}