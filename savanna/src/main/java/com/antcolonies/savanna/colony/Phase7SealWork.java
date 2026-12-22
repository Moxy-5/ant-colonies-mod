package com.antcolonies.savanna.colony;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.LandReady;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity.Form;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/** A bounded reachability probe for an already selected Phase 7 incident. RaidDefence owns the reservation. */
public final class Phase7SealWork {
    private static final int RADIUS = 12;
    private static final int MAX_PROBES = 4;
    private static final int MAX_EXPANSIONS = 600;

    private Phase7SealWork() {}

    /**
     * Validate the helper and the exact adjacent work cell, without a route search.
     * The plug may already be solid when the same face is used to reopen it.
     * The caller separately verifies an actual arrival and unobstructed placement.
     */
    public static boolean canStand(ServerLevel level, Colony colony, BlockPos stand, BlockPos plug,
            TermiteWorkerEntity worker) {
        if (!Phase7Trial.active(colony) || !eligible(colony, worker) || !LandReady.at(level, worker.blockPosition())
                || stand.equals(plug) || stand.distSqr(plug) > 2
                || !LandReady.at(level, stand) || !LandReady.at(level, plug)) return false;
        var map = new LevelCellMap(level, worker);
        return Foothold.floor(stand).isValid(map) || Foothold.channel(stand).isValid(map);
    }

    /**
     * Prefer available nest workers, then minors and the nearest candidate. A path to stand must not cross the
     * future plug. No navigator is started or stopped by the probe, and nobody's load is changed.
     */
    @Nullable
    public static TermiteWorkerEntity choose(ServerLevel level, Colony colony, BlockPos stand, BlockPos plug,
            Predicate<TermiteWorkerEntity> allowed) {
        return choose(level, colony, stand, plug, allowed, new Search());
    }

    /** A transient continuation per incident. A reload restarts at the preferred candidate. */
    public static final class Search {
        private int next;
    }

    @Nullable
    public static TermiteWorkerEntity choose(ServerLevel level, Colony colony, BlockPos stand, BlockPos plug,
            Predicate<TermiteWorkerEntity> allowed, Search search) {
        if (!Phase7Trial.active(colony) || !LandReady.at(level, stand) || !LandReady.at(level, plug)) return null;
        var candidates = level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(stand).inflate(RADIUS),
                w -> eligible(colony, w) && !plug.equals(w.blockPosition()) && allowed.test(w)
                        && LandReady.at(level, w.blockPosition()) && colony.nest().isInside(level, w.blockPosition()));
        candidates.sort(Comparator.comparing((TermiteWorkerEntity w) -> w.hasRole(ColonyRole.NURSE))
                .thenComparing(w -> w.workerForm() != Form.MINOR)
                .thenComparingDouble(w -> w.blockPosition().distSqr(stand))
                .thenComparing(TermiteWorkerEntity::getUUID));
        var costs = AntPathFinder.StepCosts.forbid(List.of(plug));
        int tried = 0;
        int first = search.next < candidates.size() ? search.next : 0;
        search.next = 0;
        for (int i = first; i < candidates.size(); i++) {
            var worker = candidates.get(i);
            if (!canStand(level, colony, stand, plug, worker)) continue;
            var map = new LevelCellMap(level, worker);
            var current = start(map, worker);
            if (current == null) continue;
            if (current.cell().equals(stand)) return worker;
            if (tried++ >= MAX_PROBES) {
                search.next = i;
                break;
            }
            if (AntPathFinder.find(map, List.of(current), stand, MAX_EXPANSIONS, costs) != null) return worker;
        }
        return null;
    }

    /** One bounded search for a soldier's candidate floor posts, never for an existing assignment. */
    @Nullable
    static BlockPos reachableGuardCell(ServerLevel level, TermiteSoldierEntity soldier,
            List<BlockPos> candidates) {
        if (candidates.isEmpty() || !LandReady.at(level, soldier.blockPosition())) return null;
        var map = new LevelCellMap(level, soldier);
        var start = start(map, soldier);
        if (start == null) return null;
        // The preferred cells were sorted by role, then the native search takes the closest reachable
        // of that small set. Do not forbid transit through a work/nursery cell: it is often a doorway.
        var route = AntPathFinder.find(map, List.of(start), candidates, MAX_EXPANSIONS, AntPathFinder.StepCosts.NONE);
        return route == null ? null : route.end().cell();
    }

    @Nullable
    private static Foothold start(LevelCellMap map, AbstractAntEntity member) {
        Foothold hold = member.getNavigator().getHold();
        if (hold != null && hold.cell().equals(member.blockPosition()) && hold.isValid(map)) return hold;
        if (!member.onGround()) return null;
        BlockPos floor = AntPathFinder.floorCell(map, member.blockPosition());
        return floor == null ? null : Foothold.floor(floor);
    }

    private static boolean eligible(Colony colony, TermiteWorkerEntity worker) {
        return worker.isAlive() && !worker.isDowned() && !worker.isPinned() && !worker.isPassenger()
                && !worker.hasFullMandibles() && colony.getId().equals(worker.getColonyId());
    }
}
