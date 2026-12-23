package com.antcolonies.savanna.colony;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.colony.MoundPlan.Part;
import com.antcolonies.savanna.species.SavannaNumbers.MoundNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.StairsShape;

class Phase6CathedralPlanTest {
    private static final MoundNumbers LEGACY = new MoundNumbers(32, 2F, .5F, 3, 13);
    private static final long[] BUILD_SEEDS = {42, 1, 7, 2024, -987654321L, 31337};
    private static final MoundNumbers HEIGHT_MATCHED = new MoundNumbers(13, 2F, .5F, 3, 13);

    private static List<String> study(String file) throws IOException {
        try (var stream = Phase6CathedralPlanTest.class.getResourceAsStream("/phase6/" + file)) {
            if (stream == null) throw new AssertionError("Missing Phase 6 study fixture " + file);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
    }

    private static BlockPos position(String[] row, int from) {
        return new BlockPos(Integer.parseInt(row[from]), Integer.parseInt(row[from + 1]), Integer.parseInt(row[from + 2]));
    }

    @Test
    void generatedSeed42MatchesAllThirteenStagesAndDetailedExports() throws IOException {
        var stages = MoundPlan.growth(LEGACY, 42, true);
        assertEquals(14, stages.size(), "Index zero is unused");
        Map<Integer, Map<BlockPos, Part>> fixture = new HashMap<>();
        for (String line : study("construction.stages")) {
            if (line.isBlank()) continue;
            String[] row = line.strip().split("\\s+");
            int stage = Integer.parseInt(row[0]);
            fixture.computeIfAbsent(stage, h -> new HashMap<>()).put(position(row, 1), Part.valueOf(row[4]));
        }
        assertEquals(IntStream.rangeClosed(1, 13).boxed().collect(Collectors.toSet()), fixture.keySet());
        for (int h = 1; h <= 13; h++) {
            assertEquals(fixture.get(h), stages.get(h).parts(), "Coordinate/type fixture at stage " + h);
        }
        for (int h : new int[] {4, 8, 13}) {
            var shape = stages.get(h);
            Map<BlockPos, Direction> facing = new HashMap<>();
            Map<BlockPos, StairsShape> corner = new HashMap<>();
            Map<BlockPos, Integer> thickness = new HashMap<>();
            Map<BlockPos, Integer> ages = new HashMap<>();
            for (String line : study("seed_42_cathedral_" + h + ".txt")) {
                if (line.isBlank()) continue;
                String[] row = line.strip().split("\\s+");
                BlockPos pos = position(row, 0);
                Part part = Part.valueOf(row[3]);
                assertEquals(part, shape.parts().get(pos));
                if (part != Part.OPEN) ages.put(pos, Integer.parseInt(row[4]));
                if (part == Part.SPIRE) thickness.put(pos, Integer.parseInt(row[5]));
                if (part == Part.RAMP) {
                    facing.put(pos, Direction.valueOf(row[5].toUpperCase(Locale.ROOT)));
                    corner.put(pos, StairsShape.valueOf(row[6].toUpperCase(Locale.ROOT)));
                }
            }
            assertEquals(ages, shape.age(), "Ages at stage " + h);
            assertEquals(facing, shape.facing(), "Ramp facings at stage " + h);
            assertEquals(corner, shape.corner(), "Ramp corners at stage " + h);
            assertEquals(thickness, shape.thickness(), "Spire widths at stage " + h);
        }
        var mature = stages.get(13).parts();
        assertEquals(223, mature.values().stream().filter(part -> part != Part.OPEN).count());
        assertEquals(90, mature.values().stream().filter(part -> part == Part.TUNNEL).count());
        assertEquals(45, stages.get(8).parts().values().stream().filter(part -> part == Part.TUNNEL).count());
        assertEquals(7, mature.values().stream().filter(part -> part == Part.OPEN).count());
        assertEquals(8, extent(mature.keySet(), Direction.Axis.X));
        assertEquals(10, extent(mature.keySet(), Direction.Axis.Z));
        assertEquals(13, extent(mature.keySet(), Direction.Axis.Y));
    }

    private static int extent(Set<BlockPos> cells, Direction.Axis axis) {
        var bounds = cells.stream().mapToInt(pos -> axis.choose(pos.getX(), pos.getY(), pos.getZ())).summaryStatistics();
        return bounds.getMax() - bounds.getMin() + 1;
    }

    @Test
    void firstStageIsTheSameOpenSoilRingForSeveralSeeds() {
        for (long seed : new long[] {1, 7, 42, 31337}) {
            var parts = MoundPlan.shapeOf(1, LEGACY, seed, true).parts();
            assertEquals(9, parts.size());
            assertEquals(Part.OPEN, parts.get(BlockPos.ZERO));
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x != 0 || z != 0) assertEquals(Part.WALL, parts.get(new BlockPos(x, 0, z)));
                }
            }
        }
    }

    @Test
    void sameSeedAndHeightSeparateAsyncPlansSoilAndReach() {
        long seed = 0x5CA1AB1EL;
        assertFalse(MoundPlan.grownSoon(HEIGHT_MATCHED, seed, true));
        assertFalse(MoundPlan.grownSoon(HEIGHT_MATCHED, seed));
        var legacy = MoundPlan.growth(HEIGHT_MATCHED, seed);
        var trial = MoundPlan.growth(HEIGHT_MATCHED, seed, true);
        assertNotSame(legacy, trial);
        assertSame(legacy, MoundPlan.growthSoon(HEIGHT_MATCHED, seed));
        assertSame(trial, MoundPlan.growthSoon(HEIGHT_MATCHED, seed, true));
        assertSame(trial, MoundPlan.growth(LEGACY, seed, true));
        assertNotEquals(legacy.get(13).parts(), trial.get(13).parts());
        int[] legacyWalls = MoundPlan.wallsIfKnown(HEIGHT_MATCHED, seed);
        int[] trialWalls = MoundPlan.wallsIfKnown(HEIGHT_MATCHED, seed, true);
        assertNotSame(legacyWalls, trialWalls);
        assertEquals(MoundPlan.walls(legacy.get(13)), legacyWalls[13]);
        assertEquals(MoundPlan.walls(trial.get(13)), trialWalls[13]);
        int[] legacyReach = MoundPlan.reachIfKnown(HEIGHT_MATCHED, seed);
        int[] trialReach = MoundPlan.reachIfKnown(HEIGHT_MATCHED, seed, true);
        assertNotSame(legacyReach, trialReach);
        assertEquals(reach(legacy.get(13)), legacyReach[13]);
        assertEquals(reach(trial.get(13)), trialReach[13]);
        assertArrayEquals(trialReach, MoundPlan.reachIfKnown(LEGACY, seed, true));
        assertTrue(MoundPlan.isGrownForTests(HEIGHT_MATCHED, seed));
        assertTrue(MoundPlan.isGrownForTests(HEIGHT_MATCHED, seed, true));
    }

    @Test
    void seed42UsesUnchangedThirtyTwoStageControl() throws IOException {
        var legacy = MoundPlan.growth(LEGACY, 42);
        assertEquals(33, legacy.size());
        assertSame(legacy.get(32), MoundPlan.stage(32, LEGACY, 42, false));
        assertEquals(14, MoundPlan.growth(LEGACY, 42, true).size());

        Map<BlockPos, Part> fixture = new HashMap<>();
        for (String line : study("seed_42_stage_32.txt")) {
            if (line.isBlank()) continue;
            String[] row = line.strip().split("\\s+");
            fixture.put(position(row, 0), Part.valueOf(row[3]));
        }
        assertEquals(1195, fixture.size());
        assertEquals(fixture, legacy.get(32).parts(), "Legacy seed-42 coordinate/type export");
        System.out.println("[p6-plan] seed=42 legacy stages=32 coordinateFixtures=1195");
    }

    private static List<MoundPlan.Shape> cathedralStages(long seed) {
        var stages = MoundPlan.growth(LEGACY, seed, true);
        assertEquals(14, stages.size(), "Every seed should have thirteen stages");
        return stages.subList(1, stages.size());
    }

    @Test
    void everyStageForSixSeedsBuildsFromInsideAndRepairsOutside() {
        for (long seed : BUILD_SEEDS) {
            var stages = cathedralStages(seed);
            String where = "variant=Cathedral seed=" + seed;
            // The raw geometry check is independent of the cached staged result, and checks outside repairs after
            // every stage. Then replay the exported-shape rules without any unplanned tunnel carving.
            assertEquals(List.of(), MoundGrowth.problems(13, h -> MoundPlan.shapeOf(h, LEGACY, seed, true)), where);
            assertEquals(List.of(), MoundGrowth.check(stages, null), where + " staged deterministic");
            assertEquals(List.of(), MoundGrowth.unreachableOutside(stages), where + " exterior");
            for (var stage : stages) {
                assertEquals(Part.OPEN, stage.parts().get(BlockPos.ZERO), where + " plugged entrance");
                assertTrue(stage.parts().size() >= 9, where + " empty stage");
                assertTrue(stage.parts().keySet().stream().allMatch(cell -> cell.getY() >= 0 && cell.getY() < 13),
                        where + " an occupied cell or shaft exceeds the one-cell compact model cap");
            }
            assertTrue(stages.getLast().parts().size() > stages.getFirst().parts().size(), where + " did not grow");
            System.out.printf(Locale.ROOT, "[p6-plan] seed=%d stages=%d final=%d stuck=0 inaccessible=0%n",
                    seed, stages.size(), stages.getLast().parts().size());
        }
    }

    private static final class BlockerRandom extends Random {
        private int candidates;
        private int blocked;

        BlockerRandom(long seed) {
            super(seed);
        }

        @Override
        public double nextDouble() {
            double draw = super.nextDouble();
            candidates++;
            if (draw < .10) blocked++;
            return draw;
        }
    }

    @Test
    void randomOrderAndActualTenPercentTemporaryBlockersStillFinish() {
        for (long seed : BUILD_SEEDS) {
            var stages = cathedralStages(seed);
            // The last stage is clear in the stock checker. Blockers are sampled on intermediate plans only.
            int candidateCells = stages.subList(0, stages.size() - 1).stream().mapToInt(s -> s.parts().size()).sum();
            int trials = seed == 42 ? 10 : 3;
            int draws = 0;
            int blocked = 0;
            for (int trial = 0; trial < trials; trial++) {
                String where = "seed=" + seed + " trial=" + trial;
                assertEquals(List.of(), MoundGrowth.check(stages, new Random(0x600L + trial)), where + " shuffled work");
                var blocker = new BlockerRandom(0x6600L + trial);
                assertEquals(List.of(), MoundGrowth.checkWithSurprises(stages, blocker, .10), where + " temporary blockers");
                assertEquals(candidateCells, blocker.candidates, where + " each intermediate cell must be considered");
                assertTrue(blocker.blocked > 0 && blocker.blocked < blocker.candidates, where + " vacuous obstruction");
                draws += blocker.candidates;
                blocked += blocker.blocked;
            }
            System.out.printf(Locale.ROOT, "[p6-plan] seed=%d shuffled=%d obstructed=%d draws=%d blocked=%d stuck=0%n",
                    seed, trials, trials, draws, blocked);
        }
    }

    private static int reach(MoundPlan.Shape shape) {
        return shape.parts().keySet().stream().mapToInt(pos -> (int) Math.ceil(Math.hypot(pos.getX(), pos.getZ()))).max().orElse(0);
    }
}
