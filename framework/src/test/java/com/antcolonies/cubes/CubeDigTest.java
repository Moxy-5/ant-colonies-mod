package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.antcolonies.cubes.CubeDig.Outcome;
import com.antcolonies.cubes.CubeDig.Result;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** {@link CubeDig#dig} on a pretend ground: who is paid, what is told, and what it says of the shape and the ground. */
class CubeDigTest {
    private static final BlockPos HERE = new BlockPos(5, 60, -3);

    /** All soil, but for the stones; a change anywhere moves its one version. */
    private static final class Pretend implements CubeDig.Ground, CubeDig.Teller {
        final Map<BlockPos, Long> cut = new HashMap<>();
        final Set<BlockPos> stones = new HashSet<>(), missing = new HashSet<>();
        final List<String> told = new ArrayList<>();
        long version = 1;

        @Override
        public long cubes(int x, int y, int z) {
            BlockPos at = new BlockPos(x, y, z);
            return missing.contains(at) ? CubeMask.FULL : cut.getOrDefault(at, CubeMask.FULL);
        }

        @Override
        public boolean loaded(BlockPos block) {
            return !missing.contains(block);
        }

        @Override
        public boolean mayCut(BlockPos block) {
            return !stones.contains(block);
        }

        @Override
        public BlockState soil(BlockPos block) {
            return null;
        }

        @Override
        public long take(BlockPos block, long cubes) {
            long gone = cubes(block) & cubes;
            cut.put(block, cubes(block) & ~gone);
            version++;
            return gone;
        }

        @Override
        public long version(BoundingBox area) {
            return version;
        }

        @Override
        public void blockDug(BlockPos block) {
            told.add("block");
        }

        @Override
        public void shapeDug(CubeJob job) {
            told.add("shape");
        }

        Result dig(SoilPoints points, BlockPos block, long cubes, CubeJob job, long seen) {
            return CubeDig.dig(this, points, this, block, cubes, job, seen);
        }
    }

    private final Pretend ground = new Pretend();
    private final SoilPoints points = new SoilPoints();

    @Test
    void nobodyIsPaidTwiceForACube() {
        long lump = CubeMask.box(0, 0, 0, 2, 2, 4);     // 16 cubes, 80 points
        Result first = ground.dig(points, HERE, lump, null, CubeDig.NO_VERSION);
        assertEquals(new Result(Outcome.DUG, lump, null, 1, 16, false, false, 2), first);
        Result again = ground.dig(points, HERE, lump, null, CubeDig.NO_VERSION);
        assertEquals(Outcome.NOTHING_LEFT, again.outcome());
        assertEquals(0, again.cubes());
        assertEquals(0, again.pellets());
        assertEquals(16, points.left());
        Result half = ground.dig(points, HERE, CubeMask.box(0, 0, 0, 3, 2, 4), null, CubeDig.NO_VERSION);
        assertEquals(CubeMask.box(2, 0, 0, 3, 2, 4), half.removed());   // only what the first left
        assertEquals(16 + 8 * 5, points.left());
        assertTrue(ground.told.isEmpty());
    }

    @Test
    void aWholeBlockBiteByBiteIsFivePelletsAndOneWord() {
        int pellets = 0;
        for (int cube = 0; cube < 64; cube++) {
            assertTrue(ground.told.isEmpty());
            pellets += ground.dig(points, HERE, 1L << cube, null, CubeDig.NO_VERSION).pellets();
        }
        assertEquals(5, pellets);
        assertEquals(0, points.left());
        assertEquals(List.of("block"), ground.told);
    }

    @Test
    void aShapeOverSeveralBlocksIsToldOnceByItsLastCube() {
        CubeJob job = new CubeJob(HERE, CubeShape.slope(Direction.EAST, 1, 2));
        assertTrue(job.shape().blocks() > 2);
        int cubes = 0;
        for (int i = 0; i < job.shape().blocks(); i++) {
            assertTrue(ground.told.isEmpty());
            Result result = ground.dig(points, job.block(i), CubeMask.FULL, job, CubeDig.NO_VERSION);
            assertEquals(job.shape().cubes(i), result.removed());       // never more than the shape wants
            assertEquals(i == job.shape().blocks() - 1, result.shapeDone());
            cubes += result.cubes();
        }
        assertEquals(job.shape().count(), cubes);
        assertEquals(List.of("shape"), ground.told);
        Result after = ground.dig(points, job.block(0), CubeMask.FULL, job, CubeDig.NO_VERSION);
        assertEquals(Outcome.NOTHING_LEFT, after.outcome());
        assertTrue(after.shapeDone());
        assertEquals(List.of("shape"), ground.told);
    }

    @Test
    void aShapePartlyInMissingLandIsNotDone() {
        CubeJob job = new CubeJob(HERE, CubeShape.slope(Direction.EAST, 1, 2));
        ground.missing.add(job.block(1));
        for (int i = 0; i < job.shape().blocks(); i++) {
            Result result = ground.dig(points, job.block(i), CubeMask.FULL, job, CubeDig.NO_VERSION);
            assertEquals(i == 1 ? Outcome.NOT_LOADED : Outcome.DUG, result.outcome());
            assertFalse(result.shapeDone());
        }
        assertTrue(ground.told.isEmpty());
    }

    @Test
    void anOldVersionIsSaidAndDoesNotStopHer() {
        long seen = ground.version;
        Result mine = ground.dig(points, HERE, 1, null, seen);
        assertFalse(mine.groundChanged());
        Result hers = ground.dig(points, HERE, 2, null, seen);          // (she looked before my bite)
        assertEquals(Outcome.DUG, hers.outcome());
        assertTrue(hers.groundChanged());
        assertFalse(ground.dig(points, HERE, 4, null, hers.version()).groundChanged());
    }

    @Test
    void stoneGivesNothing() {
        ground.stones.add(HERE);
        Result result = ground.dig(points, HERE, CubeMask.FULL, null, CubeDig.NO_VERSION);
        assertEquals(Outcome.NOT_SOIL, result.outcome());
        assertEquals(0, points.left());
        assertTrue(ground.cut.isEmpty());
    }

    @Test
    void dugForNobodyPaysNobody() {
        Result result = ground.dig(null, HERE, CubeMask.FULL, null, CubeDig.NO_VERSION);
        assertEquals(64, result.cubes());
        assertEquals(0, result.pellets());
    }
}
