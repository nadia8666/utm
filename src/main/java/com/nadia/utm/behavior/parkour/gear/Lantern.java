package com.nadia.utm.behavior.parkour.gear;

import com.nadia.utm.client.animation.AnimationController;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.light.data.PointLightData;
import foundry.veil.api.client.render.light.data.SpotLightData;
import foundry.veil.api.client.render.light.renderer.LightRenderHandle;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;

public class Lantern extends Gear {
    public Lantern() {
        super(0, new int[]{0}, Slot.UTILITY);
    }

    public PointLightData pointLight = new PointLightData();
    public SpotLightData spotLight = new SpotLightData();
    public LightRenderHandle<PointLightData> pointHandle;
    public LightRenderHandle<SpotLightData> spotHandle;
    public boolean visible = false;


    public void createLights() {
        pointLight.setRadius(10);
        pointLight.setBrightness(0.85f);
        pointLight.setColor(1f, 0.741f, 0.521f);

        spotLight.setAngle((float) Math.toRadians(20));
        spotLight.setDistance(30);
        spotLight.setBrightness(1);
        spotLight.setColor(1f, 0.941f, 0.721f);

        pointHandle = VeilRenderSystem.renderer().getLightRenderer().addLight(pointLight);
        spotHandle = VeilRenderSystem.renderer().getLightRenderer().addLight(spotLight);
    }

    public void removeLights() {
        pointHandle.free();
        pointHandle = null;

        spotHandle.free();
        spotHandle = null;
    }

    @Override
    public void step(LocalPlayer bound, double delta) {
        super.step(bound, delta);

        boolean equipped = this.isEquipped();

        if (equipped != visible) {
            visible = equipped;

            if (equipped) createLights();
            else removeLights();
        }
    }

    public void updateLight(LocalPlayer bound, float partialTick) {
        if (visible) {
            Vec3 p = AnimationController.headPosition(bound, partialTick);
            Vector3d pos = new Vector3d(p.x, p.y, p.z);
            pointLight.setPosition(pos);
            spotLight.getPositionMutable().set(pos);

            Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            spotLight.getOrientationMutable().set(new Quaternionf().rotateX((float) Math.toRadians(-camera.getXRot())).rotateY((float) Math.toRadians(camera.getYRot())));
        }
    }
}
