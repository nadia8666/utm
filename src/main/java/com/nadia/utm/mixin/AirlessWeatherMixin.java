package com.nadia.utm.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.nadia.utm.client.renderer.planets.PlanetRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Level.class, remap = false)
public class AirlessWeatherMixin {
    @ModifyReturnValue(method = {"getRainLevel", "getThunderLevel"}, at = @At("RETURN"))
    private float utm$weather(float strength) {
        return (Object) this instanceof ClientLevel level ? strength * PlanetRenderer.atmosphere(level) : strength;
    }
}