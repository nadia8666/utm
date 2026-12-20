package com.nadia.utm.registry.particle;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.particle.ColorParticle;
import com.nadia.utm.particle.GenericParticleProvider;
import com.nadia.utm.particle.RedSweepParticle;
import com.nadia.utm.particle.pkfrbParticle;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

import static com.nadia.utm.registry.particle.utmParticleTypes.*;

@SuppressWarnings("unused")
@ForceLoad(dist = Dist.CLIENT)
public class utmParticleProviders {
    static {
        utmEventHost.register(RegisterParticleProvidersEvent.class, event -> {
            COLOR_PARTICLES.forEach((name, particle) -> event.registerSpriteSet(particle.get(), sprites -> new GenericParticleProvider<>(sprites, ColorParticle::new)));
            event.registerSpriteSet(RED_SWEEP.get(), sprites -> new GenericParticleProvider<>(sprites, RedSweepParticle::new));
            event.registerSpriteSet(PKFIREBEGIN.get(), sprites -> new GenericParticleProvider<>(sprites, pkfrbParticle::new)); // im lazy
        });
    }
}
