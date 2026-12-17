package com.nadia.utm.behavior.parkour.gear;

import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.light.data.PointLightData;
import foundry.veil.api.client.render.light.renderer.LightRenderHandle;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Vector3d;

public class Lantern extends Gear {
    public Lantern() {
        super(0, new int[]{0}, Slot.UTILITY);
    }

    public PointLightData light = new PointLightData();
    public LightRenderHandle<PointLightData> handle;
    public boolean visible = false;


    public void createLight() {
        light.setRadius(10);
        light.setBrightness(0.5f);
        light.setColor(1f, 0.941f, 0.721f);

        handle = VeilRenderSystem.renderer().getLightRenderer().addLight(light);
    }

    @Override
    public void step(LocalPlayer bound, double delta) {
        super.step(bound, delta);

        boolean equipped = this.isEquipped();

        if (equipped != visible) {
            visible = equipped;

            if (equipped) {
                createLight();
                light.setPosition(new Vector3d(bound.position().x, bound.position().y, bound.position().z));
            } else {
                handle.free();
                handle = null;
            }
        }
    }
}
