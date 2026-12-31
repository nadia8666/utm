package com.nadia.utm.behavior.parkour;

import com.nadia.utm.block.misc.aerowall.AerowallBlock;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.networking.payloads.ShatterPayload;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;

@ForceLoad(dist = Dist.CLIENT)
public final class Shatter {
    private record Broken(ClientLevel level, BlockState state, long restoreAt) {
    }

    private static final Map<BlockPos, Broken> BROKEN = new HashMap<>();

    public static boolean broken(BlockPos pos) {
        return BROKEN.containsKey(pos);
    }

    static void touch(LocalPlayer player) {
        boolean smashing = !Physics.grounded && Actor.momentum >= 4 || Dash.active;
        if (!smashing) return;

        AABB box = player.getBoundingBox().expandTowards(Actor.bodyVelocity.scale(Sim.TICK_DELTA * 3)).inflate(0.05);
        if (Physics.ship instanceof SubLevel subLevel && Sable.HELPER.getContaining(player.level(), player.position()) == null)
            box = Cast.transformBounds(box, Cast.pose(subLevel)::transformPositionInverse);

        AABB reach = box;
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = player.level().getBlockState(at);
            boolean breakable = state.getBlock() instanceof AerowallBlock || state.is(Tags.Blocks.GLASS_PANES);
            if (!breakable || broken(at) || state.getShape(player.level(), at).toAabbs().stream().noneMatch(part -> part.move(at).intersects(reach)))
                continue;

            BlockPos pos = at.immutable();
            shatter(pos);
            PacketDistributor.sendToServer(new ShatterPayload(pos));
        }
    }

    public static void shatter(BlockPos pos) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || broken(pos)) return;

        BlockState state = level.getBlockState(pos);
        boolean pane = state.is(Tags.Blocks.GLASS_PANES);
        if (!pane && !(state.getBlock() instanceof AerowallBlock)) return;

        BROKEN.put(pos, new Broken(level, state, level.getGameTime() + 600));
        level.addDestroyBlockEffect(pos, state);
        level.playLocalSound(pos, state.getBlock() instanceof AerowallBlock ? SoundEvents.SLIME_BLOCK_BREAK : SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1, 1, false);
        if (pane) level.setBlock(pos, state.getFluidState().createLegacyBlock(), 18);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        BROKEN.entrySet().removeIf(entry -> {
            Broken broken = entry.getValue();
            if (broken.level() != mc.level) return true;
            if (mc.level.getGameTime() < broken.restoreAt()) return false;
            if (mc.player != null && mc.player.getBoundingBox().intersects(new AABB(entry.getKey()))) return false;

            if (broken.state().is(Tags.Blocks.GLASS_PANES)) mc.level.setBlock(entry.getKey(), broken.state(), 18);
            return true;
        });
    }

    static {
        utmEventHost.register(ClientTickEvent.Post.class, Shatter::tick);
    }
}
