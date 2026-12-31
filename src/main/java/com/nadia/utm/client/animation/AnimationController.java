package com.nadia.utm.client.animation;

import com.nadia.utm.config.utmClientConfig;
import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.AnimationPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@ForceLoad(dist = Dist.CLIENT)
public final class AnimationController {
    public static boolean enabled() {
        return utmClientConfig.ANIMATION_SYSTEM.getAsBoolean() && utmServerConfig.parkourEnabled();
    }

    private static final float MAX_FRAME_DELTA = 0.1f;

    private static long lastNanos = 0;

    public static void onFrame(RenderFrameEvent.Pre event) {
        long now = System.nanoTime();
        float delta = lastNanos == 0 ? 0 : Math.min(MAX_FRAME_DELTA, (now - lastNanos) / 1.0E9f);
        lastNanos = now; // ipod

        Minecraft mc = Minecraft.getInstance();
        boolean paused = mc.isPaused();
        if (paused) delta = 0;
        if (!paused && mc.player != null) ItemAnimation.updateUse(mc.player);

        AnimationController.update(delta);
    }

    static {
        AnimationList.init();
        utmEventHost.register(RegisterClientReloadListenersEvent.class, event -> event.registerReloadListener(AnimationRegistry.INSTANCE));
        utmEventHost.register(RenderLevelStageEvent.class, FirstPersonBody::render);
        utmEventHost.register(ClientPlayerNetworkEvent.LoggingOut.class, event -> AnimationController.clear());
    }

    private static final float EYE_Y = -1.904f;
    private static final float PURGE_INTERVAL = 2f;
    private static final float CAMERA_SMOOTH_TIME = 0.03f;

    private static final Map<UUID, Animator> ANIMATORS = new HashMap<>();
    private static final Vector3f CAMERA_DELTA = new Vector3f();
    private static boolean cameraValid = false;
    private static float purgeTimer = 0;

    public static Animator get(AbstractClientPlayer player) {
        return ANIMATORS.get(player.getUUID());
    }

    public static Animator localOrNull() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? null : ANIMATORS.get(player.getUUID());
    }

    public static Animator local() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) throw new IllegalStateException("no local player");

        return ANIMATORS.computeIfAbsent(player.getUUID(), id -> new Animator(id, true));
    }

    public static void clear() {
        ANIMATORS.clear();
        AnimHandle.resetAll();
        cameraValid = false;
    }

    public static void applyRemote(UUID player, List<AnimationPayload.Operator> operators) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null || self.getUUID().equals(player)) return;

        Animator animator = ANIMATORS.computeIfAbsent(player, id -> new Animator(id, false));
        for (AnimationPayload.Operator operator : operators) animator.applyRemote(operator);
    }

    public static void update(float dt) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;

        if (self == null || mc.level == null) {
            clear();
            return;
        }

        purgeTimer += dt;
        if (purgeTimer >= PURGE_INTERVAL) {
            purgeTimer = 0;
            ANIMATORS.keySet().removeIf(id -> !id.equals(self.getUUID()) && mc.level.getPlayerByUUID(id) == null);
        }

        for (Animator animator : ANIMATORS.values()) animator.update(dt);

        Animator me = ANIMATORS.get(self.getUUID());
        if (me == null) {
            cameraValid = false;
            return;
        }

        List<AnimationPayload.Operator> operators = me.drainPending();
        for (int from = 0; from < operators.size(); from += AnimationPayload.MAX_OPS) {
            List<AnimationPayload.Operator> chunk = List.copyOf(operators.subList(from, Math.min(operators.size(), from + AnimationPayload.MAX_OPS)));
            PacketDistributor.sendToServer(new AnimationPayload(self.getUUID(), chunk));
        }


        updateCamera(me, dt);
    }

    private static void updateCamera(Animator local, float dt) {
        float crouch = CrouchPose.amount(Minecraft.getInstance().player);
        if (!local.hasActive() && crouch <= 0) {
            cameraValid = false;
            return;
        }

        Pose pose = local.hasActive() ? local.evaluate(true) : new Pose();

        int head = Bone.HEAD.ordinal();
        if (!pose.touched[head] && crouch <= 0) {
            cameraValid = false;
            return;
        }

        Quaternionf rotation = pose.rotation[head];
        float[] scale = pose.scale[head];
        float[] position = pose.position[head].clone();
        position[1] += CrouchPose.headDrop(crouch);

        Vector3f eye = new Vector3f(0, EYE_Y * scale[1], 0);
        rotation.transform(eye);

        Vector3f target = new Vector3f(position[0] + eye.x, position[1] + eye.y - EYE_Y, position[2] + eye.z);
        if (cameraValid) CAMERA_DELTA.lerp(target, 1 - (float) Math.exp(-dt / CAMERA_SMOOTH_TIME));
        else CAMERA_DELTA.set(target);
        cameraValid = true;
    }

    public static Vec3 headPosition(LocalPlayer player, float partialTick) {
        Vec3 eyes = player.getPosition(partialTick).add(0, player.getEyeHeight(), 0);
        return cameraValid ? eyes.add(headOffset(player, partialTick)) : eyes;
    }

    public static Vec3 cameraOffset(LocalPlayer player, float partialTick) {
        if (!cameraValid || !FirstPersonBody.enabled(Minecraft.getInstance())) return null;
        return headOffset(player, partialTick);
    }

    private static Vec3 headOffset(LocalPlayer player, float partialTick) {
        float yaw = player.getViewYRot(partialTick);
        Vector3f local = new Vector3f(-CAMERA_DELTA.x, -CAMERA_DELTA.y, CAMERA_DELTA.z).div(16f);
        local.rotateY((float) Math.toRadians(180.0 - yaw));
        return new Vec3(local.x, local.y, local.z).scale(1 - SwimPose.weight(player)).scale(enabled() ? 1 : 0);
    }
}
