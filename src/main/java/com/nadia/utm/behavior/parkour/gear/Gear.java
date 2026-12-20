package com.nadia.utm.behavior.parkour.gear;

import com.nadia.utm.behavior.parkour.Actor;
import com.nadia.utm.behavior.parkour.Physics;
import com.nadia.utm.behavior.parkour.Sim;
import com.nadia.utm.behavior.parkour.gear.bounce.BounceRail;
import com.nadia.utm.behavior.parkour.gear.grappler.Grappler;
import com.nadia.utm.behavior.parkour.gear.lantern.Lantern;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.events.GearItemRegisteredEvent;
import com.nadia.utm.event.utmEventHost;
import com.nadia.utm.registry.data.utmDataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.HashSet;
import java.util.Set;

@SuppressWarnings("StaticInitializerReferencesSubClass")
@ForceLoad(dist = Dist.CLIENT)
public class Gear {
    public enum Slot {GEAR, UTILITY}

    public static Grappler GRAPPLER;
    public static BounceRail BOUNCE;
    public static Lantern LANTERN;
    public static Gear[] ALL;
    private static final Set<Gear> EQUIPPED = new HashSet<>();

    public static Gear fromType(GearTypes type) {
        return switch (type) {
            case GRAPPLER -> GRAPPLER;
            case BOUNCE -> BOUNCE;
            case LANTERN -> LANTERN;
        };
    }

    public GearModel model;
    public int maxLevel;
    public int[] maxAmmo;
    public int level = 0;
    public int ammo;

    public Item item;
    public Slot slot = Slot.GEAR;

    public Gear(int maxLevel, int[] maxAmmo, GearModel model) {
        this.maxLevel = maxLevel;
        this.maxAmmo = maxAmmo;
        this.model = model;
        ammo = maxAmmo[level];
    }

    public Gear(int maxLevel, int[] maxAmmo, Slot slot, GearModel model) {
        this(maxLevel, maxAmmo, model);
        this.slot = slot;
    }

    public boolean canActivate() {
        return ammo > 0;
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

    public boolean use(LivingEntity player) {
        return false;
    }

    public void reset() {
        refillAmmo();
    }

    public void step(LivingEntity bound, double delta) {
    }

    protected static void launch(Vec3 velocity) {
        Physics.setVelocity2(velocity);
        Physics.grounded = false;
        Actor.bodyVelocity = velocity;
        Actor.state = velocity.y > 0 ? Actor.State.JUMPING : Actor.State.FALLING;
    }

    public static void useEquipped(LivingEntity player) {
        for (Gear gear : ALL)
            if (gear.isEquipped() && gear.use(player)) return;
    }

    public static void resetAll() {
        for (Gear gear : ALL)
            gear.reset();
    }

    public void updateLevel(ItemStack stack) {
        int level = stack.getOrDefault(utmDataComponents.GEAR_LEVEL, 0);
        if (level != this.level) {
            this.level = level;
            this.refillAmmo();
        }
    }

    public static void step(LivingEntity bound) {
        double delta = Sim.TICK_DELTA;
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

    public static void postRegister(GearItem item) {
        Gear gear = fromType(item.gearID);
        gear.item = item;
    }

    static {
        GRAPPLER = new Grappler();
        BOUNCE = new BounceRail();
        LANTERN = new Lantern();

        ALL = new Gear[]{GRAPPLER, BOUNCE, LANTERN};

        utmEventHost.register(GearItemRegisteredEvent.class, (event) -> postRegister(event.ITEM));
    }
}
