package com.nadia.utm.behavior.space;

import com.nadia.utm.registry.attachment.utmAttachments;
import com.nadia.utm.registry.planets.utmPlanets;
import com.nadia.utm.util.AdvancementUtil;
import com.nadia.utm.utm;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;

public final class HomePlanet {
    public static utmPlanets.Planet of(ServerPlayer player) {
        utmPlanets.Planet home = utmPlanets.get(player.getData(utmAttachments.REGISTERED_PLANET));
        return home != null && home.reachable() ? home : utmPlanets.EARTH;
    }

    public static void set(ServerPlayer player, utmPlanets.Planet planet) {
        player.setData(utmAttachments.REGISTERED_PLANET, planet.IDENTIFIER());
        if (planet.is(utmPlanets.EARTH) && !utmPlanets.isEarth(player.getRespawnDimension()))
            player.setRespawnPosition(Level.OVERWORLD, null, 0, false, false);
    }

    static void enforce(ServerPlayer player) {
        utmPlanets.Planet current = utmPlanets.of(player.level());
        utmPlanets.Planet home = of(player);

        if (current != null && current.is(home)) {
            if (!home.is(utmPlanets.EARTH) && !player.getRespawnDimension().equals(home.KEY()))
                player.setRespawnPosition(home.KEY(), surface(player.serverLevel(), player.blockPosition()), player.getYRot(), true, false);
            if (home.is(utmPlanets.AG23)) AdvancementUtil.AwardAdvancement(player, utm.key("2313ag/suffocate"));
        } else if (current != null && current.reachable() && !current.is(utmPlanets.EARTH)) {
            set(player, current);
        } else if (!home.is(utmPlanets.EARTH) && player.server.getLevel(home.KEY()) instanceof ServerLevel target) {
            BlockPos landing = surface(target, player.blockPosition());
            player.changeDimension(new DimensionTransition(target, player.position().with(net.minecraft.core.Direction.Axis.Y, landing.getY()),
                    player.getDeltaMovement(), player.getYRot(), player.getXRot(), entity -> {
            }));
        }
    }

    private static BlockPos surface(ServerLevel level, BlockPos column) {
        int y = Positioning.getSurface(level, column.getX(), column.getZ());
        if (y != -13579) return column.atY(y);

        level.setBlock(column.atY(-64), Blocks.COBBLESTONE.defaultBlockState(), 3);
        return column.atY(-63);
    }
}