package com.antcolonies.savanna.driver.life;

import java.util.EnumSet;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.driver.nest.DriverStep;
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
    /** Nobody has laid for so long: she cleans her side of the queen all the same (ticks). */
    private static final int CLEANS = 1800;
    /** Half the queen's width where they press to her, how near the last little way begins, and its pace (blocks, blocks a tick). */
    private static final double QUEEN_SIDE = 0.107, LAST = 0.7, STEP = 0.03;

    private final DriverAntEntity ant;
    @Nullable
    private DriverLife life;
    @Nullable
    private DriverAntQueenEntity queen;
    private int place, ticks, stays, notThere, clip;
    private long cleanedAt;
    private boolean felt;

    public DriverPressGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.getRandom().nextInt(20) != 0 || ant.isActing() || ant.build() == DriverAntEntity.Build.SOLDIER || !ant.onGround() || ant.hasFullMandibles() || !(ant.level() instanceof ServerLevel level)) {
            return false;
        }
        Colony colony = ant.getColony();
        life = colony == null ? null : DriverLife.of(colony).orElse(null);
        queen = life != null && colony.getQueen(level) instanceof DriverAntQueenEntity one && ant.distanceToSqr(one) < 36.0 ? one : null;
        if (queen == null || !queen.getNavigator().isDone()) {
            return false;
        }
        place = life.takePress(ant.getUUID(), level.getGameTime(), place(ant.position()) > 0 ? 1 : -1);
        return place >= 0;
    }

    @Override
    public void start() {
        ticks = 0;
        notThere = 0;
        clip = 0;
        felt = false;
        cleanedAt = ant.level().getGameTime();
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
        if (clip > 0) {
            ant.stopActing();
        }
    }

    @Override
    public void tick() {
        ticks++;
        long now = ant.level().getGameTime();
        life.keepPress(ant.getUUID(), now);
        double size = ant.getLengthMm() / ant.build().commonest;
        Vec3 at = DriverLife.pressPoint(queen, place, QUEEN_SIDE + (ant.build() == DriverAntEntity.Build.SMALL ? 0.054 : 0.072) * size);
        Vec3 way = at.subtract(ant.position());
        double far = way.horizontalDistance();
        if (Math.abs(way.y) < 0.3 && far < LAST) {
            if (!ant.getNavigator().isDone()) {
                ant.getNavigator().stop();
            }
            float faces = queen.yBodyRot + (place(at) > 0 ? 90.0F : -90.0F);
            if (far > 0.015) {
                notThere++;
                DriverStep.toward(ant, at, STEP);
                turn(far > 0.12 ? (float) Math.toDegrees(Math.atan2(-way.x, way.z)) : faces);
                return;
            }
            ant.getNavigator().stepToward(ant.position(), 1.0); // (as one closed in: nobody shuffles her aside)
            if (turn(faces)) {
                plays(now);
            }
            return;
        }
        if (clip > 0) {
            clip = 0;
            ant.stopActing();
        }
        notThere++;
        if (ant.getNavigator().isDone() && notThere % 20 == 1 && !ant.getNavigator().moveTo(BlockPos.containing(at.x, queen.getY() + 0.1, at.z), 1.0)) {
            notThere = GIVE_UP;
        }
    }

    /** On which side of the queen the point lies: above 0 her left. */
    private double place(Vec3 at) {
        double yaw = Math.toRadians(queen.yBodyRot);
        return (at.x - queen.getX()) * Math.cos(yaw) + (at.z - queen.getZ()) * Math.sin(yaw);
    }

    private boolean turn(float to) {
        float now = Mth.approachDegrees(ant.yBodyRot, to, 12.0F);
        ant.setYRot(now);
        ant.setYBodyRot(now);
        ant.setYHeadRot(now);
        return Mth.degreesDifferenceAbs(now, to) < 2.0F;
    }

    /** Come to her, she feels her side; then she rests against her, cleans her when she has laid, gives way to a sister on her left. */
    private void plays(long now) {
        if (clip > 1) { // (the next one is asked for a tick before the last one ends, so she never stands up in between)
            clip--;
            return;
        }
        String next;
        if (!felt) {
            felt = true;
            life.arrived(place, now);
            next = "press_feel";
        } else if (life.laidAt() > cleanedAt || now - cleanedAt > CLEANS) {
            cleanedAt = now;
            next = "press_clean";
        } else {
            next = life.pushedAt(place, now) ? "press_foot" : "press";
        }
        clip = ant.act(next);
        if (clip == 0) {
            clip = 20; // (she has no such clip)
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
