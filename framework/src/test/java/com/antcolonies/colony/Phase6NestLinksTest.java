package com.antcolonies.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

class Phase6NestLinksTest {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    @Test
    void pairedFloorUsesTheActualLegacyRoomsAtEitherDepthAndOrientation() {
        for (Direction forward : SIDES) {
            for (int depth : new int[] {Nest.MIN_SHAFT_DEPTH, Nest.SHAFT_DEPTH}) {
                BlockPos shaft = new BlockPos(15, 65, 16).below(depth);
                NestPlan.Chamber royal = NestPlan.chambers(shaft, forward, 1).getFirst();
                var gardens = NestPlan.gardens(royal, forward, 6);
                Set<BlockPos> oldFloor = new HashSet<>(royal.cells());
                oldFloor.add(shaft);
                gardens.forEach(garden -> oldFloor.addAll(garden.cells()));
                assertEquals(73, oldFloor.size());

                Set<BlockPos> proposed = new HashSet<>(oldFloor);
                for (int side : new int[] {-1, 1}) {
                    proposed.addAll(Phase6NestLinks.approach(royal.center(), forward, side));
                    proposed.add(Phase6NestLinks.crossDoor(royal.center(), forward, side));
                }
                assertEquals(85, proposed.size());
                assertTrue(proposed.stream().allMatch(pos -> pos.getY() == shaft.getY()));
                Set<BlockPos> avoidRoyal = Set.copyOf(royal.room());
                Direction clockwise = forward.getClockWise();
                Set<BlockPos> beds = new HashSet<>();
                for (int i = 0; i < gardens.size(); i++) {
                    for (int dz : new int[] {-1, 1}) {
                        if (i == 0 && dz == -1) {
                            continue; // keep the two royal-side G1 corners free for brood
                        }
                        for (int dx : new int[] {-1, 1}) {
                            beds.add(gardens.get(i).center().relative(clockwise, dx).relative(forward, dz));
                        }
                    }
                }
                assertEquals(22, beds.size());
                assertEquals(0, beds.stream().filter(distances(oldFloor, avoidRoyal, shaft)::containsKey).count());
                assertEquals(22, beds.stream().filter(distances(proposed, avoidRoyal, shaft)::containsKey).count());

                BlockPos westLink = Phase6NestLinks.approach(royal.center(), forward, -1).getLast();
                BlockPos westGarden = gardens.get(3).center();
                assertEquals(13, distances(proposed, avoidRoyal, shaft).get(westGarden).intValue());
                Set<BlockPos> closedWest = new HashSet<>(avoidRoyal);
                closedWest.add(westLink);
                assertEquals(21, distances(proposed, closedWest, shaft).get(westGarden).intValue());

                BlockPos lastDoor = gardens.get(5).cells().getFirst();
                assertFalse(distances(proposed, Set.of(lastDoor), shaft).containsKey(gardens.get(5).center()));
                assertTrue(distances(proposed, Set.of(), shaft).containsKey(gardens.get(5).center()));
            }
        }
    }

    @Test
    void excavationRequiresALoadedReachableFaceDrySoilRoofAndNoProtectedCell() {
        BlockPos target = new BlockPos(0, 62, 0);
        BlockPos face = target.north();
        BlockPos roof = target.above();
        Predicate<BlockPos> yes = pos -> true;
        Predicate<BlockPos> no = pos -> false;
        assertTrue(Phase6NestLinks.safeToExcavate(target, face, yes, yes, yes, no, yes));
        for (BlockPos unloaded : Set.of(target, roof, face)) {
            assertFalse(Phase6NestLinks.safeToExcavate(target, face, pos -> !pos.equals(unloaded),
                    yes, yes, no, yes));
        }
        assertFalse(Phase6NestLinks.safeToExcavate(target, face, yes, no, yes, no, yes)); // water or stone
        assertFalse(Phase6NestLinks.safeToExcavate(target, face, yes, yes, no, no, yes)); // shallow/no soil roof
        assertFalse(Phase6NestLinks.safeToExcavate(target, face, yes, yes, yes, target::equals, yes)); // other gallery
        assertFalse(Phase6NestLinks.safeToExcavate(target, face, yes, yes, yes, roof::equals, yes)); // protected roof
        assertFalse(Phase6NestLinks.safeToExcavate(target, face, yes, yes, yes, no, no)); // obstructed face
        assertFalse(Phase6NestLinks.safeToExcavate(target, target.below(), yes, yes, yes, no, yes));
        assertFalse(Phase6NestLinks.safeToExcavate(target, target.north(2), yes, yes, yes, no, yes));
    }

    private static Map<BlockPos, Integer> distances(Set<BlockPos> floor, Set<BlockPos> forbidden, BlockPos start) {
        Map<BlockPos, Integer> result = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        result.put(start, 0);
        while (!queue.isEmpty()) {
            BlockPos here = queue.remove();
            for (Direction side : SIDES) {
                BlockPos cell = here.relative(side);
                if (floor.contains(cell) && !forbidden.contains(cell) && !result.containsKey(cell)) {
                    result.put(cell, result.get(here) + 1);
                    queue.add(cell);
                }
            }
        }
        return result;
    }
}
