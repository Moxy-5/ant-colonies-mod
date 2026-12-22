package com.antcolonies.savanna.colony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.savanna.entity.MatabeleEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * <b>Where a raid's legs reach round its spot</b> (BUGS 452, its leftover: in the soak of 2026-11-28 33 majors went in
 * turn for two termites "in the open" 4 to 7 blocks off and each at once found no way, and the attack ended empty: the
 * judge read blocks, the legs need a route a body can walk and climb). Asked once a raid, as the front comes to the
 * halting place: the legs of its smallest raider and of its biggest major each flood out from the halting place over
 * the raid's reach round the spot ({@link AntPathFinder#reachable}), and the raid's one test of a termite it can get at
 * ({@link MatabeleEntity#wayInto(ServerLevel, BlockPos, RaidReach)}) then asks it: a termite to walk in to counts only
 * if a raider's legs reach its cell, one behind mud a major may bite open only if a major's legs reach a floor in bite
 * reach of the mud. Real Megaponera find their termites with their feet and antennae, and a termite their feet cannot
 * get to is no prey. Before the raid sets out (the brain's choice of spot) the blocks alone are asked, as before: no
 * route through the land that far is planned for a choice.
 */
public final class RaidReach {
    /** How many blocks past the raid's reach round the spot (and round the way to it) the flood may go (a way in may swing out a little). */
    private static final int ROOM = 3;
    /** How far up and down past the spot and the halting place the flood may go (blocks; the termites' galleries lie a few blocks down). */
    private static final int HEIGHT = 8;
    /** The flood's cap for each body (footholds): a full reach of about 10 blocks round the spot is about 3,000 to 6,000. */
    private static final int MOST = 12000;

    private final Set<BlockPos> walked;
    private final Set<BlockPos> floorsOfMajors;
    private final double biteReach;
    private final long nanos;
    private final String bodies;

    private RaidReach(Set<BlockPos> walked, Set<BlockPos> floorsOfMajors, long nanos, String bodies) {
        this.walked = walked;
        this.floorsOfMajors = floorsOfMajors;
        this.biteReach = MatabeleEntity.biteReach();
        this.nanos = nanos;
        this.bodies = bodies;
    }

    /**
     * The legs' reach from {@code from} over the raid's reach round {@code spot}, by the smallest of the {@code raiders}
     * and by the biggest of them that breaks in. Null when there is no raider to ask or no place to start from (then the
     * blocks alone are asked).
     */
    @Nullable
    public static RaidReach from(ServerLevel level, BlockPos from, BlockPos spot, double reach, List<MatabeleEntity> raiders) {
        List<MatabeleEntity> living = raiders.stream().filter(MatabeleEntity::isAlive).toList();
        if (living.isEmpty()) {
            return null;
        }
        MatabeleEntity smallest = living.stream().min(Comparator.comparingDouble(MatabeleEntity::getBbWidth)).orElseThrow();
        MatabeleEntity biggestMajor = living.stream().filter(MatabeleEntity::breaksIn)
                .max(Comparator.comparingDouble(MatabeleEntity::getBbWidth)).orElse(null);
        // (the box round the spot and the way to it from the halting place: in the soak of 2026-11-28 one raid halted 25
        // blocks short of its spot, outside a box round the spot alone, and its flood reached only its first cell)
        double room = reach + ROOM;
        int low = Math.min(spot.getY(), from.getY()) - HEIGHT;
        int high = Math.max(spot.getY(), from.getY()) + HEIGHT;
        java.util.function.Predicate<BlockPos> within = cell -> cell.getY() >= low && cell.getY() <= high
                && fromWay(cell, from, spot) <= room;
        long started = System.nanoTime();
        Set<BlockPos> walked = new HashSet<>();
        Set<BlockPos> floorsOfMajors = new HashSet<>();
        List<String> bodies = new ArrayList<>();
        for (MatabeleEntity body : biggestMajor == null || biggestMajor == smallest ? List.of(smallest) : List.of(smallest, biggestMajor)) {
            LevelCellMap map = new LevelCellMap(level, body);
            List<Foothold> starts = starts(map, from);
            if (starts.isEmpty()) {
                continue;
            }
            Set<Foothold> reached = AntPathFinder.reachable(map, starts, within, MOST);
            bodies.add((body.hasMajorBody() ? "a major of " : "a minor of ") + String.format("%.1f", body.getLengthMm()) + " mm, "
                    + reached.size());
            for (Foothold at : reached) {
                walked.add(at.cell());
                if (body.breaksIn() && at.surface() == Direction.DOWN && !at.inChannel()) {
                    floorsOfMajors.add(at.cell());
                }
            }
        }
        if (bodies.isEmpty()) {
            return null;
        }
        return new RaidReach(walked, floorsOfMajors, System.nanoTime() - started, String.join("; ", bodies));
    }

    /** Where the legs start at the halting place: its footholds, or where a body dropped there lands. */
    private static List<Foothold> starts(LevelCellMap map, BlockPos from) {
        List<Foothold> starts = AntPathFinder.footholdsIn(map, from);
        if (starts.isEmpty()) {
            Foothold landing = AntPathFinder.landing(map, from);
            return landing == null ? List.of() : List.of(landing);
        }
        return starts;
    }

    /**
     * Whether some raider's legs reach into this cell, or the cell under it (a termite on a ramp or a slab stands in the
     * cell over the slope the legs hold, {@link AntPathFinder#floorCell}).
     */
    public boolean walksInto(BlockPos cell) {
        return walked.contains(cell) || walked.contains(cell.below());
    }

    /**
     * Whether a major's legs reach a floor to bite this cover from: as {@link MatabeleEntity#breakIn} walks, a floor
     * within bite reach of the cover's middle, not in the cover's own cell.
     */
    public boolean bitesFrom(BlockPos cover) {
        Vec3 middle = Vec3.atCenterOf(cover);
        double most = (biteReach - 0.3) * (biteReach - 0.3);
        int r = (int) Math.ceil(biteReach);
        for (BlockPos cell : BlockPos.betweenClosed(cover.offset(-r, -r, -r), cover.offset(r, r, r))) {
            if (!cell.equals(cover) && floorsOfMajors.contains(cell) && cell.distToCenterSqr(middle) <= most) {
                return true;
            }
        }
        return false;
    }

    /** The diary's words: how far the legs reached and what it took. */
    public String words() {
        return "the legs' reach from the halting place: " + walked.size() + " cells (footholds: " + bodies + ") in "
                + String.format("%.1f", nanos / 1.0e6) + " ms";
    }

    /** How far (blocks, flat) a cell lies from the straight way between the halting place and the spot. */
    private static double fromWay(BlockPos cell, BlockPos from, BlockPos spot) {
        double ax = from.getX(), az = from.getZ();
        double bx = spot.getX() - ax, bz = spot.getZ() - az;
        double px = cell.getX() - ax, pz = cell.getZ() - az;
        double length = bx * bx + bz * bz;
        double t = length < 1.0E-9 ? 0.0 : Math.max(0.0, Math.min(1.0, (px * bx + pz * bz) / length));
        double dx = px - bx * t, dz = pz - bz * t;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
