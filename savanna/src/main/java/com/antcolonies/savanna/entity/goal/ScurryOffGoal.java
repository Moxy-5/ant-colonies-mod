package com.antcolonies.savanna.entity.goal;

import java.util.EnumSet;

import com.antcolonies.entity.AbstractAntEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * An insect with no colony to call and no nest to run to, just hurt: it runs a few blocks away from what hurt it (any
 * way, if that has no place), over whatever ground its legs can walk.
 */
public class ScurryOffGoal extends Goal {
    /** How far it runs (blocks), and how many places it tries (each is a route search). */
    private static final double NEAR = 3.0;
    private static final double FAR = 6.0;
    private static final int TRIES = 4;

    /** A hurt this long ago (ticks) no longer sends it running: longer than a blow throws it through the air. */
    private static final int FRIGHT = 40;

    private final AbstractAntEntity ant;
    private final double speed;
    /** Hurt, and not yet run from it: when (its age in ticks), and where the hurt came from, if from anywhere. */
    private boolean frightened;
    private int frightenedAt;
    private Vec3 from;

    /** @param faster how many times its walking pace it runs (the pace goes with the square of the game's speed number) */
    public ScurryOffGoal(AbstractAntEntity ant, double faster) {
        this.ant = ant;
        this.speed = Math.sqrt(faster);
        setFlags(EnumSet.of(Flag.MOVE));
    }

    /**
     * It was just hurt. Told by the insect itself, not read from the game's hurt time: a blow throws it into the air, where
     * it can start nothing, and that time is over before it lands.
     */
    public void hurt(DamageSource source) {
        frightened = true;
        frightenedAt = ant.tickCount;
        from = source.getSourcePosition();
    }

    @Override
    public boolean canUse() {
        return frightened && ant.tickCount - frightenedAt <= FRIGHT && ant.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return !ant.getNavigator().isDone();
    }

    @Override
    public void start() {
        frightened = false;
        double away = from == null ? ant.getRandom().nextDouble() * Math.PI * 2.0 : Math.atan2(ant.getZ() - from.z, ant.getX() - from.x);
        for (int i = 0; i < TRIES; i++) {
            double angle = away + (ant.getRandom().nextDouble() - 0.5) * (1.0 + i);
            double far = NEAR + ant.getRandom().nextDouble() * (FAR - NEAR);
            BlockPos column = BlockPos.containing(ant.getX() + Math.cos(angle) * far, ant.getY(), ant.getZ() + Math.sin(angle) * far);
            BlockPos spot = floorAt(column);
            if (spot != null && ant.getNavigator().moveTo(spot, speed)) {
                return;
            }
        }
    }

    /** The floor to stand on in this column, a little above to a little below. */
    private BlockPos floorAt(BlockPos column) {
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos at = column.above(dy);
            if (ant.level().getBlockState(at).getCollisionShape(ant.level(), at).isEmpty() && ant.level().getFluidState(at).isEmpty()
                    && ant.level().getBlockState(at.below()).isFaceSturdy(ant.level(), at.below(), Direction.UP)) {
                return at;
            }
        }
        return null;
    }

    @Override
    public void stop() {
        ant.getNavigator().stop();
    }
}
