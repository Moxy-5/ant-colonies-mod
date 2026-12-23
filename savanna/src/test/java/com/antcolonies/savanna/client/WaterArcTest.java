package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.world.phys.Vec3;

/** The squirt of water an elephant throws into its mouth ({@link WaterJet}). */
class WaterArcTest {
    /** Water thrown at a place comes down there, near and far, level, up and down: flown here step by step from its speed and the pull alone. */
    @Test
    void aSquirtArrivesWhereItIsAimed() {
        Vec3 from = new Vec3(10.3, 64.7, -5.2);
        for (double far : new double[] {0.2, 1, 3, 6}) {
            for (double slope : new double[] {0, 60, -60}) {
                for (double strength : new double[] {0, 0.5, 1}) {
                    double tilt = Math.toRadians(slope), flat = far * Math.cos(tilt);
                    Vec3 to = from.add(flat * 0.6, far * Math.sin(tilt), flat * 0.8);
                    WaterArc arc = WaterArc.between(from, to, strength);
                    String what = far + " blocks at " + slope + " degrees, strength " + strength;
                    int steps = 10000;
                    double dt = arc.ticks() / steps;
                    Vec3 at = from, speed = arc.speed();
                    for (int i = 0; i < steps; i++) {
                        speed = speed.add(0, -WaterArc.PULL * dt, 0);
                        at = at.add(speed.scale(dt));
                    }
                    assertTrue(at.distanceTo(to) < 0.1, what + ": flown, it misses by " + at.distanceTo(to));
                    assertTrue(arc.at(arc.ticks()).distanceTo(to) < 0.1, what + ": drawn, it misses by " + arc.at(arc.ticks()).distanceTo(to));
                    assertTrue(arc.at(0).distanceTo(from) < 1.0E-6, what + ": it does not leave from the start");
                }
            }
        }
    }
}
