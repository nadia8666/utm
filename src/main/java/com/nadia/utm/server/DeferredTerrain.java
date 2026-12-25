package com.nadia.utm.server;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.LongPredicate;

@ForceLoad
public class DeferredTerrain {
    private static final double HEIGHT = 500;
    private static final long RELOAD_TIMEOUT = 200;
    private static final long FRESH = 0;
    private static final long STUCK = -1;

    private static final Map<ServerLevel, Long2LongMap> HOLLOW = new WeakHashMap<>();

    static {
        utmEventHost.register(LevelTickEvent.Post.class, event -> {
            if (event.getLevel() instanceof ServerLevel level && HOLLOW.containsKey(level))
                level.players().forEach(level.getChunkSource()::move);
        });
    }

    public static boolean defer(ServerLevel level, ChunkPos pos) {
        List<ServerPlayer> players = level.players().stream().filter(player -> near(level, player, pos)).toList();
        boolean deferred = !players.isEmpty() && players.stream().allMatch(player -> player.getY() > HEIGHT);

        var hollow = HOLLOW.computeIfAbsent(level, key -> new Long2LongOpenHashMap());
        if (deferred) hollow.put(pos.toLong(), FRESH);
        else hollow.remove(pos.toLong());
        return deferred;
    }

    public static boolean hollow(ServerLevel level, ChunkPos pos) {
        var hollow = HOLLOW.get(level);
        return hollow != null && hollow.containsKey(pos.toLong());
    }

    public static boolean reloading(ServerLevel level, ServerPlayer viewer, LongPredicate loaded) {
        var hollow = HOLLOW.get(level);
        if (hollow == null) return false;

        boolean reloading = false;
        long now = level.getGameTime();
        var entries = hollow.long2LongEntrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            if (!loaded.test(entry.getLongKey())) {
                entries.remove();
                continue;
            }

            ChunkPos pos = new ChunkPos(entry.getLongKey());
            long since = entry.getLongValue();
            if (since == STUCK || !near(level, viewer, pos)) continue;
            if (level.players().stream().noneMatch(player -> player.getY() <= HEIGHT && near(level, player, pos)))
                continue;

            if (since == FRESH) {
                since = now;
                entry.setValue(since);
                send(level, pos, false);
            }

            if (now - since < RELOAD_TIMEOUT) reloading = true;
            else {
                entry.setValue(STUCK);
                send(level, pos, true);
            }
        }
        return reloading;
    }

    private static boolean near(ServerLevel level, ServerPlayer player, ChunkPos pos) {
        return player.chunkPosition().getChessboardDistance(pos) <= level.getServer().getPlayerList().getViewDistance() + 1;
    }

    private static void send(ServerLevel level, ChunkPos pos, boolean load) {
        var source = level.getChunkSource();
        var chunk = source.getChunkNow(pos.x, pos.z);
        if (load && chunk == null) return;

        var packet = load
                ? new ClientboundLevelChunkWithLightPacket(chunk, source.getLightEngine(), null, null)
                : new ClientboundForgetLevelChunkPacket(pos);
        source.chunkMap.getPlayers(pos, false).forEach(player -> player.connection.send(packet));
    }
}
