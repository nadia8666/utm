package com.nadia.utm.behavior.parkour;

import com.nadia.utm.client.animation.AnimationList;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import static com.nadia.utm.behavior.parkour.States.climb;

public final class Vault extends MovementState {
    public static final double S = Actor.SCALE;
    public static final double VAULT_STALLING = 0.75;
    public static final double MAX_VAULT_GRACE = 1.5;
    public static final double VAULT_SNAP = 0.05 * S;

    private static Vec3 vaultDir = Vec3.ZERO;
    private static double vaultSpeed = 0;
    private static Cast.Hit vaultHips = null;
    private static double vaultStart = 0;
    private static double vaultBest = Double.NEGATIVE_INFINITY;
    private static double vaultLastProgress = 0;
    private static boolean vaultPassed = false;

    Vault() {
    }

    // monkey vault (why is it called that?). wait. i just ifgured it out.
    public void start(double speed, Cast.Hit hips, Vec3 dir) {
        if (active() || climb.active() || !claim()) return;

        AnimationList.MONKEYVAULT.play(0.1f, 1, 2);
        vaultDir = dir;
        vaultSpeed = speed;
        vaultHips = hips;
        vaultStart = Sim.time;
        vaultBest = Double.NEGATIVE_INFINITY;
        vaultLastProgress = vaultStart;
        vaultPassed = false;

        Actor.state = Actor.State.JUMPING;
        Actor.ammoJump = false;
        Actor.speedBoost();
        Actor.resetAmmo();
        Sounds.play("grab2");
        Sounds.play("cloth", 0.5f, Sounds.vary(1, 0.1));
    }

    @Override
    protected void carry(java.util.function.UnaryOperator<Vec3> point, java.util.function.UnaryOperator<Vec3> direction) {
        vaultDir = direction.apply(vaultDir);
    }

    @Override
    public void reset() {
        discard();
    }

    @Override
    protected void exit() {
        Actor.jumpingTime = -1;
    }

    @Override
    protected void update(LocalPlayer p) {
        double now = Sim.time;
        boolean going = (now - vaultStart < 0.175 || !vaultPassed)
                && now - vaultLastProgress < VAULT_STALLING
                && now - vaultStart < MAX_VAULT_GRACE;

        if (!going) {
            if (!vaultPassed) Actor.setVelocity(Vec3.ZERO);

            end();
            Sounds.play("cloth", 0.5f, Sounds.vary(1, 0.1));

            if (Binds.isDown(Binds.Bind.UPMOVE) && vaultHips != null && vaultHips.hit())
                vaultJump(p, vaultDir, vaultSpeed);
            else AnimationList.MONKEYVAULT.stop(0.2f);
            return;
        }

        Actor.state = Actor.State.JUMPING;
        Actor.setVelocity(new Vec3(0, 7 * S, 0).add(vaultDir.scale(vaultSpeed)));

        double offset = Actor.rootPos(p).subtract(vaultHips.pos()).dot(vaultDir);
        vaultPassed = offset > 0.5 * S && Cast.spaceFree(p.position());

        if (offset > vaultBest + VAULT_SNAP) {
            vaultBest = offset;
            vaultLastProgress = now;
        }
    }

    // springboard
    public static void vaultJump(LocalPlayer p, Vec3 dir, double speed) {
        Vec3 longVel = dir.scale(Math.max(Actor.speed() * Jump.LEAP_MULTIPLIER, speed)).add(0, 32 * S, 0);
        Vec3 upVel = dir.scale(Math.max(10 * S, speed / 3.2)).add(0, 45 * S, 0);

        Actor.setVelocity(Actor.inputVector.length() > Actor.INPUT_ZERO_THRESHOLD ? longVel : upVel);

        Actor.state = Actor.State.JUMPING;
        Physics.grounded = false;
        p.setOnGround(false);
        Actor.jumpingTime = Sim.time;
        Actor.lastVaultJump = Sim.time;
        Sounds.jump(Actor.velocity.y);
        AnimationList.MONKEYVAULT.stop(0.35f);
        AnimationList.SPRINGBOARD.play(0.2f);
        Actor.speedBoost();
        Actor.lastLandedTick = 0;
    }
}
