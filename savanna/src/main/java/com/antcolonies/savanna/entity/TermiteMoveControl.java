package com.antcolonies.savanna.entity;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.nav.AntMoveControl;
import com.antcolonies.nav.Route;
import com.antcolonies.nav.StepKind;
import com.antcolonies.savanna.colony.SavannaParts;

import net.minecraft.core.BlockPos;

/** Keep right on ordinary straight gallery floors in the termite trial. */
final class TermiteMoveControl extends AntMoveControl {
    private final AbstractAntEntity termite;
    private static final double OFFSET = 0.2;
    private Route.Step checked;
    private int dx, dz;

    TermiteMoveControl(AbstractAntEntity termite) {
        super(termite);
        this.termite = termite;
    }

    @Override
    public void setWantedPosition(double x, double y, double z, double speed) {
        var nav = termite.getNavigator();
        var route = nav.getPlannedRoute();
        int next = nav.getNextWaypoint();
        var step = route != null && next > 0 && next < route.size() ? route.step(next) : null;
        if (step != checked) {
            checked = step;
            dx = dz = 0;
            if (step != null && step.kind() == StepKind.WALK)
                checkPassage(route.step(next - 1).to().cell(), step.to().cell());
        }
        // The ordinary lane target lies on the next cell's centre line along the walk.
        // Leave crowd detours, waiting and exact movement alone.
        if (step != null && speed > 0 && (dx != 0 || dz != 0) && !nav.isMovingExactly()) {
            var to = step.to().cell();
            if (dx != 0 && x == to.getX() + 0.5 && Math.abs(z - to.getZ() - 0.5) <= 0.25)
                z = to.getZ() + 0.5 + dx * OFFSET;
            if (dz != 0 && z == to.getZ() + 0.5 && Math.abs(x - to.getX() - 0.5) <= 0.25)
                x = to.getX() + 0.5 - dz * OFFSET;
        }
        super.setWantedPosition(x, y, z, speed);
    }

    private void checkPassage(BlockPos from, BlockPos to) {
        var colony = termite.getColony();
        if (colony == null || colony.version() != SavannaParts.TERMITE_TRIAL || from.getY() != to.getY()
                || from.distManhattan(to) != 1) return;
        var level = termite.level();
        int x = to.getX() - from.getX(), z = to.getZ() - from.getZ();
        if (level.isEmptyBlock(to) && solid(to.above()) && solid(to.below())
                && solid(to.offset(-z, 0, x)) && solid(to.offset(z, 0, -x))) {
            dx = x;
            dz = z;
        }
    }

    private boolean solid(BlockPos pos) {
        var level = termite.level();
        return level.getBlockState(pos).isCollisionShapeFullBlock(level, pos);
    }
}
