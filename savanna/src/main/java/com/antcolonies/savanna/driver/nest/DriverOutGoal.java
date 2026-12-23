package com.antcolonies.savanna.driver.nest;

import java.util.EnumSet;

import com.antcolonies.savanna.entity.DriverAntEntity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * Out of a half dug piece of the slope. A digger or a carrier who is called away there (hurt, the game loaded, her place gone)
 * stands where the shared legs know no way onto the slope: she goes these last steps by {@link DriverStep}, as she came.
 */
public final class DriverOutGoal extends Goal {
    private static final double PACE = 0.03;

    private final DriverAntEntity ant;
    @Nullable
    private BlockPos out;

    public DriverOutGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Nullable
    private BlockPos find() {
        DriverHome home = ant.hurtTime > 0 ? null : DriverDigGoal.homeOf(ant);
        return home == null ? null : home.wayOutOf((ServerLevel) ant.level(), ant);
    }

    @Override
    public boolean canUse() {
        return !ant.isActing() && !ant.isClimbing() && (out = find()) != null;
    }

    @Override
    public boolean canContinueToUse() {
        return (out = find()) != null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        ant.getNavigator().stop();
        ant.getNavigator().letGo();
    }

    @Override
    public void tick() {
        if (out != null) {
            DriverStep.walk(ant, Vec3.atBottomCenterOf(out), ant.yBodyRot, PACE, false);
        }
    }
}
