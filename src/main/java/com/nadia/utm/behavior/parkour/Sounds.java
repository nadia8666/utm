package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.config.utmServerConfig;
import com.nadia.utm.networking.payloads.ParkourSoundPayload;
import com.nadia.utm.registry.sound.ParkourSound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class Sounds {
    private static final float VOLUME_SCALE = 0.25f;

    private record Delayed(double at, Runnable run) {
    }

    private static final List<Delayed> DELAYED = new ArrayList<>();
    private static Wind slowWind = null;
    private static Wind fastWind = null;

    static {
        AnimationList.LAND4S.onMarker("HandEvent", () -> play("cloth", 1, vary(1, 0.1)));
        AnimationList.LAND4S.onMarker("Cloth", () -> play("cloth", 0.5f, vary(1, 0.1)));
    }

    public static float vary(double base, double spread) {
        return (float) (base + ThreadLocalRandom.current().nextDouble(-spread, spread));
    }

    public static void play(String name) {
        ParkourSound sound = ParkourSound.ALL.get(name);
        play(name, sound.volume(), sound.speed());
    }

    public static void play(String name, float volume, float speed) {
        ParkourSound sound = ParkourSound.ALL.get(name);
        float gain = Math.clamp(volume / sound.volume() * VOLUME_SCALE, 0f, 1f);
        float pitch = Math.clamp(speed / sound.speed(), 0.5f, 2f);

        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound.event().getId(), SoundSource.PLAYERS,
                gain, pitch, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
        PacketDistributor.sendToServer(new ParkourSoundPayload(name, gain, pitch));
    }

    public static void cloth(double delay, float volume) {
        DELAYED.add(new Delayed(Sim.time + delay, () -> play("cloth", volume, vary(1, 0.1))));
    }

    public static void jump(double verticalVelocity) {
        play("jump", 0.7f, (float) (0.8 + Actor.clamp(verticalVelocity / Actor.SCALE / 40, 0, 0.2)));
        cloth(0.05, 0.75f);
    }

    public static void reset() {
        DELAYED.clear();
    }

    public static void step(LocalPlayer p) {
        for (int i = DELAYED.size() - 1; i >= 0; i--) {
            if (Sim.time < DELAYED.get(i).at()) continue;
            DELAYED.remove(i).run().run();
        }

        if (slowWind == null || slowWind.isStopped() || slowWind.owner != p) slowWind = wind(p, "slow_wind", 12, 65, 2);
        if (fastWind == null || fastWind.isStopped() || fastWind.owner != p)
            fastWind = wind(p, "fast_wind", 75, 200, 4);
    }

    private static Wind wind(LocalPlayer p, String name, double min, double max, double topSpeed) {
        Wind wind = new Wind(p, ParkourSound.ALL.get(name), min, max, topSpeed);
        Minecraft.getInstance().getSoundManager().play(wind);
        return wind;
    }

    private static final class Wind extends AbstractTickableSoundInstance {
        private final LocalPlayer owner;
        private final double min;
        private final double max;
        private final double topSpeed;
        private final float baked;
        private double rate = 1;

        private Wind(LocalPlayer owner, ParkourSound sound, double min, double max, double topSpeed) {
            super(sound.event().get(), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.owner = owner;
            this.min = min;
            this.max = max;
            this.topSpeed = topSpeed;
            this.baked = sound.speed();
            looping = true;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            volume = 0;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (owner != Actor.bound || owner.isRemoved() || !utmServerConfig.parkourEnabled()) {
                stop();
                return;
            }

            double speed = owner.isPassenger() ? 0 : Actor.velocity.length() / Actor.SCALE;
            double alpha = Actor.alphaFromRange(speed, min, max, 0, 1) / 4 * VOLUME_SCALE;
            volume += (float) ((alpha - volume) * 0.2);
            rate += (0.5 + alpha * (topSpeed - 0.5) - rate) * 0.2;
            pitch = (float) Math.clamp(rate / baked, 0.5, 2);
        }
    }
}
