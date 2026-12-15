package com.nadia.utm.behavior.parkour;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.List;

public final class PlacedBoxes { // what if we made sbale utilo but.. in prkour
    public static List<AABB> of(Level level, BlockPos pos, BlockState state, Player player) {
        SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        return state.getCollisionShape(level, pos, CollisionContext.of(player)).toAabbs().stream()
                .map(local -> subLevel == null ? local.move(pos) : toWorld(subLevel, local.move(pos)))
                .toList();
    }

    private static AABB toWorld(SubLevel subLevel, AABB box) {
        AABB bounds = null;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 point = subLevel.logicalPose().transformPosition(new Vec3(
                    (corner & 1) == 0 ? box.minX : box.maxX,
                    (corner & 2) == 0 ? box.minY : box.maxY,
                    (corner & 4) == 0 ? box.minZ : box.maxZ));
            AABB dot = new AABB(point, point);
            bounds = bounds == null ? dot : bounds.minmax(dot);
        }
        return bounds;
    }
}
