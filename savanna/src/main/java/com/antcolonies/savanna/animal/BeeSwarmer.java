package com.antcolonies.savanna.animal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A real bee flying in a calm swarm's cloud (the bees' plan, stage 6, part B; its job {@code SWARMER}): it circles the
 * swarm's middle on its own orbit, drifting in and out and up and down, cruising when it has to catch up and hovering
 * when it is in its place ({@code hover_fly}, {@code cruise_fly}, the clips stage 3 already plays). It keeps out of
 * blocks, rising past them. Its swarm landing or gone, it is gone with the cloud.
 */
final class BeeSwarmer {
    /** Its top speed and how fast it changes speed (blocks a tick: a little quicker than its swarm, as a defender's). */
    static final double TOP = 0.3, ACCEL = 0.05;

    private final HoneyBeeEntity bee;
    private final BeeSwarm swarm;
    private final double radius, lift, spin;
    private double angle;
    private Vec3 vel = Vec3.ZERO;
    private int ticks;

    BeeSwarmer(HoneyBeeEntity bee, BeeSwarm swarm) {
        this.bee = bee;
        this.swarm = swarm;
        var r = bee.getRandom();
        radius = 1.0 + r.nextDouble() * 1.4;
        lift = -0.4 + r.nextDouble() * 0.8;
        spin = (0.04 + r.nextDouble() * 0.05) * (r.nextBoolean() ? 1 : -1);
        angle = r.nextDouble() * Math.PI * 2;
        bee.act(HoneyBeeEntity.HOVER);
    }

    BeeSwarm swarm() {
        return swarm;
    }

    void tick(ServerLevel level) {
        if (swarm.isRemoved() || swarm.state() >= BeeSwarm.LAND) {
            bee.discard();            // (in with the cloud)
            return;
        }
        ticks++;
        angle += spin;
        double r = radius * (1 + 0.25 * Math.sin(ticks * 0.05 + angle));
        Vec3 mid = swarm.position();
        Vec3 p = mid.add(Math.cos(angle) * r, lift + 0.4 * Math.sin(ticks * 0.13 + angle), Math.sin(angle) * r);
        steer(level, p);
        double speed = vel.length();
        byte d = bee.doing();
        bee.act(d == HoneyBeeEntity.CRUISE ? (speed < 0.09 ? HoneyBeeEntity.HOVER : HoneyBeeEntity.CRUISE)
                : (speed > 0.13 ? HoneyBeeEntity.CRUISE : HoneyBeeEntity.HOVER));
        Vec3 way = speed > 0.03 ? vel : p.subtract(mid);
        bee.faceWay(way, speed > 0.13 ? (float) Mth.clamp(-Math.toDegrees(Math.atan2(vel.y, vel.horizontalDistance())), -30.0, 30.0) : 0.0F);
    }

    private void steer(ServerLevel level, Vec3 p) {
        Vec3 at = bee.position();
        Vec3 way = p.subtract(at);
        double d = way.length();
        Vec3 want = d < 1.0E-4 ? Vec3.ZERO : way.scale(Math.min(TOP, d * 0.3) / d);
        Vec3 change = want.subtract(vel);
        if (change.length() > ACCEL) {
            change = change.scale(ACCEL / change.length());
        }
        vel = vel.add(change);
        Vec3 next = at.add(vel);
        if (!HoverFlight.fits(level, HoverFlight.BEE.body(next))) {
            Vec3 up = at.add(0, Math.max(0.1, vel.length()), 0);
            next = HoverFlight.fits(level, HoverFlight.BEE.body(up)) ? up : at;
            vel = Vec3.ZERO;
        }
        bee.place(next);
    }
}
