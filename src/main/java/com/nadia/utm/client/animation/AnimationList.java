package com.nadia.utm.client.animation;

import com.nadia.utm.behavior.parkour.Actor;
import com.nadia.utm.behavior.parkour.Sim;
import com.nadia.utm.client.animation.AnimationDef.AnimType;
import com.nadia.utm.client.animation.AnimationDef.AnimationPriority;

import java.util.ArrayList;
import java.util.List;

import static com.nadia.utm.client.animation.AnimationDef.AnimationPriority.*;

public final class AnimationList {
    private static final List<AnimHandle> ALL = new ArrayList<>();

    private static AnimHandle add(AnimationDef.Builder builder) {
        AnimHandle handle = builder.register();
        ALL.add(handle);
        return handle;
    }

    private static AnimHandle add(String name, AnimType type, AnimationPriority priority, boolean looped) {
        AnimationDef.Builder builder = AnimationDef.builder(name).type(type).priority(priority);
        return add(looped ? builder.looped() : builder);
    }

    public static void init() {
    }

    public static List<AnimHandle> all() {
        return List.copyOf(ALL);
    }

    // idle
    public static final AnimHandle IDLE_ANIM = add("idle", AnimType.GROUND, IDLE, true);
    public static final AnimHandle FIDGET1 = add(AnimationDef.builder("fidget1").type(AnimType.STATIONARY).priority(IDLE).fidget());
    public static final AnimHandle FIDGET2 = add(AnimationDef.builder("fidget2").type(AnimType.STATIONARY).priority(IDLE).fidget());
    public static final AnimHandle FIDGET3 = add(AnimationDef.builder("fidget3").type(AnimType.STATIONARY).priority(IDLE).fidget());
    public static final AnimHandle FIDGET4 = add(AnimationDef.builder("fidget4").type(AnimType.STATIONARY).priority(IDLE).fidget());
    public static final AnimHandle CROUCH_IDLE = add("crouch_idle", AnimType.GROUND, IDLE, true);
    public static final AnimHandle CRAWL_IDLE = add("crawl_idle", AnimType.GROUND, IDLE, true);

    // running
    public static final AnimHandle RUN_INTERNAL = add("run_internal", AnimType.GROUND, CORE, true);
    public static final AnimHandle JOG = add(AnimationDef.builder("jog").type(AnimType.GROUND).priority(MOVEMENT).looped().syncTo(RUN_INTERNAL));
    public static final AnimHandle RUN = add(AnimationDef.builder("run").type(AnimType.GROUND).priority(MOVEMENT).looped().syncTo(RUN_INTERNAL));
    public static final AnimHandle SPRINT = add(AnimationDef.builder("sprint").type(AnimType.GROUND).priority(MOVEMENT).looped().syncTo(RUN_INTERNAL));
    public static final AnimHandle DASH = add(AnimationDef.builder("dash").type(AnimType.GROUND).priority(MOVEMENT).looped().syncTo(RUN_INTERNAL));
    public static final AnimHandle CRAWL = add(AnimationDef.builder("crawl").type(AnimType.GROUND).priority(MOVEMENT).looped().syncTo(RUN_INTERNAL));
    public static final AnimHandle CROUCH_RUN = add(AnimationDef.builder("crouch_run").type(AnimType.GROUND).priority(MOVEMENT).looped().syncTo(RUN_INTERNAL));

    // falling
    public static final AnimHandle FALL = add("fall", AnimType.AIR, MOVEMENT, true);
    public static final AnimHandle DROP = add("drop", AnimType.AIR, CORE, false);
    public static final AnimHandle DROPDOWN = add("dropdown", AnimType.AIR, ACTION3, false);
    public static final AnimHandle LONGFALL = add("longfall", AnimType.AIR, ACTION, true);
    public static final AnimHandle STABILIZEFALL = add("stabilizefall", AnimType.AIR, ACTION2, true);
    public static final AnimHandle COIL = add("coil", AnimType.AIR, ACTION4, false);
    public static final AnimHandle SWIM = add(AnimationDef.builder("swim").type(AnimType.NONE).priority(MOVEMENT).looped());
    public static final AnimHandle SWIM_AFTERBOOST = add(AnimationDef.builder("swim_afterboost").type(AnimType.NONE).priority(ACTION2));

    // land
    public static final AnimHandle ROLL = add("roll", AnimType.GROUND, ACTION2, false);
    public static final AnimHandle LAND = add("land", AnimType.GROUND, ACTION, false);
    public static final AnimHandle LAND4S = add("land4s", AnimType.GROUND, ACTION, false);
    public static final AnimHandle LANDSTRAIGHT = add("landstraight", AnimType.GROUND, ACTION, false);
    public static final AnimHandle LANDHARD = add("landhard", AnimType.NONE, ACTION, false);
    public static final AnimHandle LANDHARD_BACKWARDS = add("landhard_backwards", AnimType.NONE, ACTION, false);

    // jump
    public static final AnimHandle JUMP_L = add("jump_l", AnimType.AIR, ACTION, false);
    public static final AnimHandle JUMP_R = add("jump_r", AnimType.AIR, ACTION, false);
    public static final AnimHandle EDGE_JUMP_L = add("edge_jump_l", AnimType.AIR, ACTION, false);
    public static final AnimHandle EDGE_JUMP_R = add("edge_jump_r", AnimType.AIR, ACTION, false);
    public static final AnimHandle FLAILJUMP = add("flailjump", AnimType.AIR, ACTION, false);

    // wc
    public static final AnimHandle WALLCLIMB_L = add("wallclimb_l", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLCLIMB_R = add("wallclimb_r", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLSTEP_L = add("wallstep_l", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLSTEP_R = add("wallstep_r", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLCLIMB_LAST_L = add("wallclimb_last_l", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLCLIMB_LAST_R = add("wallclimb_last_r", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLCLUTCH = add("wallclutch", AnimType.AIR, ACTION, false);
    public static final AnimHandle LEDGE_CLUTCH = add("ledge_clutch", AnimType.AIR, ACTION2, false);
    public static final AnimHandle LEDGE_CLUTCH_LOW = add("ledge_clutch_low", AnimType.AIR, ACTION2, false);
    public static final AnimHandle WALLBOOST = add("wallboost", AnimType.AIR, ACTION2, false);
    public static final AnimHandle BOOSTFAIL = add("boostfail", AnimType.AIR, ACTION2, false);

    // wr
    public static final AnimHandle WALLRUN_L = add("wallrun_l", AnimType.AIR, ACTION, true);
    public static final AnimHandle WALLRUN_R = add("wallrun_r", AnimType.AIR, ACTION, true);
    public static final AnimHandle WALLRUN_L_END = add("wallrun_l_end", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLRUN_R_END = add("wallrun_r_end", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLRUN_L_JUMP = add("wallrun_l_jump", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLRUN_R_JUMP = add("wallrun_r_jump", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLRUN_L_JUMP_SHALLOW = add("wallrun_l_jump_shallow", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLRUN_R_JUMP_SHALLOW = add("wallrun_r_jump_shallow", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLBOUNCE = add("wallbounce", AnimType.AIR, ACTION, false);
    public static final AnimHandle WALLKICK_BACK = add("wallkick_back", AnimType.AIR, ACTION, false);

    public static final AnimHandle DROPKICK = add("dropkick", AnimType.NONE, ACTION4, false);

    public static final AnimHandle PIPECLIMB = add("pipeclimb", AnimType.NONE, ACTION2, true);
    public static final AnimHandle PIPERIGHT = add("piperight", AnimType.NONE, ACTION3, true);
    public static final AnimHandle PIPELEFT = add("pipeleft", AnimType.NONE, ACTION3, true);
    public static final AnimHandle PIPEJUMPLEFT = add("pipejumpleft", AnimType.NONE, ACTION3, false);
    public static final AnimHandle PIPEJUMPRIGHT = add("pipejumpright", AnimType.NONE, ACTION3, false);
    public static final AnimHandle PIPESLIDE = add("pipeslide", AnimType.NONE, ACTION3, true);

    // climb
    public static final AnimHandle LEDGECLIMB = add("ledgeclimb", AnimType.NONE, ACTION4, false);
    public static final AnimHandle LEDGECLIMB2 = add("ledgeclimb2", AnimType.NONE, ACTION4, false);
    public static final AnimHandle BARRIERVAULT = add("barriervault", AnimType.NONE, ACTION4, false);
    public static final AnimHandle MANTLE = add("mantle", AnimType.NONE, ACTION4, false);
    public static final AnimHandle FASTMANTLE = add("fastmantle", AnimType.NONE, ACTION4, false);
    public static final AnimHandle MONKEYVAULT = add("monkeyvault", AnimType.AIR, ACTION4, false);
    public static final AnimHandle SPRINGBOARD = add("springboard", AnimType.AIR, ACTION4, false);

    // powerslide
    public static final AnimHandle POWERSLIDE_IN = add("powerslide_in", AnimType.NONE, ACTION2, false);
    public static final AnimHandle POWERSLIDE_SLOW = add("powerslide_slow", AnimType.NONE, ACTION, true);
    public static final AnimHandle POWERSLIDE = add("powerslide", AnimType.NONE, ACTION, true);

    // tools
    public static final AnimHandle PLACE_LEFT = add(AnimationDef.builder("place_left").type(AnimType.NONE).priority(ITEM_USE).global());
    public static final AnimHandle PLACE_RIGHT = add(AnimationDef.builder("place_right").type(AnimType.NONE).priority(ITEM_USE).global());

    public static final AnimHandle BOW_PULL_START = add(AnimationDef.builder("bow_pull_start").type(AnimType.NONE).priority(ITEM_USE));
    public static final AnimHandle BOW_PULL = add(AnimationDef.builder("bow_pull").type(AnimType.NONE).priority(ITEM_USE).looped());

    public static final AnimHandle CROSSBOW_CHARGE_START = add(AnimationDef.builder("crossbow_charge_start").type(AnimType.NONE).priority(ITEM_USE));
    public static final AnimHandle CROSSBOW_CHARGE = add(AnimationDef.builder("crossbow_charge").type(AnimType.NONE).priority(ITEM_USE).looped());

    public static final AnimHandle THROWING_SPEAR_CHARGE_START = add(AnimationDef.builder("throwing_spear_charge_start").type(AnimType.NONE).priority(ITEM_USE));
    public static final AnimHandle THROWING_SPEAR_CHARGE = add(AnimationDef.builder("throwing_spear_charge").type(AnimType.NONE).priority(ITEM_USE).looped());
    public static final AnimHandle THROWING_SPEAR_THROW = add(AnimationDef.builder("throwing_spear_throw").type(AnimType.NONE).priority(ITEM_USE));

    public static final AnimHandle WEAPON_BLOCK = add(AnimationDef.builder("weapon_block").type(AnimType.NONE).priority(ITEM_USE).looped());

    public static final AnimHandle EAT_RIGHT = add(AnimationDef.builder("eat_right").type(AnimType.NONE).priority(ITEM_USE).looped());
    public static final AnimHandle EAT_LEFT = add(AnimationDef.builder("eat_left").type(AnimType.NONE).priority(ITEM_USE).looped());

    public static final AnimHandle DRINK_RIGHT = add(AnimationDef.builder("drink_right").type(AnimType.NONE).priority(ITEM_USE).looped());
    public static final AnimHandle DRINK_LEFT = add(AnimationDef.builder("drink_left").type(AnimType.NONE).priority(ITEM_USE).looped());

    public static final AnimHandle FIREWORK_USE = add(AnimationDef.builder("firework_use").type(AnimType.NONE).priority(ITEM_USE).global());
    public static final AnimHandle FLINT_AND_STEEL_USE = add(AnimationDef.builder("flint_and_steel_use").type(AnimType.NONE).priority(ITEM_USE).global());
    public static final AnimHandle LANTERN_PLACE = add(AnimationDef.builder("lantern_place").type(AnimType.NONE).priority(ITEM_USE).global());

    public static final AnimHandle SWORD_SWING = add(AnimationDef.builder("sword_swing").type(AnimType.NONE).priority(ITEM_ATTACK).global());
    public static final AnimHandle AXE_SWING = add(AnimationDef.builder("axe_swing").type(AnimType.NONE).priority(ITEM_ATTACK).global());

    public static final AnimHandle ATTACK_GENERIC = add(AnimationDef.builder("attack_generic").type(AnimType.NONE).priority(ITEM_ATTACK).global());

    public static final AnimHandle SWEEP_SWORD = add(AnimationDef.builder("sweep_sword").type(AnimType.NONE).priority(ITEM_ATTACK).global());
    public static final AnimHandle SWEEP_AXE = add(AnimationDef.builder("sweep_axe").type(AnimType.NONE).priority(ITEM_ATTACK).global());

    public static final AnimHandle USE_SCYTHE = add(AnimationDef.builder("use_scythe").type(AnimType.NONE).priority(ITEM_USE).global());
    public static final AnimHandle SWEEP_SCYTHE = add(AnimationDef.builder("sweep_scythe").type(AnimType.NONE).priority(ITEM_ATTACK).global());

    public static final AnimHandle HOLD_MAP_L = add(AnimationDef.builder("hold_map_l").type(AnimType.NONE).priority(ACTION4).global().looped());
    public static final AnimHandle HOLD_MAP_R = add(AnimationDef.builder("hold_map_r").type(AnimType.NONE).priority(ACTION4).global().looped());

    public static final AnimHandle SIT = add("sit", AnimType.NONE, ACTION4, true);

    // utility
    public static final List<AnimHandle> FIDGETS = List.of(FIDGET1, FIDGET2, FIDGET3, FIDGET4);
    private static final List<AnimHandle> RUN_ANIMS = List.of(JOG, RUN, SPRINT, DASH);

    // grappler
    public static final AnimHandle GRAPPLE_THROW = add("grapple_throw", AnimType.NONE, ACTION, false);
    public static final AnimHandle GRAPPLE_PULL = add("grapple_pull", AnimType.AIR, ACTION, false);
    public static final AnimHandle GRAPPLE_PULL_SWING = add("grapple_pull_swing", AnimType.AIR, ACTION, false);
    public static final AnimHandle GRAPPLE_SWING = add("grapple_swing", AnimType.AIR, ACTION3, true);

    // bounce rail
    public static final AnimHandle MAG_BOUNCE_LEFT = add("mag_bounce_left", AnimType.AIR, ACTION3, false);
    public static final AnimHandle MAG_BOUNCE_RIGHT = add("mag_bounce_right", AnimType.AIR, ACTION3, false);


    public static List<AnimHandle> runAnims() {
        return RUN_ANIMS;
    }

    public static AnimHandle dominantRunAnim() {
        AnimHandle selected = RUN_ANIMS.getFirst();
        float highest = 0;

        for (AnimHandle anim : RUN_ANIMS) {
            float weight = anim.weightCurrent();
            if (weight > highest) {
                highest = weight;
                selected = anim;
            }
        }

        return selected;
    }

    public static void safeStopType(AnimType type) {
        for (AnimHandle anim : ALL) {
            if (anim.def.type() == type && anim.isPlaying()) anim.safeStop();
        }
    }

    public static void safeStopUnlooped() {
        for (AnimHandle anim : ALL) {
            if (!anim.def.looped() && anim.isPlaying()) anim.safeStop();
        }
    }

    public static void safeStopAll() {
        for (AnimHandle anim : ALL) {
            if (anim.isPlaying()) anim.safeStop();
        }
    }

    public static void stopAll() {
        for (AnimHandle anim : ALL) {
            if (anim.isPlaying() && !anim.def.uncancellable()) anim.stop();
        }
    }

    public static void step() {
        AnimHandle.tickDelayed(Sim.time);

        boolean stopStationary = Actor.velocity.length() > 2 * Actor.SCALE;
        boolean stopGround = !Actor.ground;
        boolean stopAir = Actor.ground && !Actor.isJumping();

        for (AnimHandle anim : ALL) {
            if (!anim.isPlaying()) continue;

            AnimType type = anim.def.type();
            if ((stopStationary && type == AnimType.STATIONARY) || (stopGround && type == AnimType.GROUND) || (stopAir && type == AnimType.AIR))
                anim.safeStop();
        }
    }
}
