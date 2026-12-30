package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimHandle;
import com.nadia.utm.client.animation.AnimationList;
import com.nadia.utm.util.SableUtil;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

import static com.nadia.utm.behavior.parkour.States.climb;
import static com.nadia.utm.behavior.parkour.States.vault;

public final class PipeClimb extends MovementState {
    private static final double S = Actor.SCALE;
    private static final double CLIMB_SPEED = 16 * S;
    private static final double SLIDE_ALPHA = -2.25;
    private static final double INPUT_RESPONSE = 15;
    private static final double MAX_ACCELERATION = 1.15;
    private static final double ACCELERATION_RATE = 1.0 / 12;
    private static final double JUMP_HEIGHT = 16 * S;
    private static final double JUMP_DURATION = 1.5;
    private static final double JUMP_COOLDOWN = 2.5;
    private static final double TOP_MARGIN = 3 * S;
    private static final double FALL_CATCH_SPEED = -75 * S;
    private static final double MAX_GRAB_FALL = -150 * S;
    private static final double MIN_GRAB_SPEED = 2 * S;
    private static final double FACING_LIMIT = -0.5;
    private static final double LOOK_AWAY_LIMIT = 0.5;
    private static final double REGRAB_DELAY = 0.5;
    private static final double REACH = 0.45;
    private static final double STANDOFF = 0.02;
    private static final double LEAVE_JUMP_SPEED = 16 * S;
    private static final double AUTO_CLIMB_FALL = -15 * S;
    private static final double AUTO_CLIMB_NEAR_TOP = S;
    private static final double AUTO_CLIMB_DELAY = 0.3;
    private static final double CYCLE_PER_STUD = 0.15;
    private static final double LOOK_ANIM_ALPHA = 0.2;
    private static final double SHIP_SEARCH = 1;

    public BlockPos ladder = null;
    public Direction facing = Direction.NORTH;
    private double height = 0;
    private double alpha = 0;
    private double acceleration = 1;
    private double jumpStart = -10;
    private double jumpBase = 0;
    private double released = -10;
    private boolean catching = false;
    private double autoClimbAt = 0;
    private double cycle = 0;
    private int lookSide = 0;
    private boolean slideAnim = false;

    PipeClimb() {
    }

    @Override
    public void reset() {
        discard();
        ladder = null;
    }

    @Override
    protected void exit() {
        released = Sim.time;
        for (AnimHandle anim : new AnimHandle[]{AnimationList.PIPECLIMB, AnimationList.PIPELEFT, AnimationList.PIPERIGHT,
                AnimationList.PIPEJUMPLEFT, AnimationList.PIPEJUMPRIGHT, AnimationList.PIPESLIDE}) {
            anim.safeStop();
        }
    }

    @Override
    protected void idle(LocalPlayer p) {
        double fall = Actor.velocity.y;
        if (Sim.time - released < REGRAB_DELAY || climb.active() || vault.active()) return;
        if (Actor.velocity.length() <= MIN_GRAB_SPEED || fall < MAX_GRAB_FALL) return;

        Vec3 look = Actor.flat(p.getLookAngle()).normalize();
        Vec3 probe = Actor.rootPos(p).add(look.scale(REACH));

        List<SubLevel> frames = new ArrayList<>();
        for (SubLevel subLevel : Sable.HELPER.getAllIntersecting(p.level(), new BoundingBox3d(new AABB(probe, probe).inflate(SHIP_SEARCH))))
            frames.add(subLevel);
        frames.add(null);

        SubLevel frame = null;
        BlockPos found = null;
        Direction side = null;
        for (SubLevel candidate : frames) {
            BlockPos at = BlockPos.containing(candidate == null ? probe : Cast.pose(candidate).transformPositionInverse(probe));
            var state = p.level().getBlockState(at);
            if (!(state.getBlock() instanceof LadderBlock)) continue;

            Direction facingSide = state.getValue(LadderBlock.FACING);
            Vec3 into = Vec3.atLowerCornerOf(facingSide.getNormal().multiply(-1));
            if (candidate != null) into = Cast.pose(candidate).transformNormal(into);
            if (into.dot(look) < FACING_LIMIT) continue;

            frame = candidate;
            found = at;
            side = facingSide;
            break;
        }
        if (found == null || !claim()) return;

        Physics.ship = frame;
        ladder = found;
        facing = side;
        height = local(p.position()).y;
        catching = fall < FALL_CATCH_SPEED;
        alpha = catching ? fall / CLIMB_SPEED : Actor.localInputVector.z > 0 ? 1 : 0;
        acceleration = 1;
        jumpStart = -10;
        Actor.resetAmmo();
        Actor.setVelocity(Vec3.ZERO);
        Binds.clearSticky(Binds.Bind.UPMOVE);

        var rungs = found.getY();
        while (p.level().getBlockState(found.atY(rungs + 1)).getBlock() instanceof LadderBlock) rungs++;
        boolean nearTop = rungs + 1 - p.getY() < AUTO_CLIMB_NEAR_TOP;
        autoClimbAt = fall < AUTO_CLIMB_FALL || nearTop ? Sim.time + AUTO_CLIMB_DELAY : 0;
        cycle = 0.25;
        lookSide = 0;
        slideAnim = false;
        AnimationList.PIPECLIMB.play(0.1f, 1, 0);
        Sounds.play("pipegrab");
    }

    @Override
    protected void update(LocalPlayer p) {
        if (ladder == null || !(p.level().getBlockState(ladder).getBlock() instanceof LadderBlock)) {
            end();
            return;
        }

        Actor.resetAmmo();

        int bottom = ladder.getY();
        int top = ladder.getY();
        while (p.level().getBlockState(ladder.atY(bottom - 1)).getBlock() instanceof LadderBlock) bottom--;
        while (p.level().getBlockState(ladder.atY(top + 1)).getBlock() instanceof LadderBlock) top++;
        double maxHeight = Math.max(bottom, top + 1 - TOP_MARGIN - (Actor.rootPos(p).y - p.getY()));

        double delta = Sim.TICK_DELTA;
        double input = Actor.localInputVector.z;
        boolean sliding = Binds.isDown(Binds.Bind.DOWNMOVE);
        double target = sliding ? SLIDE_ALPHA : input;

        if (catching) {
            alpha += delta * CLIMB_SPEED * Math.max(0.5, Math.abs(alpha / 5));
            if (alpha > Math.min(target, 0)) catching = false;
        } else {
            alpha += (target - alpha) * Math.min(1, delta * INPUT_RESPONSE);
        }

        double sinceJump = Sim.time - jumpStart;
        boolean jumping = sinceJump < JUMP_DURATION;
        acceleration = input > 0 && !sliding && !jumping ? Math.min(MAX_ACCELERATION, acceleration + delta * ACCELERATION_RATE) : 1;
        double moved = alpha * CLIMB_SPEED * acceleration * delta;
        double previousHeight = height;

        if (jumping) {
            jumpBase += moved;
            height = jumpBase + JUMP_HEIGHT * (1 - Math.pow(2.5, -10 * sinceJump / JUMP_DURATION));
        } else {
            height += moved;
        }
        height = Actor.clamp(height, bottom, maxHeight);

        float timePos = AnimationList.PIPECLIMB.time();
        if (sliding) cycle += ((cycle > 0.5 ? 0.75 : 0.25) - cycle) * Math.min(1, delta * 10);
        else cycle += (height - previousHeight) / S * CYCLE_PER_STUD;
        cycle -= Math.floor(cycle);
        if (AnimationList.PIPECLIMB.isPlaying()) AnimationList.PIPECLIMB.track().setTime((float) cycle);

        float min = (float) Math.min(timePos, cycle);
        float max = (float) Math.max(timePos, cycle);
        boolean passedGrasp = (min < 0.83f && max > 0.83f) || (min < 0.33f && max > 0.33f);
        if (passedGrasp && Math.abs(cycle - timePos) < 0.5 && Math.abs(alpha) > 0.35 && !jumping)
            Sounds.play("pipestep");

        if (sliding != slideAnim) {
            slideAnim = sliding;
            if (sliding) AnimationList.PIPESLIDE.play(0.065f);
            else AnimationList.PIPESLIDE.safeStop();
        }

        Vec3 stand = new Vec3(ladder.getX() + 0.5 + facing.getStepX() * STANDOFF, height, ladder.getZ() + 0.5 + facing.getStepZ() * STANDOFF);
        Actor.moveRootTo(p, world(stand, false).add(0, Actor.rootPos(p).y - p.getY(), 0));
        Actor.setVelocity(Vec3.ZERO);
        Actor.state = Actor.State.FALLING;

        Vec3 into = world(Vec3.atLowerCornerOf(facing.getNormal().multiply(-1)), true);
        Vec3 look = Actor.flat(p.getLookAngle()).normalize();

        int side = look.dot(into) < LOOK_AWAY_LIMIT && Math.abs(alpha) < LOOK_ANIM_ALPHA
                ? look.dot(new Vec3(-into.z, 0, into.x)) > 0 ? 1 : -1
                : 0;
        if (side != lookSide) {
            lookSide = side;
            AnimationList.PIPERIGHT.safeStop();
            AnimationList.PIPELEFT.safeStop();
            if (side > 0) AnimationList.PIPERIGHT.play(0.1f);
            if (side < 0) AnimationList.PIPELEFT.play(0.1f);
        }

        if (Binds.sticky(Binds.Bind.UPMOVE)) {
            Binds.clearSticky(Binds.Bind.UPMOVE);
            if (look.dot(into) < LOOK_AWAY_LIMIT) {
                Sounds.play("pipejump");
                end();
                Wallrun.wallJump(p, look, null, Actor.alphaFromRange(LEAVE_JUMP_SPEED, 0, Actor.SPRINT_THRESHOLD, 0, 1), null);
                return;
            }
            if (Sim.time - jumpStart > JUMP_COOLDOWN) {
                jumpStart = Sim.time;
                jumpBase = height;
                (cycle < 3.0 / 30 || cycle > 16.0 / 30 ? AnimationList.PIPEJUMPRIGHT : AnimationList.PIPEJUMPLEFT).play();
                Sounds.play("pipejump");
            }
        }

        if (height >= maxHeight && (Binds.isDown(Binds.Bind.UPMOVE) || Sim.time > autoClimbAt)) {
            Vec3 lip = world(new Vec3(ladder.getX() + 0.5 - facing.getStepX() * 0.5, top + 1, ladder.getZ() + 0.5 - facing.getStepZ() * 0.5), false);
            Climb.Args args = Climb.attemptClimb(p, lip, into.scale(-1), "Narrow", into);
            if (args != null) {
                end();
                climb.start(p, args, null, null);
            }
        } else if (height <= bottom && alpha < -0.25) {
            end();
        }
    }

    public Quaternionf tilt() {
        if (!active() || !(Physics.ship instanceof ClientSubLevel subLevel)) return null;

        Quaterniondc orientation = subLevel.renderPose().orientation();
        Quaterniond twist = new Quaterniond(0, orientation.y(), 0, orientation.w()).normalize();
        return new Quaternionf(new Quaterniond(orientation).mul(twist.conjugate()));
    }

    private static Vec3 local(Vec3 point) {
        return Physics.ship instanceof SubLevel subLevel ? Cast.pose(subLevel).transformPositionInverse(point) : point;
    }

    private static Vec3 world(Vec3 value, boolean direction) {
        if (!(Physics.ship instanceof SubLevel subLevel)) return value;
        return direction ? Cast.pose(subLevel).transformNormal(value) : Cast.pose(subLevel).transformPosition(value);
    }

    // being in a ladder does not always equal being attached to a ship so in the case of incredible failures get the normal from the Container
    public Vec3 getFacing() {
        Vec3 normal = Vec3.atLowerCornerOf(States.pipeClimb.facing.getNormal()).scale(-1);
        if (SableCompanion.INSTANCE.getContaining(Actor.bound.level(), SableUtil.toVec(ladder)) instanceof SubLevel level)
            normal = level.logicalPose().transformNormal(normal);

        return normal;
    }
}
