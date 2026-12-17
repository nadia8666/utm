package com.nadia.utm.behavior.parkour.gear;

import com.nadia.utm.behavior.parkour.FixedSim;
import com.nadia.utm.registry.data.utmDataComponents;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.HashSet;
import java.util.Set;

@SuppressWarnings("StaticInitializerReferencesSubClass")
public class Gear {
    public enum Slot {GEAR, UTILITY}

    public static Gear GRAPPLER;
    public static Gear BOUNCE;
    public static Gear LANTERN;
    public static Gear[] ALL;
    private static final Set<Gear> EQUIPPED = new HashSet<>();

    public int maxLevel;
    public int[] maxAmmo;
    public int level = 0;
    public int ammo;

    public Item item;
    public Slot slot = Slot.GEAR;

    public Gear(int maxLevel, int[] maxAmmo) {
        this.maxLevel = maxLevel;
        this.maxAmmo = maxAmmo;
        ammo = maxAmmo[level];
    }

    public Gear(int maxLevel, int[] maxAmmo, Slot slot) {
        this(maxLevel, maxAmmo);
        this.slot = slot;
    }

    public boolean canActivate() {
        return ammo > maxAmmo[level];
    }

    public boolean decrementAmmo() {
        if (ammo > 0) {
            ammo--;
            return true;
        }

        return false;
    }

    public boolean activate() {
        if (canActivate()) {
            decrementAmmo();
            return true;
        }

        return false;
    }

    public void step(LocalPlayer bound, double delta) {

    }

    public void updateLevel(ItemStack stack) {
        int level = stack.getOrDefault(utmDataComponents.GEAR_LEVEL, 0);
        if (level != this.level) {
            this.level = level;
            this.refillAmmo();
        }
    }

    public static void step(LocalPlayer bound) {
        double delta = FixedSim.TICK_DELTA;
        EQUIPPED.clear();

        CuriosApi.getCuriosInventory(bound).ifPresent(inventory -> {
            for (Gear gear : ALL)
                inventory.findFirstCurio(gear.item).ifPresent(slot -> {
                    gear.updateLevel(slot.stack());

                    EQUIPPED.add(gear);
                });
        });

        for (Gear gear : ALL)
            gear.step(bound, delta);
    }

    public void refillAmmo() {
        this.ammo = this.maxAmmo[this.level];
    }

    public boolean isEquipped() {
        return EQUIPPED.contains(this);
    }

    public static void refillAllAmmo() {
        for (Gear gear : ALL)
            gear.refillAmmo();
    }

    static {
        GRAPPLER = new Grappler();
        BOUNCE = new BounceRail();
        LANTERN = new Lantern();

        ALL = new Gear[]{GRAPPLER, BOUNCE, LANTERN};
    }
}
