package com.antcolonies.colony;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Coordinates and conservative excavation gate for the Phase 6 passage study. No legacy plan changes. */
final class Phase6NestLinks {
    private Phase6NestLinks() {
    }

    /** The finite route graph uses the real legacy floor plus twelve proposed cells. */
    record Plan(Set<BlockPos> floor, List<BlockPos> west, List<BlockPos> east, BlockPos westCross,
            BlockPos eastCross, Set<BlockPos> additions, List<BlockPos> gardenCells) {
        static Plan of(BlockPos bottom, NestLayout layout) {
            NestPlan.Chamber royal = layout.of(NestPlan.Kind.QUEEN);
            if (royal == null || layout.gardens().size() < 3) {
                return null;
            }
            var forward = layout.direction();
            List<BlockPos> west = approach(royal.center(), forward, -1);
            List<BlockPos> east = approach(royal.center(), forward, 1);
            BlockPos westCross = crossDoor(royal.center(), forward, -1);
            BlockPos eastCross = crossDoor(royal.center(), forward, 1);
            Set<BlockPos> additions = new HashSet<>(west);
            additions.addAll(east);
            additions.add(westCross);
            additions.add(eastCross);
            Set<BlockPos> floor = new HashSet<>(royal.cells());
            floor.add(bottom);
            layout.gardens().forEach(garden -> floor.addAll(garden.cells()));
            return new Plan(Set.copyOf(floor), west, east, westCross, eastCross, Set.copyOf(additions),
                    layout.gardens().stream().flatMap(garden -> garden.room().stream()).toList());
        }
    }

    /** The previous open cell toward the shaft, for a live bite to recheck this exact path. */
    static Map<BlockPos, BlockPos> connections(Set<BlockPos> walkable, BlockPos start) {
        if (!walkable.contains(start)) {
            return Map.of();
        }
        Map<BlockPos, BlockPos> reached = new HashMap<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        todo.add(start);
        reached.put(start, start);
        while (!todo.isEmpty()) {
            BlockPos current = todo.remove();
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos next = current.relative(direction);
                if (walkable.contains(next) && reached.putIfAbsent(next, current) == null) {
                    todo.add(next);
                }
            }
        }
        return Map.copyOf(reached);
    }

    /** Five approach cells per side, from the shaft tunnel toward G2/G3. */
    static List<BlockPos> approach(BlockPos royal, Direction forward, int side) {
        Direction outward = sideDirection(forward, side);
        BlockPos joint = royal.relative(forward, -3);
        List<BlockPos> cells = new ArrayList<>(5);
        for (int i = 1; i <= 4; i++) {
            cells.add(joint.relative(outward, i));
        }
        cells.add(royal.relative(forward, -2).relative(outward, 4));
        return List.copyOf(cells);
    }

    /** The door linking G1 and G4/G5, on the same floor. */
    static BlockPos crossDoor(BlockPos royal, Direction forward, int side) {
        return royal.relative(forward, 4).relative(sideDirection(forward, side), 2);
    }

    private static Direction sideDirection(Direction forward, int side) {
        if (!forward.getAxis().isHorizontal() || (side != -1 && side != 1)) {
            throw new IllegalArgumentException("Expected a horizontal nest orientation and a side of -1 or 1");
        }
        return side < 0 ? forward.getCounterClockWise() : forward.getClockWise();
    }

    /**
     * A new passage bite can only join the existing reachable floor sideways, in loaded, dry excavatable ground
     * below an intact soil roof. The caller supplies ownership/gallery exclusion and actual stand clearance.
     */
    static boolean safeToExcavate(BlockPos target, BlockPos face, Predicate<BlockPos> loaded,
            Predicate<BlockPos> dryDiggable, Predicate<BlockPos> intactRoof, Predicate<BlockPos> protectedCell,
            Predicate<BlockPos> clearReachableFace) {
        BlockPos roof = target.above();
        return target.getY() == face.getY() && target.distManhattan(face) == 1
                && loaded.test(target) && loaded.test(roof) && loaded.test(face)
                && !protectedCell.test(target) && !protectedCell.test(roof)
                && dryDiggable.test(target) && intactRoof.test(roof) && clearReachableFace.test(face);
    }
}
