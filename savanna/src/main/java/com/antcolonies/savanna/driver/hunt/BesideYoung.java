package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.driver.life.DriverLife;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.driver.nest.DriverStep;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Her way down into the room, to the edge of the grubs' heap: there prey is laid down. Every number is my pick. */
final class BesideYoung {
    /**
     * The grubs in the room, as the curtain counts it (the queen's middle is 0, she lies along x): food is laid along the
     * edge of their heap, from here to there. The heap itself is drawn by {@code client/curtain/BroodHeap}: change both.
     */
    private static final double GRUBS_FROM = 0.28, GRUBS_TO = 0.80, GRUBS_EDGE = 0.70;
    /** Her last little way to them (blocks a tick), and the longest she takes over it (ticks). */
    private static final double STEP = 0.03;
    private static final int STEPS = 80;
    /** So many walks may fail, so long after each other (ticks), before she lays it down where she is. */
    private static final int FAILS = 3, AGAIN = 20;

    private final DriverAntEntity ant;
    /** Where she stands to lay it down, and the way she faces; null: only a cell of the room. */
    @Nullable
    private Vec3 stand;
    @Nullable
    private BlockPos goal;
    private float faces;
    private int steps, fails, wait;

    BesideYoung(DriverAntEntity ant) {
        this.ant = ant;
    }

    /** Whether she is in the room: what she lays down here is home. */
    static boolean inRoom(ServerLevel level, @Nullable Colony colony, DriverAntEntity ant) {
        return colony != null && (colony.nest().getAllRoomCells(level).contains(ant.blockPosition()) || colony.nest().getNurseryCells(level).contains(ant.blockPosition()));
    }

    /** A tick nearer. True: she stands there, or there is no way for her. */
    boolean arrived(ServerLevel level, Colony colony) {
        if (goal != null && ant.getNavigator().isDone()) {
            if (ant.blockPosition().distManhattan(goal) <= 1) {
                return stand == null || upToThem();
            }
            goal = null;
            fails++;
            wait = AGAIN;
        }
        if (goal != null || --wait > 0) {
            return false;
        }
        if (fails >= FAILS) {
            return true;
        }
        DriverPlan plan = DriverHome.of(colony).map(DriverHome::plan).orElse(null);
        if (plan == null) {
            return true;
        }
        goal = beside(level, colony) && fails == 0 ? BlockPos.containing(stand.x, stand.y + 0.1, stand.z) : cell(level, colony, plan);
        if (goal == null || !ant.getNavigator().moveTo(goal, 1.0) && !ant.blockPosition().equals(goal)) {
            goal = null;
            fails++;
            wait = AGAIN;
        }
        return false;
    }

    /** A cell of the nursery, or of the room; not one the queen lies in: her own point is near her front, her body goes on behind it. */
    @Nullable
    private BlockPos cell(ServerLevel level, Colony colony, DriverPlan plan) {
        stand = null;
        Vec3 at = plan.queenPlace().add(0.0, 0.1, 0.0), back = Vec3.directionFromRotation(0.0F, plan.queenYaw()).scale(-0.6);
        Set<BlockPos> hers = new java.util.HashSet<>(List.of(BlockPos.containing(at), BlockPos.containing(at.add(back))));
        List<BlockPos> cells = new ArrayList<>(colony.nest().getNurseryCells(level));
        cells.removeAll(hers);
        if (cells.isEmpty()) {
            cells.addAll(colony.nest().getAllRoomCells(level));
            cells.removeAll(hers);
        }
        BlockPos floor = plan.cell(0, DriverPlan.FLOOR, 0);
        return cells.stream().min(Comparator.comparingDouble(cell -> cell.distSqr(floor))).orElse(null);
    }

    /** Picks a place at the edge of the grubs' heap; false while no curtain says where the room's middle is. */
    private boolean beside(ServerLevel level, Colony colony) {
        var curtain = DriverLife.of(colony).map(life -> life.curtain(level)).orElse(null);
        steps = 0;
        if (curtain == null) {
            stand = null;
            return false;
        }
        Vector3f at = new Vector3f((float) Mth.nextDouble(ant.getRandom(), GRUBS_FROM, GRUBS_TO), 0.0F, (float) (GRUBS_EDGE + LayPartGoal.laysAt(ant))).rotateY(curtain.roomTurn());
        Vector3f way = new Vector3f(0.0F, 0.0F, -1.0F).rotateY(curtain.roomTurn());
        stand = curtain.position().add(at.x, at.y, at.z);
        faces = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        return true;
    }

    /** The last little way on her own feet, then she turns to them. True when she stands there, or has tried long enough. */
    private boolean upToThem() {
        if (++steps > STEPS) {
            return true;
        }
        Vec3 way = stand.subtract(ant.position());
        double far = way.horizontalDistance();
        if (far > 0.02) {
            DriverStep.toward(ant, stand, STEP);
            turn(far > 0.1 ? (float) Math.toDegrees(Math.atan2(-way.x, way.z)) : faces);
            return false;
        }
        ant.getNavigator().stepToward(ant.position(), 1.0); // (as one closed in: nobody shuffles her aside)
        return turn(faces);
    }

    private boolean turn(float to) {
        JawReach.turn(ant, Mth.approachDegrees(ant.yBodyRot, to, 15.0F));
        return Mth.degreesDifferenceAbs(ant.yBodyRot, to) < 2.0F;
    }
}
