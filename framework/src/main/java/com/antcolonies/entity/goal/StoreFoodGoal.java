package com.antcolonies.entity.goal;

import java.util.EnumSet;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.FoodStore;
import com.antcolonies.colony.Population;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.nav.AntPathFinder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * An ant holding a seed (or any piece of its species' food, such as a termite's forage or a stick it picked up) carries
 * it to the food store and adds it to a heap on the floor there (a seed pile, a forage pile: the species profile's pile).
 */
public class StoreFoodGoal extends Goal {
    /** How close (sideways, in blocks) the ant must get before it puts the seed down. */
    private static final double REACH = 0.9;
    /** If the ant can't get there in a minute it drops the seed where it stands. */
    private static final int GIVE_UP_TICKS = 1200;

    private final AbstractAntEntity ant;
    /** The walk home to the store (after a few spots with no way to them, the ant drops the seed). */
    private final Errand<BlockPos> errand;
    @Nullable
    private Colony colony;
    @Nullable
    private BlockPos spot;
    private int ticks;
    private long retryAt;
    private long arrival = -1;
    private long chewing = -1;
    @Nullable private FoodStore.Offer collecting;
    @Nullable private FoodStore.Processing processing;
    private static final int CHEW_TICKS = 20;
    private static final int PREFER_YOUNG_TICKS = 60;

    public StoreFoodGoal(AbstractAntEntity ant) {
        this.ant = ant;
        this.errand = new Errand<>(ant);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        // A seed on its way to the mill is not stored (unless the trip is called off: then MillBreadGoal lets go of it).
        if (ant.getColonyId() == null || !(ant.level() instanceof ServerLevel level)) {
            return false;
        }
        boolean carrying = ant.isCarryingSeed();
        // An available major can walk to a waiting carrier. No nearby-entity scan or simultaneous arrival.
        if (!carrying && (!(ant instanceof Population.WorkerForms forms) || !forms.secondWorkerForm()
                || ant.hasFullMandibles() || ant.isOnColonyErrand())) return false;
        colony = ColonyManager.get(level).getColony(ant.getColonyId());
        if (colony != null && colony.version() == 1 && level.getGameTime() < retryAt) return false;
        processing = colony == null ? null : colony.food().processor();
        collecting = null;
        if (!carrying) {
            if (processing == null || !processing.processing() || !processing.processor(ant, true)) return false;
            collecting = colony.food().waiting(level);
            if (collecting == null) return false;
            spot = collecting.bed();
            return true;
        }
        if (resolveRejectedFirstPiece(level)) return false;
        if (phase6Return()) {
            var free = colony.food().phase6FoodTargets(level, false, ant);
            spot = free.isEmpty() ? null : free.getFirst();
        } else {
            spot = colony == null ? null : colony.food().pickFoodSpot(level, ant.getRandom());
        }
        if (spot == null) {
            if (waitForBed()) return false;
            dropSeed();
            return false;
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return colony != null && spot != null && (collecting != null ? !ant.hasFullMandibles() : ant.isCarryingSeed());
    }

    @Override
    public void start() {
        ticks = 0;
        errand.begin();
        arrival = chewing = -1;
        if (collecting == null) walkToSpot();
    }

    @Override
    public void stop() {
        errand.stop();
        endProcessing();
        collecting = null;
        processing = null;
        spot = null;
        colony = null;
    }

    @Override
    public void tick() {
        if (spot == null || colony == null || !(ant.level() instanceof ServerLevel level)) {
            return;
        }
        if (collecting != null) {
            collect(level);
            return;
        }
        if (!ant.isCarryingSeed()) return; // another worker received the piece earlier in this tick
        if (resolveRejectedFirstPiece(level)) {
            endProcessing();
            spot = null;
            return;
        }
        if (colony.version() == 1) colony.foodMap().checkReturn(level, ant);
        if (++ticks >= GIVE_UP_TICKS) {
            if (phase6Return() || processing != null && processing.processing()) {
                waitForBed();
                spot = null;
            } else dropSeed();
            return;
        }
        if (phase6Return() && (!colony.nest().phase6ReachableFloor(level).contains(spot)
                || errand.isIn(spot) && !colony.food().phase6CanReceive(level, spot, ant))) {
            walkToSpot();
            return;
        }
        if (phase6Return() ? errand.isIn(spot) : errand.within(spot, REACH)) {
            long chewedFor = 0;
            if (processing != null) {
                if (arrival < 0) {
                    arrival = level.getGameTime();
                    colony.food().arrived();
                }
                if (processing.processing() && !ready(level)) return;
                chewedFor = chewing < 0 ? 0 : level.getGameTime() - chewing;
                endProcessing();
            }
            var held = ant.getCarriedSeed();
            if (colony.food().depositCarried(level, spot, held, ant, chewedFor)) {
                colony.food().witnessedPhysicalDeposit(level, spot, ant, held);
                ant.setCarriedSeed(net.minecraft.world.item.ItemStack.EMPTY);
                colony.food().releaseStorePlace(ant.getUUID());
                ColonyManager.get(level).markChanged();
            } else {
                errand.notThere(spot); // that heap is full
                if (!phase6Return()) spot = colony.food().pickFoodSpot(level, ant.getRandom());
                walkToSpot();
            }
        } else {
            if (arrival >= 0) endProcessing();
            if (!errand.isWalking()) walkToSpot();
        }
    }

    private void collect(ServerLevel level) {
        var offer = colony.food().waiting(level);
        if (offer == null || !collecting.owner().equals(offer.owner()) || !spot.equals(offer.bed())
                || ++ticks > 200 || !processing.processor(ant, true)) {
            spot = null;
            return;
        }
        if (errand.within(spot, REACH) && colony.food().receive(level, ant, offer)) {
            collecting = null;
            ticks = 0;
            ColonyManager.get(level).markChanged();
        } else if (!errand.isWalking() && !errand.setOff(spot, 1.0)) {
            waitForBed();
            spot = null;
        }
    }

    /** The fragment stays in the jaws through the whole motion. A stopped goal loses time, never its cargo. */
    private boolean ready(ServerLevel level) {
        long now = level.getGameTime();
        errand.stop();
        ant.getLookControl().setLookAt(spot.getX() + 0.5, spot.getY() + 0.15, spot.getZ() + 0.5);
        if (chewing < 0) {
            if (!colony.food().foodSpots(level, ant.getRandom()).contains(spot)) {
                errand.notThere(spot);
                endProcessing();
                spot = colony.food().pickFoodSpot(level, ant.getRandom());
                walkToSpot();
                return false;
            }
            if (!processing.processor(ant, now - arrival < PREFER_YOUNG_TICKS)) {
                colony.food().offer(ant, spot);
                return false;
            }
            colony.food().withdrawOffer(ant.getUUID());
            chewing = now;
            ant.setActivity(AbstractAntEntity.ACTIVITY_ALLOGROOM);
        }
        if (now - chewing >= CHEW_TICKS) return true;
        if ((now - chewing) % 10 == 0) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ant.getCarriedSeed()), ant.getX(), ant.getY() + 0.1,
                    ant.getZ(), 2, 0.05, 0.03, 0.05, 0.02);
            level.playSound(null, ant.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.15F, 1.8F);
        }
        return false;
    }

    private void endProcessing() {
        if (arrival >= 0 && colony != null) colony.food().withdrawOffer(ant.getUUID());
        if (chewing >= 0) ant.setActivity(AbstractAntEntity.ACTIVITY_NONE);
        arrival = chewing = -1;
    }

    /**
     * Sets off to the spot in the food store; with no way there, to the nearest other spot there is a way to. Drops the
     * seed with none left. (The spot itself is picked at random round the store, not the nearest: seed heaps grow to a
     * whole block, and heaps filling from the door inward would stand in the way.)
     */
    private void walkToSpot() {
        if (phase6Return() && ant.level() instanceof ServerLevel level) {
            // One real navigation search chooses an available corner via actual side passages, not via the queen.
            // If none can be reached, keep the older nursery-first compromise without enforcing a bed limit.
            boolean major = ant instanceof Population.WorkerForms forms && forms.secondWorkerForm();
            if (major && errand.setOff(colony.food().phase6FoodTargets(level, true, ant), 1.0,
                    AntPathFinder.StepCosts.forbid(colony.nest().phase6RouteExclusions(level, true)))
                    || errand.setOff(colony.food().phase6FoodTargets(level, false, ant), 1.0,
                    AntPathFinder.StepCosts.forbid(colony.nest().phase6RouteExclusions(level, false)))) {
                spot = ant.getNavigator().getGoal();
            } else {
                errand.stop();
                waitForBed();
                spot = null;
            }
            return;
        }
        spot = errand.setOffToNearest(spot, () -> colony.food().foodSpots(ant.level(), ant.getRandom()), 1.0);
        if (spot == null && !waitForBed()) dropSeed();
    }

    private boolean phase6Return() {
        return colony != null && colony.nest().phase6Cathedral() && (processing == null || !processing.processing());
    }

    // A busy trial bed cannot accept a handoff. Keep the load, freeing movement for danger or shelter.
    private boolean waitForBed() {
        if (colony == null || colony.version() != 1) return false;
        retryAt = ant.level().getGameTime() + 40;
        return true;
    }

    /** Retire a spent duplicate, or release unusable actual cargo only after a real entity took it. */
    private boolean resolveRejectedFirstPiece(ServerLevel level) {
        if (colony == null || !ant.isCarryingSeed()) return false;
        var held = ant.getCarriedSeed().copy();
        if (!colony.food().spentFirstFragment(level, held)) {
            if (!colony.food().rejectsHeldFirstPiece(level, ant, held)) return false;
            if (!level.isPositionEntityTicking(ant.blockPosition()) || level.getEntity(ant.getUUID()) != ant) return true;
            var loose = new net.minecraft.world.entity.item.ItemEntity(level, ant.getX(), ant.getY() + 0.1, ant.getZ(),
                    colony.food().forDrop(held).copy());
            loose.setDefaultPickUpDelay();
            if (!level.addFreshEntity(loose) || level.getEntity(loose.getUUID()) != loose || !loose.isAlive()) {
                retryAt = level.getGameTime() + 40; // e.g. a cancelled join; never lose the original cargo
                return true;
            }
            var stillHeld = ant.getCarriedSeed();
            if (!ant.isAlive() || level.getEntity(ant.getUUID()) != ant || ant.getColonyId() == null
                    || !ant.getColonyId().equals(colony.getId()) || stillHeld.getCount() != held.getCount()
                    || !net.minecraft.world.item.ItemStack.isSameItemSameComponents(held, stillHeld)) {
                loose.discard(); // a reentrant transfer retained custody elsewhere
                return true;
            }
            colony.food().seedDropped();
        }
        ant.setCarriedSeed(net.minecraft.world.item.ItemStack.EMPTY);
        colony.food().withdrawOffer(ant.getUUID());
        colony.food().releaseStorePlace(ant.getUUID());
        ColonyManager.get(level).markChanged();
        return true;
    }

    private void dropSeed() {
        if (ant.isCarryingSeed()) {
            com.antcolonies.ColonyFrameworkMod.LOGGER.info("[seed] ant {} could not take its seed to the food store and dropped it at {} (after {} ticks, {} failed routes)",
                    ant.getId(), ant.blockPosition().toShortString(), ticks, errand.spotsWithNoWay());
            Colony mine = ant.getColonyId() != null && ant.level() instanceof ServerLevel level ? ColonyManager.get(level).getColony(ant.getColonyId()) : null;
            var seed = ant.getCarriedSeed();
            ant.spawnAtLocation(mine == null ? seed : mine.food().forDrop(seed));
            ant.setCarriedSeed(net.minecraft.world.item.ItemStack.EMPTY);
            if (mine != null) {
                mine.food().releaseStorePlace(ant.getUUID());
                mine.food().seedDropped();
            }
        }
    }
}
