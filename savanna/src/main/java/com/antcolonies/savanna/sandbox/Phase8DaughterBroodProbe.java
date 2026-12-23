package com.antcolonies.savanna.sandbox;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.AwayReport;
import com.antcolonies.colony.Brood.Commitment;
import com.antcolonies.colony.Brood.WorkerPath;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase8DaughterBinding;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Test-only readback of Phase 8 handoffs. Does not lay, carry, feed, mature, or otherwise advance a colony. */
final class Phase8DaughterBroodProbe {
    private Phase8DaughterBroodProbe() {}

    enum Stage { EGG, LARVA, CARRIED_EGG, INSIDE_EGG, INSIDE_LARVA, FROZEN_EGG, FROZEN_LARVA, FOLDED_EGG, FOLDED_LARVA }

    record Witness(Commitment identity, Stage stage, @Nullable UUID actor, long clock, int portions) {
        boolean authoritative() { return stage != Stage.FOLDED_EGG && stage != Stage.FOLDED_LARVA; }
        @Nullable LineageBrood.Sex sex() { return LineageBrood.sex(identity); }
    }

    record Census(long at, int laid, int liveWorkerTotal, int broodTotal, boolean rescueStarted, int awayRescueEvents,
                  int harvestedBroodMeals, @Nullable UUID firstHarvestBrood, List<Witness> young,
                  List<UUID> minors, List<UUID> majors) {
        List<Witness> owners(UUID member) {
            return young.stream().filter(Witness::authoritative).filter(w -> w.identity().id().equals(member)).toList();
        }
    }

    /** Use at checkpoints, not each tick: this includes an actual save projection for the unloaded/cargo stores. */
    @Nullable
    static Census checkpoint(ServerLevel level, Colony child, Phase8Settlement.Seal seal) {
        if (!exactDaughter(level, child, seal)) return null;
        var census = new ArrayList<Witness>();
        child.brood().getEggs(level).forEach(e -> add(census, e.commitment(), Stage.EGG, e.getUUID(), e.getHatchAt(), 0));
        child.brood().getLarvae(level).forEach(e -> add(census, e.commitment(), Stage.LARVA, e.getUUID(), e.getLastFed(), e.getFed()));
        var saved = child.save();
        for (Tag tag : saved.getList("carriedEggs", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            add(census, Commitment.load(row), Stage.CARRIED_EGG, row.getUUID("carrier"), row.getLong("left"), 0);
        }
        for (Tag tag : saved.getList("youngInside", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            add(census, Commitment.load(row), row.getBoolean("egg") ? Stage.INSIDE_EGG : Stage.INSIDE_LARVA,
                    null, row.getLong("left"), row.getInt("fed"));
        }
        for (Tag tag : saved.getCompound("away").getList("frozen", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            boolean folded = row.getBoolean("folded");
            Stage stage = switch (row.getString("kind")) {
                case "EGG" -> folded ? Stage.FOLDED_EGG : Stage.FROZEN_EGG;
                case "LARVA" -> folded ? Stage.FOLDED_LARVA : Stage.FROZEN_LARVA;
                default -> null;
            };
            if (stage != null) add(census, Commitment.load(row), stage, row.getUUID("id"), row.getLong("left"), row.getInt("fed"));
        }
        var workers = level.getEntitiesOfClass(TermiteWorkerEntity.class, child.nestArea(), w -> w.isAlive()
                && child.getId().equals(w.getColonyId()) && !child.away().isFrozen(w.getUUID()));
        var meals = FoodCycle.nutrition(child);
        return new Census(level.getGameTime(), child.queenCare().getEggsLaid(), child.getCount(Caste.WORKER),
                child.brood().countBrood(level), saved.getBoolean("secondBatch"), child.away().report().get(AwayReport.What.SECOND_BATCH),
                meals == null ? 0 : meals.harvestedBroodMeals(), meals == null ? null : meals.firstBrood(), List.copyOf(census),
                workers.stream().filter(w -> !w.secondWorkerForm()).map(Entity::getUUID).sorted().toList(),
                workers.stream().filter(TermiteWorkerEntity::secondWorkerForm).map(Entity::getUUID).sorted().toList());
    }

    private static void add(List<Witness> out, @Nullable Commitment identity, Stage stage, @Nullable UUID actor, long clock, int fed) {
        if (identity != null) out.add(new Witness(identity, stage, actor, clock, fed));
    }

    private static boolean exactDaughter(ServerLevel level, Colony child, Phase8Settlement.Seal seal) {
        return seal != null && level.getServer().isSameThread() && ColonyManager.get(level).getColony(child.getId()) == child
                && Phase8DaughterBinding.isBoundChild(child, seal) && child.lineageBirthAllowed(level);
    }

    /** Larvae and worker bodies have distinct runtime UUIDs. Prove a single same-site replacement or report no proof. */
    @Nullable
    static TermiteWorkerEntity matchedNewborn(ServerLevel level, Colony child, Phase8Settlement.Seal seal,
                                               AntLarvaEntity former, UUID stableYoung) {
        if (!exactDaughter(level, child, seal) || former.getRemovalReason() != Entity.RemovalReason.DISCARDED
                || !child.getId().equals(former.getColonyId()) || !former.isFull() || former.commitment() == null
                || !stableYoung.equals(former.commitment().id())) return null;
        WorkerPath path = former.commitment().path();
        if (path != WorkerPath.FEMALE_FIRST && path != WorkerPath.MALE_SECOND) return null;
        boolean major = path == WorkerPath.MALE_SECOND;
        long now = level.getGameTime();
        var births = level.getEntitiesOfClass(TermiteWorkerEntity.class, former.getBoundingBox().inflate(.55),
                w -> w.isAlive() && w.getGrownUpAt() >= now - 1 && w.getGrownUpAt() <= now
                        && child.getId().equals(w.getColonyId()) && w.secondWorkerForm() == major
                        && w.distanceToSqr(former) < .25);
        return births.size() == 1 ? births.getFirst() : null;
    }
}
