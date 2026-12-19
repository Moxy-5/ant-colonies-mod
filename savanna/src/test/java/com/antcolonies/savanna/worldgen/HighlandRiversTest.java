package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

/** The highland's rivers ({@link HighlandRivers}) held to the page's rule ({@code node tools/drylands/highland/golden.js}), square by square. */
class HighlandRiversTest {
    /** The made-up land of {@code golden.js}. */
    static final class Made implements HighlandRivers.Land {
        private interface At {
            double at(int x, int z);
        }

        private static double flat(At f, double x, double z) {
            int i = (int) Math.floor(x / 4), j = (int) Math.floor(z / 4);
            double p = x / 4 - i, q = z / 4 - j;
            return (f.at(4 * i, 4 * j) * (1 - p) + f.at(4 * i + 4, 4 * j) * p) * (1 - q) + (f.at(4 * i, 4 * j + 4) * (1 - p) + f.at(4 * i + 4, 4 * j + 4) * p) * q;
        }

        @Override
        public double river(int x, int z) {
            double i = x / 4.0, j = z / 4.0;
            return Highland.noise(i / 70, j / 70, 33) - .5 + .25 * (Highland.noise(i / 23, j / 23, 34) - .5);
        }

        @Override
        public double over(int x, int z) {
            return 46 * Highland.noise(x / 4.0 / 190, z / 4.0 / 190, 31) - 12;
        }

        @Override
        public boolean here(double x, double z) {
            return true;
        }

        @Override
        public boolean valley(double x, double z) {
            return flat((a, b) -> Highland.noise(a / 4.0 / 150, b / 4.0 / 150, 32), x, z) > .55;
        }

        @Override
        public boolean any(int x0, int z0, int side) {
            return true;
        }

        @Override
        public double high(int x, int z) {
            double l = flat(this::over, x, z);
            return 70 + l + step(x, z, l, Highland.smooth(2, 6, l));
        }

        @Override
        public double roll(int x, int z) {
            return Highland.swell(x, z);
        }

        @Override
        public boolean steppe(double x, double z) {
            return flat(this::over, x, z) > 4;
        }
    }

    private static List<JsonObject> squares() throws Exception {
        List<JsonObject> out = new ArrayList<>();
        try (var in = new InputStreamReader(new GZIPInputStream(HighlandRiversTest.class.getResourceAsStream("/highland_rivers_page.json.gz")), StandardCharsets.UTF_8)) {
            JsonParser.parseReader(in).getAsJsonArray().forEach(e -> out.add(e.getAsJsonObject()));
        }
        return out;
    }

    @Test
    void thePagesRivers() throws Exception {
        HighlandRivers rivers = new HighlandRivers(new Made());
        int water = 0, columns = 0, off = 0;
        for (JsonObject page : squares()) {
            int x = page.get("x").getAsInt(), z = page.get("z").getAsInt();
            HighlandRivers.Square mine = rivers.square(x, z, 32);
            assertTrue(mine != null, "no river at " + x + ", " + z);
            String ground = page.get("ground").getAsString(), wet = page.get("water").getAsString(), kind = page.get("kind").getAsString();
            for (int i = 0; i < 32 * 32; i++) {
                if (i % 7 == 0) { // (the distance alone is the same as with the land worked out)
                    assertEquals(mine.away()[i], rivers.away(x + i / 32, z + i % 32), 1e-4, "how far the river is at " + (x + i / 32) + ", " + (z + i % 32));
                }
                int w = wet.charAt(i) - 48 + 40;
                columns++;
                water += mine.water()[i] > 0 ? 1 : 0;
                if (ground.charAt(i) - 48 + 40 != mine.ground()[i] || (w == 40 ? 0 : w) != mine.water()[i] || kind.charAt(i) - '0' != mine.kind()[i]) {
                    off++;
                }
            }
        }
        assertTrue(water > 5000, water + " columns of water");
        assertTrue(off <= columns / 2000, off + " of " + columns + " columns are not the page's"); // (a height just between two blocks may round the other way)
    }

    /** A column comes out the same from any square, from a river first met anywhere. */
    @Test
    void theSameFromAnyChunk() throws Exception {
        HighlandRivers whole = new HighlandRivers(new Made());
        List<JsonObject> squares = squares();
        for (int s = squares.size() - 1; s >= 0; s -= 3) {
            int x0 = squares.get(s).get("x").getAsInt(), z0 = squares.get(s).get("z").getAsInt();
            HighlandRivers.Square big = whole.square(x0 - 32, z0 - 32, 96);
            for (int c = 0; c < 36; c += 5) {
                int x = x0 - 32 + c / 6 * 16, z = z0 - 32 + c % 6 * 16;
                HighlandRivers.Square small = new HighlandRivers(new Made()).square(x, z, 16);
                for (int i = 0; i < 256 && small != null; i++) {
                    int at = big.at(x + i / 16, z + i % 16);
                    assertEquals(big.ground()[at], small.ground()[i], "the ground at " + (x + i / 16) + ", " + (z + i % 16));
                    assertEquals(big.water()[at], small.water()[i], "the water at " + (x + i / 16) + ", " + (z + i % 16));
                }
            }
        }
    }

    /** The savanna's own river at every distance past a river's end: it is run into or not, and the river is never longer than its land (it once ended a billion blocks off and ate the memory). */
    @Test
    void aRiverEndsWhereItsLandDoes() {
        for (int from = 400; from < 520; from++) {
            int wet = from;
            HighlandRivers.Land straight = new HighlandRivers.Land() {
                @Override
                public double river(int x, int z) {
                    return x - 2;
                }

                @Override
                public double over(int x, int z) {
                    return z < 0 || z >= wet ? -20 : 12;
                }

                @Override
                public boolean here(double x, double z) {
                    return z > 0 && z < 400;
                }

                @Override
                public boolean valley(double x, double z) {
                    return false;
                }

                @Override
                public boolean any(int x0, int z0, int side) {
                    return true;
                }

                @Override
                public double high(int x, int z) {
                    return 70 + over(x, z);
                }

                @Override
                public double roll(int x, int z) {
                    return 0;
                }

                @Override
                public boolean steppe(double x, double z) {
                    return false;
                }
            };
            List<HighlandRivers.River> rivers = new HighlandRivers(straight).near(0, 100, 16, 116);
            assertEquals(1, rivers.size());
            double[] z = rivers.get(0).z;
            assertTrue(z.length < 400 && Math.min(z[0], z[z.length - 1]) > -120 && Math.max(z[0], z[z.length - 1]) < 520, "water from " + wet + ": a river of " + z.length + " spots");
        }
    }

    /** The ledges of the page's made-up land (the highland's first ledges, as {@code tools/drylands/highland/highland.js} keeps them for its rivers' checks). */
    private static double step(int x, int z, double up, double ledged) {
        if (ledged <= 0 || up > Highland.UP * 1.2) {
            return 0;
        }
        double v = up + (Highland.noise(x * 0.13, z * 0.13, 141) - 0.5) * 1.3 + (Highland.noise(x * 0.03, z * 0.03, 142) - 0.5) * 4, f = v / 6 - Math.floor(v / 6);
        double there = Highland.smooth(0.40, 0.56, Highland.noise(x * 0.021, z * 0.021, 143)) * ledged * Highland.smooth(1.2, 1, up / Highland.UP) * 0.9;
        return there * 2 * 1.5 * (f > 0.5 ? 1 - f : -f);
    }
}
