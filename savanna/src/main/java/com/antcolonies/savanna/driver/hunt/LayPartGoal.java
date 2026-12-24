package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.driver.DriverClips;
import com.antcolonies.savanna.driver.life.DriverFood;
import com.antcolonies.savanna.driver.nest.DriverStep;
import com.antcolonies.savanna.driver.trail.SmellTrail;
import com.antcolonies.savanna.driver.trail.SmellTrails;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.EnumSet;

/**
 * She has come home with a part of a bug and lays it down there ({@code lay_down}); one of a colony takes it down into the room and lays it
 * beside the young, and in that tick it is food ({@link DriverFood}). Or she cannot get home with it, and lays it down where
 * she is, for another to find: nobody stands about with a part for ever. Every number is my pick.
 */
public class LayPartGoal extends Goal {
    /** For so long she came no nearer to home (ticks), by so little (blocks): she lays it down there and takes none for a while. */
    private static final int STUCK = 2400, TAKES_NONE = 1200;
    private static final double NEARER = 1.0;
    /** Round home they lie so far out (blocks), and she takes so long at most to get to her spot (ticks). */
    private static final double SPREAD = 0.55, STEP = 0.04;
    private static final int STEPS = 60;

    private final DriverAntEntity ant;
    @Nullable
    private Vec3 spot;
    private double nearest = Double.MAX_VALUE;
    private int since, steps, clip, moment;
    private boolean home, done;
    /** Down into her colony's room; null: she has none. */
    @Nullable
    private BesideYoung toYoung;
    /** The longest she takes over that (ticks). */
    private static final int WALKS = 1800;

    public LayPartGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!ant.isCarrying(BugLoads.PART) || !(ant.level() instanceof ServerLevel level)) {
            nearest = Double.MAX_VALUE;
            since = ant.tickCount;
            return false;
        }
        HelpCarryGoal.tookUp(ant); // (also one who comes back from a save with it)
        if (ant.isActing() || !ant.onGround() || ant.isClimbing()) {
            return false;
        }
        Colony colony = ant.getColony();
        SmellTrail trail = ant.trail() == null ? null : SmellTrails.get(level).trail(level, ant.trail());
        BlockPos to = trail != null ? trail.home() : colony != null ? colony.getCenter() : null;
        double far = to == null ? Double.MAX_VALUE : Math.sqrt(to.distSqr(ant.blockPosition()));
        if (far < nearest - NEARER) {
            nearest = far;
            since = ant.tickCount;
        }
        home = trail != null && far < 1.5 || colony != null && colony.nest().isInside(level, ant.blockPosition());
        // (one of a colony whose trail is gone goes in as any strayed ant does, with what she has)
        return home || to == null || ant.tickCount - since > STUCK;
    }

    @Override
    public void start() {
        steps = 0;
        clip = 0;
        done = false;
        spot = null;
        toYoung = null;
        ant.getNavigator().stop();
        if (home && ant.getColony() != null) {
            toYoung = new BesideYoung(ant);
        } else if (home && ant.level() instanceof ServerLevel level && ant.trail() != null) {
            SmellTrail trail = SmellTrails.get(level).trail(level, ant.trail());
            spot = trail == null ? null : Vec3.atBottomCenterOf(trail.home()).add((ant.getRandom().nextDouble() - 0.5) * 2.0 * SPREAD, 0.0, (ant.getRandom().nextDouble() - 0.5) * 2.0 * SPREAD);
        }
    }

    @Override
    public boolean canContinueToUse() {
        return !done;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        if (clip > 0) {
            ant.stopActing();
        }
        ant.getNavigator().stop();
        since = ant.tickCount;
    }

    @Override
    public void tick() {
        if (clip == 0 && toYoung != null && ant.level() instanceof ServerLevel level) {
            Colony colony = ant.getColony();
            if (colony != null && ++steps < WALKS && !toYoung.arrived(level, colony)) {
                return;
            }
            home = BesideYoung.inRoom(level, colony, ant);
            spot = null;
            ant.getNavigator().stop();
        }
        if (clip == 0 && spot != null && ++steps < STEPS && JawReach.far(ant, spot) > 0.03) {
            JawReach.turn(ant, spot);
            if (DriverStep.toward(ant, spot, STEP)) {
                return;
            }
        }
        if (clip == 0) {
            clip = Math.max(20, ant.act(DriverClips.or(ant, "lay_down", "drop")));
            moment = DriverClips.at(ant, DriverClips.Moment.LAY_DOWN);
            return;
        }
        if (--moment == 0) {
            layDown(home);
        }
        if (--clip <= 1) {
            clip = 0;
            done = true;
        }
    }

    private void layDown(boolean served) {
        if (BugLoads.heldBy(ant) instanceof BugLoads.Held held && ant.level() instanceof ServerLevel level) {
            ant.letGoOf(BugLoads.PART);
            Colony colony = ant.getColony();
            if (served && colony != null) {
                DriverFood.of(colony).ifPresent(food -> food.add(held.part().worth()));
                ColonyManager.get(level).markChanged();
            }
            BugInPieces.lay(level, held, ant.position().add(Vec3.directionFromRotation(0.0F, ant.yBodyRot).scale(laysAt(ant))), ant.yBodyRot, served);
            if (!served) {
                ant.takesNoPartFor(TAKES_NONE);
            }
        }
    }

    /** Where her jaws take up and lay down, ahead of her middle (clips.md, section 3; blocks). */
    static double laysAt(DriverAntEntity ant) {
        double far = switch (ant.build()) {
            case SMALL -> 0.06;
            case MEDIUM -> 0.10;
            case SOLDIER -> 0.20;
        };
        return far * ant.getLengthMm() / ant.build().commonest;
    }
}
