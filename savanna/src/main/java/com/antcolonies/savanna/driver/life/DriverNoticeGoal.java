package com.antcolonies.savanna.driver.life;

import java.util.EnumSet;

import com.antcolonies.savanna.entity.DriverAnt;
import com.antcolonies.savanna.entity.DriverAntEntity;

import net.minecraft.world.entity.ai.goal.Goal;

/** A soldier at rest: somebody goes by at her side, and she turns only her heavy head to her, looks, and turns it back. */
public class DriverNoticeGoal extends Goal {
    /** How near one goes by (blocks from box to box), and how long she then lets others pass (ticks). My picks. */
    private static final double NEAR = 0.2;
    private static final int AGAIN = 300;

    private final DriverAntEntity ant;
    private String clip = "";
    private int noticedAt = -AGAIN;

    public DriverNoticeGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.build() != DriverAntEntity.Build.SOLDIER || ant.tickCount - noticedAt < AGAIN || ant.getRandom().nextInt(4) != 0
                || ant.isActing() || !ant.onGround() || !ant.getNavigator().isDone() || ant.hasFullMandibles()) {
            return false;
        }
        double yaw = Math.toRadians(ant.yBodyRot);
        for (DriverAnt other : ant.level().getEntitiesOfClass(DriverAnt.class, ant.getBoundingBox().inflate(NEAR, 0.05, NEAR),
                other -> other != ant && other.isAlive() && !other.getNavigator().isDone())) {
            double dx = other.getX() - ant.getX(), dz = other.getZ() - ant.getZ();
            double ahead = -dx * Math.sin(yaw) + dz * Math.cos(yaw), left = dx * Math.cos(yaw) + dz * Math.sin(yaw);
            if (ahead > -0.05 && Math.abs(left) > 0.04) {
                clip = left > 0 ? "notice_l" : "notice_r";
                return ant.clipTicks(clip) > 0;
            }
        }
        return false;
    }

    @Override
    public void start() {
        noticedAt = ant.tickCount;
        ant.act(clip);
    }

    @Override
    public boolean canContinueToUse() {
        return ant.acts().equals(clip);
    }

    @Override
    public void stop() {
        if (ant.acts().equals(clip)) {
            ant.stopActing();
        }
    }
}
