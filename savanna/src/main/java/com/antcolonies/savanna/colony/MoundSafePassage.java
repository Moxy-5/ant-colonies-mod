package com.antcolonies.savanna.colony;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.Channel;
import com.antcolonies.nav.CellMap;
import com.antcolonies.nav.Doorway;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.nav.Route;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import org.jetbrains.annotations.Nullable;

/** A bounded read-only look at the actual route that would remain after a trial press or plug. */
final class MoundSafePassage {
    private static final int SEARCH_CAP = 768;
    private static final int THREATENED_RADIUS = 6;

    private MoundSafePassage() {}

    record Window(BlockPos cell, Direction side) {}

    /** Do not assume a fresh piece supports the worker or treat a newly shut window as a passage. */
    @Nullable
    static Route home(Level level, Colony c, AbstractAntEntity ant, Foothold start,
            @Nullable BlockPos build, @Nullable Window close, boolean outsideStart) {
        BlockPos home = c.nest().getShaftBottom(level);
        if (home == null || !LandReady.at(level, home) || !LandReady.at(level, start.cell())) return null;
        CellMap ordinary = new LevelCellMap(level, ant);
        CellMap after = new CellMap() {
            private boolean walkable(BlockPos p) {
                if (p.equals(build) || !LandReady.at(level, p)) return false;
                // A worker on the far face of a local work aperture may find the next existing door.
                return c.nest().isInside(level, p) || outsideStart && p.distManhattan(start.cell()) <= 6;
            }

            @Override public boolean isOpen(BlockPos p) {
                return walkable(p) && ordinary.isOpen(p);
            }

            @Override public boolean isSolidFace(BlockPos p, Direction face) {
                // Excluded space is not treated as a newly proven support.
                return LandReady.at(level, p) && ordinary.isSolidFace(p, face);
            }

            @Override public int slopeHeight(BlockPos p, int u, int w) {
                return walkable(p) ? ordinary.slopeHeight(p, u, w) : -1;
            }

            @Override public int channelSides(BlockPos p) {
                if (!walkable(p)) return 0;
                int mask = ordinary.channelSides(p);
                return close != null && close.cell.equals(p) ? mask & ~(1 << close.side.get3DDataValue()) : mask;
            }

            @Override public Doorway doorway(BlockPos p) {
                return walkable(p) ? ordinary.doorway(p) : null;
            }

            @Override public boolean isMouth(BlockPos p) {
                return walkable(p) && ordinary.isMouth(p);
            }
        };
        return start.isValid(after) ? AntPathFinder.find(after, start, home, SEARCH_CAP) : null;
    }

    /**
     * Don't shut on a body, or take away the only route of a nearby worker beyond this temporary aperture.
     * Unloaded neighbors, a worker with no valid foothold, or an inconclusive bounded search mean wait.
     */
    static boolean canClose(Level level, Colony c, Window window, @Nullable BlockPos build, @Nullable AbstractAntEntity owner) {
        BlockPos cell = window.cell;
        BlockPos outside = cell.relative(window.side);
        if (!LandReady.round(level, cell, 2)) return false;
        var choke = new AABB(cell).minmax(new AABB(outside)).inflate(0.10);
        if (!level.getEntitiesOfClass(LivingEntity.class, choke, w -> w != owner && w.isAlive()).isEmpty()) return false;
        if (!(level.getBlockState(cell).getBlock() instanceof Channel channel)) return false;
        for (var other : level.getEntitiesOfClass(AbstractAntEntity.class, new AABB(outside).inflate(THREATENED_RADIUS),
                w -> w != owner && w.isAlive() && c.getId().equals(w.getColonyId()) && channel.fits(w)
                        && w.blockPosition().distManhattan(outside) <= THREATENED_RADIUS)) {
            // A roofed or catalogued cell is not necessarily connected to a safe return.
            // Consider every local worker that fits this channel, including workers already classified inside.
            var footing = other.getNavigator().getFoothold();
            if (footing == null || home(level, c, other, footing, build, window, true) == null) return false;
        }
        return true;
    }
}
