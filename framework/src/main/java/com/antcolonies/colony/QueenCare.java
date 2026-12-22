package com.antcolonies.colony;

import java.util.UUID;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.species.SpeciesProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The queen's side of the colony: how much bread she has been fed, the egg she carries (or the burst of eggs after rich
 * bread), the workers on their way to feed her, and her hunger clock (she starves after days without food). A queen of
 * a species with {@code laying} in its profile (the termite queen) carries no egg: she lays a steady stream of them as
 * long as she is fed (see {@link #layInStream}), and what she has been fed is the food in her (up to the profile's meal).
 */
public class QueenCare {
    // Her numbers (meal size, rich meal and burst, how long she carries an egg, how long she lasts unfed) come from the
    // species profile: colony.profile().queen(). Rich bread is made from rich seeds, see antcolonies:rich_seeds.

    /** How long (in ticks) a worker on its way to feed the queen counts as feeding her. */
    private static final int FEED_CLAIM_TICKS = 1300;

    private final Colony colony;

    /** How many pieces of bread the workers have fed the queen for her next egg (the profile's meal = full). Saved. */
    private int queenBread;
    /** The game time when the egg she carries comes out (-1 = she carries none). During a burst: when the next egg is due. Saved. */
    private long eggDue = -1;
    /** How many pieces of rich bread the workers have fed the queen towards a burst (the profile's rich meal = it starts). Saved. */
    private int queenRich;
    /** Eggs the queen still has to lay in her burst (0 = no burst going on). Saved. */
    private int burstLeft;
    /** How many eggs the queen has laid in all. Saved. */
    private int eggsLaid;
    /** When the next egg of the founding batch comes ({@link Colony#NOT_SET} = not counting yet). Saved. */
    private long nextFoundingEgg = Colony.NOT_SET;
    /** A queen who lays a steady stream: the game time when her next egg comes ({@link Colony#NOT_SET} = not counting). Saved. */
    private long nextStreamEgg = Colony.NOT_SET;
    /** The game time of the queen's last piece of bread, or of the last time she needed none. Saved. */
    private long queenLastFed = Colony.NOT_SET;
    /**
     * The queen starved while the colony was away (she was frozen in her room, so she dies when it is loaded again, see
     * {@link #queenStarves}). Saved.
     */
    private boolean starvedAway;
    /**
     * Whether the colony has ever had a worker (saved; noted by her hunger clock once a second): what tells a colony
     * that ran down to its queen from a queen still waiting for her first workers (see {@link #isSpent}).
     */
    private boolean hadWorkers;
    /**
     * The founding batch failed (every first worker died and no young are left) and the queen is laying her second,
     * smaller batch from the fat she has left (the profile's {@code founding.second_batch_eggs}). Saved.
     */
    private boolean secondBatch;
    /** The scoped native daughter egg commit spans entity join callbacks; it is never persisted. */
    private boolean layingLineageEgg;
    /** Earliest uncertain founding due from disk; not a new timer or a persisted replacement history. */
    private long daughterReloadedAtDue = Colony.NOT_SET;
    private boolean sawOriginalDaughterYoungAfterLoad;
    private String daughterClutchHold;
    /** The workers on their way to feed the queen: ant -> game time when the claim runs out. Not saved. */
    private Claims<UUID> feeders = new Claims<>();

    QueenCare(Colony colony) {
        this.colony = colony;
    }

    public int getQueenBread() {
        return queenBread;
    }

    public int getQueenRich() {
        return queenRich;
    }

    /** Eggs left in the queen's burst (0 = none going on). */
    public int getBurstLeft() {
        return burstLeft;
    }

    /** Whether the queen carries an egg right now. */
    public boolean isIncubating() {
        return eggDue >= 0;
    }

    /** The game time when the egg she carries comes out (-1 if she carries none). */
    public long getEggDue() {
        return eggDue;
    }

    public int getEggsLaid() {
        return eggsLaid;
    }

    /** New personal physiology only. Preserve the colony's clutch/history and all older viable eggs. */
    void resetForSuccessor() {
        queenBread = 0;
        queenRich = 0;
        burstLeft = 0;
        eggDue = -1;
        queenLastFed = Colony.NOT_SET;
        nextFoundingEgg = Colony.NOT_SET;
        nextStreamEgg = Colony.NOT_SET;
        starvedAway = false;
        feeders = new Claims<>();
    }

    /** True at the end of the current founding clutch, before any ordinary eggs follow it. */
    public boolean atFoundingBatchSize() {
        var founding = colony.profile().founding().orElse(null);
        return founding != null && eggsLaid == batchEggs(founding);
    }

    public long getQueenLastFed() {
        return queenLastFed;
    }

    public void setQueenLastFed(long time) {
        queenLastFed = time;
    }

    /** True when the queen sits in her finished room (the workers feed her there, and her egg comes out there). */
    public boolean isQueenHome(ServerLevel level) {
        BlockPos room = colony.nest().getFinishedRoomCenter(level);
        AbstractAntEntity queen = room == null ? null : colony.getQueen(level);
        return queen != null && Math.abs(queen.getX() - (room.getX() + 0.5)) <= 2.5
                && Math.abs(queen.getZ() - (room.getZ() + 0.5)) <= 2.5 && Math.abs(queen.getY() - room.getY()) < 1.5;
    }

    /**
     * Whether the queen can take more bread: she is home and not carrying an egg, the nursery is not full of young, and
     * the workers already on their way with bread would not fill her.
     */
    public boolean needsFeeding(ServerLevel level) {
        feeders.prune(level.getGameTime());
        return eggDue < 0 && queenBread + feeders.size() < colony.profile().queen().meal() && isQueenHome(level)
                && !colony.brood().isFull(level);
    }

    /** A worker sets out to bring the queen bread. False if she needs no more food right now. */
    public boolean claimFeeding(ServerLevel level, UUID ant) {
        if (!needsFeeding(level)) {
            return false;
        }
        feeders.put(ant, level.getGameTime() + FEED_CLAIM_TICKS);
        return true;
    }

    /** The worker has fed her, or gave up. */
    public void releaseFeeding(UUID ant) {
        feeders.remove(ant);
    }

    /**
     * A worker gives the queen one piece of bread. With a full meal she starts carrying an egg, which comes out after
     * the incubation time. False if she takes no more right now (the worker keeps the bread).
     */
    public boolean feedQueen(ServerLevel level, boolean rich) {
        if (colony.royalLineage().isPresent() && (!isAlive() || !colony.lineageClockValid(level.getGameTime()))) return false;
        SpeciesProfile.QueenNumbers numbers = colony.profile().queen();
        if (!takesPiece(eggDue >= 0, queenBread, numbers)) {
            return false;
        }
        queenLastFed = level.getGameTime();
        if (colony.profile().laying().isPresent()) {
            queenBread++; // a queen who lays a steady stream just holds the food (see layInStream)
            return true;
        }
        Meal meal = afterPiece(queenBread, queenRich, rich, numbers);
        queenBread = meal.bread();
        queenRich = meal.rich();
        if (meal.burstStarts()) {
            burstLeft = numbers.burstEggs();
            eggDue = level.getGameTime() + numbers.burstIntervalTicks();
        } else if (meal.eggStarts()) {
            eggDue = level.getGameTime() + numbers.incubationTicks();
        }
        return true;
    }

    /** Whether the queen takes another piece of bread: not while she carries an egg, nor once her meal is full. */
    public static boolean takesPiece(boolean carryingEgg, int bread, SpeciesProfile.QueenNumbers numbers) {
        return !carryingEgg && bread < numbers.meal();
    }

    /**
     * What a queen's meal counts are after one more piece (test revamp R5: {@link #feedQueen}'s rule as a plain method):
     * a plain piece adds to her meal, and a full meal starts an egg; a rich piece adds to her rich meal, and a full rich
     * meal starts a burst of eggs (one every burst interval, needing no more food), both meals starting over.
     */
    public static Meal afterPiece(int bread, int rich, boolean richPiece, SpeciesProfile.QueenNumbers numbers) {
        if (richPiece) {
            return rich + 1 >= numbers.richMeal() ? new Meal(0, 0, false, true) : new Meal(bread, rich + 1, false, false);
        }
        return new Meal(bread + 1, rich, bread + 1 >= numbers.meal(), false);
    }

    /** The queen's meal counts after a piece, and whether an egg or a burst of eggs starts with it. */
    public record Meal(int bread, int rich, boolean eggStarts, boolean burstStarts) {
    }

    /** Whether the egg the queen carries is ready to come out. */
    public boolean isEggDue(ServerLevel level) {
        if (eggDue < 0 || level.getGameTime() < eggDue) {
            return false;
        }
        return burstLeft == 0 || !colony.brood().isFull(level); // a burst egg waits while the nursery is full of young
    }

    /**
     * A queen founding her colony lays one egg of her founding batch, from her own reserves (no meal needed), at this
     * spot; it is put in its place at once (it hatches where it lies).
     */
    public void layFoundingEgg(ServerLevel level, double x, double y, double z) {
        if (colony.hasSuccessorRoyals() || !colony.lineageMayLay(level.getGameTime())) return;
        if (colony.brood().hasDaughterBirth()) {
            var founding = colony.profile().founding().orElse(null);
            if (founding != null) layDaughterFoundingEgg(level, x, y, z, founding);
            return;
        }
        var commitment = nextFoundingWorker();
        var egg = colony.brood().spawnEgg(level, x, y, z);
        egg.setCommitment(commitment);
        egg.setPlaced(true);
    }

    private Brood.Commitment nextFoundingWorker() {
        eggsLaid++;
        int ordinal = secondBatch ? eggsLaid - colony.profile().founding().orElseThrow().eggs() : eggsLaid;
        return colony.brood().foundingWorker(ordinal, secondBatch);
    }

    /** Snapshot the exact original, current royal and retry the same due ordinal after a refused physical join. */
    private boolean layDaughterFoundingEgg(ServerLevel level, double x, double y, double z, SpeciesProfile.Founding founding) {
        if (layingLineageEgg) return false;
        var royal = colony.royalLineage().orElse(null);
        var queen = colony.getQueen(level);
        long now = level.getGameTime(), due = nextFoundingEgg;
        int laid = eggsLaid;
        boolean recovery = secondBatch;
        if (!lineageMayLay(level, royal, queen, now) || laid < 0 || laid >= batchEggs(founding) || due == Colony.NOT_SET || now < due) return false;
        int ordinal = recovery ? laid + 1 - founding.eggs() : laid + 1;
        var commitment = colony.brood().daughterFoundingWorker(ordinal, recovery);
        if (commitment == null) return false;
        var witness = colony.brood().daughterFoundingWitness(level, commitment);
        if (witness == Brood.FoundingWitness.HOLD) {
            holdDaughterClutch("exact native nursery or recorded brood is unresolved");
            return false;
        }
        if (witness == Brood.FoundingWitness.PRESENT_EXACT || witness == Brood.FoundingWitness.PRESENT_ADULT) {
            // A newer entity save may already own this recorded ordinal. Never construct another body or move
            // the current one. Only an affirmative exact identity/path admits the historical count.
            if (!lineageMayLay(level, royal, queen, now) || eggsLaid != laid || secondBatch != recovery
                    || nextFoundingEgg != due) return false;
            if (!recovery && witness == Brood.FoundingWitness.PRESENT_EXACT) sawOriginalDaughterYoungAfterLoad = true;
            commitDaughterOrdinal(level, laid, now, founding);
            if (daughterReloadedAtDue != Colony.NOT_SET)
                daughterReloadedAtDue += Math.min(now - daughterReloadedAtDue, (long) founding.eggIntervalTicks());
            return true;
        }
        if (!colony.isFounding() || colony.nest().isEntranceOpen(level)) return false;
        if (oldDaughterClutchCouldHaveHatched(now)) {
            holdDaughterClutch("old saved ordinal could already have hatched; no exact body to reconcile");
            return false;
        }
        layingLineageEgg = true;
        try {
            return colony.brood().insertLineageEgg(level, x, y, z, commitment, true, () -> {
                if (!lineageMayLay(level, royal, queen, now) || !colony.isFounding() || colony.nest().isEntranceOpen(level)
                        || eggsLaid != laid || secondBatch != recovery || nextFoundingEgg != due) return false;
                commitDaughterOrdinal(level, laid, now, founding);
                daughterReloadedAtDue = Colony.NOT_SET; // a new directly witnessed lay, not an inferred historical one
                return true;
            });
        } finally {
            layingLineageEgg = false;
        }
    }

    private void commitDaughterOrdinal(ServerLevel level, int laid, long now, SpeciesProfile.Founding founding) {
        eggsLaid = laid + 1;
        nextFoundingEgg = now + founding.eggIntervalTicks();
        daughterClutchHold = null;
        ColonyManager.get(level).markChanged();
    }

    private boolean oldDaughterClutchCouldHaveHatched(long now) {
        return daughterReloadedAtDue != Colony.NOT_SET
                && now - daughterReloadedAtDue >= colony.profile().brood().hatchTicks();
    }

    private void holdDaughterClutch(String reason) {
        if (!reason.equals(daughterClutchHold)) {
            daughterClutchHold = reason;
            ColonyFrameworkMod.LOGGER.warn("[phase8-clutch] daughter {} held at {}: {}", colony.getId(), eggsLaid, reason);
        }
    }

    private void observeOriginalDaughterYoung(ServerLevel level, SpeciesProfile.Founding founding) {
        if (daughterReloadedAtDue == Colony.NOT_SET || sawOriginalDaughterYoungAfterLoad || secondBatch
                || eggsLaid != founding.eggs()) return;
        for (int ordinal = 1; ordinal <= founding.eggs(); ordinal++) {
            var member = colony.brood().daughterFoundingWorker(ordinal, false);
            if (member != null && colony.brood().daughterFoundingWitness(level, member) == Brood.FoundingWitness.PRESENT_EXACT) {
                sawOriginalDaughterYoungAfterLoad = true;
                return;
            }
        }
    }

    private boolean lineageMayLay(ServerLevel level, RoyalLineage royal, AbstractAntEntity queen, long now) {
        return queen != null && queen.isAlive() && queen == colony.getQueen(level) && colony.royalLineage().orElse(null) == royal
                && now == level.getGameTime() && colony.lineageMayLay(now) && colony.lineageClockValid(now)
                && colony.away().isHere(level) && !colony.away().isComingBack() && !colony.away().catchingUp()
                && colony.brood().verifiedLineageOwner(level) && isQueenHome(level);
    }

    /**
     * The founding batch (species with {@code founding} in their profile), called by the queen once a second. Once the
     * founders have sealed themselves in and she lies in her home, she lays the batch's eggs one by one from her own
     * reserves; and the founders feed the young on their own body fat, the hungriest one a piece every feed interval,
     * until the batch has grown into the first workers. Fat feeding stops once that many workers exist, or once she has
     * laid eggs beyond the batch (those are fed by the nurses). Returns true if anything changed that should be saved.
     */
    public boolean raiseFoundingBatch(ServerLevel level, AbstractAntEntity queen) {
        if (layingLineageEgg || colony.hasSuccessorRoyals()
                || !colony.isCurrentRoyal(RoyalLineage.Role.QUEEN, queen.getUUID())) return false;
        SpeciesProfile.Founding founding = colony.profile().founding().orElse(null);
        if (founding == null) {
            return false;
        }
        long now = level.getGameTime();
        boolean changed = false;
        boolean daughter = colony.brood().hasDaughterBirth();
        if (daughter && (!colony.brood().isVerifiedDaughter(level) || !colony.away().isHere(level)
                || colony.away().isComingBack() || colony.away().catchingUp() || colony.getQueen(level) != queen || !isQueenHome(level))) {
            return false; // do not start a hidden clutch or give simulated body fat while physical ownership is unresolved
        }
        boolean sealedIn = isQueenHome(level) && !colony.nest().isEntranceOpen(level);
        if (daughter) observeOriginalDaughterYoung(level, founding);
        changed |= startSecondBatch(level, founding);
        boolean nativeReconcileDue = daughter && nextFoundingEgg != Colony.NOT_SET && now >= nextFoundingEgg;
        if ((sealedIn && colony.isFounding() || nativeReconcileDue)
                && eggsLaid < batchEggs(founding) && colony.lineageMayLay(now)) {
            if (nextFoundingEgg == Colony.NOT_SET) {
                nextFoundingEgg = now + founding.eggIntervalTicks();
                changed = true;
            } else if (now >= nextFoundingEgg) {
                BlockPos spot = colony.brood().pickEggSpot(level, queen.getRandom());
                Vec3 at = spot == null ? queen.position() : Vec3.atBottomCenterOf(spot);
                if (daughter) {
                    double height = spot == null ? 0 : Brood.restingHeight(level, spot);
                    if (height >= 0) changed |= layDaughterFoundingEgg(level, at.x, at.y + height, at.z, founding);
                } else {
                    layFoundingEgg(level, at.x, at.y, at.z);
                    nextFoundingEgg = now + founding.eggIntervalTicks();
                    changed = true;
                }
            }
        }
        boolean raising = eggsLaid <= batchEggs(founding) && colony.getCount(Caste.WORKER) < founding.eggs();
        if (raising && now % founding.feedIntervalTicks() < 20) {
            // The hungriest young one gets the next piece.
            colony.brood().getLarvae(level).stream().filter(young -> !young.isFull() && !LineageBrood.isProtected(young.commitment()))
                    .filter(young -> !daughter || colony.brood().uniqueLineageYoung(level, young.commitment()))
                    .filter(young -> colony.version() == 0 || !young.hasFeeder(now) && young.getLastFed() != now)
                    .min((a, b) -> Integer.compare(a.getFed(), b.getFed()))
                    .ifPresent(young -> {
                        young.feed();
                        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, young.getX(), young.getY() + 0.2, young.getZ(), 2, 0.1, 0.05, 0.1, 0.0);
                    });
        }
        return changed;
    }

    /** How many eggs the founding queen lays from her own fat in all: the founding batch, and the second one once that failed. */
    private int batchEggs(SpeciesProfile.Founding founding) {
        return founding.eggs() + (secondBatch ? founding.secondBatchEggs() : 0);
    }

    /**
     * A founding queen whose first workers have all died with no young left (the user's decision, 2026-10-15): she lays
     * one more, smaller batch from the fat she has left, as a few real founding queens with reserves do. Only a queen who
     * has laid just her founding batch (an older queen who has lost every worker has no founding fat left). True if it starts now.
     */
    private boolean startSecondBatch(ServerLevel level, SpeciesProfile.Founding founding) {
        if (colony.hasSuccessorRoyals() || !colony.lineageMayLay(level.getGameTime()) || secondBatch
                || founding.secondBatchEggs() <= 0 || eggsLaid != founding.eggs() || !colony.isFounding()
                || colony.brood().countBrood(level) > 0) {
            return false;
        }
        if (colony.brood().hasDaughterBirth()) {
            var rescue = colony.brood().daughterFoundingWorker(1, true);
            if (colony.nest().isEntranceOpen(level) || rescue == null || colony.away().hasUnfoldedYoung()
                    || colony.brood().hasOpaqueDaughterYoung(level)
                    || colony.brood().daughterFoundingWitness(level, rescue) != Brood.FoundingWitness.ABSENT) {
                holdDaughterClutch("unresolved daughter nursery is not confirmed loss");
                return false;
            }
            if (oldDaughterClutchCouldHaveHatched(level.getGameTime()) && !sawOriginalDaughterYoungAfterLoad) {
                holdDaughterClutch("old save cannot positively distinguish first loss from an already spent rescue");
                return false;
            }
            daughterClutchHold = null;
        }
        secondBatch = true;
        nextFoundingEgg = Colony.NOT_SET;
        colony.away().note(level, AwayReport.What.SECOND_BATCH, 1);
        ColonyFrameworkMod.LOGGER.info("[queen] colony {}: her first workers are all dead; she lays a second batch from what fat she has left", colony.getId());
        return true;
    }

    /**
     * A founding queen with no batch left to raise and nobody to feed her (her first workers, and her second batch, are
     * dead, or an older queen has lost every worker): she gets hungry like any queen, so she starves and the nest is
     * abandoned (most real founding queens that lose their first workers die).
     *
     * <p>A species with no founding of its own (its colonies split to found, the queen never lives alone: Megaponera)
     * has no batch to raise: its queen is spent once a colony that has had workers has none left (code review R6-2:
     * before, she counted as founding again and lived on alone for ever, her nest never free). A queen still waiting
     * for her first workers (put down with a spawn egg) keeps her grace.
     */
    public boolean isSpent(Level level) {
        SpeciesProfile.Founding founding = colony.profile().founding().orElse(null);
        if (founding == null) {
            return hadWorkers && colony.isFounding();
        }
        return colony.isFounding() && eggsLaid >= founding.eggs() && colony.brood().countBrood(level) == 0
                && (eggsLaid >= batchEggs(founding) && (secondBatch || founding.secondBatchEggs() <= 0) || eggsLaid > founding.eggs() && !secondBatch);
    }

    /**
     * A queen who lays a steady stream of eggs (the profile's {@code laying}; called by her once a second): while she is
     * in her room, has the food for an egg in her and the nursery is not full of young, an egg comes every interval
     * (shorter the more she has swollen: {@code size}, 0 to 1), using up that food. Not while the colony is founding
     * (that batch is laid from her own fat). True when an egg is due now: the queen then picks the spot behind her and
     * calls {@link #layStreamEgg}.
     */
    public boolean layInStream(ServerLevel level, float size) {
        SpeciesProfile.Laying laying = colony.profile().laying().orElse(null);
        if (laying == null || layingLineageEgg) {
            return false;
        }
        if (colony.away().isAway(level)) {
            // A far colony's queen is still a real mob in loaded land, but her colony lives as numbers: the away brain
            // lays her eggs as numbers by this same clock ({@link #liveAway}). Before (far colonies' speed, 2026-11-09)
            // she also laid real eggs here, each folded into the numbers within 20 s: the same egg by a longer way.
            return false;
        }
        long now = level.getGameTime();
        boolean canLay = (!colony.isFounding() || colony.hasSuccessorRoyals()) && colony.lineageMayLay(now)
                && queenBread >= laying.foodPerEgg() && isQueenHome(level) && !colony.brood().isFull(level);
        if (!canLay) {
            nextStreamEgg = Colony.NOT_SET; // the clock starts again once she can lay
            return false;
        }
        if (nextStreamEgg == Colony.NOT_SET) {
            nextStreamEgg = now + laying.intervalFor(size);
            return false;
        }
        return now >= nextStreamEgg;
    }

    /** The queen lays the egg of her steady stream at this spot (see {@link #layInStream}); it uses up its food. */
    public void layStreamEgg(ServerLevel level, double x, double y, double z, float size) {
        if (layingLineageEgg || colony.version() != 0 && colony.brood().isFull(level)) return;
        SpeciesProfile.Laying laying = colony.profile().laying().orElseThrow();
        long now = level.getGameTime();
        if (!colony.lineageMayLay(now)) return;
        if (colony.royalLineage().isEmpty()) {
            eggsLaid++;
            queenBread = Math.max(0, queenBread - laying.foodPerEgg());
            nextStreamEgg = now + laying.intervalFor(size);
            colony.brood().spawnEgg(level, x, y, z).setCommitment(colony.brood().streamEgg(eggsLaid));
            return;
        }
        if (queenBread < laying.foodPerEgg() || !isQueenHome(level) || nextStreamEgg == Colony.NOT_SET
                || now < nextStreamEgg || colony.away().isAway(level)
                || colony.isFounding() && !colony.hasSuccessorRoyals()) return;
        // Both a parent and a daughter own one interval, place, price and ordinal, even
        // when a synchronous join listener calls back into the queen or cancels admission.
        var royal = colony.royalLineage().orElse(null);
        var queen = colony.getQueen(level);
        int laid = eggsLaid, bread = queenBread;
        long due = nextStreamEgg;
        if (!lineageMayLay(level, royal, queen, now) || laid < 0 || laid == Integer.MAX_VALUE) return;
        var committed = colony.brood().streamEgg(laid + 1);
        if (committed == null) return;
        layingLineageEgg = true;
        try {
            colony.brood().insertLineageEgg(level, x, y, z, committed, false, () -> {
                if (!lineageMayLay(level, royal, queen, now) || eggsLaid != laid || queenBread != bread
                        || nextStreamEgg != due || colony.isFounding() && !colony.hasSuccessorRoyals()) return false;
                eggsLaid = laid + 1;
                queenBread = bread - laying.foodPerEgg();
                nextStreamEgg = now + laying.intervalFor(size);
                colony.notePaidLineageEgg(level, committed);
                ColonyManager.get(level).markChanged();
                return true;
            });
        } finally {
            layingLineageEgg = false;
        }
    }

    /** The game time of the next egg of the steady stream ({@link Colony#NOT_SET} if she cannot lay now). */
    public long getNextStreamEgg() {
        return nextStreamEgg;
    }

    /**
     * The egg the queen carries comes out where she lies, once it is ready and she is in her room: called by the queen
     * herself once a second (a species fed for each egg, with no steady stream; review R1-1: only the away brain let
     * the egg out, so a queen a player stayed beside never laid, and could not starve while she carried it). While her
     * colony lives as numbers the away brain lays it by the same clock ({@link #liveAway}). True if an egg came out.
     */
    public boolean layCarriedEgg(ServerLevel level, double x, double y, double z) {
        if (colony.profile().laying().isPresent() || colony.away().isAway(level) || !isEggDue(level) || !isQueenHome(level)) {
            return false;
        }
        eggCameOut(level);
        colony.brood().spawnEgg(level, x, y, z);
        return true;
    }

    private void eggCameOut(ServerLevel level) {
        eggsLaid++;
        if (burstLeft > 0) {
            // A burst egg: the next one is due a minute later, until the burst is over.
            burstLeft--;
            eggDue = burstLeft > 0 ? level.getGameTime() + colony.profile().queen().burstIntervalTicks() : -1;
        } else {
            queenBread = 0;
            eggDue = -1;
        }
    }

    // --- while the colony is away (the brain, part 2, step 2b) ------------------------------------------------------

    /** Whether the queen is alive as far as the brain knows (she may be frozen in unloaded land, or starved there). */
    boolean isAlive() {
        return !colony.isQueenless() && !starvedAway;
    }

    /**
     * Whether the nurses (numbers, while the colony is away) should bring the queen food: she is home ({@code home}: she
     * was in her room when the colony went away), does not carry an egg, has room for more, and the nursery is not full.
     */
    boolean wantsFoodAway(ServerLevel level, boolean home) {
        return isAlive() && home && eggDue < 0 && queenBread < colony.profile().queen().meal() && !colony.brood().isFull(level);
    }

    /**
     * Once a second while the colony is away: the queen lives on in her room as the brain's numbers. Frozen there, she
     * lays as she would ({@code home}: she was in her room; {@code sealedIn}: and the founders had closed the entrance;
     * {@code size}: how swollen a termite queen is): the founding batch from her own fat (and the founders feed the young
     * on theirs), the steady stream of a termite queen, or the egg she carries. Her eggs are numbers (see {@link Brood#young},
     * put in the nursery by the nurses at once). Her hunger clock runs as always; she starves if nobody feeds her (she dies
     * when the colony is loaded again). True if anything changed.
     */
    boolean liveAway(ServerLevel level, boolean home, boolean sealedIn, float size) {
        if (layingLineageEgg || !isAlive() || !colony.lineageClockValid(level.getGameTime())) {
            return false;
        }
        long now = level.getGameTime();
        int hatch = colony.profile().brood().hatchTicks();
        boolean changed = false;
        SpeciesProfile.Founding founding = colony.profile().founding().orElse(null);
        if (founding != null && !colony.hasSuccessorRoyals() && !colony.brood().hasDaughterBirth()) {
            // Ordinary parents retain established away simulation; a daughter never spends a founder ordinal/body
            // reserve on a virtual birth or meal while its actual native brood and royals are unavailable.
            changed |= startSecondBatch(level, founding);
            if (sealedIn && colony.isFounding() && eggsLaid < batchEggs(founding) && colony.lineageMayLay(now)) {
                if (nextFoundingEgg == Colony.NOT_SET) {
                    nextFoundingEgg = now + founding.eggIntervalTicks();
                } else if (now >= nextFoundingEgg) {
                    colony.brood().addInside(Brood.Young.egg(hatch).withCommitment(nextFoundingWorker()));
                    colony.away().note(level, AwayReport.What.EGGS_LAID, 1);
                    nextFoundingEgg = now + founding.eggIntervalTicks();
                }
                changed = true;
            }
            boolean raising = eggsLaid <= batchEggs(founding) && colony.getCount(Caste.WORKER) < founding.eggs();
            if (raising && now % founding.feedIntervalTicks() < 20) {
                int young = colony.brood().hungriestInside(level, true);
                if (young >= 0) {
                    colony.brood().feedInside(young); // from the founders' own fat
                    colony.away().note(level, AwayReport.What.YOUNG_FED, 1);
                    changed = true;
                }
            }
        }
        SpeciesProfile.Laying laying = colony.profile().laying().orElse(null);
        if (laying != null) {
            boolean canLay = (!colony.isFounding() || colony.hasSuccessorRoyals()) && colony.lineageMayLay(now)
                    && queenBread >= laying.foodPerEgg() && home && !colony.brood().isFull(level);
            if (!canLay) {
                nextStreamEgg = Colony.NOT_SET;
            } else if (nextStreamEgg == Colony.NOT_SET) {
                nextStreamEgg = now + laying.intervalFor(size);
            } else if (now >= nextStreamEgg) {
                eggsLaid++;
                queenBread = Math.max(0, queenBread - laying.foodPerEgg());
                nextStreamEgg = now + laying.intervalFor(size);
                var commitment = colony.brood().streamEgg(eggsLaid);
                colony.brood().addInside(Brood.Young.egg(hatch).withCommitment(commitment));
                colony.notePaidLineageEgg(level, commitment);
                colony.away().note(level, AwayReport.What.EGGS_LAID, 1);
                changed = true;
            }
        } else if (home && isEggDue(level)) {
            eggCameOut(level);
            colony.brood().addInside(Brood.Young.egg(hatch));
                colony.away().note(level, AwayReport.What.EGGS_LAID, 1);
            changed = true;
        }
        if (hungerRunsOut(level)) {
            starvedAway = true;
            colony.royalLineage().ifPresent(pair -> colony.confirmRoyalLoss(
                    level, RoyalLineage.Role.QUEEN, pair.queen(), pair.generation()));
            colony.away().noteQueenStarved();
            ColonyFrameworkMod.LOGGER.info("[away] colony {}: the queen starved while the colony was away", colony.getId());
            changed = true;
        }
        return changed;
    }

    /**
     * Called by the queen once a second. Her hunger clock only runs while she wants food and gets none: it starts over
     * every time she is fed and for as long as she needs nothing (she carries an egg, she has her full meal, or the
     * nursery is full of young). Returns true when she has gone the profile's starve time without it.
     */
    public boolean queenStarves(ServerLevel level) {
        if (starvedAway) {
            return true; // she starved while the colony was away, frozen in her room
        }
        if (colony.away().isComingBack()) {
            return false; // back in range: the brain looked after her while away (AwayLife.settle ends that first)
        }
        return hungerRunsOut(level);
    }

    /** Her hunger clock (here or away): true when she has gone the profile's starve time without food while she wanted some. */
    private boolean hungerRunsOut(ServerLevel level) {
        long now = level.getGameTime();
        SpeciesProfile.QueenNumbers numbers = colony.profile().queen();
        hadWorkers |= colony.getMemberCount() - colony.coFounderCount() > 0;
        boolean satisfied = !(royalsGetHungry(colony) || colony.isHungerOn() && isSpent(level)) || eggDue >= 0 || queenBread >= numbers.meal() || colony.brood().isFull(level);
        if (queenLastFed == Colony.NOT_SET || satisfied) {
            queenLastFed = now;
            return false;
        }
        return now - queenLastFed >= numbers.starveTicks();
    }

    /**
     * Whether the queen (and the king) can get hungry now: the colony's hunger is on, it is not founding (the founders
     * live on their own body fat, nobody could feed them yet), and for a species whose workers only get hungry once the
     * store has held its first piece (termites: a young colony has no garden yet, its first workers feed the royals on
     * what they find) once it has.
     */
    public static boolean royalsGetHungry(Colony colony) {
        return colony.isHungerOn() && (colony.hasSuccessorRoyals() || !colony.isFounding()
                && (!colony.profile().worker().diet().hungryFromFirstFood() || colony.food().hasHadFood()));
    }

    void save(CompoundTag tag) {
        tag.putInt("queenBread", queenBread);
        tag.putInt("queenRich", queenRich);
        tag.putInt("burstLeft", burstLeft);
        tag.putLong("queenLastFed", queenLastFed);
        tag.putLong("eggDue", eggDue);
        tag.putInt("eggsLaid", eggsLaid);
        tag.putLong("nextFoundingEgg", nextFoundingEgg);
        tag.putLong("nextStreamEgg", nextStreamEgg);
        tag.putBoolean("queenStarvedAway", starvedAway);
        tag.putBoolean("secondBatch", secondBatch);
        tag.putBoolean("hadWorkers", hadWorkers);
    }

    /** A saved native daughter must not fall back to another first clutch or rescue on malformed old-shaped fields. */
    void validateDaughterClutch(CompoundTag raw, RoyalLineage royal, long now) {
        if (royal.birth() == null) return; // earlier ordinary, Phase 4–7 and 8A owners keep their existing defaults
        var founding = colony.profile().founding().orElseThrow();
        var laying = colony.profile().laying().orElseThrow();
        if (!raw.contains("eggsLaid", Tag.TAG_INT) || eggsLaid < 0
                || !raw.contains("secondBatch", Tag.TAG_BYTE) || raw.getByte("secondBatch") < 0
                || raw.getByte("secondBatch") > 1 || secondBatch && eggsLaid < founding.eggs()
                || !raw.contains("nextFoundingEgg", Tag.TAG_LONG) || !raw.contains("nextStreamEgg", Tag.TAG_LONG)
                || !clutchDue(nextFoundingEgg, royal.birth().boundAt(), now, founding.eggIntervalTicks())
                || !clutchDue(nextStreamEgg, royal.birth().boundAt(), now,
                        Math.max(laying.eggIntervalTicks(), laying.eggIntervalTicksFullSize()))
                || royal.generation() > 1 && nextFoundingEgg != Colony.NOT_SET) {
            throw new IllegalArgumentException("Unsupported native daughter clutch history for " + colony.getId());
        }
        daughterReloadedAtDue = nextFoundingEgg == Colony.NOT_SET ? royal.birth().boundAt() : nextFoundingEgg;
    }

    private static boolean clutchDue(long due, long boundAt, long now, int interval) {
        return due == Colony.NOT_SET || due > boundAt && due != Long.MAX_VALUE
                && (due <= now || due - now <= interval);
    }

    void load(CompoundTag tag) {
        queenBread = tag.contains("queenBread") ? tag.getInt("queenBread") : tag.getInt("queenSeeds"); // (old saves: seeds)
        queenRich = tag.getInt("queenRich");
        burstLeft = tag.getInt("burstLeft");
        queenLastFed = tag.contains("queenLastFed") ? tag.getLong("queenLastFed") : Colony.NOT_SET;
        eggDue = tag.contains("eggDue") ? tag.getLong("eggDue") : -1;
        eggsLaid = tag.getInt("eggsLaid");
        nextFoundingEgg = tag.contains("nextFoundingEgg") ? tag.getLong("nextFoundingEgg") : Colony.NOT_SET;
        nextStreamEgg = tag.contains("nextStreamEgg") ? tag.getLong("nextStreamEgg") : Colony.NOT_SET;
        starvedAway = tag.getBoolean("queenStarvedAway");
        secondBatch = tag.getBoolean("secondBatch");
        // (an older save: a queen who has laid was fed by workers; only read for a species with no founding of its own)
        hadWorkers = tag.contains("hadWorkers") ? tag.getBoolean("hadWorkers") : eggsLaid > 0;
    }
}
