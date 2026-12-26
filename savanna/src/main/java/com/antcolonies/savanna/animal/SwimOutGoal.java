package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.EnumSet;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * In water too deep to stand in, a big land animal swims straight for the nearest dry ground and heaves itself out (made
 * for the Cape buffalo, shared with the lions 2026-11-25, {@code docs/plans/lion.md}). It has no swim route: Minecraft's
 * route search finds none from deep water for a 2-wide body, and floating low its feet are more than a step under a flush
 * bank, so against the bank it pushes itself up, over an edge one block above the water too.
 */
public final class SwimOutGoal extends Goal {
    /** How far round it looks for dry ground (blocks), and how often anew (ticks). */
    static final int SHORE_REACH = 12, LOOK_EVERY = 20;
    /** How hard it heaves itself up against the bank (blocks a tick, upward). */
    static final double HEAVE = 0.3;
    /**
     * Its paddle toward the shore (blocks a tick, 1 a second; my pick): Minecraft moves a mob in water at about a twentieth of
     * its walk (a lion crossed 4 blocks in a minute, 2026-11-25), so the swim is driven here, not by its move control's pace.
     */
    static final double PADDLE = 0.05;
    private final PathfinderMob mob;
    private final double pace;
    /** A tall one wades: it swims out only from water deeper than this, standing on the bed or not (blocks; 0: any it floats in). */
    private final double wades;
    /** Only out of a pool walled in all round (no bank level with the water in reach), where no route leads out. */
    private final boolean walledOnly;
    @Nullable
    private Vec3 shore;
    /** The highest standing point it can heave itself onto: an edge one block above the water (my pick). */
    private int climbsTo;
    private int lookedAt = -LOOK_EVERY;

    /** Swims out at this pace (its move control's share of its speed). */
    public SwimOutGoal(PathfinderMob mob, double pace) {
        this(mob, pace, 0.0);
    }

    /**
     * The same for one tall enough to stand in deep water: from {@code wades} blocks on it goes ashore, for its routes run at
     * the water's top and one on the bed 2 blocks under never gets along them (the elephant, 2026-12-21).
     */
    public SwimOutGoal(PathfinderMob mob, double pace, double wades) {
        this(mob, pace, wades, false);
    }

    /**
     * The same, only out of a walled pool ({@code walledOnly}): for an animal that swims on after its herd or away from a
     * danger, so it still crosses a stream, but does not bob against a wall for as long as it is scared or alone.
     */
    public SwimOutGoal(PathfinderMob mob, double pace, double wades, boolean walledOnly) {
        this.walledOnly = walledOnly;
        this.mob = mob;
        this.pace = pace;
        this.wades = wades;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return mob.isAlive() && mob.isInWater() && (wades > 0.0 ? tooDeep() : !mob.onGround() && mob.getFluidHeight(FluidTags.WATER) > 0.5 * mob.getScale())
                && (!walledOnly || walledIn());
    }

    /** Whether the only bank it can climb is one block above the water (looked for once a second at most). */
    private boolean walledIn() {
        if (Math.abs(mob.tickCount - lookedAt) >= LOOK_EVERY) {
            lookedAt = mob.tickCount;
            shore = nearestShore();
        }
        return shore != null && shore.y == climbsTo;
    }

    /** Once swimming it keeps on until out (heaved up against the bank it is shallow for a moment; stopping there it slid back, 2026-11-25). */
    @Override
    public boolean canContinueToUse() {
        return mob.isAlive() && (mob.isInWater() ? !mob.onGround() || tooDeep() : !mob.onGround() && climbs());
    }

    /** Whether the bank it makes for is one it can heave itself onto, out of the water and over the edge. */
    private boolean climbs() {
        return shore != null && shore.y <= climbsTo;
    }

    private boolean tooDeep() {
        return wades > 0.0 && mob.getFluidHeight(FluidTags.WATER) > wades;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        mob.getNavigation().stop();
        shore = null;
        lookedAt = mob.tickCount - LOOK_EVERY;
    }

    @Override
    public void tick() {
        if (mob.isInWater() && mob.tickCount - lookedAt >= LOOK_EVERY) {   // (not halfway up a bank: the water's top is read here)
            lookedAt = mob.tickCount;
            shore = nearestShore();
        }
        if (shore == null) {
            return;                                         // nothing dry in reach: it floats (the float goal keeps it up)
        }
        mob.getMoveControl().setWantedPosition(shore.x, shore.y, shore.z, pace);   // turns it to the shore and plays its walk
        double dx = shore.x - mob.getX(), dz = shore.z - mob.getZ(), d = Math.sqrt(dx * dx + dz * dz);
        Vec3 v = mob.getDeltaMovement();
        double along = d < 1.0E-3 ? PADDLE : (v.x * dx + v.z * dz) / d;
        if (d >= 1.0E-3 && along < PADDLE) {
            mob.setDeltaMovement(v.x + dx / d * (PADDLE - along), v.y, v.z + dz / d * (PADDLE - along));
        }
        if (mob.horizontalCollision && (mob.isInWater() || climbs() && mob.getY() < shore.y)) {
            Vec3 now = mob.getDeltaMovement();
            mob.setDeltaMovement(now.x, Math.max(now.y, HEAVE), now.z); // against the bank: up, then its step takes it out
        }
    }

    /**
     * The nearest bank level with the water within {@link #SHORE_REACH}, else the nearest one a block above it, else the
     * nearest dry ground at all, its standing point; null if none. A still higher bank is only bobbed against: its heave
     * stops as it leaves the water (review R20-36).
     */
    @Nullable
    private Vec3 nearestShore() {
        Level level = mob.level();
        BlockPos at = mob.blockPosition();
        int top = at.getY();                                // the water's top block here
        while (top < at.getY() + 16 && level.getFluidState(new BlockPos(at.getX(), top + 1, at.getZ())).is(FluidTags.WATER)) {
            top++;
        }
        climbsTo = top + 2;
        Vec3 best = null, low = null, edge = null;
        double bestD = Double.MAX_VALUE, lowD = Double.MAX_VALUE, edgeD = Double.MAX_VALUE;
        int highest = at.getY() + 3 + (wades > 0.0 ? (int) mob.getFluidHeight(FluidTags.WATER) : 0);   // (from the water's top, for one deep in it)
        for (int dx = -SHORE_REACH; dx <= SHORE_REACH; dx++) {
            for (int dz = -SHORE_REACH; dz <= SHORE_REACH; dz++) {
                BlockPos column = at.offset(dx, 0, dz);
                if (!LandReady.at(level, column)) {
                    continue;
                }
                BlockPos cell = GroundTop.cell(level, column);
                if (!level.getFluidState(cell).isEmpty() || !level.getFluidState(cell.below()).isEmpty()
                        || cell.getY() > highest) {
                    continue;                               // water, or a cliff it could never climb
                }
                double d = dx * dx + dz * dz;
                if (d < bestD) {
                    bestD = d;
                    best = Vec3.atBottomCenterOf(cell);
                }
                if (d < lowD && cell.getY() <= top + 1 && waterside(level, cell, top)) {
                    lowD = d;
                    low = Vec3.atBottomCenterOf(cell);
                } else if (d < edgeD && cell.getY() == climbsTo && waterside(level, cell, top)) {
                    edgeD = d;
                    edge = Vec3.atBottomCenterOf(cell);
                }
            }
        }
        return low != null ? low : edge != null ? edge : best;
    }

    /** Whether the water, its top block at {@code top}, lies beside this cell. */
    private static boolean waterside(Level level, BlockPos cell, int top) {
        for (Direction way : Direction.Plane.HORIZONTAL) {
            BlockPos beside = new BlockPos(cell.getX() + way.getStepX(), top, cell.getZ() + way.getStepZ());
            if (LandReady.at(level, beside) && level.getFluidState(beside).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }
}
