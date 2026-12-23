package com.antcolonies.savanna.colony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.goal.DigGoal;
import com.antcolonies.entity.goal.ScoutGoal;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.entity.goal.FoundingCareGoal;

import net.minecraft.server.level.ServerLevel;

/** Adjust the shared age split at its normal refresh, not on each worker's goal tick. */
final class FoundingJobs implements Colony.JobPreferences {
    private final Colony colony;

    FoundingJobs(Colony colony) {
        this.colony = colony;
    }

    @Override
    public void adjust(ServerLevel level, Map<UUID, ColonyRole> jobs) {
        var founding = colony.profile().founding().orElse(null);
        // A depleted fork (no founding clutch), mature colony or partial view of a larger
        // workforce is not a first generation. No founding profile means no exception.
        if (founding == null || jobs.isEmpty() || jobs.size() > founding.eggs()
                || colony.getCount(Caste.WORKER) > founding.eggs() || colony.isQueenless()
                || !colony.queenCare().atFoundingBatchSize()) return;

        // Only registered bodies, never neighbours or unloaded workers. Prefer younger nurses
        // and older cutters, with the same stable tie break as the ordinary age split.
        var workers = new ArrayList<TermiteWorkerEntity>();
        for (UUID id : jobs.keySet()) {
            if (!(level.getEntity(id) instanceof TermiteWorkerEntity w)
                    || w.getAgeTicks() >= colony.profile().worker().nurseUntilTicks()) return;
            workers.add(w);
        }
        workers.sort(Comparator.comparingLong(TermiteWorkerEntity::getGrownUpAt).reversed()
                .thenComparing(TermiteWorkerEntity::getUUID));
        boolean plug = colony.nest().isEntrancePlugged(level) && colony.nest().mayOpenEntrance(level);
        if (plug && workers.size() == 1) return; // let the first adult bite the plug

        // Below the normal three-worker nursing threshold, cover just the founding handoff
        // while young remain. Never pull a digger or a private finder away from its work.
        boolean handoff = !colony.part(SavannaParts.KING_CARE).orElseThrow().nurseTookOver()
                && colony.brood().countBrood(level) > 0;
        if (jobs.containsValue(ColonyRole.NURSE) || handoff) {
            var nurse = workers.stream().filter(w -> !w.secondWorkerForm() && available(w))
                    .filter(w -> !colony.foodMap().hasPrivateDiscovery(w.getUUID()) && !w.runsGoal(ScoutGoal.class)
                            && !w.runsGoal(DigGoal.class) && colony.food().claimedPlant(level, w.getUUID()) == null)
                    .filter(w -> !handoff || colony.nest().getHomeRoomCells(level).contains(w.blockPosition()))
                    .min(Comparator.comparing(w -> !w.runsGoal(FoundingCareGoal.class))).orElse(null);
            if (nurse != null) prefer(jobs, workers, nurse, ColonyRole.NURSE);
        }

        // With two workers the younger one was the only builder. When she covers care,
        // her partner takes the plug first, instead of waiting for idle-job fallback.
        if (plug && workers.size() == 2 && !jobs.containsValue(ColonyRole.BUILDER)) {
            jobs.replaceAll((id, role) -> role == ColonyRole.FORAGER ? ColonyRole.BUILDER : role);
            return;
        }

        // In an investigation only a major can cut. Leave the plant claim, route, cargo
        // and deposit to the normal goals. Don't preempt the last digger of a sealed nest.
        if (!colony.foodMap().investigationsEnabled() || !colony.isForagingTime(level)) return;
        var majors = workers.reversed().stream().filter(w -> w.secondWorkerForm() && available(w)).toList();
        if (majors.isEmpty() || majors.stream().anyMatch(w -> jobs.get(w.getUUID()) == ColonyRole.FORAGER)) return;
        if (!plug || jobs.containsValue(ColonyRole.FORAGER)) {
            prefer(jobs, workers.reversed(), majors.getFirst(), ColonyRole.FORAGER);
        }
    }

    private static boolean available(TermiteWorkerEntity worker) {
        return !worker.isNoAi() && worker.mayBeCalledAway(AbstractAntEntity.Call.HELP);
    }

    // When a slot already exists, trade the age assignments rather than adding a post.
    // Roles guide the next goal only; no active goal is stopped and no worker data is edited.
    private static void prefer(Map<UUID, ColonyRole> jobs, List<TermiteWorkerEntity> workers,
                               TermiteWorkerEntity candidate, ColonyRole wanted) {
        var old = jobs.get(candidate.getUUID());
        if (old == wanted) return;
        for (var worker : workers) {
            if (jobs.get(worker.getUUID()) == wanted) {
                jobs.put(worker.getUUID(), old);
                break;
            }
        }
        jobs.put(candidate.getUUID(), wanted);
    }
}
