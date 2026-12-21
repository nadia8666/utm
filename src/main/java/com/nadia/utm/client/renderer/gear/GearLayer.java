package com.nadia.utm.client.renderer.gear;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nadia.utm.behavior.parkour.gear.Gear;
import com.nadia.utm.behavior.parkour.gear.GearModel;
import com.nadia.utm.client.animation.FirstPersonBody;
import com.nadia.utm.client.renderer.utmRenderTypes;
import com.nadia.utm.client.renderer.utmShaders;
import com.nadia.utm.config.utmClientConfig;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.registry.model.PartialEntityModelRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.function.Consumer;

import static com.nadia.utm.client.renderer.glint.utmGlintContainer.*;

@SuppressWarnings("deprecation")
@ForceLoad(dist = Dist.CLIENT)
public class GearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public GearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    public static ItemStack stack(Player player, Gear gear) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inventory -> inventory.findFirstCurio(gear.item()))
                .map(SlotResult::stack)
                .orElse(ItemStack.EMPTY);
    }

    private static ItemStack visibleStack(Player player, Gear gear) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inventory -> inventory.findFirstCurio(gear.item()))
                .filter(slotResult -> slotResult.slotContext().visible())
                .map(SlotResult::stack)
                .orElse(ItemStack.EMPTY);
    }

    @Override
    public void render(@NotNull PoseStack ms, @NotNull MultiBufferSource buffer, int light, @NotNull AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (player.isInvisible()) return;

        boolean firstPerson = FirstPersonBody.rendering && player == Minecraft.getInstance().player;
        Matrix4f entry = new Matrix4f(ms.last().pose());
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0);

        for (Gear gear : Gear.ALL) {
            ItemStack stack = visibleStack(player, gear);
            if (stack.isEmpty()) continue;

            for (GearModel.PartBase part : gear.model.parts()) {
                if (firstPerson && hiddenInFirstPerson(part.limb())) continue;

                Matrix4f pivot = pivot(player, part);
                ModelPart limb = limb(part.limb());
                if (pivot == null && !limb.visible) continue;

                PoseStack pose = ms;
                if (pivot != null) {
                    pose = new PoseStack();
                    pose.mulPose(pivot);
                }

                pose.pushPose();
                if (pivot == null) {
                    limb.translateAndRotate(pose);
                    pose.translate(part.offset().x / 16, part.offset().y / 16, part.offset().z / 16);
                    pose.mulPose(Axis.ZP.rotationDegrees(180));
                }
                pose.mulPose(Axis.XP.rotationDegrees((float) part.rotation().x));
                pose.mulPose(Axis.YP.rotationDegrees((float) part.rotation().y));
                pose.mulPose(Axis.ZP.rotationDegrees((float) part.rotation().z));
                pose.translate(-0.5, -0.5, -0.5);
                PoseStack drawPose = pose;
                Consumer<RenderType> emit = (part.wiggles() && utmClientConfig.wiggleEnabled())
                        ? AntennaeSkin.prepare(player, entry, new Matrix4f(entry).invert().mul(drawPose.last().pose()), partialTick, buffer, light, overlay)
                        : type -> PartialEntityModelRenderer.render(drawPose, part.model().get(), type, buffer, light, overlay);
                draw(stack, buffer, emit);
                if (part.tip() != null) {
                    Vector3f tip = pose.last().pose().transformPosition((float) part.tip().x, (float) part.tip().y, (float) part.tip().z, new Vector3f());
                    GrappleRopes.captureTip(player.getUUID(), new Vec3(tip.x, tip.y, tip.z));
                }
                pose.popPose();
            }
        }
    }

    private static boolean hiddenInFirstPerson(GearModel.Limb limb) {
        return switch (limb) {
            case HEAD, BODY -> true;
            case LEFT_LEG, RIGHT_LEG -> FirstPersonBody.hideLegs;
            default -> false;
        };
    }

    private ModelPart limb(GearModel.Limb limb) {
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        return switch (limb) {
            case HEAD -> model.head;
            case BODY -> model.body;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_LEG -> model.leftLeg;
            case RIGHT_LEG -> model.rightLeg;
        };
    }

    private static Matrix4f pivot(AbstractClientPlayer player, GearModel.PartBase part) {
        if (!ModList.get().isLoaded("figura")) return null;

        String path = part.model().modelLocation().getPath();
        String name = path.substring(path.lastIndexOf('/') + 1) + "_gear_pivot";
        return FiguraPivots.find(player.getUUID(), name, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
    }

    private static void draw(ItemStack stack, MultiBufferSource buffer, Consumer<RenderType> emit) {
        emit.accept(RenderType.itemEntityTranslucentCull(TextureAtlas.LOCATION_BLOCKS));

        if (!stack.hasFoil() || !(buffer instanceof MultiBufferSource.BufferSource source)) return;

        boolean changed = GLINT_COLOR.passUpdate(stack, source, false);
        changed = GLINT_LOCATION.passUpdate(stack, source, changed);
        changed = GLINT_SPEED.passUpdate(stack, source, changed);
        changed = GLINT_SCALE.passUpdate(stack, source, changed);
        changed = GLINT_ADDITIVE.passUpdate(stack, source, changed);

        if (changed) {
            int color = GLINT_COLOR.THREAD.get();
            setGlintColor(color != -1 ? color : DEFAULT_COLOR, GLINT_ADDITIVE.THREAD.get() ? utmShaders.GLINT_ADDITIVE : utmShaders.GLINT_OVERLAY);
            source.endBatch(utmRenderTypes.ADDITIVE_GLINT_ITEM.get());
            source.endBatch(utmRenderTypes.OVERLAY_GLINT_ITEM.get());
        }

        emit.accept(GLINT_ADDITIVE.THREAD.get() ? utmRenderTypes.ADDITIVE_GLINT_ITEM.get() : utmRenderTypes.OVERLAY_GLINT_ITEM.get());
    }

    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new GearLayer(renderer));
    }

    static {
        utmEventHost.register(EntityRenderersEvent.AddLayers.class, GearLayer::addLayers);
    }
}
