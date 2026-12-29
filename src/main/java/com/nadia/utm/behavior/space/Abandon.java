package com.nadia.utm.behavior.space;

import com.nadia.utm.networking.payloads.AbandonPromptPayload;
import com.nadia.utm.registry.planets.utmPlanets;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.api.CuriosApi;

public final class Abandon {
    public static void prompt(ServerPlayer player) {
        if (HomePlanet.of(player).is(utmPlanets.EARTH)) {
            player.sendSystemMessage(Component.translatable("utm.abandon.on_earth"));
            return;
        }

        PacketDistributor.sendToPlayer(player, new AbandonPromptPayload());
    }

    public static void confirm(ServerPlayer player) {
        if (HomePlanet.of(player).is(utmPlanets.EARTH)) return;

        player.closeContainer();
        player.stopRiding();
        player.getInventory().clearContent();
        CuriosApi.getCuriosInventory(player).ifPresent(curios -> curios.getCurios().values().forEach(slots -> {
            for (int slot = 0; slot < slots.getStacks().getSlots(); slot++) {
                slots.getStacks().setStackInSlot(slot, ItemStack.EMPTY);
                slots.getCosmeticStacks().setStackInSlot(slot, ItemStack.EMPTY);
            }
        }));
        player.setExperienceLevels(0);
        player.setExperiencePoints(0);

        ServerLevel earth = player.server.overworld();
        BlockPos spawn = earth.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, earth.getSharedSpawnPos());
        HomePlanet.set(player, utmPlanets.EARTH);
        player.teleportTo(earth, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, earth.getSharedSpawnAngle(), 0);
    }
}