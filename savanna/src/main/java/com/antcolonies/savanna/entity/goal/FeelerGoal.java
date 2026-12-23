package com.antcolonies.savanna.entity.goal;

import java.util.EnumSet;

import com.antcolonies.savanna.entity.DriverAnt;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * A driver ant's feelers, her eyes and nose (she is blind). They gather soil from the ground she walks on, more in a tunnel
 * with soil all round; when enough has gathered and she stands with nothing to do, she cleans the one she cleaned longest
 * ago, or both. And where she has lost her way, has fallen, or has come out of a tunnel, she stops and feels about.
 * Never a roll of the dice: each has its cause.
 */
public class FeelerGoal extends Goal {
    /** Blocks walked till a feeler wants cleaning, till both do, and what a block in a tunnel counts for (my picks). */
    private static final double DIRTY = 14.0;
    private static final double BOTH_DIRTY = 28.0;
    private static final double IN_A_TUNNEL = 3.0;
    /** A fall this deep (blocks) and she feels where she is. */
    private static final double FELL = 0.4;

    private final DriverAnt ant;
    private double soil;
    private boolean leftNext;
    private boolean lost;
    private boolean cleans;
    private Vec3 last;
    private boolean wasInTunnel, cameOut, wasFailed;
    private double airFrom = Double.NaN;

    public FeelerGoal(DriverAnt ant) {
        this.ant = ant;
        this.leftNext = ant.getId() % 2 == 0;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Each server tick, whatever she does: what her feelers have been through. */
    public void feel() {
        Vec3 now = ant.position();
        boolean inTunnel = ant.getNavigator().getTunnelPose() != null;
        boolean stands = ant.onGround() || inTunnel || ant.isClimbing();
        if (last != null && stands) {
            soil += Math.min(0.2, now.distanceTo(last)) * (inTunnel ? IN_A_TUNNEL : 1.0);
        }
        last = now;
        if (stands) {
            lost |= !Double.isNaN(airFrom) && airFrom - now.y > FELL;
            airFrom = Double.NaN;
        } else {
            airFrom = Double.isNaN(airFrom) ? now.y : Math.max(airFrom, now.y);
        }
        boolean failed = ant.getNavigator().hasFailed();
        cameOut = !inTunnel && (cameOut || wasInTunnel); // (she touches the ground a tick after the tunnel let go of her)
        lost |= cameOut && stands || failed && !wasFailed;
        cameOut &= !stands;
        wasInTunnel = inTunnel;
        wasFailed = failed;
        if (ant.isInWater()) {
            soil = 0; // washed
        }
    }

    @Override
    public boolean canUse() {
        return (lost || soil >= DIRTY) && !ant.isActing() && ant.getNavigator().isDone() && maySit();
    }

    private boolean maySit() {
        return ant.onGround() && !ant.isClimbing() && ant.getNavigator().getTunnelPose() == null && !ant.isInWater()
                && ant.hurtTime == 0 && !ant.hasFullMandibles();
    }

    @Override
    public void start() {
        ant.getNavigator().stop();
        cleans = !lost;
        boolean both = soil >= BOTH_DIRTY;
        if (ant.act(lost ? "look" : both ? "groom_antenna_both" : leftNext ? "groom_antenna_l" : "groom_antenna_r") == 0) {
            soil = 0; // (a queen has no such clips: her workers clean her)
        }
        lost = false;
    }

    @Override
    public boolean canContinueToUse() {
        return ant.isActing() && maySit();
    }

    @Override
    public void stop() {
        if (ant.isActing() && ant.hurtTime == 0) {
            ant.stopActing(); // (broken off; a blow has its own clip by now)
        } else if (cleans && ant.hurtTime == 0) {
            soil = 0;
            leftNext = !leftNext;
        }
    }
}
