package com.antcolonies.colony;

import java.util.List;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.SwellingQueen;
import com.antcolonies.species.SpeciesProfile;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/**
 * The brain, part 2, step 2b: life in the nest as numbers. While the colony is away everybody is a number (the queen is
 * frozen in her room), so the brain does what the real insects would: the nurses (the young workers among the numbers)
 * mill seeds into bread and feed the queen and the young, the queen lays, the eggs hatch, the larvae grow up into
 * workers or soldiers or starve, and the fungus grows nodules on the comb. The young that are numbers grow up the same
 * way while the colony is here too, until they come out into the nursery ({@link Brood#comeOut}). The numbers' own
 * meals are {@link Meals}.
 *
 * <p>Never reads or changes a block: the counts change at once, the blocks later, out of sight ({@link NestLedger}).
 * What the brain cannot read while away (where the queen sits, how swollen she is, what the garden looks like) is what
 * it last saw while the nest was loaded.
 *
 * <p>Species-neutral: the nurses' food is ant bread or fungus nodules ({@link NurseFood}); a species with a fungus
 * garden grows its own nurse food, one that mills bread makes it from its seeds.
 */
public class NestLife {
    /**
     * How long (ticks) one job takes a nurse: milling one seed into bread, or carrying one piece of food to the queen or
     * a larva, with the walk (half a minute; my pick, to confirm).
     */
    static final int NURSE_JOB_TICKS = 600;

    private final Colony colony;
    /** The nurses' work not done yet (jobs, a fraction of one carried over to the next second). Not saved. */
    private double nurseWork;
    /** What the brain last saw of the queen while the nest was loaded: in her room, sealed in with the founders, how swollen. Saved. */
    private boolean queenHome;
    private boolean sealedIn;
    private float queenSize;
    /**
     * Founding (the queen alone, or the royal pair): what the brain last saw the founders still had to do before they
     * are closed in, as ticks of one founder's work (the bites of every block left, and the walk down and packing the
     * hole shut); 0 when nothing is left. While away the founders work it off ({@link #foundWhileAway}). Saved.
     */
    private long foundingWorkLeft;
    /** The founders finished digging and closed themselves in while away: on return they are put in their chamber (see {@link BuildLife}). Saved. */
    private boolean foundedAway;
    /**
     * A young nest whose food store room is not dug yet: what the brain last saw the builders still had to do before it
     * is open, as ticks of one builder's work (each block's bites, each bite's soil carried up to the hill); 0 when it is
     * dug (or the plan has no food room). While away the builder numbers work it off ({@link #digStoreAway}). Saved.
     */
    private long storeWorkLeft;
    /** Which level of the nest the food room is (it may only be dug once the colony has unlocked it), and its floor cells. Saved. */
    private int storeLevel;
    private int storeCells;

    NestLife(Colony colony) {
        this.colony = colony;
    }

    /** Once a second while the nest is loaded: what the brain will need to know about the queen while the colony is away. */
    void watch(ServerLevel level) {
        AbstractAntEntity queen = colony.getQueen(level);
        if (queen == null) {
            return; // (her part of the world is not loaded: keep what was seen last)
        }
        queenHome = colony.queenCare().isQueenHome(level);
        sealedIn = queenHome && !colony.nest().isEntranceOpen(level);
        queenSize = queen instanceof SwellingQueen swelling ? swelling.getSize() : 0.0F;
        if (sealedIn) {
            foundingWorkLeft = 0;
            foundedAway = false; // (in their chamber, closed in: as it should be)
        } else if (!colony.isFounding()) {
            foundingWorkLeft = 0; // (the first workers are out: founded away or not, the queen is put in her chamber on return)
        } else if (!foundedAway) {
            List<net.minecraft.core.BlockPos> left = colony.nest().foundersDigLeft(level);
            if (left != null) {
                long work = SETTLE_TICKS;
                for (net.minecraft.core.BlockPos pos : left) {
                    work += (long) BuildLife.bites(level, pos) * BuildLife.BITE_TICKS;
                }
                foundingWorkLeft = work;
            }
        }
        Nest.StoreDig store = colony.nest().foodStoreDigLeft(level);
        if (store != null) {
            long work = 0;
            for (net.minecraft.core.BlockPos pos : store.left()) {
                work += BuildLife.bites(level, pos) * (BuildLife.BITE_TICKS + BuildLife.trip(pos, colony.getCenter()));
            }
            storeWorkLeft = work;
            storeLevel = store.level();
            storeCells = store.floorCells();
        }
    }

    /**
     * How long (ticks) the founders take, once their chamber is dug, to go down into it and pack the hole shut behind
     * them (half a minute; my pick, to confirm).
     */
    static final int SETTLE_TICKS = 600;

    /** How many founders dig: the queen, and the king with her (royal pairs). */
    int founders() {
        int founders = 1;
        for (ColonyHooks.CoFounders more : colony.hooks().all(ColonyHooks.CO_FOUNDERS)) {
            founders += more.count();
        }
        return founders;
    }

    /** Whether the founders still have digging (or closing in) to do while away. */
    boolean foundersAtWork() {
        return colony.isFounding() && !sealedIn && !foundedAway && foundingWorkLeft > 0;
    }

    /** The founders finished and closed themselves in while away: they still have to be put in their chamber on return. */
    boolean foundedAway() {
        return foundedAway;
    }

    /** The founders are in their chamber with the hole shut (from {@link BuildLife}, on return). */
    void foundersSettled() {
        foundedAway = false;
    }

    /**
     * Once a second while away, founding: the founders dig on, at the real pace (each of them as one digger); once all
     * of it is done they are in their chamber, closed in, and the queen starts on her founding batch (as she would here).
     */
    private boolean foundWhileAway(ServerLevel level) {
        if (!foundersAtWork()) {
            return false;
        }
        foundingWorkLeft -= 20L * founders();
        if (foundingWorkLeft > 0) {
            return false;
        }
        foundingWorkLeft = 0;
        foundedAway = true;
        queenHome = true;
        sealedIn = colony.profile().nest().sealWhileFounding();
        colony.away().noteFoundersSealed();
        com.antcolonies.ColonyFrameworkMod.LOGGER.info("[away] colony {}: the founders dug their chamber and closed themselves in while away", colony.getId());
        return true;
    }

    /**
     * Once a second while away, a young nest whose food store is not dug yet: the builder numbers dig toward it at the
     * real pace (the user's bug, 2026-10-15: a queen's first workers grew up while away but never foraged, as the brain
     * saw no room for seeds in a nest that had only her founding chamber, and they starved). Once it is done the brain
     * counts the room as open, so the foragers bring seeds in; the blocks are dug on return ({@link BuildLife}), rooms
     * first, before the seeds are put down.
     */
    private boolean digStoreAway(ServerLevel level) {
        if (storeWorkLeft <= 0 || colony.isFounding() || colony.nest().levelsUnlocked(level) <= storeLevel) {
            return false;
        }
        int builders = colony.building().buildersInside(level);
        if (builders <= 0) {
            return false;
        }
        storeWorkLeft -= builders * 20L;
        if (storeWorkLeft <= 0) {
            storeWorkLeft = 0;
            colony.food().storeDugAway(storeCells);
            com.antcolonies.ColonyFrameworkMod.LOGGER.info("[away] colony {}: the workers dug out the food store while away", colony.getId());
        }
        return true;
    }

    /** For the tests: what the builders still have to dig before the food store is open (ticks of one builder's work). */
    public long storeWorkLeft() {
        return storeWorkLeft;
    }

    /** For the tests: whether the brain counts the queen in her chamber for the time away (as last seen). */
    public boolean queenHomeAsSeen() {
        return queenHome;
    }

    /** For the tests: what the founders still have to do (ticks of one founder's work). */
    public long foundingWorkLeft() {
        return foundingWorkLeft;
    }

    /**
     * Once a second, here ({@code away} false, from {@link Colony#tick}) or away (from {@link AwayLife#tickAway}): the
     * young that are numbers grow up; while away also the queen, the nurses' work and the fungus. True if anything changed.
     */
    boolean tick(ServerLevel level, boolean away) {
        boolean changed = growUp(level);
        if (away) {
            changed |= foundWhileAway(level);
            changed |= digStoreAway(level);
            changed |= colony.queenCare().liveAway(level, queenHome, sealedIn, queenSize);
            for (ColonyHooks.AwayWork work : colony.hooks().all(ColonyHooks.AWAY_BESIDE_QUEEN)) {
                changed |= work.work(level); // (the termite king)
            }
            changed |= nurse(level);
            for (ColonyHooks.AwayWork work : colony.hooks().all(ColonyHooks.AWAY_AFTER_NURSES)) {
                changed |= work.work(level); // (the fungus garden)
            }
        } else {
            // With a watcher preventing young from coming out, one hidden nurse needs 30 seconds
            // to finish a job. Keep that fraction only while the trial has both a nurse and a dependent.
            if (colony.brood().insideCount() == 0 || NurseFood.care(colony) == null || nursesInside(level) == 0) {
                nurseWork = 0;
            }
            changed |= feedYoungInside(level);
        }
        return changed;
    }

    // --- the young ----------------------------------------------------------------------------------------------

    /**
     * The young that are numbers, a second on: an egg's clock runs (one a worker was carrying is put in the nursery at
     * once and starts its clock), and it hatches into a larva (a termite colony short of soldiers makes it a nymph that
     * grows into one). A larva's hunger clock runs while it still has to eat: with the profile's larva starve time it dies
     * and leaves a body. A full one grows up into one of the numbers, a worker or the soldier it was growing into (not
     * past the colony's worker cap: it waits, and a termite nymph waiting then grows into a soldier if they are short).
     */
    private boolean growUp(ServerLevel level) {
        List<Brood.Young> young = colony.brood().young();
        if (young.isEmpty()) {
            return false;
        }
        SpeciesProfile.BroodNumbers numbers = colony.profile().brood();
        long now = level.getGameTime();
        boolean changed = false;
        for (int i = 0; i < young.size(); i++) {
            Brood.Young one = young.get(i);
            if (!colony.brood().uniqueLineageYoung(level, one.commitment())) continue;
            if (one.isEgg()) {
                long left = one.left() < 0 ? numbers.hatchTicks() : one.left() - 20;
                if (left <= 0) {
                    young.set(i, colony.brood().hatched(level, one.commitment()));
                    colony.away().note(level, AwayReport.What.HATCHED, 1);
                } else {
                    young.set(i, Brood.Young.egg(left).withCommitment(one.commitment()));
                }
                changed = true;
                continue;
            }
            String growsInto = one.growsInto();
            if (one.fed() < colony.brood().mealFor(growsInto, one.commitment())) {
                long hungry = colony.isHungerOn() ? one.left() + 20 : 0;
                if (hungry >= numbers.larvaStarveTicks()) {
                    young.remove(i--);
                    colony.brood().lineageLost(level, one.commitment());
                    colony.ledger().addBodies(1);
                    colony.away().note(level, AwayReport.What.YOUNG_STARVED, 1);
                    ColonyFrameworkMod.LOGGER.info("[nest] colony {}: a young one that is a number starved", colony.getId());
                } else {
                    young.set(i, Brood.Young.larva(one.fed(), hungry, growsInto).withCommitment(one.commitment()));
                }
                changed = true;
                continue;
            }
            // Original/rescue daughter ordinals wait for actual native publication and its saved receipt.
            if (colony.brood().requiresNativeDaughterClutchMolt(one.commitment())) continue;
            if (LineageBrood.isProtected(one.commitment())) {
                if (one.left() < Brood.HARDEN_TICKS) {
                    young.set(i, Brood.Young.larva(one.fed(), one.left() + 20, null).withCommitment(one.commitment()));
                    changed = true;
                } else if (colony.brood().matureLineage(level, one.commitment(), null)) {
                    young.remove(i--);
                    colony.away().note(level, AwayReport.What.GREW_UP, 1);
                    changed = true;
                }
                continue;
            }
            if (growsInto == null && colony.getCount(Caste.WORKER) >= colony.profile().colony().maxWorkers()) {
                if (Brood.committedWorker(one.commitment()) || colony.brood().firstSoldierTrial()) continue;
                String wanted = colony.brood().soldierWanted(level);
                if (wanted != null) {
                    young.set(i, Brood.Young.larva(one.fed(), 0, wanted).withCommitment(one.commitment())); // it eats the soldier's bigger meal first
                    changed = true;
                }
                continue;
            }
            if (Brood.trialSoldier(one.commitment()) && one.left() < Brood.HARDEN_TICKS) {
                young.set(i, Brood.Young.larva(one.fed(), one.left() + 20, growsInto).withCommitment(one.commitment()));
                changed = true;
                continue;
            }
            young.remove(i--);
            colony.brood().addAdult(growsInto == null ? Caste.WORKER : growsInto, now, one.commitment());
            colony.away().note(level, AwayReport.What.GREW_UP, 1);
            changed = true;
        }
        return changed;
    }

    /**
     * While the colony is here the real nurses look after the real young; the young that are numbers (waiting for a
     * free spot out of sight in the nursery) are fed by the nurses inside, the hungriest first, as fast as they work.
     */
    private boolean feedYoungInside(ServerLevel level) {
        if (colony.brood().insideCount() == 0) {
            return false;
        }
        boolean changed = false;
        nurseWork = Math.min(nurseWork + nursesInside(level) * 20.0 / NURSE_JOB_TICKS, Math.max(1, nursesInside(level)));
        while (nurseWork >= 1) {
            int larva = colony.brood().hungriestInside(level, false);
            if (larva < 0 || nurseFoodLeft(level) <= 0) {
                break;
            }
            serveYoung(level, larva);
            nurseWork--;
            changed = true;
        }
        return changed;
    }

    /** The selected young and the source are sampled before a single debit and a single transfer. */
    private void serveYoung(ServerLevel level, int index) {
        var young = colony.brood().chooseAtFirstServing(level, colony.brood().young().get(index));
        colony.brood().young().set(index, young);
        var care = NurseFood.care(colony);
        boolean harvested = care != null && colony.nurseFood().nextHarvested(level);
        takePiece(level, false);
        colony.brood().feedInside(index);
        if (care != null) {
            var id = young.commitment() == null ? null : young.commitment().id();
            care.served(level, NurseFood.Recipient.BROOD, id, harvested, true, young.fed(),
                    colony.brood().young().get(index).fed());
        }
    }

    // --- the nurses, while away ---------------------------------------------------------------------------------

    /**
     * How many of the worker numbers are nurses: the young ones, at least as many as {@code nurses_from_workers} asks
     * for (the colony moves the next youngest over when it is short, as with the real workers, see
     * {@link Colony#shareOut}).
     */
    private int nursesInside(ServerLevel level) {
        int workers = colony.population().inside(Caste.WORKER);
        int[] ages = colony.population().insideByAge(level.getGameTime());
        return Colony.shareOut(workers, colony.profile().colony().nurses(workers), ages)[ColonyRole.NURSE.ordinal()];
    }

    /**
     * The nurses' work while away, one job each {@link #NURSE_JOB_TICKS}: first food for the queen when she wants some
     * (rich bread first), then for the king when he wants some, then the hungriest young, then milling a seed into bread
     * while there is less than is wanted (a rich seed when the queen wants rich bread).
     */
    private boolean nurse(ServerLevel level) {
        int nurses = nursesInside(level);
        nurseWork = Math.min(nurseWork + nurses * 20.0 / NURSE_JOB_TICKS, Math.max(1, nurses));
        boolean changed = false;
        QueenCare queen = colony.queenCare();
        List<ColonyHooks.NurseJob> feeds = colony.hooks().all(ColonyHooks.NURSE_FEEDS);
        while (nurseWork >= 1) {
            if (queen.wantsFoodAway(level, queenHome) && nurseFoodLeft(level) > 0) {
                int before = queen.getQueenBread();
                if (queen.feedQueen(level, takePiece(level, true))) {
                    var care = NurseFood.care(colony);
                    if (care != null) care.served(level, NurseFood.Recipient.QUEEN, null, false, true, before, queen.getQueenBread());
                }
                colony.away().note(level, AwayReport.What.QUEEN_FED, 1);
            } else if (anyJob(level, feeds)) {
                // (another member fed: the termite king)
            } else if (colony.brood().hungriestInside(level, false) >= 0 && nurseFoodLeft(level) > 0) {
                int larva = colony.brood().hungriestInside(level, false);
                serveYoung(level, larva);
                colony.away().note(level, AwayReport.What.YOUNG_FED, 1);
            } else {
                break;
            }
            nurseWork--;
            changed = true;
        }
        return changed;
    }

    /** The first of these jobs that is wanted now is done: true if one was. */
    private boolean anyJob(ServerLevel level, List<ColonyHooks.NurseJob> jobs) {
        for (ColonyHooks.NurseJob job : jobs) {
            if (job.job(level, this)) {
                return true;
            }
        }
        return false;
    }

    // --- the nurses' food ---------------------------------------------------------------------------------------

    /**
     * How many pieces of the nurses' food there are as far as the brain knows: the bread counted; or the nodules on the
     * comb (in the world while the nest is loaded, as last seen while away) and what the ledger still owes the world.
     */
    public int nurseFoodLeft(ServerLevel level) {
        NurseFood food = colony.nurseFood();
        return food == null ? 0 : food.counted(level);
    }

    /**
     * One of the numbers takes a piece of the nurses' food (for itself or a young one). Its block comes off later, out of
     * sight. False if there was none.
     */
    public boolean takeNurseFood(ServerLevel level) {
        if (nurseFoodLeft(level) <= 0) {
            return false;
        }
        takePiece(level, false);
        return true;
    }

    /** Takes a piece the brain knows is there; returns whether it was rich bread ({@code wantRich}: rich first, for the queen). */
    private boolean takePiece(ServerLevel level, boolean wantRich) {
        NurseFood food = colony.nurseFood();
        boolean rich = food != null && food.takeCounted(level, wantRich); // (food the ledger counts alone, the garden's nodules, keeps no count of its own)
        colony.ledger().addNurseFood(-1);
        return rich;
    }

    void save(CompoundTag tag) {
        CompoundTag life = new CompoundTag();
        life.putBoolean("queenHome", queenHome);
        life.putBoolean("sealedIn", sealedIn);
        life.putFloat("queenSize", queenSize);
        life.putLong("foundingWorkLeft", foundingWorkLeft);
        life.putBoolean("foundedAway", foundedAway);
        life.putLong("storeWorkLeft", storeWorkLeft);
        life.putInt("storeLevel", storeLevel);
        life.putInt("storeCells", storeCells);
        tag.put("nestLife", life);
    }

    void load(CompoundTag tag) {
        CompoundTag life = tag.getCompound("nestLife");
        queenHome = !tag.contains("nestLife") || life.getBoolean("queenHome"); // (older saves: she sat in her room)
        sealedIn = life.getBoolean("sealedIn");
        queenSize = life.getFloat("queenSize");
        foundingWorkLeft = life.getLong("foundingWorkLeft");
        foundedAway = life.getBoolean("foundedAway");
        storeWorkLeft = life.getLong("storeWorkLeft");
        storeLevel = life.getInt("storeLevel");
        storeCells = life.getInt("storeCells");
    }
}
