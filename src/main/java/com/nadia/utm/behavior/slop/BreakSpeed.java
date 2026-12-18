package com.nadia.utm.behavior.slop;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@ForceLoad
public final class BreakSpeed {
    static {
        utmEventHost.register(PlayerEvent.BreakSpeed.class, event -> event.setNewSpeed(event.getNewSpeed() * 1.4f));
    }
}
