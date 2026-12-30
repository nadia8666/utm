package com.nadia.utm.behavior.space;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.registry.planets.utmPlanets;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

@ForceLoad
public final class CrewReturn { // more sable crash prevention
    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    static {
        utmEventHost.register(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) remember(player);
        });
        utmEventHost.register(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) recall(player);
        });
        utmEventHost.register(ServerTickEvent.Post.class, event -> board(event.getServer()));
    }

    static void departed(ServerSubLevel ship, ServerLevel destination) {
        Pose3d pose = ship.logicalPose();
        CompoundTag record = new CompoundTag();
        record.putString("Dimension", destination.dimension().location().toString());
        put(record, "Position", pose.position().x(), pose.position().y(), pose.position().z());
        put(record, "Pivot", pose.rotationPoint().x(), pose.rotationPoint().y(), pose.rotationPoint().z());
        put(record, "Turn", pose.orientation().x(), pose.orientation().y(), pose.orientation().z(), pose.orientation().w());

        Departures departures = departures(destination.getServer());
        departures.records.put(ship.getUniqueId().toString(), record);
        departures.setDirty();
    }

    private static void remember(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        WAITING.remove(player.getUUID());
        if (!(Sable.HELPER.getTrackingOrVehicleSubLevel(player) instanceof ServerSubLevel ship)) {
            data.remove("utm_ship");
            return;
        }

        Vec3 spot = ship.getPlot().contains(player.position()) ? player.position() : ship.logicalPose().transformPositionInverse(player.position());
        data.putString("utm_ship", ship.getUniqueId().toString());
        put(data, "utm_spot", spot.x, spot.y, spot.z);
    }

    private static void recall(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains("utm_ship")) return;

        CompoundTag record = departures(player.server).records.get(data.getString("utm_ship"));
        if (record == null) return;

        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(record.getString("Dimension")));
        ServerLevel level = player.server.getLevel(dimension);
        if (level == null || level == player.level()) return;

        utmPlanets.Planet planet = utmPlanets.of(level);
        if (planet != null) HomePlanet.set(player, planet);

        Pose3d pose = new Pose3d(vector(record, "Position"),
                new Quaterniond(record.getDouble("Turn0"), record.getDouble("Turn1"), record.getDouble("Turn2"), record.getDouble("Turn3")),
                vector(record, "Pivot"), new Vector3d(1, 1, 1));
        Vector3d spot = vector(data, "utm_spot");
        Vec3 at = pose.transformPosition(new Vec3(spot.x, spot.y, spot.z));
        player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), player.getXRot());
        WAITING.put(player.getUUID(), 200);
    }

    private static void board(MinecraftServer server) {
        for (Iterator<Map.Entry<UUID, Integer>> iterator = WAITING.entrySet().iterator(); iterator.hasNext(); ) {
            Map.Entry<UUID, Integer> entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                iterator.remove();
                continue;
            }

            ServerLevel level = player.serverLevel();
            CompoundTag data = player.getPersistentData();
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            SubLevel ship = container == null ? null : container.getSubLevel(UUID.fromString(data.getString("utm_ship")));
            entry.setValue(entry.getValue() - 1);

            if (ship != null) {
                Vector3d spot = vector(data, "utm_spot");
                Vec3 at = ship.logicalPose().transformPosition(new Vec3(spot.x, spot.y, spot.z));
                for (int lift = 0; lift < 4 && !level.noCollision(player, player.getBoundingBox().move(at.subtract(player.position()))); lift++)
                    at = at.add(0, 1, 0);

                player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), player.getXRot());
                player.resetFallDistance();
                iterator.remove();
            } else if (entry.getValue() <= 0) {
                BlockPos column = player.blockPosition();
                int ground = Travel.getSurface(level, column.getX(), column.getZ());
                if (ground != -13579)
                    player.teleportTo(level, player.getX(), ground, player.getZ(), player.getYRot(), player.getXRot());
                player.resetFallDistance();
                iterator.remove();
            } else {
                player.setDeltaMovement(Vec3.ZERO);
                player.resetFallDistance();
            }
        }
    }

    private static void put(CompoundTag tag, String key, double... values) {
        for (int i = 0; i < values.length; i++) tag.putDouble(key + i, values[i]);
    }

    private static Vector3d vector(CompoundTag tag, String key) {
        return new Vector3d(tag.getDouble(key + 0), tag.getDouble(key + 1), tag.getDouble(key + 2));
    }

    private static Departures departures(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Departures::new, Departures::load), "utm_departures");
    }

    private static class Departures extends SavedData {
        private final Map<String, CompoundTag> records = new HashMap<>();

        private static Departures load(CompoundTag tag, HolderLookup.Provider registries) {
            Departures departures = new Departures();
            tag.getAllKeys().forEach(key -> departures.records.put(key, tag.getCompound(key)));
            return departures;
        }

        @Override
        public @NotNull CompoundTag save(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
            records.forEach(tag::put);
            return tag;
        }
    }
}