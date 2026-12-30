package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.DropkickPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;

import static com.nadia.utm.behavior.parkour.States.powerslide;
import static com.nadia.utm.behavior.parkour.States.swing;

public final class Dropkick implements ActorFunction {
    private static final double S = Actor.SCALE;
    private static final double HIT_START = 14.0 / 60;
    private static final double HIT_LENGTH = 0.5;
    private static final double LAND_CHECK = 29.0 / 60;
    private static final double HIT_RADIUS = 2.5 * S;
    private static final double DROPKICK_DURATION = 2.15; // deviation
    private static final double LAND_SPEED_LOSS = 4;
    private static final double LAND_VELOCITY_KEPT = 0.85;
    private static final double RECOIL = 7 * S;
    private static final double RECOIL_LIFT = 3 * S;

    private final Set<Integer> hit = new HashSet<>();
    private double start = -1;
    private Vec3 last = Vec3.ZERO;
    private boolean attackHeld = false;
    private boolean absorbing = false;
    private boolean frozen = false;

    Dropkick() {
        utmEventHost.register(InputEvent.InteractionKeyMappingTriggered.class, event -> {
            LocalPlayer p = Minecraft.getInstance().player;
            if (!event.isAttack() || !Physics.controls(p) || !absorbing && !(start < 0 && ready(p))) return;

            event.setCanceled(true);
            event.setSwingHand(false);
        });
    }

    private static boolean ready(LocalPlayer p) {
        return Actor.coiling || powerslide.active() && !p.onGround() || swing.active();
    }

    @Override
    public void reset() {
        start = -1;
        hit.clear();
        AnimationList.DROPKICK.stop();
    }

    public void cancel() {
        reset();
    }

    @Override
    public void step(LocalPlayer p) {
        boolean attack = !Binds.captured(Minecraft.getInstance()) && Minecraft.getInstance().options.keyAttack.isDown();
        boolean pressed = attack && !attackHeld;
        attackHeld = attack;
        if (!attack) absorbing = false;
        Vec3 root = Actor.rootPos(p);

        if (start < 0) {
            if (!pressed || !ready(p)) return;
            absorbing = true;

            if (powerslide.active()) powerslide.end();
            start = Sim.time;
            last = root;
            hit.clear();
            frozen = false;
            AnimationList.DROPKICK.play(0);
            AnimationList.COIL.stop();

            Vec3 flat = Actor.velocity.with(Direction.Axis.Y, 0);
            double mag = flat.length();
            Vec3 dir = mag > 0.001 ? flat.normalize() : Actor.rootLook(Actor.bound);

            if (swing.active()) {
                mag = Math.max(mag + 12 * Actor.SCALE, mag * 1.1);
                dir = Actor.rootLook(Actor.bound);
                swing.stop();
            }

            double y = Actor.velocity.y;
            double maxVertical = 16 * Actor.SCALE;
            double maxVerticalDampened = y > maxVertical ? maxVertical + (y - maxVertical) / (5 * Actor.SCALE) : y;

            double diff = Math.min(Math.clamp(y, 0, Actor.MAX_MOMENTUM), flat.length());
            double boost = Math.clamp(y - maxVerticalDampened, 0, 12 * Actor.SCALE);

            Actor.setVelocity(dir.scale(Math.max(mag, diff + boost)).add(0, Math.min(maxVertical, maxVerticalDampened), 0));

            Sounds.play("dropkickcloth");
            return;
        }

        double elapsed = Sim.time - start;
        if (elapsed > 0.05 && elapsed < 0.05 + HIT_LENGTH) {
            for (LivingEntity target : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(last, root).inflate(HIT_RADIUS), target -> target != p && target.isAlive())) {
                if (!hit.add(target.getId())) continue;

                double speed = Actor.velocity.length();
                if (hit.size() == 1) Sounds.play("dropkickhit");
                PacketDistributor.sendToServer(new DropkickPayload(target.getId(), (float) speed));
                if (hit.size() == 1) {
                    Vec3 back = Actor.flat(p.getLookAngle()).normalize().scale(-(speed / 2 + RECOIL));
                    Actor.setVelocity(back.add(0, RECOIL_LIFT, 0));
                }
            }
        }

        last = root;

        if (!frozen && elapsed > LAND_CHECK) {
            frozen = true;
            AnimationList.DROPKICK.adjustSpeed(0);
        }

        if (elapsed > LAND_CHECK && p.onGround() || swing.active() || !AnimationList.DROPKICK.isPlaying() || elapsed >= DROPKICK_DURATION) {
            boolean playing = AnimationList.DROPKICK.isPlaying();
            AnimationList.DROPKICK.stop();
            if (playing && Actor.ground && !powerslide.active() && start != -1) {
                Actor.incMomentum(-LAND_SPEED_LOSS);
                Actor.setVelocity(Actor.velocity.scale(LAND_VELOCITY_KEPT));
            }

            start = -1;
        }
    }
}
