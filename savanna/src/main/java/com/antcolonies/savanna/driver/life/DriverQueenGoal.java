package com.antcolonies.savanna.driver.life;

import java.util.EnumSet;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.nav.AntNavigator;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * The driver ant queen of a colony: she waits at the trunk till her room is dug, walks down the slope, lies down in her
 * place to the pixel, her head the right way, and stays. (Not {@code QueenToRoomGoal}: that one ends in a block's middle.)
 */
public class DriverQueenGoal extends Goal {
    /** Her last little way, by our own steps (blocks a tick: her walking pace), and how fast she turns there (degrees a tick). */
    private static final double STEP = 0.0175;
    private static final float TURN = 3.0F;
    /** So near her cell's way ends and the last little way begins (blocks, sideways). */
    private static final double LAST = 1.1;
    /** No way there: she asks again after this long (ticks). */
    private static final int RETRY = 60;

    private final DriverAntQueenEntity queen;
    private int askAgain, noWay;

    public DriverQueenGoal(DriverAntQueenEntity queen) {
        this.queen = queen;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Nullable
    private DriverHome home() {
        Colony colony = queen.getColony();
        DriverHome home = colony == null ? null : DriverHome.of(colony).orElse(null);
        return home == null || home.plan() == null ? null : home;
    }

    /** Whether she lies in her place in the finished room. */
    public static boolean liesAt(DriverAntQueenEntity queen, DriverPlan plan) {
        return queen.position().distanceToSqr(plan.queenPlace()) < 0.05 * 0.05;
    }

    /** What her legs do, in words. */
    static String describe(DriverAntQueenEntity queen) {
        AntNavigator legs = queen.getNavigator();
        return legs.isDone() ? legs.hasFailed() ? "no way: " + legs.whyNoWay() : "standing" : "walking to " + legs.getGoal().toShortString();
    }

    @Override
    public boolean canUse() {
        return home() != null;
    }

    @Override
    public void stop() {
        queen.getNavigator().stop();
    }

    @Override
    public void tick() {
        DriverHome home = home();
        if (home == null || queen.isActing()) {
            return;
        }
        DriverPlan plan = home.plan();
        if (!home.roomReady()) {
            walk(plan.waitPlace());
            return;
        }
        Vec3 place = plan.queenPlace();
        Vec3 way = place.subtract(queen.position());
        boolean here = queen.blockPosition().equals(BlockPos.containing(place.add(0.0, 0.1, 0.0)));
        if (here || Math.abs(way.y) < 0.3 && way.horizontalDistance() < LAST && !queen.isClimbing()) {
            lieDown(place, way.horizontalDistance(), plan.queenYaw());
            noWay = 0;
        } else {
            // (her place blocked: to the nearest finished floor, every other try)
            walk(BlockPos.containing((noWay % 2 == 0 ? place : home.nearestFloor(place)).add(0.0, 0.1, 0.0)));
        }
    }

    private void walk(BlockPos cell) {
        if (!queen.getNavigator().isDone() || --askAgain > 0) {
            return;
        }
        if (queen.blockPosition().distManhattan(cell) == 0) {
            return;
        }
        noWay = queen.getNavigator().moveTo(cell, 1.0) && noWay % 2 == 0 ? 0 : noWay + 1;
        askAgain = RETRY;
    }

    private void lieDown(Vec3 place, double left, float yaw) {
        if (!queen.getNavigator().isDone()) {
            queen.getNavigator().stop();
        }
        queen.getNavigator().stepToward(queen.position(), 1.0); // (as one closed in: she is never shuffled aside)
        if (left > 0.001) {
            Vec3 way = place.subtract(queen.position());
            double part = Math.min(1.0, STEP / left);
            queen.setDeltaMovement(0.0, queen.getDeltaMovement().y, 0.0);
            queen.setPos(queen.getX() + way.x * part, queen.getY(), queen.getZ() + way.z * part);
        }
        float to = Mth.approachDegrees(queen.getYRot(), yaw, TURN);
        queen.setYRot(to);
        queen.setYBodyRot(to);
        queen.setYHeadRot(to);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
