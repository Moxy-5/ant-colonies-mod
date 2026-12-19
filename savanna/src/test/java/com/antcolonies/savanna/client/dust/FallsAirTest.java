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
            out.add(new FallsAir.Foot(x - wide / 2, 64.89, 0, drop, 0, 1, true, true));
        }
        return out;
    }

    private static final class Seen implements FallsAir.Out {
        final List<double[]> puffs = new ArrayList<>(), froth = new ArrayList<>();
        int foam, spray, now, most, mostFroth;

        private static int up(List<double[]> all, int now) {
            all.removeIf(p -> p[0] <= now);
            return all.size();
        }

        @Override
        public void foam(double x, double y, double z, double wayX, double wayZ, double big) {
            foam++;
            puffs.add(new double[] {now + FallsAir.lives(big)});
        }

        @Override
        public void spray(double x, double y, double z, double wayX, double wayZ, double big) {
            spray++;
            puffs.add(new double[] {now + FallsAir.lives(big)});
        }

        @Override
        public void froth(double x, double y, double z, double wayX, double wayZ) {
            assertTrue(Math.abs(z - 1.5) <= 9, "froth far from its fall");
            froth.add(new double[] {now + 70});
        }

        @Override
        public void ring(double x, double y, double z) {
            froth.add(new double[] {now + 32});
        }
    }

    private static Seen run(List<FallsAir.Foot> feet, double z, double wanted) {
        FallsAir air = new FallsAir(new Random(5));
        Seen seen = new Seen();
        for (; seen.now < 400; seen.now++) {
            int up = Seen.up(seen.puffs, seen.now), froth = Seen.up(seen.froth, seen.now);
            seen.most = Math.max(seen.most, up);
            seen.mostFroth = Math.max(seen.mostFroth, froth);
            air.tick(feet, seen, up, froth, 0, 66, z, wanted);
        }
        return seen;
    }

    @Test
    void foamAndSprayStandAtTheFootNearby() {
        List<FallsAir.Foot> great = fall(10, 10);
        Seen near = run(great, 12, 1), off = run(great, 50, 1), gone = run(great, 80, 1), half = run(great, 12, 0.5), none = run(great, 12, 0);
        assertTrue(near.foam > 100 && near.spray > near.foam && near.mostFroth > 3, "a great fall near by: " + near.foam + " of foam, " + near.spray + " of spray, froth " + near.mostFroth);
        assertTrue(near.most > 25 && near.most < 60, "the page's 3.8 a foot, so about 38: " + near.most);
        assertTrue(off.most < near.most * 0.7 && off.most > 0 && half.most < near.most * 0.75, "thinner: " + off.most + ", " + half.most);
        assertEquals(0, gone.foam + gone.spray + gone.mostFroth);
        assertEquals(0, none.foam + none.spray + none.mostFroth);
        Seen little = run(fall(4, 2), 12, 1);
        assertTrue(little.most > 0 && little.most < 14, "a cascade: " + little.most);
        Seen huge = run(fall(400, 10), 12, 1);
        assertTrue(huge.most <= FallsAir.MOST && huge.mostFroth <= FallsAir.MOST_FROTH, "the most: " + huge.most + ", " + huge.mostFroth);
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
