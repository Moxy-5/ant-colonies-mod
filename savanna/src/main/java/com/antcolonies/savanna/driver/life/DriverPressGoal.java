package com.antcolonies.savanna.driver.life;

import java.util.EnumSet;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * She stands pressed to her queen's side, facing her, for a while, then another takes the place: round the queen on the
 * march and in the room (real driver ant workers crowd their queen all the time).
 */
public class DriverPressGoal extends Goal {
    /** How long she stays (ticks, from and to; my picks). */
    private static final int FROM = 400, TO = 1200;
    private static final int GIVE_UP = 300;

    private final DriverAntEntity ant;
    @Nullable
    private DriverLife life;
    @Nullable
    private DriverAntQueenEntity queen;
    private int place, ticks, stays, notThere;

    public DriverPressGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.getRandom().nextInt(20) != 0 || ant.isActing() || !ant.onGround() || ant.hasFullMandibles() || !(ant.level() instanceof ServerLevel level)) {
            return false;
        }
        Colony colony = ant.getColony();
        life = colony == null ? null : DriverLife.of(colony).orElse(null);
        queen = life != null && colony.getQueen(level) instanceof DriverAntQueenEntity one && ant.distanceToSqr(one) < 36.0 ? one : null;
        if (queen == null || !queen.getNavigator().isDone()) {
            return false;
        }
        place = life.takePress(ant.getUUID(), level.getGameTime());
        return place >= 0;
    }

    @Override
    public void start() {
        ticks = 0;
        notThere = 0;
        stays = Mth.nextInt(ant.getRandom(), FROM, TO);
    }

    @Override
    public boolean canContinueToUse() {
        return queen != null && queen.isAlive() && queen.getNavigator().isDone() && ticks < stays && notThere < GIVE_UP;
    }

    @Override
    public void stop() {
        if (life != null) {
            life.leavePress(ant.getUUID());
        }
        ant.getNavigator().stop();
    }

    @Override
    public void tick() {
        ticks++;
        Vec3 at = DriverLife.pressPoint(queen, place);
        Vec3 way = at.subtract(ant.position());
        life.keepPress(ant.getUUID(), ant.level().getGameTime());
        if (way.horizontalDistance() < 0.05 && Math.abs(way.y) < 0.3) {
            ant.getNavigator().stop();
            float to = Mth.approachDegrees(ant.getYRot(), (float) Math.toDegrees(Math.atan2(-(queen.getX() - ant.getX()), queen.getZ() - ant.getZ())), 8.0F);
            ant.setYRot(to);
            ant.setYHeadRot(to);
            ant.getNavigator().stepToward(at, 1.0); // (as one closed in: nobody shuffles her aside)
            return;
        }
        notThere++;
        BlockPos cell = BlockPos.containing(at.x, queen.getY() + 0.1, at.z);
        if (!ant.getNavigator().isDone()) {
            return;
        }
        if (ant.blockPosition().distManhattan(cell) <= 1 && ant.getNavigator().stepToward(at, 1.0)) {
            return;
        }
        if (notThere % 20 == 1 && !ant.blockPosition().equals(cell) && !ant.getNavigator().moveTo(cell, 1.0)) {
            notThere = GIVE_UP;
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
