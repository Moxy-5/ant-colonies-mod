package com.antcolonies.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** An insect that can be seen is never left out ({@link OutOfSight}), and one shut in by solid blocks is. */
class OutOfSightTest {
    private static final int SIZE = 32;

    /** Worlds of random blocks, from nearly open to more than half full: wherever a line gets through, she is drawn. */
    @Test
    void whoeverCanBeSeenIsDrawn() {
        Random random = new Random(5);
        int seen = 0, hidden = 0, drawnUnseen = 0;
        for (int world = 0; world < 6000; world++) {
            boolean[] blocks = new boolean[SIZE * SIZE * SIZE];
            double full = 0.02 + 0.6 * random.nextDouble();
            for (int i = 0; i < blocks.length; i++) {
                blocks[i] = random.nextDouble() < full;
            }
            OutOfSight.Ground ground = (x, y, z) -> x >= 0 && y >= 0 && z >= 0 && x < SIZE && y < SIZE && z < SIZE && blocks[(y * SIZE + z) * SIZE + x];
            Vec3 ant = somewhere(random), eye = somewhere(random);
            double half = 0.3 + 0.7 * random.nextDouble();
            AABB box = AABB.ofSize(ant, 2 * half, 2 * half, 2 * half);
            boolean gone = OutOfSight.hidden(ground, box, eye, false);
            boolean line = false;
            for (int i = 0; i < 300 && !line; i++) {
                // (the eye may have moved a little since it was asked)
                Vec3 from = i % 2 == 0 ? eye : eye.add(moved(random), moved(random), moved(random));
                Vec3 to = new Vec3(Mth.lerp(random.nextDouble(), box.minX, box.maxX), Mth.lerp(random.nextDouble(), box.minY, box.maxY),
                        Mth.lerp(random.nextDouble(), box.minZ, box.maxZ));
                line = clear(ground, from, to);
            }
            assertFalse(gone && line, "world " + world + ": in sight from " + eye + " at " + ant + ", but left out");
            seen += line ? 1 : 0;
            hidden += gone ? 1 : 0;
            drawnUnseen += !line && !gone ? 1 : 0;
        }
        System.out.println("[out of sight] " + seen + " in sight, " + hidden + " left out, " + drawnUnseen + " drawn though no line was found");
        assertTrue(seen > 500 && hidden > 500, seen + " in sight, " + hidden + " left out");
    }

    /** A room under the ground: nobody in it is drawn, until one block above is dug. */
    @Test
    void aClosedRoomIsLeftOutUntilItIsOpened() {
        AABB ant = AABB.ofSize(new Vec3(0.5, -4.5, 0.5), 1.4, 1.2, 1.4);
        Vec3 eye = new Vec3(2.5, 6.0, 1.5);
        OutOfSight.Ground closed = (x, y, z) -> y < 0 && !(Math.abs(x) <= 2 && Math.abs(z) <= 2 && y >= -5 && y <= -3);
        assertTrue(OutOfSight.hidden(closed, ant, eye, false));
        OutOfSight.Ground open = (x, y, z) -> closed.solid(x, y, z) && !(x == 1 && z == 0);
        assertFalse(OutOfSight.hidden(open, ant, eye, false));
        // one who flies in the ground sees out of the blocks about them
        assertFalse(OutOfSight.hidden(closed, ant, new Vec3(0.5, -10.5, 0.5), true));
        assertFalse(OutOfSight.hidden(closed, ant, new Vec3(0.5, 0.2, 9.5), true));
    }

    private static double moved(Random random) {
        return (random.nextDouble() * 2 - 1) * OutOfSight.EYE_MOVED;
    }

    private static Vec3 somewhere(Random random) {
        return new Vec3(2 + (SIZE - 4) * random.nextDouble(), 2 + (SIZE - 4) * random.nextDouble(), 2 + (SIZE - 4) * random.nextDouble());
    }

    /** Walks the line from block to block, each side it goes through in turn, so that it cannot slip past a corner. */
    private static boolean clear(OutOfSight.Ground ground, Vec3 from, Vec3 to) {
        double[] a = {from.x, from.y, from.z}, way = {to.x - from.x, to.y - from.y, to.z - from.z};
        int[] at = {Mth.floor(from.x), Mth.floor(from.y), Mth.floor(from.z)};
        while (!ground.solid(at[0], at[1], at[2])) {
            int axis = -1;
            double nearest = 1.0;
            for (int k = 0; k < 3; k++) {
                double t = way[k] == 0 ? 2.0 : ((way[k] > 0 ? at[k] + 1 : at[k]) - a[k]) / way[k];
                if (t < nearest) {
                    nearest = t;
                    axis = k;
                }
            }
            if (axis < 0) {
                return true;
            }
            at[axis] += way[axis] > 0 ? 1 : -1;
        }
        return false;
    }
}
