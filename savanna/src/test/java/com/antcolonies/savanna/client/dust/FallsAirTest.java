package com.antcolonies.savanna.client.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.junit.jupiter.api.Test;

/**
 * The highland's falls alive ({@link FallsAir}, {@link FallBow}) round falls made up here: foam and spray near, thinner far off, none past their reach or at the Particles
 * setting's Minimal, never more than the most; the rumble heard well before the roar, both growing evenly as one comes; the rainbow only in mist,
 * with the sun behind one, never in rain, at 42 degrees from the point straight opposite the sun. What it costs is printed.
 */
class FallsAirTest {
    /** A fall along x, {@code wide} columns, falling towards +z into a pool at 64. */
    private static List<FallsAir.Foot> fall(int wide, int drop) {
        List<FallsAir.Foot> out = new ArrayList<>();
        for (int x = 0; x < wide; x++) {
            out.add(new FallsAir.Foot(x - wide / 2, 64.89, 0, drop, 0, 1, true, true, x == 0 || x == wide - 1 ? 0.7 : 1));
        }
        return out;
    }

    private static final class Seen implements FallsAir.Out {
        final List<int[]> up = new ArrayList<>();
        final int[] let = new int[FallsAir.Part.values().length], most = new int[let.length];
        int now, mostUp;

        int foam() {
            return most[FallsAir.Part.FOAM.ordinal()];
        }

        @Override
        public void let(FallsAir.Part part, FallsAir.Foot foot, int life) {
            assertTrue(life >= part.least(foot) && life <= part.most(foot) && life >= 10, part + " lives " + life);
            assertTrue(foot.pool() || !part.pool, part + " on rock");
            let[part.ordinal()]++;
            up.add(new int[] {now + life, part.ordinal()});
        }

        /** Counts what is up now. */
        int count() {
            up.removeIf(p -> p[0] <= now);
            int[] of = new int[let.length];
            up.forEach(p -> of[p[1]]++);
            for (int i = 0; i < of.length; i++) {
                most[i] = Math.max(most[i], of[i]);
            }
            mostUp = Math.max(mostUp, up.size());
            return up.size();
        }
    }

    private static Seen run(List<FallsAir.Foot> feet, double z, double wanted) {
        FallsAir air = new FallsAir(new Random(5));
        Seen seen = new Seen();
        for (; seen.now < 400; seen.now++) {
            air.tick(feet, seen, seen.count(), 0, 66, z, wanted);
        }
        return seen;
    }

    private static int most(Seen seen, FallsAir.Part part) {
        return seen.most[part.ordinal()];
    }

    /** Neon's page keeps 8 puffs of foam, 3 of mist, 5 drops, 3 patches of froth and 2 rings up at every block of a cascade's foot; a great fall has half as many again. */
    @Test
    void theFootHoldsThePagesBank() {
        Seen little = run(fall(4, 2), 6, 1);
        int[] page = {32, 12, 20, 7, 4, 12, 8}; // (4 feet: foam, mist, drops, streaks 0.9 a block of drop, a lip each, froth, rings)
        for (FallsAir.Part part : FallsAir.Part.values()) {
            int want = page[part.ordinal()], got = most(little, part);
            assertTrue(got >= want * 0.9 && got <= want * 1.7 + 6, "a cascade's " + part + ": " + got + " up at most, the page has " + want);
        }
        List<FallsAir.Foot> great = fall(10, 10);
        Seen near = run(great, 12, 1), off = run(great, 50, 1), gone = run(great, 80, 1), half = run(great, 12, 0.5), none = run(great, 12, 0);
        assertTrue(near.foam() >= 108 && near.foam() <= 190, "a great fall's foam, 12 a foot: " + near.foam());
        assertTrue(most(near, FallsAir.Part.STREAK) >= 75 && most(near, FallsAir.Part.SPRAY) >= 40, "its streaks and mist: " + most(near, FallsAir.Part.STREAK) + ", " + most(near, FallsAir.Part.SPRAY));
        assertTrue(off.foam() < near.foam() * 0.7 && off.foam() > 0 && half.foam() < near.foam() * 0.75, "thinner far off and at Decreased: " + off.foam() + ", " + half.foam());
        assertEquals(0, most(off, FallsAir.Part.DROP) + most(off, FallsAir.Part.STREAK) + most(off, FallsAir.Part.RING), "the small parts are seen only near by");
        assertEquals(0, gone.mostUp + none.mostUp);
        List<FallsAir.Foot> rock = new ArrayList<>();
        fall(4, 6).forEach(f -> rock.add(new FallsAir.Foot(f.x(), 65, f.z(), f.drop(), 0, 1, false, true, 1)));
        Seen dry = run(rock, 6, 1);
        assertTrue(dry.foam() > 20 && most(dry, FallsAir.Part.FROTH) + most(dry, FallsAir.Part.RING) == 0, "on rock: foam, no froth or rings");
        long from = System.nanoTime();
        Seen huge = run(fall(400, 10), 12, 1);
        assertTrue(huge.mostUp <= FallsAir.MOST && huge.mostUp > FallsAir.MOST * 0.9, "the most: " + huge.mostUp);
        System.out.println(String.format(Locale.ROOT, "[falls] up at once: a cascade 4 wide %d, a great fall 10 wide %d (foam %d); 400 feet cost the rule %.3f ms a tick",
                little.mostUp, near.mostUp, near.foam(), (System.nanoTime() - from) / 4e8));
    }

    @Test
    void aFallIsHeardBeforeItIsSeen() {
        List<FallsAir.Foot> great = fall(10, 10);
        FallsAir.Heard h = new FallsAir.Heard();
        StringBuilder said = new StringBuilder("[falls] a fall of 10, 10 wide, heard (rumble, roar, round):");
        double deep = 0, loud = 0;
        for (int z = 110; z >= 2; z--) { // (walking up to it)
            FallsAir.heard(great, 0, 66, z, h);
            assertTrue(h.rumble >= deep - 1e-9 && h.roar >= loud - 1e-9, "quieter nearer, at " + z);
            assertTrue(h.rumble - deep < 0.1 && h.roar - loud < 0.1, "it jumps up at " + z);
            assertTrue(h.roar < 0.01 || h.rumble > 0.2, "the roar before the rumble at " + z);
            deep = h.rumble;
            loud = h.roar;
            if (z == 90 || z == 70 || z == 40 || z == 20 || z == 10 || z == 3) {
                said.append(String.format(Locale.ROOT, " at %d: %.2f %.2f %.2f;", z, h.rumble, h.roar, h.round));
            }
        }
        assertTrue(deep > 0.8 && loud > 0.6 && h.round > 0.5, "by the fall: " + said);
        FallsAir.heard(great, 0, 66, 70, h);
        assertTrue(h.rumble > 0.12 && h.roar == 0, "70 off the rumble alone: " + h.rumble + ", " + h.roar);
        FallsAir.heard(fall(3, 2), 0, 66, 60, h);
        assertTrue(h.rumble < 0.12, "a cascade is no thunder: " + h.rumble);
        FallsAir.heard(List.of(), 0, 66, 0, h);
        assertEquals(0, h.rumble + h.roar + h.round);
        System.out.println(said);
    }

    /** The bow after a while at a fall, seen from {@code x, y, z}; its brightest step. */
    private static double bow(FallBow bow, List<FallsAir.Foot> feet, double x, double y, double z, double day, double clear, double moon, double wanted) {
        for (int t = 0; t < 60; t++) {
            bow.tick(feet, x, y, z, day, clear, moon, wanted);
        }
        double most = 0;
        for (double b : bow.bright) {
            most = Math.max(most, b);
        }
        return most;
    }

    @Test
    void theRainbowStandsWithTheSunBehindOne() {
        List<FallsAir.Foot> great = fall(10, 10);
        double afternoon = 0.17, morning = 0.83; // (the sun well over the west; over the east)
        double best = 0, wrong = 0;
        FallBow found = null;
        for (int off = 6; off <= 30; off += 4) { // (west of it looking east, the afternoon's sun at one's back; and from the other side, into the sun)
            FallBow b = new FallBow();
            double now = bow(b, great, -off, 72, 4, afternoon, 1, 0, 1);
            if (now > best) {
                best = now;
                found = b;
            }
            wrong = Math.max(wrong, bow(new FallBow(), great, off, 72, 4, afternoon, 1, 0, 1));
        }
        assertTrue(best > 0.3, "with the sun behind one: " + best);
        assertTrue(wrong < best * 0.35, "into the sun: " + wrong + " against " + best);
        double[] way = new double[3];
        for (int k = 0; k < FallBow.STEPS; k++) {
            found.way(k, 42, way);
            assertEquals(1, Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]), 1e-9);
            assertEquals(Math.cos(Math.toRadians(42)), -(way[0] * found.sunX + way[1] * found.sunY), 1e-9, "42 degrees from the point opposite the sun");
        }
        assertTrue(bow(new FallBow(), great, 14, 72, 4, morning, 1, 0, 1) > 0.3, "in the morning from the east");
        double rain = 0, dusk = 0, small = 0, minimal = 0, newMoon = 0, fullMoon = 0;
        for (int off = 6; off <= 30; off += 4) {
            rain = Math.max(rain, bow(new FallBow(), great, -off, 72, 4, afternoon, 0, 0, 1));
            dusk = Math.max(dusk, bow(new FallBow(), great, -off, 72, 4, 0.25, 1, 1, 1));
            small = Math.max(small, bow(new FallBow(), fall(10, 2), -off, 72, 4, afternoon, 1, 0, 1));
            minimal = Math.max(minimal, bow(new FallBow(), great, -off, 72, 4, afternoon, 1, 0, 0));
            newMoon = Math.max(newMoon, bow(new FallBow(), great, -off, 72, 4, afternoon + 0.5, 1, 0, 1));
            fullMoon = Math.max(fullMoon, bow(new FallBow(), great, -off, 72, 4, afternoon + 0.5, 1, 1, 1));
        }
        assertEquals(0, rain + dusk + small + minimal + newMoon, 1e-9, "in rain, at dusk, at a cascade, by Minimal, with no moon");
        assertTrue(fullMoon > 0.05 && fullMoon < best * 0.5, "the moonbow: " + fullMoon);
        FallBow going = new FallBow();
        bow(going, great, -14, 72, 4, afternoon, 1, 0, 1);
        boolean any = true;
        for (int t = 0; t < 40; t++) {
            any = going.tick(List.of(), -14, 72, 4, afternoon, 1, 0, 1);
        }
        assertFalse(any, "it melts away with its fall");
        List<FallsAir.Foot> many = fall(300, 10);
        FallBow cost = new FallBow();
        long from = System.nanoTime();
        for (int t = 0; t < 2000; t++) {
            cost.tick(many, -14, 72, 4, afternoon, 1, 0, 1);
        }
        System.out.println(String.format(Locale.ROOT, "[falls] the bow at its best %.2f, the moonbow %.2f; 300 feet cost it %.3f ms a tick", best, fullMoon, (System.nanoTime() - from) / 2e9));
    }
}
