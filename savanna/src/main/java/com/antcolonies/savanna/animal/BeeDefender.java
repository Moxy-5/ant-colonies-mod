package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import org.joml.Quaternionf;

import com.antcolonies.savanna.bee.HiveBees;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A real bee defending its hive (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 4; Neon's
 * {@code cling_sting} and {@code dive_sting}): the mind of a honey bee whose job is {@code DEFENDER}. It hovers and darts
 * round its swarm's target's head; when the swarm hands it the next sting ({@link AngryBeeSwarm}'s rhythm) it lands on
 * one of {@link #POINTS} on the target's body and stings there, riding it, or, on a runner nobody can land on, swoops
 * at its face and stings in passing. The sting is barbed: the bee pulls free and drops off dying (the real bee; Minecraft's
 * own bees too). Its swarm going home, it flies back into the cloud and is gone with it.
 *
 * <p>A sting is half a heart as Minecraft's sting damage (armour lessens it, a creative player takes none) and 2 s of
 * poison (none on easy); my picks, tuned in play.
 */
public final class BeeDefender {
    /** Where a stinger lands on its target: x right, y up, z forward on a body 1.8 high and 0.6 wide, and the way out. */
    public static final float[][] POINTS = {
            {0.27F, 1.41F, 0.0F, 0.35F, 1.0F, 0.0F},       // right shoulder
            {-0.27F, 1.41F, 0.0F, -0.35F, 1.0F, 0.0F},     // left shoulder
            {0.1F, 1.27F, -0.125F, 0.0F, 0.0F, -1.0F},     // upper back
            {-0.09F, 0.98F, -0.125F, 0.0F, 0.0F, -1.0F},   // lower back
            {-0.08F, 1.22F, 0.125F, 0.0F, 0.0F, 1.0F},     // chest
            {0.1F, 0.95F, 0.125F, 0.0F, 0.0F, 1.0F},       // belly
    };
    /** Its top speed and how fast it changes speed (blocks a tick: 6 blocks a second, a little quicker than its swarm). */
    static final double TOP = 0.3, ACCEL = 0.06;
    /** The ticks the stinger is driven in (the clips' own: their stinger is out furthest there), and the clips' lengths. */
    public static final int CLING_HIT = 8, DIVE_HIT = 9, CLING_TICKS = 20, DIVE_TICKS = 18;
    /** A stinger that cannot reach its point in this long gives the sting back (ticks). */
    static final int GIVE_BACK = 50;
    /** The sting's damage (health points) and its poison (ticks). */
    public static final float STING = 1.0F;
    public static final int POISON = 40;

    enum Step {
        TAKEOFF, ORBIT, TO_CLING, LANDING, CLINGING, DIVING, BACK
    }

    private final HoneyBeeEntity bee;
    private final AngryBeeSwarm swarm;
    private Step step = Step.ORBIT;
    private int ticks;
    private Vec3 from = Vec3.ZERO, off = Vec3.ZERO, vel = Vec3.ZERO;
    private final double radius, lift, spin;
    private double angle;
    private int point = -1;
    @Nullable
    private LivingEntity on;
    /** Whether the swarm's sting it was handed is still to come (given, given back or it died: no longer). */
    private boolean owes;

    BeeDefender(HoneyBeeEntity bee, AngryBeeSwarm swarm) {
        this.bee = bee;
        this.swarm = swarm;
        var r = bee.getRandom();
        radius = 0.9 + r.nextDouble() * 0.6;
        lift = -0.2 + r.nextDouble() * 0.5;
        spin = (0.08 + r.nextDouble() * 0.08) * (r.nextBoolean() ? 1 : -1);
        angle = r.nextDouble() * Math.PI * 2;
        Vec3 out = bee.perchOut();
        if (out != null) {                       // sitting on the comb: off it first, as any bee takes off
            step = Step.TAKEOFF;
            from = bee.position();
            off = from.add(out.scale(HoneyBeeEntity.OFF));
            bee.act(HoneyBeeEntity.TAKEOFF);
        } else {
            bee.act(HoneyBeeEntity.HOVER);
        }
    }

    AngryBeeSwarm swarm() {
        return swarm;
    }

    /** Whether it is free to take the next sting: circling its target. */
    boolean ready() {
        return step == Step.ORBIT && !bee.goingIn();
    }

    /** The next stinger of a hive's swarm: of its defenders circling, the nearest to the target. */
    @Nullable
    static BeeDefender nextStinger(ServerLevel level, BlockPos hive, LivingEntity target) {
        BeeDefender best = null;
        double far = Double.MAX_VALUE;
        for (HoneyBeeEntity b : HiveBees.outOf(level, hive)) {
            BeeDefender d = b.defender();
            if (d != null && d.ready()) {
                double dist = b.distanceToSqr(target);
                if (dist < far) {
                    far = dist;
                    best = d;
                }
            }
        }
        return best;
    }

    /** The swarm hands it a sting: onto the target's body, or a dive at a runner's face. */
    void sting(LivingEntity target, boolean running) {
        ticks = 0;
        owes = true;
        if (!running) {
            point = swarm.claimPoint();
            if (point >= 0) {
                step = Step.TO_CLING;
                return;
            }
        }
        step = Step.DIVING;
        from = bee.position();
        bee.act(HoneyBeeEntity.DIVE);
    }

    // ---------------------------------------------------------------- its tick (the server's)

    void tick(ServerLevel level) {
        if (swarm.isRemoved()) {
            bee.discard();
            return;
        }
        LivingEntity target = swarm.target(level);
        boolean after = swarm.chasing() && target != null && !bee.goingIn();
        ticks++;
        switch (step) {
            case TAKEOFF -> {
                double t = ease(ticks / (double) HoneyBeeEntity.TAKEOFF_TICKS);
                bee.place(from.lerp(off, t));
                if (ticks >= HoneyBeeEntity.TAKEOFF_TICKS) {
                    bee.leavePerch();
                    next(Step.ORBIT);
                    bee.act(HoneyBeeEntity.HOVER);
                }
            }
            case ORBIT -> {
                if (!after) {
                    next(Step.BACK);
                    return;
                }
                angle += spin;
                Vec3 eye = target.getEyePosition();
                Vec3 p = eye.add(Math.cos(angle) * radius, lift + 0.2 * Math.sin(ticks * 0.21 + angle), Math.sin(angle) * radius);
                steer(level, p);
                flying(eye);
            }
            case TO_CLING -> {
                if (!after || ticks > GIVE_BACK) {
                    giveBack();
                    return;
                }
                Vec3 approach = place(target, point, 1.0F).add(normal(target, point, 1.0F).scale(0.3));
                steer(level, approach);
                flying(target.getEyePosition());
                if (bee.position().distanceTo(approach) < 0.15) {
                    next(Step.LANDING);
                    from = bee.position();
                    on = target;
                    bee.act(HoneyBeeEntity.LAND);
                }
            }
            case LANDING -> {
                if (target == null || target != on) {
                    giveBack();
                    return;
                }
                double t = ease(ticks / (double) HoneyBeeEntity.LAND_TICKS);
                bee.place(from.lerp(place(target, point, 1.0F), t));
                if (ticks >= HoneyBeeEntity.LAND_TICKS) {
                    next(Step.CLINGING);
                    bee.ride(target, point);
                    bee.act(HoneyBeeEntity.CLING);
                }
            }
            case CLINGING -> {
                LivingEntity rode = on;
                if (rode == null || !rode.isAlive() || rode.isRemoved()) {
                    die();
                    return;
                }
                bee.place(place(rode, point, 1.0F));
                if (ticks == CLING_HIT) {
                    hit(level, rode);
                }
                if (ticks >= CLING_TICKS) {
                    die();
                }
            }
            case DIVING -> {
                if (ticks <= DIVE_HIT && target != null) {
                    Vec3 face = target.getEyePosition().add(target.getLookAngle().scale(0.25));
                    bee.place(from.lerp(face, ease(ticks / (double) DIVE_HIT)));
                    bee.faceWay(face.subtract(from), 20.0F);
                    if (ticks == DIVE_HIT) {
                        hit(level, target);
                        vel = face.subtract(from).normalize().scale(0.15).add(0, 0.05, 0);
                    }
                } else {
                    vel = vel.scale(0.8);
                    bee.place(bee.position().add(vel));
                }
                if (ticks >= DIVE_TICKS) {
                    die();
                }
            }
            case BACK -> {
                Vec3 to = swarm.position();
                steer(level, to);
                flying(to);
                if (bee.position().distanceTo(to) < 0.5 || ticks > 200) {
                    bee.discard();                // back in the cloud
                }
            }
        }
    }

    private void next(Step s) {
        step = s;
        ticks = 0;
    }

    /** Whether its sting is still on its way (the swarm hands out the next only once none is). */
    boolean owesSting() {
        return owes && bee.isAlive() && !bee.isRemoved();
    }

    private void giveBack() {
        owes = false;
        swarm.freePoint(point);
        point = -1;
        on = null;
        swarm.stingAgain();
        next(Step.ORBIT);
        bee.act(HoneyBeeEntity.HOVER);
    }

    /** The sting: its damage and poison, the sound. Given only within reach of the target's body. */
    private void hit(ServerLevel level, LivingEntity target) {
        if (Math.sqrt(target.getBoundingBox().distanceToSqr(bee.position())) > 0.6) {
            return;
        }
        owes = false;
        // a creative player is stung (the sound, the stinger lost) but never hurt
        boolean unhurt = target instanceof Player p && (p.isCreative() || p.isSpectator());
        boolean hurt = !unhurt && target.hurt(level.damageSources().sting(bee), STING);
        if (hurt && level.getDifficulty() != Difficulty.EASY && level.getDifficulty() != Difficulty.PEACEFUL) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, POISON, 0), bee);
        }
        level.playSound(null, target.getX(), target.getEyeY(), target.getZ(), SoundEvents.BEE_STING, SoundSource.HOSTILE, 1.0F, 1.0F);
        swarm.stung();
    }

    /** Its barbed sting stays: it pulls free and drops off dying. */
    private void die() {
        owes = false;
        swarm.freePoint(point);
        point = -1;
        on = null;
        bee.unride();
        bee.kill();
    }

    /** Flies toward {@code p} with a top speed and a turn of speed (no route: it keeps out of blocks, rising past them). */
    private void steer(ServerLevel level, Vec3 p) {
        Vec3 at = bee.position();
        Vec3 way = p.subtract(at);
        double d = way.length();
        Vec3 want = d < 1.0E-4 ? Vec3.ZERO : way.scale(Math.min(TOP, d * 0.5) / d);
        Vec3 change = want.subtract(vel);
        if (change.length() > ACCEL) {
            change = change.scale(ACCEL / change.length());
        }
        vel = vel.add(change);
        Vec3 next = at.add(vel);
        if (!HoverFlight.fits(level, HoverFlight.BEE.body(next))) {
            Vec3 up = at.add(0, Math.max(0.1, vel.length()), 0);
            if (HoverFlight.fits(level, HoverFlight.BEE.body(up))) {
                next = up;
            } else {
                next = at;
            }
            vel = Vec3.ZERO;
        }
        bee.place(next);
    }

    /** Its clip and its heading in flight: cruising along its way, hovering facing {@code look}. */
    private void flying(Vec3 look) {
        double speed = vel.length();
        byte d = bee.doing();
        bee.act(d == HoneyBeeEntity.CRUISE ? (speed < 0.09 ? HoneyBeeEntity.HOVER : HoneyBeeEntity.CRUISE)
                : (speed > 0.13 ? HoneyBeeEntity.CRUISE : HoneyBeeEntity.HOVER));
        if (speed > 0.13) {
            bee.faceWay(vel, (float) Mth.clamp(-Math.toDegrees(Math.atan2(vel.y, vel.horizontalDistance())), -30.0, 30.0));
        } else {
            bee.faceWay(look.subtract(bee.position()), 0.0F);
        }
    }

    private static double ease(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // ---------------------------------------------------------------- where a cling point is (both sides)

    private static Vec3 local(Entity on, int i) {
        float[] p = POINTS[Mth.clamp(i, 0, POINTS.length - 1)];
        float sx = on.getBbWidth() / 0.6F, sy = on.getBbHeight() / 1.8F;
        return new Vec3(p[0] * sx, p[1] * sy, p[2] * sx);
    }

    private static float yaw(Entity on, float partialTick) {
        return on instanceof LivingEntity l ? Mth.rotLerp(partialTick, l.yBodyRotO, l.yBodyRot) : on.getViewYRot(partialTick);
    }

    /** A body-space way (x right, y up, z forward) turned to the world by the body's heading. */
    private static Vec3 turn(Vec3 v, float yawDegrees) {
        double a = Math.toRadians(yawDegrees);
        double fx = -Math.sin(a), fz = Math.cos(a), rx = -Math.cos(a), rz = -Math.sin(a);
        return new Vec3(rx * v.x + fx * v.z, v.y, rz * v.x + fz * v.z);
    }

    /** Where a bee's feet are on cling point {@code i} of {@code on}, in the world. */
    public static Vec3 place(Entity on, int i, float partialTick) {
        return on.getPosition(partialTick).add(turn(local(on, i), yaw(on, partialTick)));
    }

    /** The way out of {@code on}'s body at cling point {@code i}, in the world. */
    public static Vec3 normal(Entity on, int i, float partialTick) {
        float[] p = POINTS[Mth.clamp(i, 0, POINTS.length - 1)];
        return turn(new Vec3(p[3], p[4], p[5]).normalize(), yaw(on, partialTick));
    }

    /** A clinging bee's body turn: its back out of the body, its head up it (or out along a shoulder). */
    public static Quaternionf clingTurn(Entity on, int i, float partialTick) {
        Vec3 n = normal(on, i, partialTick);
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 head = up.subtract(n.scale(up.dot(n)));
        if (head.lengthSqr() < 0.04) {
            head = new Vec3(n.x, 0, n.z);
        }
        return HoneyBeeEntity.turnOf(head, n);
    }
}
