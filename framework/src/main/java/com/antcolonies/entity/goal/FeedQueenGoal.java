package com.antcolonies.entity.goal;

import java.util.EnumSet;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.NurseFood;
import com.antcolonies.entity.AbstractAntEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;

/**
 * Feeds the queen: the worker takes one piece of ant bread off a heap in the nursery (a termite: a fungus nodule off
 * the comb in a garden, see {@code Colony.nurseFood}), carries it to the queen in her room and gives it to her. After
 * the species profile's queen meal she carries an egg (a termite queen lays a steady stream while she is fed). If the queen does not want the
 * bread after all, the worker puts it back on a bread heap. A termite nurse feeds her mouth to mouth (see
 * {@link MouthToMouth}): it eats the nodule at the comb, walks to her head, and the two pass it head to head.
 */
public class FeedQueenGoal extends Goal {
    /** How close (sideways, in blocks) the ant must get to a heap or to the queen. */
    private static final double REACH = 0.9;
    /** After a minute the ant gives up. */
    private static final int GIVE_UP_TICKS = 1200;
    /** Time (in ticks) before this ant looks for the queen's food again after finding no way to a heap. */
    private static final int RETRY_TICKS = 200;

    private enum Leg { TO_PILE, SWALLOW, TO_QUEEN, PASS, BACK_TO_PILE }

    private final AbstractAntEntity ant;
    /** The walks to the food, to the queen, and back. */
    private final Errand<BlockPos> errand;
    @Nullable
    private Colony colony;
    private Leg leg = Leg.TO_PILE;
    /** The heap to take bread from, or to put it back on. */
    @Nullable
    private BlockPos pile;
    private int ticks;
    /** Ticks into eating the nodule, or into passing it head to head (mouth to mouth). */
    private int moment;
    private boolean done;
    /** Game time before which this ant does not try again. Not saved. */
    private long nextTry;

    public FeedQueenGoal(AbstractAntEntity ant) {
        this.ant = ant;
        this.errand = new Errand<>(ant);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.getColonyId() == null || !(ant.level() instanceof ServerLevel level)) {
            return false;
        }
        // An ant that holds bread (something interrupted the walk) carries on to the queen.
        if (ant.isCarryingBread()) {
            colony = ColonyManager.get(level).getColony(ant.getColonyId());
            leg = Leg.TO_QUEEN;
            pile = null;
            return colony != null;
        }
        // Only look for work now and then, so ants don't all think on the same tick (every time just before it would count as idle).
        if (ant.hasFullMandibles() || !ant.looksForWork(20) || !ant.mayDo(ColonyRole.NURSE)
                || level.getGameTime() < nextTry) {
            return false;
        }
        colony = ColonyManager.get(level).getColony(ant.getColonyId());
        if (colony == null || colony.nurseFood().available(level) <= 0 || !colony.queenCare().claimFeeding(level, ant.getUUID())) {
            return false;
        }
        pile = colony.nurseFood().findFood(level, ant.getRandom());
        if (!errand.setOff(pile, 1.0)) {
            colony.queenCare().releaseFeeding(ant.getUUID());
            nextTry = level.getGameTime() + RETRY_TICKS; // no bread, or no way to it
            return false;
        }
        leg = Leg.TO_PILE;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return colony != null && !done && ticks < GIVE_UP_TICKS;
    }

    @Override
    public void start() {
        ticks = 0;
        done = false;
        errand.begin();
    }

    @Override
    public void stop() {
        errand.stop();
        if (colony != null) {
            colony.queenCare().releaseFeeding(ant.getUUID());
        }
        pile = null;
        colony = null;
    }

    @Override
    public void tick() {
        if (colony == null || !(ant.level() instanceof ServerLevel level)) {
            return;
        }
        // An interrupted carrier may already have dropped its load. Do not pass or put back a phantom piece.
        if (leg != Leg.TO_PILE && !ant.isCarryingBread() && NurseFood.care(colony) != null) {
            done = true;
            return;
        }
        ticks++;
        switch (leg) {
            case TO_PILE -> walkToPile(level);
            case SWALLOW -> swallow(level);
            case TO_QUEEN -> walkToQueen(level);
            case PASS -> passToQueen(level);
            case BACK_TO_PILE -> walkBack(level);
        }
    }

    /** First leg: to a heap of bread in the nursery, where the ant takes a piece. */
    private void walkToPile(ServerLevel level) {
        if (errand.within(pile, REACH)) {
            ItemStack taken = colony.nurseFood().takeFoodAt(level, pile, true); // she gets the rich bread first
            if (!taken.isEmpty()) {
                ColonyManager.get(level).markChanged();
                errand.stop();
                if (MouthToMouth.on(colony)) {
                    ant.swallowToPassOn(taken); // it eats the nodule here and carries it in its crop
                    leg = Leg.SWALLOW;
                    moment = 0;
                } else {
                    ant.setCarriedSeed(taken);
                    leg = Leg.TO_QUEEN;
                }
            } else {
                pile = colony.nurseFood().findFood(level, ant.getRandom()); // somebody else took the last piece there
                if (!errand.setOff(pile, 1.0)) {
                    done = true;
                }
            }
        } else if (!errand.walkOn(pile, 1.0)) {
            done = true;
        }
    }

    /** Mouth to mouth: the nurse eats the nodule at the comb before it goes to the queen. */
    private void swallow(ServerLevel level) {
        if (pile != null) {
            ant.getLookControl().setLookAt(pile.getX() + 0.5, pile.getY(), pile.getZ() + 0.5);
        }
        MouthToMouth.swallowing(level, ant, moment);
        if (++moment >= MouthToMouth.SWALLOW_TICKS) {
            leg = Leg.TO_QUEEN;
        }
    }

    /** Second leg: to the queen, who takes the bread (mouth to mouth: to her head). */
    private void walkToQueen(ServerLevel level) {
        AbstractAntEntity queen = colony.getQueen(level);
        if (queen == null) {
            giveBack(level);
            return;
        }
        if (ant.isFoodInCrop()) {
            Errand.At at = MouthToMouth.atMouth(ant, queen, REACH + Math.max(0.0, queen.getBbWidth() / 2.0 - 0.15));
            if (at == Errand.At.THERE) {
                errand.stop();
                leg = Leg.PASS;
                moment = 0;
            } else if (at == Errand.At.STEPPING) {
                // the last little step to her mouth
            } else if (!errand.walkOn(MouthToMouth.cellAtMouth(queen), 1.0) && !errand.walkOn(queen.blockPosition(), 1.0)) { // her mouth first
                giveBack(level);
            }
            return;
        }
        ant.getLookControl().setLookAt(queen);
        if (errand.within(queen, REACH)) {
            handOver(level);
        } else if (!errand.walkOn(queen.blockPosition(), 1.0)) {
            giveBack(level);
        }
    }

    /** Mouth to mouth: head to head with the queen for a moment, then she has the food. */
    private void passToQueen(ServerLevel level) {
        AbstractAntEntity queen = colony.getQueen(level);
        if (queen == null) {
            giveBack(level);
            return;
        }
        if (NurseFood.care(colony) != null && (!queen.isAlive() || Math.abs(ant.getY() - queen.getY()) >= 1.5
                || ant.distanceToSqr(queen) > Math.pow(REACH + queen.getBbWidth() / 2.0 + 0.6, 2))) {
            leg = Leg.TO_QUEEN;
            return;
        }
        MouthToMouth.faceEachOther(ant, queen);
        MouthToMouth.passing(level, ant, queen, ant.getCarriedSeed(), moment);
        if (++moment >= MouthToMouth.FEED_TICKS) {
            handOver(level);
        }
    }

    /** The queen takes the food; if she wants no more right now, it goes back on a heap. */
    private void handOver(ServerLevel level) {
        if (NurseFood.care(colony) != null) {
            var queen = colony.getQueen(level);
            if (queen == null || !queen.isAlive() || !ant.hasLineOfSight(queen)) {
                giveBack(level);
                return;
            }
        }
        int before = colony.queenCare().getQueenBread();
        if (colony.queenCare().feedQueen(level, ant.isCarryingRichBread())) {
            var care = NurseFood.care(colony);
            if (care != null) {
                care.served(level, NurseFood.Recipient.QUEEN, null, NurseFood.harvested(ant.getCarriedSeed()),
                        false, before, colony.queenCare().getQueenBread());
            }
            ant.setCarriedSeed(ItemStack.EMPTY);
            ColonyManager.get(level).markChanged();
            done = true;
            return;
        }
        giveBack(level); // she wants no more right now
    }

    /**
     * The food goes back on a heap (she wants no more; review R3-31: also with no queen, or no way to her: the goal ended
     * with the food kept, began again two ticks later because of the food, and the worker stood there for ever).
     */
    private void giveBack(ServerLevel level) {
        pile = colony.nurseFood().pickReturnSpot(level, ant.getRandom());
        if (!errand.setOff(pile, 1.0)) {
            colony.nurseFood().putDownWhereItStands(level, ant); // nowhere to put it
            ant.setCarriedSeed(ItemStack.EMPTY);
            done = true;
        } else {
            leg = Leg.BACK_TO_PILE;
        }
    }

    /** Third leg, only if the queen did not want the bread: back to a bread heap. */
    private void walkBack(ServerLevel level) {
        if (errand.within(pile, REACH)) {
            if (!colony.nurseFood().putBack(level, pile, ant.isCarryingRichBread(), ant.getCarriedSeed())) {
                pile = colony.nurseFood().pickReturnSpot(level, ant.getRandom());
                if (!errand.setOff(pile, 1.0)) {
                    colony.nurseFood().putDownWhereItStands(level, ant);
                    ant.setCarriedSeed(ItemStack.EMPTY);
                    done = true;
                }
                return;
            }
            ant.setCarriedSeed(ItemStack.EMPTY);
            ColonyManager.get(level).markChanged();
            done = true;
        } else if (!errand.walkOn(pile, 1.0)) {
            colony.nurseFood().putDownWhereItStands(level, ant);
            ant.setCarriedSeed(ItemStack.EMPTY);
            done = true;
        }
    }
}
