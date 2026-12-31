package com.nadia.utm.behavior.parkour;

import com.nadia.utm.networking.payloads.StanceHeightPayload;
import com.nadia.utm.registry.attribute.utmAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.nadia.utm.behavior.parkour.States.powerslide;
import static com.nadia.utm.behavior.parkour.States.swim;

public final class Stance {
    public enum Kind {NONE, CROUCH, CRAWL, SWIM}

    public static final double CROUCH_HEIGHT = 1.5;
    public static final double LOW_HEIGHT = 0.6;
    private static final double LOW_HEIGHT_MARGIN = 0.15;

    private static double sent = 0;
    private static boolean sentProne = false;

    public static double height() {
        if (powerslide.active()) return 0;
        if (Crouch.crawling || swim.active() || Climb.low) return LOW_HEIGHT;
        return Crouch.active ? CROUCH_HEIGHT : 0;
    }

    public static Kind kind(AbstractClientPlayer player) {
        if (player == Minecraft.getInstance().player) {
            if (swim.active()) return Kind.SWIM;
            if (Crouch.crawling) return Kind.CRAWL;
            return Crouch.active ? Kind.CROUCH : Kind.NONE;
        }

        AttributeInstance height = player.getAttribute(utmAttributes.CHARACTER_HEIGHT);

        if (height == null || !height.hasModifier(StanceHeightPayload.MODIFIER)) return Kind.NONE;
        if (player.getBbHeight() > LOW_HEIGHT + LOW_HEIGHT_MARGIN) return Kind.CROUCH;

        return player.getEyeInFluidType().isAir() ? Kind.CRAWL : Kind.SWIM;
    }

    public static void update(LocalPlayer player) {
        double height = height();
        boolean prone = swim.active() || Climb.wet;
        if (height == sent && prone == sentProne) return;

        sent = height;
        sentProne = prone;
        player.refreshDimensions();
        PacketDistributor.sendToServer(new StanceHeightPayload((float) height));
    }
}
