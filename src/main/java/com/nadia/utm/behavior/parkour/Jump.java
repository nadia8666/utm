package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationDef;
import com.nadia.utm.client.animation.AnimationList;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import static com.nadia.utm.behavior.parkour.States.dropdown;
import static com.nadia.utm.behavior.parkour.States.powerslide;

public final class Jump {
    public static final double S = Actor.SCALE;
    public static final double LEAP_MULTIPLIER = 1 / 0.725;
    public static final double JUMP_BUFFER_TIME = 0.075;
    public static final double HELD_BUFFER_TIME = 0.2;

    public static boolean canJump() {

        if (dropdown.active() && !Actor.landed) return true;

        return (Actor.landed || Actor.canCoyoteJump());
    }

    private static Vec3 clampWithinCone(Vec3 a, Vec3 b) {
        double angleA = Math.atan2(a.z, a.x);
        double angleB = Math.atan2(b.z, b.x);
        double diff = angleA - angleB;
        while (diff > Math.PI) diff -= 2 * Math.PI;
        while (diff < -Math.PI) diff += 2 * Math.PI;

        double limit = Math.toRadians(120);
        if (Math.abs(diff) <= limit) return a;

        double angle = angleB + Math.signum(diff) * limit;
        return new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }

    public static void jump(LocalPlayer p) {
        if (Actor.frozen()) return;

        if ((powerslide.active() || Crouch.crawling) && Powerslide.blockedAbove(p)) {
            Crouch.crawling = true;
            powerslide.end();
            Binds.clearSticky(Binds.Bind.UPMOVE);
            return;
        }

        double now = Sim.time;
        Dropdown.lastDropdown = 0;
        Actor.swapJumpPhase();
        AnimationList.COIL.stop();
        AnimationList.ROLL.stop();
        AnimationList.safeStopType(AnimationDef.AnimType.GROUND);


        Actor.state = Actor.State.JUMPING;
        Physics.grounded = false;
        p.setOnGround(false);
        Actor.ground = false;
        Actor.landed = false;
        Actor.jumpingTime = now;
        Actor.ammoJump = false;

        Vec3 root = Actor.rootPos(p);
        Vec3 look = Actor.rootLook(p);
        Cast.Hit down = Cast.ray(root.add(look.scale(2 * S)), new Vec3(0, -Actor.scaledHeight(p, 4 * S), 0));

        double edgeJumpMult = Dash.afterboosted ? 1 : 0.65;
        boolean dashing = Dash.active
                || Dash.holdForLanding
                || now - Dash.lastRelease < 0.2
                || (!down.hit() && Dash.afterboosted && Actor.bonusMomentum > 0 && Dash.overcharge);


        Vec3 entryVelocity = Actor.velocity;
        Vec3 horizontalVelocity = Actor.flat(entryVelocity);
        double groundMin = 4 * S;
        double noGroundMin = 0;
        boolean chaining = entryVelocity.y > groundMin && dashing;

        double horizMultiplier = 1;
        double verticalAdd = 0;

        if ((!chaining && down.hit()) || !dashing) {
            Dash.holdForLanding = false;
            Dash.overcharge = false;
        } else if ((!down.hit() || entryVelocity.y > noGroundMin) && dashing) {
            horizMultiplier = 1 + (LEAP_MULTIPLIER - 1) * edgeJumpMult;
            if (Dash.totalChainJumps > 0) {
                double factor = 0.5;
                horizMultiplier += factor - factor / Dash.totalChainJumps;
            }

            verticalAdd = 2 * S * edgeJumpMult;

            if (Dash.afterboosted) {
                Dash.totalChainJumps += 1;
                Dash.holdForLanding = true;
                Dash.overcharge = true;

                if (entryVelocity.length() > Actor.BASE_MOMENTUM) {
                    Vec3 newHoriz = Actor.unit(Actor.flat(entryVelocity)).scale(Actor.speed());
                    entryVelocity = new Vec3(newHoriz.x, entryVelocity.y, newHoriz.z);
                }

                Dash.lastLongJump = now;
                Actor.speedBoost();
            } else if (Settings.flailForceBreaksChain) {
                if (Dash.overcharge) Dash.holdForLanding = true;
                else Dash.dropChain();
            }
        }

        double activeJumpPower = Actor.jumpPower() * Actor.jumpFloatPower;

        boolean edgeJump = dashing && !(!chaining && down.hit()) && (!down.hit() || entryVelocity.y > noGroundMin);
        boolean isLongJump = edgeJump && Dash.afterboosted;
        boolean flailAnim = edgeJump && !Dash.afterboosted;

        boolean inputting = Actor.inputVector.length() > Actor.INPUT_ZERO_THRESHOLD;
        double horizontalSpeed = horizontalVelocity.length();
        boolean useTheoreticalSpeed = inputting && horizontalSpeed < Actor.BASE_MOMENTUM;
        Vec3 theoretical = Actor.inputVector.scale(Actor.speed());
        Vec3 target = (useTheoreticalSpeed ? theoretical : horizontalVelocity).scale(horizMultiplier);

        double newSpeed = dashing
                ? Actor.speed()
                : Math.min(Math.min(inputting ? Actor.MAX_MOMENTUM : 0, Actor.speed()), Actor.MAX_MOMENTUM);
        double targetMagnitude = Math.max(newSpeed * horizMultiplier, horizontalSpeed);
        target = Actor.unit(target).scale(targetMagnitude);

        if (powerslide.active()) {
            Vec3 slideVelocity = Powerslide.velocity;
            Vec3 slideDir = Actor.unit(slideVelocity);
            Vec3 targetDir = inputting ? clampWithinCone(Actor.unit(Actor.inputVector), slideDir) : slideDir;
            if (targetDir.lengthSqr() == 0) targetDir = slideDir;

            target = targetDir.scale((false && isLongJump) ? Math.max(target.length(), Powerslide.entrySpeed) : Powerslide.entrySpeed);
            powerslide.stop();
        }

        if (dropdown.active()) {
            if (Dropdown.powerslideEntry) {
                target = Actor.unit(target).scale(Math.max(Dropdown.powerslideSpeed, target.length()));
                Dropdown.powerslideEntry = false;
            }

            dropdown.stop(true);
        }

        double jumpStrength = Math.max(0, entryVelocity.y) + Actor.jumpPower() * Physics.surfaceFactor(p, Block::getJumpFactor) + verticalAdd;
        double maxAdditively = 42 * S;
        double targetY = Actor.clamp(jumpStrength, 0, Math.max(maxAdditively, entryVelocity.y));

        Actor.setVelocity(new Vec3(target.x, targetY, target.z));
        Sounds.jump(targetY);
        Binds.clearSticky(Binds.Bind.UPMOVE);

        boolean leftFoot = Actor.jumpPhase.equals("left");
        if (isLongJump) (leftFoot ? AnimationList.EDGE_JUMP_L : AnimationList.EDGE_JUMP_R).play();
        else if (flailAnim) AnimationList.FLAILJUMP.play(0.2f);
        else (leftFoot ? AnimationList.JUMP_L : AnimationList.JUMP_R).play();

        Actor.jumpDecayActive = true;
        Actor.jumpDecayStart = Math.max(now, Actor.jumpingTime + 0.000001);
        Actor.activeFloatPower = (float) activeJumpPower;
    }
}
