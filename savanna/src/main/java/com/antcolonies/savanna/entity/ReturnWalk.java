package com.antcolonies.savanna.entity;

import java.util.Arrays;

import com.antcolonies.colony.AwayReport;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.FieldLife;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.goal.FleeGoal;
import com.antcolonies.entity.goal.StoreFoodGoal;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.nav.StepKind;
import com.antcolonies.savanna.entity.goal.RetreatGoal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Trial only. A loaded body owns the load again before any store or reporting action. */
final class ReturnWalk {
    private static final int MAX_STEPS = 32;
    private static final String PATH = "ReturnWalk";
    private static final String EXPOSED = "ReturnRiskChecked";

    // Old flat paths have no face array. DOWN is zero in the Minecraft direction encoding.
    private static final String FACES = "ReturnFaces";
    private long[] saved;
    private byte[] faces;
    private boolean checked;

    void load(CompoundTag tag) {
        checked = tag.getBoolean(EXPOSED);
        faces = tag.contains(FACES) ? tag.getByteArray(FACES) : null;
        saved = tag.contains(PATH) ? tag.getLongArray(PATH) : null;
    }

    void save(TermiteWorkerEntity worker, CompoundTag tag) {
        var nav = worker.getNavigator();
        var route = nav.getPlannedRoute();
        if (!checked && saved == null && route == null) return;
        Colony colony = worker.getColony();
        if (colony == null || !colony.foodMap().pendingReturn(worker.getUUID(), worker.isCarryingSeed())) return;
        if (checked) tag.putBoolean(EXPOSED, true);
        if (saved != null) {
            tag.putLongArray(PATH, saved);
            if (faces != null) tag.putByteArray(FACES, faces);
            return;
        }
        if (route == null || worker.isNoAi() || worker.staysABody() || worker.isPassenger() || worker.isVehicle()) return;
        BlockPos start = worker.blockPosition();
        BlockPos home = colony.getCenter();
        // A garden can be deeper than the distance to the entrance.
        if (worker.runsGoal(FleeGoal.class) || worker.runsGoal(RetreatGoal.class)) return;
        if (!worker.runsGoal(StoreFoodGoal.class)
                && route.end().cell().distSqr(home) >= start.distSqr(home)) return;
        if (nav.isClimbing() || nav.isInChannel()) return;
        long[] path = new long[MAX_STEPS + 1];
        byte[] sides = null;
        path[0] = start.asLong();
        int length = 1;
        int complete = 1;
        for (int i = nav.getNextWaypoint(); i < route.size() && length < path.length; i++) {
            var step = route.step(i);
            Foothold to = step.to();
            if (length == 1 && to.cell().equals(start) && to.isFloor()) continue;
            if (!supported(step.kind())) break;
            if (!to.isFloor()) {
                if (sides == null) sides = new byte[path.length];
                sides[length] = (byte) to.surface().get3DDataValue();
            }
            path[length++] = to.cell().asLong();
            if (to.isFloor()) complete = length;
        }
        if (complete > 1) {
            tag.putLongArray(PATH, Arrays.copyOf(path, complete));
            if (sides != null) tag.putByteArray(FACES, Arrays.copyOf(sides, complete));
        }
    }

    private static boolean supported(StepKind kind) {
        return switch (kind) {
            case WALK, ONTO_WALL, CLIMB_UP, CLIMB_DOWN, OFF_WALL, OVER_TOP, OVER_EDGE -> true;
            default -> false;
        };
    }

    /** Ask the live planner for legal moves, without searching for a replacement route. */
    private static final class Check implements AntPathFinder.MoveSink {
        Foothold target;
        int ticks;

        @Override
        public void add(Foothold to, StepKind kind, double cost) {
            if (supported(kind) && target.equals(to)) ticks = (int) Math.ceil(cost * FieldLife.TICKS_PER_BLOCK);
        }
    }

    private static int reach(ServerLevel level, TermiteWorkerEntity worker, long[] path, byte[] sides, long elapsed) {
        if (sides != null && (sides.length != path.length || sides[0] != 0)) return 0;
        var map = new LevelCellMap(level, worker);
        Foothold from = Foothold.floor(worker.blockPosition());
        if (!from.isValid(map) || map.isSlope(from.cell())) return 0;
        Check check = null;
        int landed = 0;
        for (int i = 1; i < path.length && elapsed > 0; i++) {
            BlockPos cell = BlockPos.of(path[i]);
            int face = sides == null ? 0 : sides[i];
            if (face < 0 || face > 5 || face == Direction.UP.get3DDataValue()
                    || !LandReady.at(level, cell) || !level.isPositionEntityTicking(cell)
                    || !level.getFluidState(cell).isEmpty()) break;
            var to = new Foothold(cell, Direction.from3DDataValue(face));
            boolean flat = to.isFloor() && !map.isSlope(cell);
            if (flat && !level.getBlockState(cell).isAir()) break;
            if (flat && from.isFloor() && !map.isSlope(from.cell()) && cell.getY() == from.cell().getY()
                    && cell.distManhattan(from.cell()) == 1) {
                if (!to.isValid(map)) break;
                elapsed -= FieldLife.TICKS_PER_BLOCK;
            } else {
                if (check == null) check = new Check();
                check.target = to;
                check.ticks = 0;
                AntPathFinder.neighbours(map, from, check);
                if (check.ticks == 0) break;
                elapsed -= check.ticks;
            }
            if (elapsed < 0) break;
            // Never materialize halfway up a face or inside a ramp.
            if (flat) landed = i;
            from = to;
        }
        return landed;
    }

    // Never carry a stale plan into a subsequent unload or roll twice on the same return.
    void afterTick(TermiteWorkerEntity worker) {
        saved = null;
        faces = null;
        if (checked && !worker.isCarryingSeed()) {
            Colony c = worker.getColony();
            if (c == null || !c.foodMap().pendingReturn(worker.getUUID(), false)) checked = false;
        }
    }

    void resume(ServerLevel level, Colony colony, TermiteWorkerEntity worker, long elapsed) {
        long[] path = saved;
        byte[] sides = faces;
        saved = null;
        faces = null;
        if (path == null || path.length < 2 || path.length > MAX_STEPS + 1 || worker.isNoAi()
                || worker.staysABody() || !worker.isAlive() || worker.isPassenger() || worker.isVehicle()
                || worker.blockPosition().asLong() != path[0]
                || !colony.foodMap().pendingReturn(worker.getUUID(), worker.isCarryingSeed())) return;

        int steps = reach(level, worker, path, sides, elapsed);
        if (steps == 0) return;
        BlockPos start = worker.blockPosition();
        BlockPos last = BlockPos.of(path[steps]);
        BlockPos mostDangerous = start;
        BlockPos lastFloor = start;
        double chance = 0;
        var danger = colony.danger();
        var losses = danger.lostNumbers();
        boolean exposed = !checked && losses != null && losses.foragers() && !danger.isEmpty();
        for (int i = 0; exposed && i < steps; i++) {
            BlockPos cell = BlockPos.of(path[i]);
            // A loss partway through a climb must drop the cargo on solid ground.
            if ((sides == null || sides[i] == 0) && level.getBlockState(cell).isAir()) lastFloor = cell;
            if (cell.getY() < colony.getCenter().getY() || colony.nest().isInside(level, cell)) continue;
            double here = danger.lossChance(level, cell, null);
            if (here > chance) {
                chance = here;
                mostDangerous = lastFloor;
            }
        }
        if (last.equals(start)) return;
        boolean lost = chance > 0 && colony.random().nextDouble() < chance;
        if (chance > 0) checked = true;
        BlockPos end = lost ? mostDangerous : last;
        worker.moveTo(end.getX() + 0.5, end.getY(), end.getZ() + 0.5, worker.getYRot(), 0);
        worker.setDeltaMovement(Vec3.ZERO);
        if (lost) {
            // Normal death drops this worker's load and clears its report. It was
            // never counted inside, so DangerMap.lose would subtract a second worker.
            colony.away().note(level, AwayReport.What.LOST_IN_DANGER, 1);
            worker.kill();
        }
    }
}
