package com.nadia.utm.client.renderer.gear;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nadia.utm.utm;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;

final class AntennaeSkin {
    private static final ResourceLocation MODEL = utm.key("models/gear/grappler_antennae.obj");
    private static final ResourceLocation TEXTURE = utm.key("item/grappler");

    private static final int CHAINS = 2;
    private static final int JOINTS = 6;
    private static final int[][][] RINGS = {{{18, 19, 20, 21}, {14, 15, 16, 17}, {10, 11, 12, 13}, {6, 7, 8, 9}, {2, 3, 4, 5}, {1}}, {{39, 40, 41, 42}, {35, 36, 37, 38}, {31, 32, 33, 34}, {27, 28, 29, 30}, {23, 24, 25, 26}, {22}}};
    private static final int EXTRAS_FIRST = 43;
    private static final int EXTRAS_LAST = 62;
    private static final int EXTRAS_JOINT = 2;

    private static final float[] STIFFNESS = {1, 0.2f, 0.12f, 0.08f, 0.05f, 0.035f};
    private static final float[] MAX_DEVIATION = {0, 0.01f, 0.025f, 0.04f, 0.055f, 0.07f};
    private static final float VELOCITY_KEPT = 0.8f;
    private static final float INERTIA = 0.35f;
    private static final float TARGET_RATE = 14;
    private static final float GRAVITY = 3;
    private static final int CONSTRAINT_PASSES = 2;
    private static final double SUBSTEP = 1.0 / 120;
    private static final int MAX_SUBSTEPS = 4;
    private static final double MAX_STEP = 0.05;
    private static final double TELEPORT_DISTANCE = 2;
    private static final int MAX_STATES = 64;

    private record Mesh(float[] positions, float[] normals, float[] uvs, int[][] faces, int[] joint,
                        Vector3f[][] rest) {
    }

    private static final class State {
        final Vector3f[][] x = new Vector3f[CHAINS][JOINTS];
        final Vector3f[][] previous = new Vector3f[CHAINS][JOINTS];
        final Vector3f[][] smoothed = new Vector3f[CHAINS][JOINTS];
        boolean initialized = false;
        long nanos = 0;
        Vec3 position = Vec3.ZERO;
        float yaw = 0;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static Mesh mesh;

    static Consumer<RenderType> prepare(AbstractClientPlayer player, Matrix4f entry, Matrix4f rel, float partialTick, MultiBufferSource buffer, int light, int overlay) {
        Mesh model = mesh();
        if (model == null) return type -> {
        };

        if (STATES.size() > MAX_STATES) STATES.clear();
        State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
        simulate(state, model, player, rel, partialTick);

        int count = model.positions.length / 3;
        float[] positions = new float[count * 3];
        float[] normals = new float[count * 3];
        skin(state, model, rel, positions, normals);

        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(TEXTURE);
        return type -> emit(buffer.getBuffer(type), model, positions, normals, sprite, entry, light, overlay);
    }

    private static void simulate(State state, Mesh model, AbstractClientPlayer player, Matrix4f rel, float partialTick) {
        Vector3f[][] target = new Vector3f[CHAINS][JOINTS];
        for (int c = 0; c < CHAINS; c++)
            for (int j = 0; j < JOINTS; j++) target[c][j] = rel.transformPosition(model.rest[c][j], new Vector3f());

        long now = Util.getNanos();
        double dt = Mth.clamp((now - state.nanos) / 1.0E9, 0, MAX_STEP);
        float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        Vec3 position = player.getPosition(partialTick);

        Vec3 moved = position.subtract(state.position);
        if (!state.initialized || moved.length() > TELEPORT_DISTANCE || dt >= MAX_STEP && now - state.nanos > 1E9) {
            for (int c = 0; c < CHAINS; c++)
                for (int j = 0; j < JOINTS; j++) {
                    state.x[c][j] = new Vector3f(target[c][j]);
                    state.previous[c][j] = new Vector3f(target[c][j]);
                    state.smoothed[c][j] = new Vector3f(target[c][j]);
                }
            state.initialized = true;
            state.nanos = now;
            state.position = position;
            state.yaw = yaw;
            return;
        }

        int steps = (int) Math.min(MAX_SUBSTEPS, Math.round(dt / SUBSTEP));
        if (steps < 1) return;

        Vector3f shift = new Vector3f((float) moved.x, (float) moved.y, (float) moved.z).rotateY((float) Math.toRadians(yaw - 180));
        shift.set(-shift.x, -shift.y, shift.z).mul(INERTIA / steps);
        float turn = (float) Math.toRadians(Mth.wrapDegrees(yaw - state.yaw)) * INERTIA / steps;
        float retained = (float) Math.pow(VELOCITY_KEPT, SUBSTEP * 60);
        float gravity = GRAVITY * (float) (SUBSTEP * SUBSTEP);
        float follow = 1 - (float) Math.exp(-TARGET_RATE * dt);

        for (int c = 0; c < CHAINS; c++) {
            Vector3f[] x = state.x[c];
            Vector3f[] previous = state.previous[c];
            Vector3f[] smoothed = state.smoothed[c];

            for (int j = 0; j < JOINTS; j++)
                smoothed[j].add(new Vector3f(target[c][j]).sub(smoothed[j]).mul(follow));

            for (int step = 0; step < steps; step++) {
                for (int j = 1; j < JOINTS; j++) {
                    x[j].sub(shift).rotateY(-turn);
                    previous[j].sub(shift).rotateY(-turn);

                    Vector3f velocity = new Vector3f(x[j]).sub(previous[j]).mul(retained);
                    previous[j].set(x[j]);
                    x[j].add(velocity).add(0, gravity, 0);

                    float pull = 1 - (float) Math.pow(1 - STIFFNESS[j], SUBSTEP * 60);
                    x[j].add(new Vector3f(smoothed[j]).sub(x[j]).mul(pull));
                }
                x[0].set(target[c][0]);
                previous[0].set(target[c][0]);

                for (int pass = 0; pass < CONSTRAINT_PASSES; pass++)
                    for (int j = 1; j < JOINTS; j++) {
                        float length = model.rest[c][j].distance(model.rest[c][j - 1]);
                        Vector3f direction = new Vector3f(x[j]).sub(x[j - 1]);
                        if (direction.lengthSquared() < 1.0E-12f) continue;
                        x[j].set(x[j - 1]).add(direction.normalize(length));
                    }
            }

            for (int j = 1; j < JOINTS; j++) {
                Vector3f offset = new Vector3f(x[j]).sub(target[c][j]);
                if (offset.length() > MAX_DEVIATION[j]) x[j].set(target[c][j]).add(offset.normalize(MAX_DEVIATION[j]));
            }
        }

        state.nanos = now;
        state.position = position;
        state.yaw = yaw;
    }

    private static void skin(State state, Mesh model, Matrix4f rel, float[] positions, float[] normals) {
        Quaternionf[][] rotation = new Quaternionf[CHAINS][JOINTS];
        for (int c = 0; c < CHAINS; c++)
            for (int j = 0; j < JOINTS; j++) {
                Vector3f from = rel.transformDirection(direction(model.rest[c], j), new Vector3f());
                rotation[c][j] = new Quaternionf().rotationTo(from, direction(state.x[c], j));
            }

        int count = positions.length / 3;
        Vector3f vertex = new Vector3f();
        Vector3f normal = new Vector3f();
        for (int i = 0; i < count; i++) {
            int joint = model.joint[i];
            int c = joint / JOINTS;
            int j = joint % JOINTS;

            vertex.set(model.positions[i * 3], model.positions[i * 3 + 1], model.positions[i * 3 + 2]).sub(model.rest[c][j]);
            rel.transformDirection(vertex);
            rotation[c][j].transform(vertex).add(state.x[c][j]);
            positions[i * 3] = vertex.x;
            positions[i * 3 + 1] = vertex.y;
            positions[i * 3 + 2] = vertex.z;
        }

        for (int i = 0; i < model.normals.length / 3; i++) {
            normal.set(model.normals[i * 3], model.normals[i * 3 + 1], model.normals[i * 3 + 2]);
            normals[i * 3] = normal.x;
            normals[i * 3 + 1] = normal.y;
            normals[i * 3 + 2] = normal.z;
        }

        Quaternionf[] byVertexNormal = new Quaternionf[model.normals.length / 3];
        for (int[] face : model.faces) {
            int corners = face.length / 3;
            for (int k = 0; k < corners; k++) {
                int normalIndex = face[k * 3 + 2];
                if (byVertexNormal[normalIndex] != null) continue;

                int joint = model.joint[face[k * 3]];
                byVertexNormal[normalIndex] = rotation[joint / JOINTS][joint % JOINTS];
                normal.set(model.normals[normalIndex * 3], model.normals[normalIndex * 3 + 1], model.normals[normalIndex * 3 + 2]);
                rel.transformDirection(normal);
                byVertexNormal[normalIndex].transform(normal);
                normals[normalIndex * 3] = normal.x;
                normals[normalIndex * 3 + 1] = normal.y;
                normals[normalIndex * 3 + 2] = normal.z;
            }
        }
    }

    private static Vector3f direction(Vector3f[] chain, int joint) {
        return new Vector3f(chain[Math.min(joint + 1, JOINTS - 1)]).sub(chain[Math.max(joint - 1, 0)]).normalize();
    }

    private static void emit(VertexConsumer consumer, Mesh model, float[] positions, float[] normals, TextureAtlasSprite sprite, Matrix4f entry, int light, int overlay) {
        Vector3f normal = new Vector3f();

        for (int[] face : model.faces) {
            int corners = face.length / 3;
            for (int k = 0; k < 4; k++) {
                int corner = Math.min(k, corners - 1);
                int v = face[corner * 3];
                int t = face[corner * 3 + 1];
                int n = face[corner * 3 + 2];

                float u = sprite.getU0() + (sprite.getU1() - sprite.getU0()) * model.uvs[t * 2];
                float w = sprite.getV0() + (sprite.getV1() - sprite.getV0()) * (1 - model.uvs[t * 2 + 1]);
                entry.transformDirection(normal.set(normals[n * 3], normals[n * 3 + 1], normals[n * 3 + 2]));

                consumer.addVertex(entry, positions[v * 3], positions[v * 3 + 1], positions[v * 3 + 2]).setColor(-1).setUv(u, w).setOverlay(overlay).setLight(light).setNormal(normal.x, normal.y, normal.z);
            }
        }
    }

    private static Mesh mesh() {
        if (mesh != null) return mesh;

        List<float[]> positions = new ArrayList<>();
        List<float[]> normals = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        List<int[]> faces = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(Minecraft.getInstance().getResourceManager().getResourceOrThrow(MODEL).open(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] part = line.trim().split("\\s+");
                switch (part[0]) {
                    case "v" ->
                            positions.add(new float[]{Float.parseFloat(part[1]), Float.parseFloat(part[2]), Float.parseFloat(part[3])});
                    case "vn" ->
                            normals.add(new float[]{Float.parseFloat(part[1]), Float.parseFloat(part[2]), Float.parseFloat(part[3])});
                    case "vt" -> uvs.add(new float[]{Float.parseFloat(part[1]), Float.parseFloat(part[2])});
                    case "f" -> {
                        int[] face = new int[(part.length - 1) * 3];
                        for (int i = 1; i < part.length; i++) {
                            String[] index = part[i].split("/");
                            for (int k = 0; k < 3; k++) face[(i - 1) * 3 + k] = Integer.parseInt(index[k]) - 1;
                        }
                        faces.add(face);
                    }
                }
            }
        } catch (Exception exception) {
            return null;
        }

        float[] position = flatten(positions, 3);
        int count = positions.size();
        int[] joint = new int[count];
        Arrays.fill(joint, -1);
        Vector3f[][] rest = new Vector3f[CHAINS][JOINTS];

        for (int c = 0; c < CHAINS; c++)
            for (int j = 0; j < JOINTS; j++) {
                Vector3f center = new Vector3f();
                for (int index : RINGS[c][j]) {
                    joint[index - 1] = c * JOINTS + j;
                    center.add(position[(index - 1) * 3], position[(index - 1) * 3 + 1], position[(index - 1) * 3 + 2]);
                }
                rest[c][j] = center.div(RINGS[c][j].length);
            }

        for (int index = EXTRAS_FIRST; index <= EXTRAS_LAST; index++) joint[index - 1] = EXTRAS_JOINT;

        mesh = new Mesh(position, flatten(normals, 3), flatten(uvs, 2), faces.toArray(new int[0][]), joint, rest);
        return mesh;
    }

    private static float[] flatten(List<float[]> list, int size) {
        float[] flat = new float[list.size() * size];
        for (int i = 0; i < list.size(); i++) System.arraycopy(list.get(i), 0, flat, i * size, size);
        return flat;
    }
}
