package com.antcolonies.savanna.client;

import net.minecraft.world.phys.Vec3;

/**
 * The way a squirt of water flies: thrown from a place so that it comes down exactly at another ({@link #between}). Only arithmetic, so a unit test
 * can run it without the game. Blocks and ticks.
 */
record WaterArc(Vec3 from, Vec3 speed, double ticks) {
    /** The fall's pull (blocks a tick, each tick): Minecraft's own for a particle of gravity 1. */
    static final double PULL = 0.04;

    /** The throw from one place to another: the further, the longer it flies and the higher it bows; the stronger (0 to 1), the faster and flatter (my picks). */
    static WaterArc between(Vec3 from, Vec3 to, double strength) {
        Vec3 way = to.subtract(from);
        double ticks = Math.max(2.0, (2.0 + 2.0 * way.length()) / (0.8 + 0.4 * strength));
        return new WaterArc(from, way.scale(1.0 / ticks).add(0.0, PULL * ticks / 2.0, 0.0), ticks);
    }

    /** Where the water is so many ticks after it was thrown. */
    Vec3 at(double t) {
        return new Vec3(from.x + speed.x * t, from.y + speed.y * t - PULL * t * t / 2.0, from.z + speed.z * t);
    }
}
