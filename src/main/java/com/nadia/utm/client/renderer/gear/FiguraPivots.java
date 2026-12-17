package com.nadia.utm.client.renderer.gear;

import net.minecraft.world.phys.Vec3;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.math.matrix.FiguraMat4;
import org.figuramc.figura.math.vector.FiguraVec3;
import org.figuramc.figura.model.FiguraModelPart;
import org.joml.Matrix4f;

import java.util.UUID;

final class FiguraPivots { // TODO: test this lol
    static Matrix4f find(UUID player, String name, Vec3 camera) {
        Avatar avatar = AvatarManager.getAvatarForPlayer(player);
        if (avatar == null || avatar.renderer == null) return null;

        FiguraModelPart part = search(avatar.renderer.root, name);
        if (part == null) return null;

        FiguraMat4 world = part.savedPartToWorldMat;
        FiguraVec3 origin = world.apply(0.0, 0.0, 0.0);
        FiguraVec3 x = world.apply(16.0, 0.0, 0.0).subtract(origin);
        FiguraVec3 y = world.apply(0.0, 16.0, 0.0).subtract(origin);
        FiguraVec3 z = world.apply(0.0, 0.0, 16.0).subtract(origin);

        return new Matrix4f(
                (float) x.x, (float) x.y, (float) x.z, 0,
                (float) y.x, (float) y.y, (float) y.z, 0,
                (float) z.x, (float) z.y, (float) z.z, 0,
                (float) (origin.x - camera.x), (float) (origin.y - camera.y), (float) (origin.z - camera.z), 1);
    }

    private static FiguraModelPart search(FiguraModelPart part, String name) {
        if (part == null || name.equals(part.name)) return part;

        for (FiguraModelPart child : part.children) {
            FiguraModelPart found = search(child, name);
            if (found != null) return found;
        }
        return null;
    }
}
