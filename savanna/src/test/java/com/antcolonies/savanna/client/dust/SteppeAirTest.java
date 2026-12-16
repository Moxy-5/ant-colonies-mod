package com.antcolonies.savanna.client.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.BiFunction;

import org.junit.jupiter.api.Test;

/**
 * The kopjes' air ({@link SteppeAir}) over land made up here: shimmer off sunlit rock only round midday and never in rain, ripples on the pools,
 * midges in swarms over them only at dusk, specks only in a grotto's sunbeam by day, drips off shaded roofs always and off bright ones only after rain;
 * nothing past 28 blocks, nothing by the Particles setting's Minimal, nothing where the steppe's own ground is not. What it costs is printed.
 */
class SteppeAirTest {
    private static final long NOON = 6000, DAWN = 0, DUSK = 12900, NIGHT = 18000;

    /** What came up, as numbers: kind, x, y, z, tick. */
    private static final class Seen implements SteppeAir.Out {
        final List<double[]> shimmer = new ArrayList<>(), ripples = new ArrayList<>(), midges = new ArrayList<>(), drips = new ArrayList<>();
        int beams;
        int now;

        @Override
        public void shimmer(double x, double y, double z) {
            shimmer.add(new double[] {x, y, z, now});
        }

        @Override
        public void ripple(double x, double y, double z) {
            ripples.add(new double[] {x, y, z, now});
        }

        @Override
        public void midge(double x, double y, double z) {
            midges.add(new double[] {x, y, z, now});
        }

        @Override
        public void drip(double x, double y, double z) {
            drips.add(new double[] {x, y, z, now});
        }

        /** How many of these are still up, each living so many ticks. */
        int up(List<double[]> all, int lives) {
            return (int) all.stream().filter(p -> now - p[3] < lives).count();
        }
    }

    /** {@code seconds} of air round an eye at 0, 70, 0 over {@code land} at a time of day, all wanted as given. */
    private static Seen run(SteppeAir.Land land, long day, double wanted, boolean wetRoofs, int seconds) {
        return run(new SteppeAir(new Random(7)), land, day, wanted, wetRoofs, seconds);
    }

    private static Seen run(SteppeAir air, SteppeAir.Land land, long day, double wanted, boolean wetRoofs, int seconds) {
        Seen seen = new Seen();
        SteppeAir.Up up = new SteppeAir.Up();
        for (int t = 0; t < seconds * 20; t++, seen.now++) {
            up.shimmer = seen.up(seen.shimmer, 55);
            up.ripples = seen.up(seen.ripples, 22);
            up.midges = seen.up(seen.midges, 120);
            air.tick(land, seen, up, 0, 70, 0, 1, 0, 0.5, wanted * SteppeAir.shimmer(day), wanted, wanted * SteppeAir.midges(day), wanted > 0, wanted,
                    wetRoofs ? 1 : SteppeAir.wet(SteppeAir.WET_FOR));
        }
        seen.beams = air.beams().size();
        return seen;
    }

    /** Land the same in every column within {@code reach} of the eye (none past it), made by {@code make}. */
    private static SteppeAir.Land land(double reach, BiFunction<Integer, Integer, SteppeAir.Column> make) {
        return (x, z) -> Math.hypot(x + 0.5, z + 0.5) > reach ? new SteppeAir.Column() : make.apply(x, z);
    }

    private static SteppeAir.Column rock() {
        SteppeAir.Column c = new SteppeAir.Column();
        c.ground = c.top = 70;
        c.hotRock = c.ours = true;
        return c;
    }

    private static SteppeAir.Column pool() {
        SteppeAir.Column c = new SteppeAir.Column();
        c.ground = c.top = 69.88;
        c.pool = c.ours = true;
        return c;
    }

    private static SteppeAir.Column beam() {
        SteppeAir.Column c = new SteppeAir.Column();
        c.ground = c.top = 64;
        c.beamTop = 74;
        c.ours = true;
        return c;
    }

    private static SteppeAir.Column roof(int light) {
        SteppeAir.Column c = new SteppeAir.Column();
        c.ground = 64;
        c.top = 74;
        c.roof = 69;
        c.underRoof = light;
        c.ours = true;
        return c;
    }

    @Test
    void theRockShimmersOnlyRoundMidday() {
        Seen noon = run(land(40, (x, z) -> rock()), NOON, 1, false, 30);
        assertTrue(noon.shimmer.size() > 200, "shimmer at noon: " + noon.shimmer.size());
        assertTrue(noon.shimmer.stream().allMatch(p -> p[1] >= 70.15 && p[1] <= 70.45), "it rises off the rock's top");
        assertEquals(0, run(land(40, (x, z) -> rock()), DAWN + 1000, 1, false, 30).shimmer.size(), "none at 7:00");
        assertEquals(0, run(land(40, (x, z) -> rock()), DUSK, 1, false, 30).shimmer.size(), "none at dusk");
        assertEquals(1.0, SteppeAir.shimmer(NOON), 1e-9);
        System.out.printf(Locale.ROOT, "shimmer: %d in 30 s at noon%n", noon.shimmer.size());
    }

    @Test
    void thePoolsRippleAndTheMidgesComeAtDusk() {
        Seen noon = run(land(40, (x, z) -> pool()), NOON, 1, false, 60), dusk = run(land(40, (x, z) -> pool()), DUSK, 1, false, 60);
        assertTrue(noon.ripples.size() > 20 && dusk.ripples.size() > 20, "ripples at any hour: " + noon.ripples.size() + ", " + dusk.ripples.size());
        assertTrue(noon.ripples.stream().allMatch(p -> p[1] == 69.88), "on the water");
        assertEquals(0, noon.midges.size(), "no midges at noon");
        assertEquals(0, run(land(40, (x, z) -> pool()), NIGHT, 1, false, 60).midges.size(), "none at midnight");
        assertTrue(dusk.midges.size() >= SteppeAir.SWARM_LEAST * 3, "midges at dusk: " + dusk.midges.size());
        assertTrue(dusk.midges.stream().allMatch(p -> p[1] > 69.88 && p[1] < 69.88 + 3), "over the water: " + dusk.midges.stream().mapToDouble(p -> p[1]).max());
        System.out.printf(Locale.ROOT, "pools: %d ripples at noon in 60 s, %d midges at dusk%n", noon.ripples.size(), dusk.midges.size());
    }

    @Test
    void theSunbeamsAreFoundTogetherAndDroppedWhenShut() {
        boolean[] open = {true};
        SteppeAir.Land land = land(40, (x, z) -> open[0] && Math.abs(x - 3) <= 1 && z == 2 ? beam() : roof(6)); // (an opening three blocks long)
        SteppeAir air = new SteppeAir(new Random(3));
        Seen found = run(air, land, NOON, 1, false, 40);
        assertEquals(3, found.beams, "the opening's three columns");
        assertTrue(air.beams().stream().allMatch(b -> b.floor == 64 && b.top == 74), "floor to the rock's top");
        open[0] = false;
        assertEquals(0, run(air, land, NOON, 1, false, 5).beams, "a block put over its opening: gone");
        assertEquals(0, run(land(40, (x, z) -> Math.abs(x - 35) <= 1 && z == 0 ? beam() : roof(6)), NOON, 1, false, 40).beams, "none past 28 blocks");
        assertEquals(0, run(land, NOON, 0, false, 40).beams, "none with Minimal particles");
        assertTrue(run(land(40, (x, z) -> beam()), NOON, 1, false, 60).beams <= SteppeAir.MOST_BEAMS, "no more than the most kept");
    }

    @Test
    void shadedRoofsDripAndBrightOnesOnlyAfterRain() {
        Seen shade = run(land(20, (x, z) -> roof(6)), NOON, 1, false, 60);
        assertTrue(shade.drips.size() > 10, "drips in a grotto: " + shade.drips.size());
        assertTrue(shade.drips.stream().allMatch(p -> p[1] < 69 && p[1] > 68.9), "off the roof's underside");
        assertEquals(0, run(land(20, (x, z) -> roof(14)), NOON, 1, false, 60).drips.size(), "a bright overhang stays dry");
        assertTrue(run(land(20, (x, z) -> roof(14)), NOON, 1, true, 60).drips.size() > 10, "it drips after rain");
        assertEquals(0, SteppeAir.wet(SteppeAir.WET_FOR), 1e-9);
        assertEquals(1, SteppeAir.wet(0), 1e-9);
    }

    @Test
    void nothingFarOffOffTheSteppeOrWithMinimalParticles() {
        Seen all = run(land(200, (x, z) -> (x + z) % 2 == 0 ? rock() : pool()), NOON, 1, false, 30);
        assertTrue(all.shimmer.stream().allMatch(p -> Math.hypot(p[0], p[2]) <= SteppeAir.FAR + 1.5), "past 28 blocks");
        Seen minimal = run(land(40, (x, z) -> (x + z) % 2 == 0 ? rock() : pool()), NOON, 0, false, 30);
        assertEquals(0, minimal.shimmer.size() + minimal.ripples.size() + minimal.drips.size(), "with Minimal particles");
        Seen elsewhere = run(land(40, (x, z) -> {
            SteppeAir.Column c = rock();
            c.ours = false;
            return c;
        }), NOON, 1, false, 30);
        assertEquals(0, elsewhere.shimmer.size(), "rock where the steppe's own ground is nowhere near");
    }

    @Test
    void whatItCosts() {
        SteppeAir.Land land = land(200, (x, z) -> switch (Math.floorMod(x * 7 + z * 3, 4)) {
            case 0 -> rock();
            case 1 -> pool();
            case 2 -> beam();
            default -> roof(6);
        });
        run(land, NOON, 1, false, 30);
        long start = System.nanoTime();
        run(land, NOON, 1, false, 60);
        double each = (System.nanoTime() - start) / 1200.0 / 1000;
        System.out.printf(Locale.ROOT, "the steppe air: %.1f microseconds a tick (made-up land, no blocks read)%n", each);
        assertTrue(each < 200, "a tick costs " + each + " microseconds");
    }
}
