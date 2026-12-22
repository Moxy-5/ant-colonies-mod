package com.antcolonies.savanna.entity.goal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.entity.goal.Errand;
import com.antcolonies.entity.goal.StayWithQueenGoal;
import com.antcolonies.savanna.colony.KingCare;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;

/** One founding egg may need gathering. Inspection never dispenses a second founding meal. */
public final class FoundingCareGoal extends Goal {
    private final AbstractAntEntity adult;
    private final boolean king;
    private final Errand<BlockPos> walk;
    private Colony colony;
    private KingCare care;
    private Entity subject;
    private BlockPos destination;
    private int elapsed, contact, retryAt;
    private boolean done;

    public FoundingCareGoal(AbstractAntEntity adult) {
        this.adult = adult;
        king = adult instanceof TermiteKingEntity;
        walk = new Errand<>(adult);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private static boolean founding(Brood.Commitment id) {
        return id != null && id.path() != Brood.WorkerPath.UNDECIDED;
    }

    private List<Entity> young(ServerLevel level, List<BlockPos> room) {
        var young = new ArrayList<Entity>();
        for (var egg : colony.brood().getEggs(level))
            if (founding(egg.commitment()) && egg.isPlaced() && room.contains(egg.blockPosition())) young.add(egg);
        for (var larva : colony.brood().getLarvae(level))
            if (founding(larva.commitment()) && room.contains(larva.blockPosition())) young.add(larva);
        return young;
    }

    // Only bring a lone egg closer. Leave the queen's position and the king's resting cell clear.
    private BlockPos besideCluster(ServerLevel level, List<BlockPos> room, List<Entity> young, Entity edge) {
        var taken = colony.brood().getBroodCells(level);
        var rest = StayWithQueenGoal.spotBesideQueen(level, colony);
        var center = colony.nest().getHomeChamber(level).center();
        return room.stream().filter(p -> !taken.contains(p) && !p.equals(rest) && !p.equals(center))
                .filter(p -> level.getBlockState(p).isAir())
                .filter(p -> young.stream().anyMatch(y -> y != edge && y.blockPosition().distSqr(p) == 1))
                .min(Comparator.comparingDouble(p -> p.distSqr(adult.blockPosition()))).orElse(null);
    }

    @Override
    public boolean canUse() {
        if (!(adult.level() instanceof ServerLevel level) || adult.tickCount < retryAt) return false;
        retryAt = adult.tickCount + 20;
        if (!king && ((TermiteWorkerEntity) adult).secondWorkerForm()) return false;
        colony = adult.getColony();
        if (colony == null || colony.version() != SavannaParts.TERMITE_TRIAL || colony.away().isAway(level)
                || colony.queenCare().getEggsLaid() == 0) return false;
        care = colony.part(SavannaParts.KING_CARE).orElseThrow();
        // A widower may finish his own existing transfer after a reload, never begin another.
        if (king && adult.isCarryingEgg()) return adult == colony.getKing(level) && colony.brood().holdsEgg(adult.getUUID());
        if (colony.isQueenless()) return false;
        if (care.nurseTookOver() || adult.hasFullMandibles()) return false;
        var founding = colony.profile().founding().orElseThrow();
        if (colony.queenCare().getEggsLaid() > founding.eggs() + founding.secondBatchEggs()
                || !king && !adult.hasRole(ColonyRole.NURSE)) return false;
        var room = colony.nest().getHomeRoomCells(level);
        if (!room.contains(adult.blockPosition())) return false;
        var brood = young(level, room);
        if (brood.isEmpty()) return false;
        destination = null;
        if (king && !care.gathered() && brood.size() > 1) {
            for (var egg : brood) {
                if (!(egg instanceof AntEggEntity) || brood.stream().anyMatch(other ->
                        other != egg && other.blockPosition().distSqr(egg.blockPosition()) <= 2)) continue;
                destination = besideCluster(level, room, brood, egg);
                if (destination != null) {
                    subject = egg;
                    return true;
                }
            }
        }
        subject = brood.get(adult.getRandom().nextInt(brood.size()));
        return true;
    }

    @Override
    public void start() {
        elapsed = contact = 0;
        done = false;
        walk.begin();
    }

    @Override
    public boolean canContinueToUse() {
        return !done && elapsed < 220 && !colony.away().isAway((ServerLevel) adult.level())
                && (king && adult.isCarryingEgg() || !colony.isQueenless() && !care.nurseTookOver() && subject != null && subject.isAlive()
                && !adult.hasFullMandibles() && (king || adult.hasRole(ColonyRole.NURSE)));
    }

    @Override
    public void tick() {
        elapsed++;
        var level = (ServerLevel) adult.level();
        if (king && adult.isCarryingEgg()) {
            deliver(level);
            return;
        }
        if (care.nurseTookOver() || subject == null || !subject.isAlive()) {
            done = true;
            return;
        }
        adult.getLookControl().setLookAt(subject);
        var at = walk.at(subject, 0.65);
        if (at != Errand.At.THERE) {
            contact = 0;
            if (at == Errand.At.NOT_YET && !walk.walkOn(subject.blockPosition(), 0.85)) done = true;
            return;
        }
        walk.stop();
        if (++contact < 8) return;
        if (!king) {
            care.handOff();
            ColonyManager.get(level).markChanged();
        } else if (destination != null && subject instanceof AntEggEntity egg
                && colony.brood().gatherFoundingEgg(level, adult, egg)) {
            care.pickedUp(adult.getUUID());
            subject = null;
            return;
        } else {
            care.inspect(level.getGameTime());
        }
        done = true;
    }

    private void deliver(ServerLevel level) {
        var room = colony.nest().getHomeRoomCells(level);
        if (destination == null) {
            if (!room.isEmpty()) destination = besideCluster(level, room, young(level, room), null);
        }
        if (destination == null || !room.contains(destination)) {
            done = true;
            return;
        }
        adult.getLookControl().setLookAt(destination.getX() + 0.5, destination.getY(), destination.getZ() + 0.5);
        var at = walk.atSpot(destination, 0.65);
        if (at == Errand.At.THERE) {
            if (colony.brood().placeEgg(level, destination, adult)) care.putDown();
            done = true;
        } else if (at == Errand.At.NOT_YET && !walk.walkOn(destination, 0.85)) done = true;
    }

    @Override
    public void stop() {
        walk.stop();
        if (king && adult.isCarryingEgg() && adult.level() instanceof ServerLevel level
                && (done || elapsed >= 220) && colony.brood().holdsEgg(adult.getUUID())) {
            colony.brood().dropEgg(level, adult);
            if (!colony.brood().holdsEgg(adult.getUUID())) care.putDown();
        }
        subject = null;
        destination = null;
        retryAt = adult.tickCount + (king ? 50 : 20);
    }
}
