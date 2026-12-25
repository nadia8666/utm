package com.nadia.utm.server;

import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.registry.fluid.utmFluids;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

@ForceLoad
public class AntiwaterInstability {
    public static final int INTERVAL = 20;

    static {
        utmEventHost.register(PlayerTickEvent.Post.class, event -> {
            if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % INTERVAL != 0) return;

            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("sophisticatedbackpacks"))
                    continue;

                IFluidHandler handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
                if (handler != null) roll(player.level(), handler, false, player.getX(), player.getY(), player.getZ());
            }
        });
    }

    public static void roll(Level level, IFluidHandler handler, boolean large, double x, double y, double z) {
        int antiwater = 0;
        int water = 0;
        int coolant = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack stack = handler.getFluidInTank(tank);
            if (stack.is(utmFluids.ANTIWATER)) antiwater += stack.getAmount();
            else if (stack.is(Fluids.WATER)) water += stack.getAmount();
            else if (stack.is(utmFluids.MUNDANEWATER)) coolant += stack.getAmount();
        }
        if (antiwater == 0) return;

        double coolantAlpha = Math.clamp(coolant / antiwater, 0, 1);
        boolean wet = water > 0;
        boolean chaos = coolantAlpha > 0 && wet;
        int chance = Mth.floor(100 * (large ? 10 : 1) * (49 * coolantAlpha + 1) * (wet ? 0.25 : 1) * (chaos ? 0.01 : 1));
        if (level.getRandom().nextIntBetweenInclusive(1, Math.max(chance, 1)) != 1) return;

        level.explode(null, x, y, z, 10F + antiwater / 1000F, true, Level.ExplosionInteraction.BLOCK);
    }
}
