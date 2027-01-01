package com.nadia.utm.client.animation;

import com.nadia.utm.client.animation.AnimationDef.AnimationPriority;
import com.nadia.utm.networking.payloads.AnimationPayload;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

public final class Animator {
    public final UUID owner;
    public final boolean isMe;

    private final Map<Integer, AnimationTrack> tracks = new LinkedHashMap<>();
    private final List<AnimationPayload.Operator> pending = new ArrayList<>();
    private int nextId = 1;

    Animator(UUID owner, boolean isMe) {
        this.owner = owner;
        this.isMe = isMe;
    }

    // api
    public AnimationTrack play(ResourceLocation animationId) {
        AnimationDef def = AnimationRegistry.animation(animationId);
        if (def == null) throw new IllegalArgumentException("[UTM] unknown animation " + animationId);

        return play(def, def.weight(), def.speed(), def.fadeIn());
    }

    public AnimationTrack play(AnimationDef def, float weight, float speed, float fadeIn) {
        return play(def, weight, speed, fadeIn, 0);
    }

    public AnimationTrack play(AnimationDef def, float weight, float speed, float fadeIn, float startTime) {
        if (!isMe) throw new IllegalStateException("[UTM] you dont own this.");

        int id = nextId++;
        AnimationTrack track = new AnimationTrack(this, id, def, weight, speed, fadeIn, startTime);
        tracks.put(id, track);
        record(AnimationPayload.Operator.play(id, def.id(), weight, speed, fadeIn, startTime));

        return track;
    }

    boolean contains(AnimationTrack track) {
        return tracks.get(track.id) == track;
    }

    public void stopAll(float fadeOut) {
        for (AnimationTrack track : List.copyOf(tracks.values())) track.stop(fadeOut);
    }

    public List<AnimationTrack> tracks() {
        return List.copyOf(tracks.values());
    }

    public boolean hasActive() {
        for (AnimationTrack track : tracks.values()) {
            if (track.effectiveWeight() > 0) return true;
        }
        return false;
    }

    // replication
    void record(AnimationPayload.Operator operator) {
        if (isMe) pending.add(operator);
    }

    List<AnimationPayload.Operator> drainPending() {
        if (pending.isEmpty()) return List.of();

        List<AnimationPayload.Operator> copy = List.copyOf(pending);
        pending.clear();
        return copy;
    }

    void applyRemote(AnimationPayload.Operator operator) {
        switch (operator.type()) {
            case PLAY -> {
                AnimationDef def = AnimationRegistry.animation(operator.animation());
                if (def == null) return;

                tracks.put(operator.track(), new AnimationTrack(this, operator.track(), def, operator.weight(), operator.speed(), operator.fade(), operator.time()));
            }
            case STOP -> {
                AnimationTrack track = tracks.get(operator.track());
                if (track != null) track.beginStop(operator.fade());
            }
            case WEIGHT -> {
                AnimationTrack track = tracks.get(operator.track());
                if (track != null) track.applyWeight(operator.weight(), operator.fade());
            }
            case SPEED -> {
                AnimationTrack track = tracks.get(operator.track());
                if (track != null) track.applySpeed(operator.speed());
            }
        }
    }

    public void update(float dt) {
        for (AnimationTrack track : tracks.values()) {
            if (track.def.syncRoot() == null) track.tick(dt, null);
        }

        for (AnimationTrack track : tracks.values()) {
            if (track.def.syncRoot() != null) track.tick(dt, syncRootFor(track.def.syncRoot()));
        }

        tracks.values().removeIf(AnimationTrack::isFinished);
    }

    private AnimationTrack syncRootFor(ResourceLocation animation) {
        AnimationTrack best = null;
        for (AnimationTrack track : tracks.values()) {
            if (track.isFinished() || !track.def.id().equals(animation)) continue;
            if (best == null || track.id > best.id) best = track;
        }
        return best;
    }

    // priority
    public Pose evaluate(AbstractClientPlayer player, boolean firstPerson) {
        Pose pose = new Pose();
        CrouchPose.pre(player, pose);

        List<AnimationTrack> sorted = new ArrayList<>();
        for (AnimationTrack track : tracks.values()) {
            if (track.effectiveWeight() > 0) sorted.add(track);
        }
        sorted.sort(Comparator.<AnimationTrack>comparingInt(t -> t.def.priority().ordinal()).reversed().thenComparingInt(t -> t.id));

        float[] position = new float[3];
        float[] scale = new float[3];
        Quaternionf rotation = new Quaternionf();

        for (Bone bone : Bone.values()) {
            int index = bone.ordinal();
            float remaining = 1;
            float px = 0, py = 0, pz = 0; // pos scale WQUATENRION
            float sx = 0, sy = 0, sz = 0;
            float qx = 0, qy = 0, qz = 0, qw = 0;
            float globalSum = 0;
            boolean any = false;
            Quaternionf rotationReference = new Quaternionf();

            int i = 0;
            while (i < sorted.size() && remaining > 1.0E-4f) {
                AnimationPriority priority = sorted.get(i).def.priority();
                int end = i;
                while (end < sorted.size() && sorted.get(end).def.priority() == priority) end++;

                float sum = 0;
                for (int k = i; k < end; k++) {
                    AnimationTrack track = sorted.get(k);
                    if (track.sample(bone, firstPerson, position, rotation, scale)) sum += track.effectiveWeight();
                }

                if (sum > 0) {
                    float influence = Math.min(1, sum) * remaining;
                    Quaternionf first = null;
                    Quaternionf group = new Quaternionf(0, 0, 0, 0);

                    for (int k = i; k < end; k++) {
                        AnimationTrack track = sorted.get(k);
                        if (!track.sample(bone, firstPerson, position, rotation, scale)) continue;

                        float share = track.effectiveWeight() / sum * influence;
                        px += position[0] * share;
                        py += position[1] * share;
                        pz += position[2] * share;
                        sx += (scale[0] - 1) * share;
                        sy += (scale[1] - 1) * share;
                        sz += (scale[2] - 1) * share;

                        if (first == null) first = new Quaternionf(rotation);
                        float flip = first.dot(rotation) < 0 ? -1 : 1;
                        group.x += rotation.x * flip * share;
                        group.y += rotation.y * flip * share;
                        group.z += rotation.z * flip * share;
                        group.w += rotation.w * flip * share;
                        if (track.def.global()) globalSum += share;
                        any = true;
                    }

                    // axis flipping
                    float side = rotationReference.dot(group) < 0 ? -1 : 1;
                    qx += group.x * side;
                    qy += group.y * side;
                    qz += group.z * side;
                    qw += group.w * side;
                    remaining -= influence;
                    rotationReference.set(qx, qy, qz, qw + remaining);
                    if (rotationReference.lengthSquared() > 1.0E-8f) rotationReference.normalize();
                    else rotationReference.identity();
                }

                i = end;
            }

            if (!any) continue;

            if (bone.isItemPivot()) {
                px += bone.restX * remaining;
                py += bone.restY * remaining;
                pz += bone.restZ * remaining;
            }

            pose.touched[index] = true;
            pose.globalShare[index] = Math.min(1, globalSum);
            pose.position[index][0] += px;
            pose.position[index][1] += py;
            pose.position[index][2] += pz;
            pose.scale[index][0] *= 1 + sx;
            pose.scale[index][1] *= 1 + sy;
            pose.scale[index][2] *= 1 + sz;

            qw += remaining;
            Quaternionf blended = new Quaternionf(qx, qy, qz, qw);
            if (blended.lengthSquared() > 1.0E-8f) blended.normalize();
            else blended.identity();
            pose.rotation[index].premul(blended);
        }

        CrouchPose.post(player, pose);

        int body = Bone.BODY.ordinal();
        for (Bone bone : Bone.values()) {
            int index = bone.ordinal();
            float share = pose.globalShare[index];
            if (bone == Bone.BODY || bone.isItemPivot() || share <= 0) continue;

            Vector3f offset = new Vector3f(bone.pivotX, bone.pivotY, 0);
            Vector3f shift = pose.rotation[body].transform(new Vector3f(offset)).sub(offset)
                    .add(pose.position[body][0], pose.position[body][1], pose.position[body][2]);

            pose.position[index][0] += shift.x * share;
            pose.position[index][1] += shift.y * share;
            pose.position[index][2] += shift.z * share;
            pose.touched[index] = true;
        }

        SwimPose.post(player, pose);

        return pose;
    }
}
