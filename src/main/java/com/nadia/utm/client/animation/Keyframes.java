package com.nadia.utm.client.animation;

import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

public record Keyframes(ResourceLocation id, float length, Map<Bone, BoneChannels> bones, List<Marker> markers) {
    public record BoneChannels(Channel position, Channel rotation, Channel scale) {
    }

    public record Marker(float time, String name) {
    }
}
