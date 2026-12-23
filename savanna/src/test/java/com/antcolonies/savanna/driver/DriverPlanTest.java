package com.antcolonies.savanna.driver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.antcolonies.cubes.CubeGround;
import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.Spots;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.CellMap;
import com.antcolonies.nav.Foothold;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.driver.nest.DriverPlan.Job;
import com.antcolonies.savanna.driver.nest.DriverPlan.Kind;
import com.antcolonies.savanna.driver.nest.DriverPlan.Part;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** The driver ants' nest on paper, dug job by job in pretend ground: nobody who walks in may be caught in it, at any moment. */
class DriverPlanTest {
    private static final BlockPos GROUND = new BlockPos(100, 64, -40);

    private static DriverPlan plan(long seed) {
        Direction front = Direction.from2DDataValue((int) (seed & 3));
        return new DriverPlan(GROUND, front, seed, (seed & 4) == 0, 4, 4, GROUND.relative(front, 2));
    }

    /** Flat soil up to y 63, with cubes taken out of it, seen as an insect that fits the small tunnels sees it. */
    private static final class Ground implements CellMap {
        final Map<BlockPos, Long> cut = new HashMap<>();
        final Map<BlockPos, Direction> ramps = new HashMap<>();
        final CubeGround cubes = (x, y, z) -> left(new BlockPos(x, y, z));

        long left(BlockPos pos) {
            return ramps.containsKey(pos) ? CubeMask.FULL : cut.getOrDefault(pos, pos.getY() < GROUND.getY() ? CubeMask.FULL : CubeMask.EMPTY);
        }

        void dig(Job job) {
            List<Part> all = new ArrayList<>(job.parts());
            all.addAll(job.edges());
            for (Part part : all) {
                cut.put(part.block().immutable(), left(part.block()) & ~part.cubes());
            }
            if (job.high() != null) {
                BlockPos ramp = job.parts().get(0).block();
                cut.remove(ramp);
                ramps.put(ramp, job.high());
            }
        }

        private boolean isCut(BlockPos pos) {
            long left = left(pos);
            return left != CubeMask.EMPTY && left != CubeMask.FULL;
        }

        @Override
        public boolean isOpen(BlockPos pos) {
            return left(pos) == CubeMask.EMPTY;
        }

        @Override
        public boolean isSolidFace(BlockPos pos, Direction face) {
            if (ramps.containsKey(pos)) {
                return face == Direction.DOWN || face == ramps.get(pos);
            }
            return CubeMask.count(left(pos) & Spots.side(face.getStepX(), face.getStepY(), face.getStepZ())) >= 10;
        }

        @Override
        public int slopeHeight(BlockPos cell, int u, int w) {
            Direction high = ramps.get(cell);
            return high == null ? -1 : 2 * switch (high) {
                case EAST -> u + 1;
                case WEST -> 8 - u;
                case SOUTH -> w + 1;
                default -> 8 - w;
            };
        }

        @Override
        public long[] ways(BlockPos cell) {
            return isCut(cell) ? Spots.ways(Spots.at(cubes, cell.getX(), cell.getY(), cell.getZ())) : Spots.NONE;
        }

        @Override
        public boolean hasDoor(BlockPos cell, long way, Direction side) {
            return Spots.hasDoor(cubes, cell.getX(), cell.getY(), cell.getZ(), way, side.getStepX(), side.getStepY(), side.getStepZ());
        }
    }

    /** Which footholds an insect gets to from {@code start} and never back from. */
    private static Set<Foothold> traps(Ground ground, BlockPos start, int[] inNiches) {
        Foothold from = Foothold.floor(start);
        Map<Foothold, List<Foothold>> back = new HashMap<>();
        Set<Foothold> seen = new HashSet<>(Set.of(from));
        ArrayDeque<Foothold> open = new ArrayDeque<>(seen);
        while (!open.isEmpty()) {
            Foothold at = open.poll();
            AntPathFinder.neighbours(ground, at, (to, kind, cost) -> {
                if (to.cell().distManhattan(GROUND) < 26) {
                    back.computeIfAbsent(to, k -> new ArrayList<>()).add(at);
                    if (seen.add(to)) {
                        open.add(to);
                    }
                }
            });
        }
        Set<Foothold> home = new HashSet<>(Set.of(from));
        open.add(from);
        while (!open.isEmpty()) {
            for (Foothold by : back.getOrDefault(open.poll(), List.of())) {
                if (home.add(by)) {
                    open.add(by);
                }
            }
        }
        inNiches[0] += (int) seen.stream().filter(Foothold::isWay).count();
        seen.removeAll(home);
        return seen;
    }

    @Test
    void sumsAsPlanned() {
        for (long seed = 0; seed < 200; seed++) {
            DriverPlan plan = plan(seed);
            int[] dug = new int[4], niches = new int[4], edges = new int[4];
            for (Job job : plan.jobs()) {
                int parts = job.parts().stream().mapToInt(p -> CubeMask.count(p.cubes())).sum();
                (job.kind() == Kind.BITES ? niches : dug)[job.stage()] += parts;
                edges[job.stage()] += job.cubes() - parts;
            }
            // (on flat ground the block over the top slope is air already: 64 less each)
            // (and some of the room's upper blocks stays hanging under the roof's edges)
            int[] most = {1056 + 64, 544 + 64, 256, 256};
            for (int stage = 0; stage < 4; stage++) {
                assertTrue(dug[stage] <= most[stage] && dug[stage] > most[stage] * 0.6, "seed " + seed + " stage " + stage + ": " + dug[stage] + " of " + most[stage]);
            }
            assertTrue(niches[0] >= 6, "no niche at the start, seed " + seed);
        }
    }

    @Test
    void noTwoAlike() {
        assertNotEquals(plan(1).dug(), plan(9).dug());
        Set<Object> all = new HashSet<>();
        for (long seed = 0; seed < 200; seed++) {
            DriverPlan p = new DriverPlan(GROUND, Direction.SOUTH, seed, true, 4, 4, GROUND);
            all.add(p.dug());
        }
        assertEquals(200, all.size());
    }

    /** After every job of 200 nests: whoever gets in anywhere gets out again, and the queen's place is reached. */
    @Test
    void nobodyIsCaught() {
        List<String> caught = new ArrayList<>();
        int[] inNiches = new int[1];
        for (long seed = 0; seed < 200; seed++) {
            DriverPlan plan = plan(seed);
            Ground ground = new Ground();
            int n = 0;
            for (Job job : plan.jobs()) {
                ground.dig(job);
                Set<Foothold> traps = traps(ground, plan.mouth(plan.firstHole()), inNiches);
                if (!traps.isEmpty()) {
                    caught.add("seed " + seed + " after job " + n + " " + job.kind() + ": " + traps.size() + " as " + traps.iterator().next());
                }
                n++;
            }
            for (int hole = 0; hole < 2; hole++) {
                assertTrue(AntPathFinder.find(ground, plan.mouth(hole), BlockPos.containing(plan.queenPlace()), 6000) != null, "no way in, seed " + seed);
            }
        }
        assertTrue(inNiches[0] > 200, "hardly a niche one can walk into: " + inNiches[0]); // (else this proves nothing about them)
        assertTrue(caught.isEmpty(), caught.size() + " times: " + caught.subList(0, Math.min(8, caught.size())));
    }

    @Test
    void everySideStillHolds() {
        for (long seed = 0; seed < 200; seed++) {
            DriverPlan plan = plan(seed);
            Ground ground = new Ground();
            plan.jobs().forEach(ground::dig);
            for (BlockPos block : plan.dug().keySet()) {
                int[] at = plan.local(block);
                boolean underTheRoof = at[1] == DriverPlan.UPPER && at[0] >= DriverPlan.X0 && at[0] <= DriverPlan.X1 && at[2] >= DriverPlan.Z0 && at[2] <= DriverPlan.Z1;
                if (ground.isCut(block) && !underTheRoof) {
                    for (Direction side : Direction.values()) {
                        if (ground.isOpen(block.relative(side))) {
                            assertTrue(ground.isSolidFace(block, side), "seed " + seed + " " + block + " " + side);
                        }
                    }
                }
            }
        }
    }

    @Test
    void placesAndSaving() {
        for (long seed = 0; seed < 8; seed++) {
            DriverPlan plan = plan(seed);
            assertEquals(plan, DriverPlan.load(plan.save()).orElseThrow());
            Vec3 there = plan.point(0.7, 0.5, -1.2);
            assertTrue(plan.local(there).distanceTo(new Vec3(0.7, 0.5, -1.2)) < 1e-9);
            assertEquals(plan.cell(0, DriverPlan.FLOOR, 0), BlockPos.containing(plan.point(0.5, 0.1, 0)));
            assertEquals(plan.cell(-1, DriverPlan.FLOOR, 1), BlockPos.containing(plan.point(-0.5, 0.1, 1)));
            assertEquals(GROUND.getY(), plan.mouth(0).getY());
        }
        assertEquals(0, DriverPlan.stageFor(20));
        assertEquals(0, DriverPlan.stageFor(69));
        assertEquals(1, DriverPlan.stageFor(70));
        assertEquals(3, DriverPlan.stageFor(400));
    }
}
