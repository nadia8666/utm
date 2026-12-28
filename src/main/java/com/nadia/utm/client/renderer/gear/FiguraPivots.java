package com.nadia.utm.client.renderer.gear;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import dev.eriksonn.aeronautics.content.items.AviatorsGogglesItem;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.math.vector.FiguraVec3;
import org.figuramc.figura.model.FiguraModelPart;
import org.joml.Matrix4f;

import java.util.UUID;

public final class FiguraPivots {
    public static final String BACKTANK = "backtank_gear_pivot";
    public static final String BACKPACK = "backpack_gear_pivot";
    public static final String GOGGLES = "goggles_gear_pivot";
    private static final double PIXELS = 16;
    private static final double MODEL_ORIGIN_HEIGHT = 1.5;

    public static boolean isGoggles(ItemStack stack) {
        return stack.getItem() instanceof GogglesItem || stack.getItem() instanceof AviatorsGogglesItem;
    }

    public static void anchor(Entity entity, String name, ModelPart limb, PoseStack pose) {
        Matrix4f pivot = entity instanceof Player ? find(entity.getUUID(), name) : null;
        if (pivot == null) limb.translateAndRotate(pose);
        else pose.mulPose(pivot);
    }

    public static void at(Entity entity, String name, ModelPart limb, PoseStack pose, Runnable render) {
        Matrix4f pivot = entity instanceof Player ? find(entity.getUUID(), name) : null;
        if (pivot == null) {
            render.run();
            return;
        }

        PartPose saved = limb.storePose();
        limb.loadPose(PartPose.ZERO);
        pose.pushPose();
        pose.mulPose(pivot);
        render.run();
        pose.popPose();
        limb.loadPose(saved);
    }

    static Matrix4f find(UUID player, String name) {
        Avatar avatar = AvatarManager.getAvatarForPlayer(player);
        if (avatar == null || avatar.renderer == null) return null;

        FiguraModelPart part = search(avatar.renderer.root, name);
        if (part == null) return null;

        FiguraVec3 pivot = part.customization.getPivot().add(part.customization.getOffsetPivot());
        Vec3 origin = toLayer(part, pivot.x, pivot.y, pivot.z);
        Vec3 x = toLayer(part, pivot.x - PIXELS, pivot.y, pivot.z).subtract(origin);
        Vec3 y = toLayer(part, pivot.x, pivot.y - PIXELS, pivot.z).subtract(origin);
        Vec3 z = toLayer(part, pivot.x, pivot.y, pivot.z + PIXELS).subtract(origin);

        return new Matrix4f(
                (float) x.x, (float) x.y, (float) x.z, 0,
                (float) y.x, (float) y.y, (float) y.z, 0,
                (float) z.x, (float) z.y, (float) z.z, 0,
                (float) origin.x, (float) origin.y, (float) origin.z, 1);
    }

    private static Vec3 toLayer(FiguraModelPart part, double x, double y, double z) {
        FiguraVec3 point = FiguraVec3.of(x, y, z);
        for (FiguraModelPart node = part; node != null; node = node.parent)
            point = node.customization.positionMatrix.apply(point.x, point.y, point.z);

        return new Vec3(-point.x / PIXELS, MODEL_ORIGIN_HEIGHT - point.y / PIXELS, point.z / PIXELS);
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