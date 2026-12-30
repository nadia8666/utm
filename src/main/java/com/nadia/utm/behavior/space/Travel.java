package com.nadia.utm.behavior.space;

import com.nadia.utm.registry.planets.utmPlanets;
import com.nadia.utm.util.SableUtil;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public final class Travel {
    public static void depart(ServerSubLevel ship, ServerLevel origin, utmPlanets.Planet destination) {
        ServerLevel target = origin.getServer().getLevel(destination.key());
        if (target == null || ship.isRemoved()) return;

        Collection<SubLevel> chain = SubLevelHelper.getConnectedChain(ship);
        for (ServerPlayer player : origin.players()) {
            if (chain.contains(Sable.HELPER.getTrackingOrVehicleSubLevel(player)))
                HomePlanet.set(player, destination);
        }
        List<UUID> moving = chain.stream().map(SubLevel::getUniqueId).toList();
        SableUtil.DimensionController.changeDimension(ship, origin, target, destination.exitHeight());

        ServerSubLevelContainer arrived = SubLevelContainer.getContainer(target);
        if (arrived == null) return;
        for (UUID id : moving) {
            if (arrived.getSubLevel(id) instanceof ServerSubLevel landed) CrewReturn.departed(landed, target);
        }
    }

    public static int getSurface(ServerLevel level, int x, int z) {
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, maxY, z);

        while (pos.getY() > minY) {
            if (!level.getBlockState(pos).isAir()) {
                return pos.above().getY();
            }
            pos.move(0, -1, 0);
        }

        return -13579;
    }
}