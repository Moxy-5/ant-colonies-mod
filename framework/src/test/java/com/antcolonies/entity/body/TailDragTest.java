package com.antcolonies.entity.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The dragged tail (the Animal Maker Engine step 2, stage A, 2026-11-19): on flat ground going straight it lies exactly
 * as the model's rest pose; round a turn it trails after the hips and then eases straight; with the hips a block up it
 * drapes down from them, never into the ground, no joint past its bend; raised a block in one go, it hangs from the
 * hips rather than jumping with them, and walked on over the step it slides up and lies on top. The numbers are the
 * monitor's (its tail in model pixels, drawn at three quarters size; places in blocks).
 */
class TailDragTest {
    /** Blocks per model pixel at the monitor's drawn size. */
    private static final double PB = 0.75 / 16.0;
    private static final double[] LENGTH = {4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4};
    /** The monitor's rest heights, worked out from its tail bones' rest turns (base 11 px up). */
    private static final double[] REST = {10.36, 9.24, 7.81, 6.25, 4.74, 3.46, 2.59, 2.19, 1.86, 1.53, 1.20, 0.87};
    private static final double[] LOWEST = new double[12];

    static {
        for (int i = 0; i < 12; i++) {
            LOWEST[i] = 4.6 - 4.0 * (i + 1) / 12 + 0.25;
        }
    }

    private static final long FRAME = 50_000_000L;   // a frame every 0.05 s

    private static TailDrag drag() {
        return new TailDrag(LENGTH, REST, LOWEST);
    }

    /** How steep each piece lies (degrees, its far end up positive). */
    private static double[] pitches(TailDrag t) {
        double[] p = new double[t.pieces()];
        for (int i = 1; i <= t.pieces(); i++) {
            double dx = t.x(i) - t.x(i - 1), dy = t.y(i) - t.y(i - 1), dz = t.z(i) - t.z(i - 1);
            p[i - 1] = Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        }
        return p;
    }

    /** No joint lower than its thickness over the ground under it, no piece too steep, no joint bent past its most. */
    private static void lies(TailDrag t, TailDrag.Ground ground, String when) {
        double[] p = pitches(t);
        for (int i = 1; i <= t.pieces(); i++) {
            double floor = ground.at(t.x(i), t.z(i)) + Math.min(LOWEST[i - 1], REST[i - 1]) * PB;
            assertTrue(t.y(i) >= floor - 1.0E-9, when + ": joint " + i + " at " + t.y(i) + " under its floor " + floor);
            assertTrue(Math.abs(p[i - 1]) <= TailDrag.MAX_STEEP + 1.0E-6, when + ": piece " + i + " lies " + p[i - 1]);
            if (i > 1) {
                assertTrue(Math.abs(p[i - 1] - p[i - 2]) <= TailDrag.MAX_JOINT + 1.0E-6, when + ": joint " + i + " bends " + (p[i - 1] - p[i - 2]));
            }
        }
    }

    @Test
    void flatAndStraightItLiesAsTheModelHasIt() {
        TailDrag t = drag();
        TailDrag.Ground flat = (x, z) -> 0.0;
        long now = 1;
        for (int f = 0; f < 60; f++, now += FRAME) {
            // walking forward (-z) half a pixel a frame, the tail behind (+z)
            t.update(flat, 0, 11 * PB, -0.5 * PB * f, 0, 1, 0, PB, true, now);
            for (int i = 1; i <= 12; i++) {
                assertEquals(REST[i - 1] * PB, t.y(i), 1.0E-9, "joint " + i + " at frame " + f);
                assertEquals(0, t.x(i), 1.0E-12, "joint " + i + " stays in line");
            }
        }
        assertEquals(1.0, t.weight(), 1.0E-9);
    }

    @Test
    void roundATurnItTrailsThenStraightens() {
        TailDrag t = drag();
        TailDrag.Ground flat = (x, z) -> 0.0;
        long now = 1;
        t.update(flat, 0, 11 * PB, 0, 0, 1, 0, PB, true, now);
        double tipX = t.x(12);
        // the hips turn a right angle on the spot: backward is now +x
        t.update(flat, 0, 11 * PB, 0, 1, 0, 0, PB, true, now += FRAME);
        double base = Math.toDegrees(Math.atan2(t.z(1) - t.z(0), t.x(1) - t.x(0)));
        assertTrue(Math.abs(base) <= TailDrag.MAX_SIDE + 1.0E-6, "the base follows the hips within a joint's reach: " + base);
        assertTrue(t.z(12) > 25 * PB, "the tip still lies back along the old line: z " + t.z(12) / PB + " px");
        assertTrue(Math.abs(t.x(12) - tipX) < t.x(6), "the tip has hardly moved, the base most");
        lies(t, flat, "just turned");
        for (int f = 0; f < 400; f++) {
            t.update(flat, 0, 11 * PB, 0, 1, 0, 0, PB, true, now += FRAME);
        }
        assertTrue(t.x(12) > 40 * PB && Math.abs(t.z(12)) < 1.5 * PB,
                "after 20 s standing it lies straight back: " + t.x(12) / PB + ", " + t.z(12) / PB + " px");
    }

    @Test
    void withTheHipsABlockUpItDrapesDownNeverIntoTheGround() {
        TailDrag t = drag();
        // a block under the hips, its edge 3 px behind them; low ground behind
        TailDrag.Ground step = (x, z) -> z < 3 * PB ? 1.0 : 0.0;
        long now = 1;
        for (int f = 0; f < 40; f++, now += FRAME) {
            t.update(step, 0, 1 + 11 * PB, 0, 0, 1, 0, PB, true, now);
            lies(t, step, "frame " + f);
        }
        assertEquals(REST[11] * PB, t.y(12), 0.1 * PB, "the tip lies on the low ground as at rest");
        assertTrue(pitches(t)[2] < -20, "a piece over the edge tips down: " + pitches(t)[2]);
    }

    @Test
    void raisedABlockAtOnceItHangsFromTheHipsThenSlidesUpOverTheEdge() {
        TailDrag t = drag();
        // a block ahead: its face 12 px in front of the tail's base (the box steps up onto it with its middle still short of it)
        TailDrag.Ground step = (x, z) -> z < -12 * PB ? 1.0 : 0.0;
        long now = 1;
        t.update(step, 0, 11 * PB, 0, 0, 1, 0, PB, true, now);
        // the hips are a block up in one frame (the box stepping up), the tail still behind on the low ground
        t.update(step, 0, 1 + 11 * PB, -0.5 * PB, 0, 1, 0, PB, true, now += FRAME);
        assertTrue(t.y(12) < 2 * PB, "the tip has not jumped up a block with the hips: " + t.y(12) / PB + " px");
        assertTrue(pitches(t)[0] < -25, "the base hangs down from the hips: " + pitches(t)[0]);
        lies(t, step, "just stepped up");
        // walking on, half a pixel a frame, until the whole tail is over the block
        for (int f = 2; f < 200; f++) {
            t.update(step, 0, 1 + 11 * PB, -0.5 * PB * f, 0, 1, 0, PB, true, now += FRAME);
            for (int i = 1; i <= 12; i++) {
                assertTrue(t.y(i) >= step.at(t.x(i), t.z(i)), "frame " + f + ": joint " + (i) + " inside the block");
            }
        }
        for (int i = 1; i <= 12; i++) {
            assertEquals(1 + REST[i - 1] * PB, t.y(i), 0.02 * PB, "joint " + i + " lies on top as at rest");
        }
    }

    /**
     * Come down a block (stage C, 2026-11-19): the hips go down off the edge with the tail still on top behind them. The
     * tail slants up from the hips over the edge and lies on the top, never through the block (as it went, the game films
     * showed), never arched up over it, and never bent a right angle or more at a joint (the drawing then turns a piece
     * over: the user saw it "flipping upside down"), and no joint snapping round from one frame to the next; then it
     * slides off as it walks on and lies on the low ground as at rest. Played at 20 and at 60 frames a second (the game
     * draws at its own rate), the hips tipped nose down as they go over the edge as in the climb down clip.
     */
    @Test
    void comeDownABlockItSlantsOverTheEdgeNeverThroughTheBlock() {
        comeDown(20);
        comeDown(60);
    }

    private static void comeDown(int fps) {
        TailDrag t = drag();
        // the block it came off behind it: its face (on a block border, as in the game) 10 px behind where the tail's
        // base ends up
        double off = 1.0 - 10 * PB;
        TailDrag.Ground step = (x, z) -> z > 1.0 ? 1.0 : 0.0;
        long frame = 1_000_000_000L / fps, now = 1;
        double[] bends = new double[12];
        // the hips walk forward 20 px and down a block in 2 s (the climb down), then on along the low ground at 10 px a second
        for (int f = 0; f <= 12 * fps; f++, now += frame) {
            double s = (double) f / fps, along = Math.min(s, 2.0) / 2.0;
            double bz = off + 20 * PB * (1 - along) - 10 * PB * Math.max(0, s - 2.0), by = 11 * PB + (1 - along);
            double pitch = 45 * Math.sin(Math.PI * Math.min(1, s / 2.2));     // the hips' tilt, the tail end up
            t.update(step, 0, by, bz, 0, 1, pitch, PB, true, now);
            String when = fps + " fps, " + String.format("%.2f", s) + " s";
            double[] p = pitches(t);
            for (int i = 1; i <= 12; i++) {
                double bend = p[i - 1] - (i > 1 ? p[i - 2] : pitch);
                if (fps == 60 && f > 0) {
                    assertTrue(Math.abs(bend - bends[i - 1]) < 25, when + ": joint " + i + " snaps from " + bends[i - 1] + " to " + bend);
                }
                bends[i - 1] = bend;
            }
            for (int i = 1; i <= 12; i++) {
                assertTrue(t.y(i) >= step.at(t.x(i), t.z(i)) - 1.0E-9, when + ": joint " + i + " inside the block");
                double my = (t.y(i) + t.y(i - 1)) / 2, mz = (t.z(i) + t.z(i - 1)) / 2;
                assertTrue(my >= step.at(0, mz) - 0.5 * PB, when + ": piece " + i + " through the block");
                assertTrue(Math.abs(bends[i - 1]) < TailDrag.MAX_FOLD + 1.0E-6, when + ": joint " + i + " bent " + bends[i - 1]);
                // down, what still lies on the block lies on it, not arched up over it
                if (s >= 2.0 && t.z(i) > 1.0 + PB) {
                    assertTrue(t.y(i) <= 1 + (LOWEST[i - 1] + 1.5) * PB, when + ": joint " + i + " arched "
                            + (t.y(i) - 1) / PB + " px over the block");
                }
            }
        }
        for (int i = 1; i <= 12; i++) {
            assertEquals(REST[i - 1] * PB, t.y(i), 0.02 * PB, fps + " fps: joint " + i + " lies on the low ground as at rest");
        }
    }

    /** Swimming under the surface (hiding after a scare), the tail stays down with the hips, not up at the surface (2026-11-19). */
    @Test
    void swimmingUnderTheTailStaysDownWithTheHips() {
        TailDrag t = drag();
        TailDrag.Ground water = new TailDrag.Ground() {
            @Override
            public double at(double x, double z) {
                return -3.0;
            }

            @Override
            public double afloat(double x, double z) {
                return -0.1;
            }
        };
        long now = 1;
        for (int f = 0; f < 60; f++, now += FRAME) {
            t.update(water, 0, -1.0, -0.5 * PB * f, 0, 1, 0, PB, true, now);
        }
        double[] p = pitches(t);
        for (int i = 1; i <= 12; i++) {
            assertTrue(t.y(i) < -0.6, "joint " + i + " at " + t.y(i) + " floated up from the sunk hips");
            assertTrue(Math.abs(p[i - 1]) < 15, "piece " + i + " lies " + p[i - 1]);
        }
    }

    /**
     * The hips sunk under their rest height over the bank (sliding over the lip into the water, 2026-11-22): the tail never
     * arches up from its root, every joint at or under it, and still out of the ground.
     */
    @Test
    void hipsSunkOverTheGroundTheTailNeverArchesUpFromTheRoot() {
        TailDrag t = new TailDrag(LENGTH, REST, LOWEST, 11.0);
        TailDrag.Ground flat = (x, z) -> 0.0;
        long now = 1;
        for (int f = 0; f < 60; f++, now += FRAME) {
            double sink = Math.min(1.0, f / 30.0);           // the root easing from its rest height down to 5 px
            t.update(flat, 0, (11.0 - 6.0 * sink) * PB, -0.5 * PB * f, 0, 1, 15.0 * sink, PB, true, now);
            lies(t, flat, "frame " + f);
        }
        for (int i = 1; i <= 12; i++) {
            assertTrue(t.y(i) <= t.y(0) + 1.0E-6, "joint " + i + " at " + t.y(i) + " over the root at " + t.y(0));
        }
        // and on flat ground at its rest height the root changes nothing: it lies as the model has it
        TailDrag rest = new TailDrag(LENGTH, REST, LOWEST, 11.0);
        now = 1;
        for (int f = 0; f < 60; f++, now += FRAME) {
            rest.update(flat, 0, 11.0 * PB, -0.5 * PB * f, 0, 1, 0.0, PB, true, now);
        }
        for (int i = 1; i <= 12; i++) {
            assertEquals(REST[i - 1] * PB, rest.y(i), 1.0E-3, "joint " + i);
        }
    }

    /**
     * Walking off a level bank into the water (its top a little over the surface), the hips sinking to float: the tail runs
     * from its root up over the lip like a rope, never dipping to the surface and climbing back out over the lip (a W from
     * the side, the user's ask after the walk-in's film, BUGS 278, 2026-11-22).
     */
    @Test
    void walkingOffALowBankTheTailRunsUpToTheLipWithNoDip() {
        TailDrag t = new TailDrag(LENGTH, REST, LOWEST, 11.0);
        TailDrag.Ground bank = new TailDrag.Ground() {
            @Override
            public double at(double x, double z) {
                return z > 0 ? 0.0 : -2.0;          // the bank behind (+z), the bottom two blocks down ahead
            }

            @Override
            public double afloat(double x, double z) {
                return z > 0 ? Double.NaN : -0.15;   // floats a little under the bank's top
            }
        };
        long now = 1;
        for (int f = 0; f <= 120; f++, now += FRAME) {
            double rz = 0.6 - 3.0 * f / 120.0;                                  // the root from over the bank out 2.4 blocks
            double sink = Math.min(1.0, Math.max(0.0, (0.6 - rz) / 2.0));
            double by = 11.0 * PB + (-0.17 - 11.0 * PB) * sink;                // down to floating
            t.update(bank, 0, by, rz, 0, 1, 15.0 * Math.sin(Math.PI * sink), PB, true, now);
            lies(t, bank, "frame " + f);
            for (int i = 1; i < 12; i++) {
                double front = Double.NEGATIVE_INFINITY, back = Double.NEGATIVE_INFINITY;
                for (int j = 0; j < i; j++) {
                    front = Math.max(front, t.y(j));
                }
                for (int j = i + 1; j <= 12; j++) {
                    back = Math.max(back, t.y(j));
                }
                assertTrue(t.y(i) >= Math.min(front, back) - 0.5 * PB, "frame " + f + ": joint " + i + " at "
                        + String.format("%.3f", t.y(i)) + " dips under the joints before (" + String.format("%.3f", front)
                        + ") and after (" + String.format("%.3f", back) + ") it");
            }
        }
    }

    /** Off a bank two blocks over the water the tail is not laid as a rope to the top: it floats out and hangs down the face. */
    @Test
    void offAHighBankTheTailStillFloatsAndHangsDownTheFace() {
        TailDrag t = new TailDrag(LENGTH, REST, LOWEST, 11.0);
        TailDrag.Ground bank = new TailDrag.Ground() {
            @Override
            public double at(double x, double z) {
                return z > 0 ? 2.0 : -1.0;
            }

            @Override
            public double afloat(double x, double z) {
                return z > 0 ? Double.NaN : -0.15;
            }
        };
        long now = 1;
        for (int f = 0; f <= 60; f++, now += FRAME) {
            t.update(bank, 0, -0.17, -0.6 - 0.6 * f / 60.0, 0, 1, 0.0, PB, true, now);      // swimming out from the face
        }
        for (int i = 1; i <= 2; i++) {          // the joints by the root float (laid as a rope, they rose toward the top)
            assertEquals(-0.15, t.y(i), 0.12, "joint " + i + " at z " + t.z(i));
        }
    }

    /**
     * Track mode (the rock python's body, 2026-12-02): led straight, round a quarter circle 1.5 blocks across and straight
     * on, every joint lies on the way the base went (a dragged rope cuts the bend's corner); then still, it stays there.
     * The python's numbers: 26 pieces of 4.2 model pixels at size 1.
     */
    @Test
    void inTrackModeTheBodyLiesOnTheWayItWent() {
        double pb = 1.0 / 16.0;
        double[] len = new double[26], rest = new double[26], low = new double[26];
        java.util.Arrays.fill(len, 4.2);
        java.util.Arrays.fill(rest, 3.0);
        java.util.Arrays.fill(low, 2.0);
        TailDrag snake = new TailDrag(len, rest, low).followingTrack(), rope = new TailDrag(len, rest, low);
        TailDrag.Ground flat = (x, z) -> 0.0;
        java.util.List<double[]> way = new java.util.ArrayList<>();
        long now = 1;
        double step = 0.04;          // blocks a frame (2.4 a second at 60 frames)
        // straight 3 blocks toward -z, a quarter circle of radius 1.5 turning toward -x, then 3 blocks on toward -x
        double r = 1.5, arc = Math.PI / 2 * r;
        for (double s = 0; s <= 3 + arc + 3; s += step, now += FRAME / 3) {
            double x, z, hx, hz;
            if (s < 3) {
                x = 0;
                z = -s;
                hx = 0;
                hz = 1;
            } else if (s < 3 + arc) {
                double a = (s - 3) / r;
                x = -r + r * Math.cos(a);
                z = -3 - r * Math.sin(a);
                hx = Math.sin(a);           // backward along the bend
                hz = Math.cos(a);
            } else {
                x = -r - (s - 3 - arc);
                z = -3 - r;
                hx = 1;
                hz = 0;
            }
            way.add(new double[] {x, z});
            snake.update(flat, x, 3 * pb, z, hx, hz, 0, pb, true, now);
            rope.update(flat, x, 3 * pb, z, hx, hz, 0, pb, true, now);
        }
        double snakeOff = 0, ropeOff = 0;
        for (int i = 1; i <= 26; i++) {
            snakeOff = Math.max(snakeOff, off(way, snake.x(i), snake.z(i)));
            ropeOff = Math.max(ropeOff, off(way, rope.x(i), rope.z(i)));
        }
        assertTrue(snakeOff < 0.05, "the body lies on its way: " + snakeOff + " off it at most");
        assertTrue(ropeOff > 3 * snakeOff, "(a dragged rope cuts the bend: " + ropeOff + ")");
        // still for two seconds: it does not straighten
        double[] tip = {snake.x(26), snake.z(26)};
        double[] last = way.get(way.size() - 1);
        for (int f = 0; f < 40; f++) {
            snake.update(flat, last[0], 3 * pb, last[1], 1, 0, 0, pb, true, now += FRAME);
        }
        assertEquals(tip[0], snake.x(26), 1.0E-6, "the tip stays where it lay");
        assertEquals(tip[1], snake.z(26), 1.0E-6, "the tip stays where it lay");
        // laid straight on asking (after a clip that gathered the body)
        snake.layStraight();
        snake.update(flat, last[0], 3 * pb, last[1], 1, 0, 0, pb, true, now += FRAME);
        assertEquals(last[1], snake.z(26), 1.0E-6, "laid straight behind the base");
    }

    /**
     * Round a hairpin tighter than a tail bends (radius 0.4: about 38 degrees a 4.2 px piece, the python starting a turn
     * from a standstill, the film 2026-12-02): every joint stays on the way, every frame, and none jumps between frames
     * (held to a tail's 20 degrees a joint, joints left the way and the next one's place flipped from one side of the
     * bend to the other: the tail tip flickered a block for a frame).
     */
    @Test
    void inTrackModeATightBendNeverFlickers() {
        double pb = 1.0 / 16.0;
        double[] len = new double[26], rest = new double[26], low = new double[26];
        java.util.Arrays.fill(len, 4.2);
        java.util.Arrays.fill(rest, 3.0);
        java.util.Arrays.fill(low, 2.0);
        TailDrag snake = new TailDrag(len, rest, low).followingTrack();
        TailDrag.Ground flat = (x, z) -> 0.0;
        java.util.List<double[]> way = new java.util.ArrayList<>();
        long now = 1;
        double step = 0.04, r = 0.4, arc = Math.PI * r;
        double[] before = null;
        double worstOff = 0, worstJump = 0;
        // 7 blocks toward -z, a half circle of radius 0.4 turning back, then 9 blocks back toward +z
        for (double s = 0; s <= 7 + arc + 9; s += step, now += FRAME / 3) {
            double x, z, hx, hz;
            if (s < 7) {
                x = 0;
                z = -s;
                hx = 0;
                hz = 1;
            } else if (s < 7 + arc) {
                double a = (s - 7) / r;
                x = -r + r * Math.cos(a);
                z = -7 - r * Math.sin(a);
                hx = Math.sin(a);
                hz = Math.cos(a);
            } else {
                x = -2 * r;
                z = -7 + (s - 7 - arc);
                hx = 0;
                hz = -1;
            }
            way.add(new double[] {x, z});
            snake.update(flat, x, 3 * pb, z, hx, hz, 0, pb, true, now);
            double[] at = new double[52];
            for (int i = 1; i <= 26; i++) {
                at[2 * i - 2] = snake.x(i);
                at[2 * i - 1] = snake.z(i);
                if (s > 7.5) {
                    worstOff = Math.max(worstOff, off(way, snake.x(i), snake.z(i)));
                }
            }
            if (before != null) {
                for (int k = 0; k < 52; k += 2) {
                    worstJump = Math.max(worstJump, Math.hypot(at[k] - before[k], at[k + 1] - before[k + 1]));
                }
            }
            before = at;
        }
        assertTrue(worstOff < 0.05, "the body lies on its way round the hairpin: " + worstOff + " off it at most");
        assertTrue(worstJump < 3 * step, "no joint jumps: one moved " + worstJump + " in a frame, the base " + step);
    }

    /**
     * Lying still after a corner with its clip swaying the base in place (a third of a block to each side, four seconds:
     * the python's idle at a corner, the film 2026-12-02), its track held: the tail's end stays where it lay, on the way it
     * came (unheld, the sway laid a tangle of track and the way back was forgotten: the tail's end flipped about).
     */
    @Test
    void inTrackModeASwayInPlaceLaysNoTrack() {
        double pb = 1.0 / 16.0;
        double[] len = new double[26], rest = new double[26], low = new double[26];
        java.util.Arrays.fill(len, 4.2);
        java.util.Arrays.fill(rest, 3.0);
        java.util.Arrays.fill(low, 2.0);
        TailDrag snake = new TailDrag(len, rest, low).followingTrack();
        TailDrag.Ground flat = (x, z) -> 0.0;
        long now = 1;
        double step = 0.04, r = 1.0, arc = Math.PI / 2 * r;
        double x = 0, z = 0;
        // 8 blocks toward -z, a quarter circle of radius 1 toward -x, 1 block on
        for (double s = 0; s <= 8 + arc + 1; s += step, now += FRAME / 3) {
            double hx, hz;
            if (s < 8) {
                x = 0;
                z = -s;
                hx = 0;
                hz = 1;
            } else if (s < 8 + arc) {
                double a = (s - 8) / r;
                x = -r + r * Math.cos(a);
                z = -8 - r * Math.sin(a);
                hx = Math.sin(a);
                hz = Math.cos(a);
            } else {
                x = -r - (s - 8 - arc);
                z = -8 - r;
                hx = 1;
                hz = 0;
            }
            snake.update(flat, x, 3 * pb, z, hx, hz, 0, pb, true, now);
        }
        double[] tip = {snake.x(26), snake.z(26)};
        snake.holdTrack(true);
        for (int f = 0; f < 240; f++) {
            double sway = 0.33 * Math.sin(f * 2 * Math.PI / 60.0);
            snake.update(flat, x, 3 * pb, z + sway, 1, 0, 0, pb, true, now += FRAME);
        }
        double moved = Math.hypot(snake.x(26) - tip[0], snake.z(26) - tip[1]);
        assertTrue(moved < 0.05, "the tail's end stays where it lay while the base sways in place: it moved " + moved);
        assertEquals(0.0, snake.x(26), 0.05, "the tail's end still lies on the way it came (the first straight)");
    }

    /**
     * Drawn twice a frame at two moments (the film's camera drew the python at the frame's own moment and again at the end
     * of the tick, 2026-12-02), the base steps on and back a little every frame: going back over the track takes it back
     * off, so the track stays the way the base went (unheld, it laid the steps back too: 7.6 blocks of track zigzagging over
     * 5 of ground, the body ran off its end and the tail's end lay along a scrap of it, folding forward a frame at a time).
     */
    @Test
    void inTrackModeStepsBackTakeTheTrackBackOff() {
        double pb = 1.0 / 16.0;
        double[] len = new double[26], rest = new double[26], low = new double[26];
        java.util.Arrays.fill(len, 4.2);
        java.util.Arrays.fill(rest, 3.0);
        java.util.Arrays.fill(low, 2.0);
        TailDrag snake = new TailDrag(len, rest, low).followingTrack();
        TailDrag.Ground flat = (x, z) -> 0.0;
        double body = 26 * 4.2 * pb, worst = 0;
        long now = 1, frame = 1_000_000_000L / 60;
        double perTick = 0.1, perFrame = perTick / 3.0;     // 2 blocks a second, 60 frames a second
        for (int f = 0; f < 450; f++, now += frame) {
            double s = f * perFrame, tickEnd = Math.ceil(s / perTick + 1.0E-9) * perTick;
            for (double at : new double[] {s, tickEnd}) {
                snake.update(flat, at, 3 * pb, 0, -1, 0, 0, pb, true, now);
                if (s > 9) {
                    worst = Math.max(worst, Math.abs(snake.x(26) - (at - body)) + Math.abs(snake.z(26)));
                }
            }
        }
        assertTrue(worst < 0.1, "the tail's end lies a body's length straight behind the base: it was off by " + worst);
    }

    /**
     * Climbing a block in track mode, its body bends round the block's top corner a body's thickness from it, its belly
     * on the edge: the drag looked for ground only under and behind each joint, so a joint just short of the edge sank
     * under its thickness and the thick body cut into the block's top corner (the python, 2026-12-02; then kept only that
     * thick over a line from the corner, a joint just past the face still lay low enough for its tipped belly to cut in).
     */
    @Test
    void inTrackModeABodyClimbingABlockDrapesOverItsEdge() {
        double pb = 1.0 / 16.0, lowest = 3.3 * pb;
        double[] len = new double[24], rest = new double[24], low = new double[24];
        java.util.Arrays.fill(len, 4.2);
        java.util.Arrays.fill(rest, 3.6);
        java.util.Arrays.fill(low, 3.3);
        TailDrag.Ground step = (x, z) -> x >= 6.0 ? 1.0 : 0.0;
        double worst = 0;
        // straight at the block, and slanting across its edge (as its slither's sway turns its pieces, 2026-12-02)
        for (double slant : new double[] {0.0, 40.0}) {
            TailDrag snake = new TailDrag(len, rest, low).followingTrack();
            double cx = Math.cos(Math.toRadians(slant)), cz = Math.sin(Math.toRadians(slant));
            long now = 1;
            for (double s = 0; s < 12 / cx; s += 0.04, now += FRAME / 3) {
                double bx = s * cx, bz = s * cz, by = (bx >= 6.0 ? 1.0 : 0.0) + 3.6 * pb;
                snake.update(step, bx, by, bz, -cx, -cz, 0, pb, true, now);
                for (int i = 1; i <= 24; i++) {
                    double past = 6.0 - snake.x(i);
                    if (bx >= 6.0 && past < lowest) {   // its head up: over the block, or within a body's thickness past its face
                        double least = 1.0 + Math.sqrt(lowest * lowest - Math.max(0.0, past) * Math.max(0.0, past));
                        worst = Math.max(worst, least - snake.y(i));
                    }
                }
            }
        }
        assertTrue(worst < 0.01, "the body bends round the block's top corner a body's thickness from it: a joint lay "
                + worst + " too close");
    }

    /** How far (x, z) lies from the way walked (blocks). */
    private static double off(java.util.List<double[]> way, double x, double z) {
        double best = Double.MAX_VALUE;
        for (int i = 1; i < way.size(); i++) {
            double[] a = way.get(i - 1), b = way.get(i);
            double ex = b[0] - a[0], ez = b[1] - a[1], l2 = ex * ex + ez * ez;
            double t = l2 < 1.0E-12 ? 0 : Math.max(0, Math.min(1, ((x - a[0]) * ex + (z - a[1]) * ez) / l2));
            best = Math.min(best, Math.hypot(x - a[0] - ex * t, z - a[1] - ez * t));
        }
        return best;
    }

    @Test
    void handedBackToTheClipItEasesOver() {
        TailDrag t = drag();
        TailDrag.Ground flat = (x, z) -> 0.0;
        long now = 1;
        t.update(flat, 0, 11 * PB, 0, 0, 1, 0, PB, true, now);
        t.update(flat, 0, 11 * PB, 0, 0, 1, 0, PB, false, now += FRAME);
        assertTrue(t.weight() > 0.5 && t.weight() < 1.0, "a moment later still mostly dragged: " + t.weight());
        for (int f = 0; f < 40; f++) {
            t.update(flat, 0, 11 * PB, 0, 0, 1, 0, PB, false, now += FRAME);
        }
        assertEquals(0.0, t.weight(), 1.0E-3);
    }
}
