package com.nadia.utm.client.renderer.gear;

import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.client.animation.AnimationController;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.LanternStatePayload;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.light.data.PointLightData;
import foundry.veil.api.client.render.light.data.SpotLightData;
import foundry.veil.api.client.render.light.renderer.LightRenderHandle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.*;

@ForceLoad(dist = Dist.CLIENT)
public final class LanternLights {
    public static boolean enabled = true;

    private record Lights(PointLightData point, SpotLightData spot,
                          LightRenderHandle<PointLightData> pointHandle, LightRenderHandle<SpotLightData> spotHandle) {
        static Lights create(boolean isLocal) {
            PointLightData point = new PointLightData();
            point.setRadius(5);
            point.setBrightness(0f);
            point.setColor(1f, 0.741f, 0.521f);

            SpotLightData spot = new SpotLightData();
            spot.setAngle((float) Math.toRadians(20));
            spot.setDistance(50);
            spot.setSize(0.75f);
            spot.setBrightness(1.5f);
            spot.setColor(1f, 0.941f, 0.721f);
            if (!isLocal)
                spot.setInscatteringStrength(4);

            var renderer = VeilRenderSystem.renderer().getLightRenderer();
            return new Lights(point, spot, renderer.addLight(point), renderer.addLight(spot));
        }

        void free() {
            pointHandle.free();
            spotHandle.free();
        }
    }

    private static final Map<UUID, Lights> ACTIVE = new HashMap<>();
    private static Boolean sent = null;

    private static void sync(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            sent = null;
            LanternStatePayload.CLIENT_OFF.clear();
        } else if (sent == null || sent != enabled) {
            sent = enabled;
            PacketDistributor.sendToServer(new LanternStatePayload(player.getUUID(), enabled));
        }
    }

    private static void update(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;

        Minecraft mc = Minecraft.getInstance();
        Set<UUID> seen = new HashSet<>();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        if (mc.level != null)
            for (AbstractClientPlayer player : mc.level.players()) {
                if (player.isSpectator() || GearLayer.stack(player, Gear.LANTERN).isEmpty()
                        || (player instanceof LocalPlayer ? !enabled : LanternStatePayload.CLIENT_OFF.contains(player.getUUID())))
                    continue;

                seen.add(player.getUUID());
                Lights lights = ACTIVE.computeIfAbsent(player.getUUID(), id -> Lights.create(player instanceof LocalPlayer));
                Vec3 head = player instanceof LocalPlayer local
                        ? AnimationController.headPosition(local, partialTick)
                        : player.getEyePosition(partialTick);
                Vector3d position = new Vector3d(head.x, head.y, head.z);

                lights.point.setPosition(position);
                lights.spot.getPositionMutable().set(position);
                Quaternionf orientation = new Quaternionf()
                        .rotateX((float) Math.toRadians(-player.getViewXRot(partialTick)))
                        .rotateY((float) Math.toRadians(player.getViewYRot(partialTick)));
                Entity vehicle = player.getVehicle();
                if (vehicle != null) {
                    SubLevel ship = Sable.HELPER.getContaining(mc.level, vehicle.position());
                    if (ship == null) ship = Sable.HELPER.getTrackingSubLevel(vehicle);
                    if (ship instanceof ClientSubLevel seated)
                        orientation.mul(new Quaternionf(seated.renderPose().orientation()).conjugate());
                }
                lights.spot.getOrientationMutable().set(orientation);
            }
        else
            clearLights();

        ACTIVE.entrySet().removeIf(entry -> {
            if (seen.contains(entry.getKey())) return false;
            entry.getValue().free();
            return true;
        });
    }

    public static void clearLights() {
        if (!ACTIVE.isEmpty()) {
            ACTIVE.forEach((v, a) -> a.free());
            ACTIVE.clear();
        }
    }

    static {
        utmEventHost.register(RenderLevelStageEvent.class, LanternLights::update);
        utmEventHost.register(ClientTickEvent.Post.class, LanternLights::sync);
    }
}
