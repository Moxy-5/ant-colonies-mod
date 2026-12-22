package com.antcolonies.colony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** Short-lived trial memory. A failed route is local only with evidence of physical separation. */
final class FailedApproaches {
    // Bound the additional work on a failed search. Never search again to find a junction.
    private static final int MAX_CELLS = 16;
    private static final Direction[] SIDES = Direction.values();
    private final Map<BlockPos, List<Failure>> failures = new HashMap<>();
    private int fallbacks;
    private final List<Failure> scouts = new ArrayList<>();

    // A random scouting destination changes on every attempt. Only share failures
    // across destinations when a small sealed space separates the scout from them.
    void missedScout(Level level, BlockPos start, BlockPos destination) {
        long now = level.getGameTime();
        scouts.removeIf(f -> f.until <= now);
        Failure pocket = observe(level, start, destination, false, now + 40);
        if (pocket != null) {
            scouts.removeIf(f -> f.cells.contains(start));
            scouts.add(pocket);
        }
    }

    boolean blocksScout(Level level, BlockPos start, BlockPos destination) {
        for (var it = scouts.iterator(); it.hasNext();) {
            Failure f = it.next();
            if (level.getGameTime() >= f.until) {
                it.remove();
            } else if (f.cells.contains(start)) {
                if (f.opened(level)) it.remove();
                else if (!f.cells.contains(destination)) return true;
            }
        }
        return false;
    }

    private record Failure(boolean indoor, long until, Set<BlockPos> cells, Set<BlockPos> walls) {
        boolean shared() {
            return cells.isEmpty();
        }

        boolean opened(Level level) {
            for (BlockPos wall : walls) {
                if (LandReady.at(level, wall) && level.getBlockState(wall).isAir()) return true;
            }
            return false;
        }
    }

    // Only ordinary air surrounded by full collision blocks qualifies. A slope, fluid,
    // unavailable neighbor or unbounded field cannot prove where the failed approach ends.
    private static Failure observe(Level level, BlockPos start, BlockPos plant, boolean indoor, long until) {
        if (!LandReady.at(level, start) || !level.getBlockState(start).isAir()) return null;
        var cells = new HashSet<BlockPos>();
        var walls = new HashSet<BlockPos>();
        var pending = new ArrayList<BlockPos>();
        cells.add(start.immutable());
        pending.add(start.immutable());
        for (int i = 0; i < pending.size(); i++) {
            BlockPos cell = pending.get(i);
            if (cell.closerThan(plant, 2)) return null;
            for (Direction side : SIDES) {
                BlockPos next = cell.relative(side);
                if (cells.contains(next) || walls.contains(next)) continue;
                if (!LandReady.at(level, next)) return null;
                var state = level.getBlockState(next);
                if (state.isAir()) {
                    if (cells.size() == MAX_CELLS) return null;
                    cells.add(next);
                    pending.add(next);
                } else if (state.isCollisionShapeFullBlock(level, next)) {
                    walls.add(next);
                } else {
                    return null;
                }
            }
        }
        return new Failure(indoor, until, cells, walls);
    }

    void remember(Level level, BlockPos plant, BlockPos start, boolean indoor, int ticks, boolean singleClaim) {
        long until = level.getGameTime() + ticks;
        // A single plant claim already serializes the first probe after expiry.
        Failure local = singleClaim ? observe(level, start, plant, indoor, until) : null;
        var list = failures.computeIfAbsent(plant.immutable(), ignored -> new ArrayList<>());
        if (local == null) {
            fallbacks++;
            list.removeIf(f -> f.indoor == indoor);
            list.add(new Failure(indoor, until, Set.of(), Set.of()));
        } else {
            list.removeIf(f -> f.indoor == indoor && f.cells.contains(start));
            list.add(local);
        }
    }

    void prune(long now) {
        failures.values().removeIf(list -> {
            list.removeIf(f -> f.until <= now);
            return list.isEmpty();
        });
    }

    boolean blocked(Level level, BlockPos plant, BlockPos start, boolean indoor) {
        var list = failures.get(plant);
        if (list == null) return false;
        for (var it = list.iterator(); it.hasNext();) {
            Failure f = it.next();
            if (f.indoor != indoor) continue;
            if (f.shared()) return true;
            if (!f.cells.contains(start)) continue;
            if (!f.opened(level)) return true;
            it.remove();
        }
        return false;
    }

    void forget(BlockPos plant) {
        failures.remove(plant);
    }

    int fallbacks() {
        return fallbacks;
    }
}
