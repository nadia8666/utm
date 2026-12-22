package com.nadia.utm.client.animation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.util.*;

public final class AnimationRegistry implements ResourceManagerReloadListener {
    public static final AnimationRegistry INSTANCE = new AnimationRegistry();
    public static final String KEYFRAME_DIR = "animation";

    private static final Logger LOGGER = LoggerFactory.getLogger("utm/animation");

    private static final Map<ResourceLocation, AnimationDef> animations = new HashMap<>();
    private static volatile Map<ResourceLocation, Keyframes> keyframes = Map.of();

    public record Keyframes(ResourceLocation id, float length, Map<Bone, BoneChannels> bones, List<Marker> markers) {
        public record BoneChannels(Channel position, Channel rotation, Channel scale) {
        }

        public record Marker(float time, String name) {
        }
    }

    static void register(AnimationDef def) {
        if (animations.put(def.id(), def) != null) throw new IllegalStateException("duplicate animation " + def.id());
    }

    public static AnimationDef animation(ResourceLocation id) {
        return animations.get(id);
    }

    public static Keyframes keyframes(ResourceLocation id) {
        return keyframes.get(id);
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<ResourceLocation, Keyframes> loaded = new HashMap<>();
        Map<ResourceLocation, Keyframes> previous = keyframes;

        for (Map.Entry<ResourceLocation, Resource> entry : manager.listResources(KEYFRAME_DIR, id -> id.getPath().endsWith(".json")).entrySet()) {
            String path = entry.getKey().getPath();
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(entry.getKey().getNamespace(), path.substring(KEYFRAME_DIR.length() + 1, path.length() - ".json".length()));

            try (BufferedReader reader = entry.getValue().openAsReader()) {
                loaded.put(id, parseKeyframes(id, JsonParser.parseReader(reader).getAsJsonObject()));
            } catch (Exception e) {
                LOGGER.error("[UTM] failed to load {}", entry.getKey(), e);
                Keyframes lastGood = previous.get(id);
                if (lastGood != null) loaded.put(id, lastGood);
            }
        }

        keyframes = Map.copyOf(loaded);

        int missing = 0;
        for (AnimationDef def : animations.values()) {
            boolean absent = false;
            for (int variant = 0; variant < (def.series() ? def.seriesCount() : 1); variant++) {
                if (!loaded.containsKey(def.keyframes(variant))) absent = true;
                else if (def.firstPersonKeyframes(variant) != null && !loaded.containsKey(def.firstPersonKeyframes(variant))) {
                    LOGGER.warn("[UTM] animation {} has no first person keyframes {}", def.id(), def.firstPersonKeyframes(variant));
                }
            }
            if (absent) missing++;
        }

        LOGGER.info("[UTM] loaded {} sets, {}/{} animations have no keyframes", loaded.size(), missing, animations.size());
    }

    private static Keyframes parseKeyframes(ResourceLocation id, JsonObject json) {
        float length = json.get("length").getAsFloat();
        Map<Bone, Keyframes.BoneChannels> bones = new EnumMap<>(Bone.class);

        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("bones").entrySet()) {
            Bone bone = Bone.byKey(entry.getKey());
            if (bone == null) {
                LOGGER.warn("[UTM] keyframes {}: where is the {} bone?", id, entry.getKey());
                continue;
            }

            JsonObject channels = entry.getValue().getAsJsonObject();
            bones.put(bone, new Keyframes.BoneChannels(
                    parseChannel(channels.getAsJsonArray("position"), false),
                    parseChannel(channels.getAsJsonArray("rotation"), true),
                    parseChannel(channels.getAsJsonArray("scale"), false)
            ));
        }

        List<Keyframes.Marker> markers = new ArrayList<>();
        if (json.has("markers")) {
            for (JsonElement element : json.getAsJsonArray("markers")) {
                JsonObject marker = element.getAsJsonObject();
                markers.add(new Keyframes.Marker(marker.get("time").getAsFloat(), marker.get("name").getAsString()));
            }
        }
        markers.sort((a, b) -> Float.compare(a.time(), b.time()));

        return new Keyframes(id, length, bones, List.copyOf(markers));
    }

    private static Channel parseChannel(JsonArray array, boolean rotation) {
        if (array == null || array.isEmpty()) return null;

        record Row(float time, float[] value, Channel.Easing easing) {
        }

        List<Row> rows = new ArrayList<>();
        int componentCount = -1;
        for (JsonElement element : array) {
            JsonObject key = element.getAsJsonObject();
            JsonArray value = key.getAsJsonArray("value");
            int count = value.size();
            if (count != 3 && (!rotation || count != 4)) {
                throw new IllegalArgumentException(rotation
                        ? "how did you mess this up"
                        : "p or s has more than 3 components");
            }
            if (componentCount != -1 && componentCount != count) {
                throw new IllegalArgumentException("9999999999e1");
            }
            componentCount = count;

            float[] components = new float[count];
            for (int i = 0; i < count; i++) components[i] = value.get(i).getAsFloat();

            rows.add(new Row(
                    key.get("time").getAsFloat(),
                    components,
                    Channel.Easing.parse(key.has("easing") ? key.get("easing").getAsString() : null)
            ));
        }
        rows.sort((a, b) -> Float.compare(a.time(), b.time()));

        float[] times = new float[rows.size()];
        float[][] values = new float[rows.size()][componentCount];
        Channel.Easing[] easings = new Channel.Easing[rows.size()];

        for (int i = 0; i < rows.size(); i++) {
            times[i] = rows.get(i).time();
            values[i] = rows.get(i).value();
            easings[i] = rows.get(i).easing();
        }

        return new Channel(times, values, easings);
    }
}
