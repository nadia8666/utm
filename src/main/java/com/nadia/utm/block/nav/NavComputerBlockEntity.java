package com.nadia.utm.block.nav;

import com.nadia.utm.behavior.space.Travel;
import com.nadia.utm.registry.block.utmBlockEntities;
import com.nadia.utm.registry.planets.utmPlanets;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public class NavComputerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final Map<UUID, String> known = new LinkedHashMap<>();
    private final Set<UUID> connected = new HashSet<>();
    private final Set<String> hiddenLines = new HashSet<>();
    private String target = "";
    private long claimedAt = -1;
    private BlockPos primary;
    private boolean onShip = false;
    private int countdown = 0;
    private int altitude = 0;
    private int exitHeight = 0;

    public NavComputerBlockEntity(BlockPos pos, BlockState state) {
        super(utmBlockEntities.NAV_COMPUTER.get(), pos, state);
        primary = pos;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        if (claimedAt < 0) claimedAt = server.getGameTime();

        SubLevel ship = Sable.HELPER.getContaining(this);
        boolean scanning = server.getGameTime() % 5 == 0;
        if (scanning) scan(ship);
        if (!(ship instanceof ServerSubLevel root) || isSecondary()) {
            countdown = 0;
            return;
        }

        utmPlanets.Planet current = utmPlanets.of(server);
        utmPlanets.Planet destination = utmPlanets.get(target);
        boolean ready = current != null && destination != null && !destination.is(current)
                && root.logicalPose().position().y() > current.exitHeight();

        int previous = countdown;
        countdown = ready ? (countdown > 0 ? countdown - 1 : 200) : 0;
        if (previous == 1 && countdown == 0 && ready) {
            target = "";
            setChanged();
            server.getServer().execute(() -> Travel.depart(root, server, destination));
        }
        if (scanning || previous / 5 != countdown / 5) sendData();
    }

    private void scan(SubLevel ship) {
        onShip = ship != null;
        connected.clear();
        primary = worldPosition;
        if (ship == null) return;

        utmPlanets.Planet current = utmPlanets.of(level);
        altitude = (int) ship.logicalPose().position().y();
        exitHeight = current == null ? 0 : (int) current.exitHeight();

        List<NavComputerBlockEntity> computers = new ArrayList<>();
        Collection<SubLevel> chain = SubLevelHelper.getConnectedChain(ship);
        for (SubLevel member : chain) {
            connected.add(member.getUniqueId());
            for (PlotChunkHolder holder : member.getPlot().getLoadedChunks()) {
                for (BlockEntity be : holder.getChunk().getBlockEntities().values()) {
                    if (be instanceof NavComputerBlockEntity computer) computers.add(computer);
                }
            }
        }

        NavComputerBlockEntity main = computers.stream()
                .min(Comparator.<NavComputerBlockEntity>comparingLong(c -> c.claimedAt).thenComparingLong(c -> c.worldPosition.asLong()))
                .orElse(this);
        primary = main.worldPosition;
        if (isSecondary()) return;

        for (SubLevel member : chain) {
            UUID id = member.getUniqueId();
            if (computers.stream().anyMatch(c -> c != this && c.known.containsKey(id))) continue;

            String name = member.getName() != null ? member.getName() : id.toString().substring(0, 8);
            if (!name.equals(known.put(id, name))) setChanged();
        }
    }

    public void target(String identifier) {
        utmPlanets.Planet destination = utmPlanets.get(identifier);
        if (!identifier.isEmpty() && (destination == null || !destination.reachable() || isSecondary() || Objects.requireNonNull(level.getServer()).getLevel(destination.key()) == null))
            return;

        target = identifier;
        countdown = 0;
        setChanged();
        sendData();
    }

    public void toggleLine(String line) {
        if (!hiddenLines.remove(line)) hiddenLines.add(line);
        setChanged();
        sendData();
    }

    public boolean showsLine(String line) {
        return !hiddenLines.contains(line);
    }

    public void forget(UUID id) {
        if (connected.contains(id) || known.remove(id) == null) return;

        setChanged();
        sendData();
    }

    public boolean isSecondary() {
        return !primary.equals(worldPosition);
    }

    public BlockPos primaryPos() {
        return primary;
    }

    public boolean onShip() {
        return onShip;
    }

    public String targetPlanet() {
        return target;
    }

    public int countdownSeconds() {
        return (countdown + 20 - 1) / 20;
    }

    public Map<UUID, String> knownParts() {
        return known;
    }

    public boolean isConnected(UUID id) {
        return connected.contains(id);
    }

    public int warnings() {
        return (int) known.keySet().stream().filter(id -> !connected.contains(id)).count();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.@NotNull Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        CompoundTag parts = new CompoundTag();
        known.forEach((id, name) -> parts.putString(id.toString(), name));
        tag.put("Parts", parts);
        tag.putString("Target", target);
        tag.putString("Hidden", String.join(",", hiddenLines));
        tag.putLong("ClaimedAt", claimedAt);
        if (!clientPacket) return;

        CompoundTag live = new CompoundTag();
        connected.forEach(id -> live.putBoolean(id.toString(), true));
        tag.put("Connected", live);
        tag.put("Primary", NbtUtils.writeBlockPos(primary));
        tag.putBoolean("OnShip", onShip);
        tag.putInt("Countdown", countdown);
        tag.putInt("Altitude", altitude);
        tag.putInt("ExitHeight", exitHeight);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.@NotNull Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        known.clear();
        CompoundTag parts = tag.getCompound("Parts");
        parts.getAllKeys().forEach(id -> known.put(UUID.fromString(id), parts.getString(id)));
        target = tag.getString("Target");
        hiddenLines.clear();
        hiddenLines.addAll(Arrays.asList(tag.getString("Hidden").split(",")));
        claimedAt = tag.contains("ClaimedAt") ? tag.getLong("ClaimedAt") : -1;
        if (!clientPacket) return;

        connected.clear();
        tag.getCompound("Connected").getAllKeys().forEach(id -> connected.add(UUID.fromString(id)));
        NbtUtils.readBlockPos(tag, "Primary").ifPresent(pos -> primary = pos);
        onShip = tag.getBoolean("OnShip");
        countdown = tag.getInt("Countdown");
        altitude = tag.getInt("Altitude");
        exitHeight = tag.getInt("ExitHeight");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.utm.launch_contraption")));
        if (!onShip) {
            tooltip.add(Component.translatable("utm.nav.not_on_ship").withStyle(ChatFormatting.GRAY));
            return true;
        }

        if (showsLine("target"))
            tooltip.add(Component.translatable("utm.nav.target", target.isEmpty() ? "-" : target.toUpperCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY));
        if (showsLine("altitude"))
            tooltip.add(Component.translatable("utm.nav.altitude", altitude, exitHeight).withStyle(ChatFormatting.GRAY));
        if (countdown > 0 && showsLine("countdown"))
            tooltip.add(Component.translatable("utm.nav.countdown", countdownSeconds()).withStyle(ChatFormatting.GOLD));
        if (warnings() > 0 && showsLine("warnings"))
            tooltip.add(Component.translatable("utm.nav.warnings", warnings()).withStyle(ChatFormatting.YELLOW));
        return true;
    }
}