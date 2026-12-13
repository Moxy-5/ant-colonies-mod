package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * The boulders ({@link BoulderShape}) held to Neon's approved page, cell for cell, and every size and turn new land makes
 * checked to be one sound rock. The rows below came out of the page's own code (its {@code addSunkenB1Rock}, run as it
 * stands): each string a layer of half-block cells from the ground up, its rows north to south from -6, each west to
 * east from -7; then the two layers of whole blocks under the ground, from -3 and -4.
 */
class BoulderShapeTest {
    private static final String[] DOME = {
            "............../............../............../....######..../...########.../...########.../...########.../...########.../....######..../............../............../..............",
            "............../............../............../.....####...../....######..../...########.../...########.../....######..../.....####...../............../............../..............",
            "............../............../............../............../.....####...../....######..../....######..../.....####...../............../............../............../.............."};
    private static final String[] DOME_UNDER = {"......../...##.../..####../..####../...###../........", "......../...##.../..####../..####../...##.../........"};
    private static final String[] BALANCING = {
            "............../............../............../....######..../....######..../...########.../...########.../...#######..../....######..../............../............../..............",
            "............../............../............../.....####...../....######..../...########.../...########.../....######..../.....####...../............../............../..............",
            "............../............../............../......##....../....######..../....######..../....######..../....######..../......##....../............../............../..............",
            "............../............../............../............../......####..../.....#####..../......####..../......###...../............../............../............../..............",
            "............../............../............../............../......###...../......####..../......###...../............../............../............../............../.............."};
    private static final String[] BALANCING_UNDER = {"......../...##.../..####../..####../..###.../........", "......../...##.../..####../..####../...##.../........"};
    private static final String[] WHALEBACK = {
            "............../............../....######..../..##########../..##########../..##########../..##########../..##########../..##########../....######..../............../..............",
            "............../............../............../....######..../...########.../...########.../...########.../...########.../....######..../............../............../.............."};
    private static final String[] WHALEBACK_UNDER = {"......../..####../.######./.######./..####../........", "......../..####../.######./.######./..####../........"};

    @Test
    void theThreeRocksAreNeonsCellForCell() {
        same(BoulderShape.Kind.DOME, DOME, DOME_UNDER);
        same(BoulderShape.Kind.BALANCING, BALANCING, BALANCING_UNDER);
        same(BoulderShape.Kind.WHALEBACK, WHALEBACK, WHALEBACK_UNDER);
    }

    private static void same(BoulderShape.Kind kind, String[] layers, String[] under) {
        BoulderShape shape = new BoulderShape(kind, 0, false, 1, kind.sink);
        for (int y = 0; y < 12; y++) {
            for (int z = -6; z < 6; z++) {
                for (int x = -7; x < 7; x++) {
                    boolean page = y < layers.length && layers[y].split("/")[z + 6].charAt(x + 7) == '#';
                    assertEquals(page, cell(shape, x, y, z), kind + " cell " + x + " " + y + " " + z);
                }
            }
        }
        for (int y = -1; y >= -2; y--) {
            for (int z = -3; z < 3; z++) {
                for (int x = -4; x < 4; x++) {
                    assertEquals(under[-1 - y].split("/")[z + 3].charAt(x + 4) == '#', shape.stone(x, y, z, 0), kind + " under " + x + " " + y + " " + z);
                }
            }
        }
    }

    private static boolean cell(BoulderShape shape, int x, int y, int z) {
        return (shape.cells(x >> 1, y >> 1, z >> 1) >> ((x & 1) | (z & 1) << 1 | (y & 1) << 2) & 1) != 0;
    }

    /** Every rock new land makes: inside its own reach and top, all of one piece standing on the ground, with no lone cell sticking out. */
    @Test
    void everySizeAndTurnIsOneSoundRock() throws Exception {
        Random random = new Random(20261213L);
        StringBuilder out = new StringBuilder();
        int nubs = 0, cellsAll = 0;
        for (int i = 0; i < 3000; i++) {
            BoulderShape.Kind kind = BoulderShape.Kind.values()[i % 3];
            boolean small = i % 4 == 3;
            double scale = small ? BoulderFeature.SIDE_SMALLEST + random.nextDouble() * (BoulderFeature.SIDE_BIGGEST - BoulderFeature.SIDE_SMALLEST)
                    : BoulderFeature.SMALLEST + random.nextDouble() * (BoulderFeature.BIGGEST - BoulderFeature.SMALLEST);
            BoulderShape shape = new BoulderShape(kind, random.nextInt(4), random.nextBoolean(), scale,
                    kind.sink + (random.nextDouble() * 2 - 1) * BoulderFeature.SINK_GIVE);
            int r = shape.reach(), top = shape.top();
            Set<List<Integer>> cells = new HashSet<>();
            for (int y = 0; y < 12; y++) {
                for (int z = -12; z < 12; z++) {
                    for (int x = -12; x < 12; x++) {
                        if (cell(shape, x, y, z)) {
                            cells.add(List.of(x, y, z));
                            assertTrue(x >> 1 >= -r && x >> 1 < r && z >> 1 >= -r && z >> 1 < r && y >> 1 < top, kind + " " + scale + " past its reach");
                        }
                    }
                }
            }
            Set<List<Integer>> met = new HashSet<>();
            ArrayDeque<List<Integer>> next = new ArrayDeque<>();
            cells.stream().filter(c -> c.get(1) == 0).findFirst().ifPresent(next::add);
            while (!next.isEmpty()) {
                List<Integer> c = next.poll();
                if (met.add(c)) {
                    beside(c).stream().filter(cells::contains).forEach(next::add);
                }
            }
            assertEquals(cells.size(), met.size(), kind + " at " + scale + " is in pieces");
            nubs += (int) cells.stream().filter(c -> beside(c).stream().filter(cells::contains).count() < 2 && c.get(1) > 0).count();
            cellsAll += cells.size();
            if (i < 36) {
                out.append(kind).append(' ').append(Math.round(scale * 100) / 100.0);
                cells.forEach(c -> out.append(' ').append(c.get(0)).append(',').append(c.get(1)).append(',').append(c.get(2)));
                out.append('\n');
            }
        }
        System.out.printf("[boulders] %d cells in 3000 rocks, %d lone ones sticking out%n", cellsAll, nubs);
        Path file = Path.of("build", "boulders.txt"); // (the first 36, to be drawn)
        Files.createDirectories(file.getParent());
        Files.writeString(file, out);
        assertEquals(0, nubs, "lone cells sticking out");
    }

    private static List<List<Integer>> beside(List<Integer> c) {
        int x = c.get(0), y = c.get(1), z = c.get(2);
        return List.of(List.of(x + 1, y, z), List.of(x - 1, y, z), List.of(x, y + 1, z), List.of(x, y - 1, z), List.of(x, y, z + 1), List.of(x, y, z - 1));
    }
}
