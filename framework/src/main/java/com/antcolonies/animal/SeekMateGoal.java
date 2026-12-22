package com.antcolonies.animal;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Finding a mate (the animal life kit, {@code docs/plans/animal-life-cycle.md}): an animal ready to breed
 * ({@link AnimalLife#readyToBreed}), with room for its kind to grow ({@link RoomToBreed}), goes to the nearest ready one
 * of its own kind it can mate with ({@link Sex#matesWith}) within its life file's mate reach, and the pair court side by
 * side for the file's courtship time (each animal's {@link HasLife#courting} hook plays its own part). Then both have
 * bred: {@link HasLife#mated} is called once on each and their wait before the next breeding starts. A kind whose life
 * file does not breed never starts it. An animal that waits for its mate ({@link HasLife#seeksMate} false) never runs
 * it; only one that takes a mate now ({@link HasLife#takesMate}) is picked. Both of the pair are marked as courting, so a
 * second suitor looks elsewhere.
 */
public class SeekMateGoal<T extends Mob & HasLife> extends Goal {
    /** How often a ready animal looks round for a mate (ticks). */
    private static final int LOOK_EVERY = 40;
    /** Give up a mate it has not reached in this long (ticks). */
    private static final int GIVE_UP = 1200;
    /** One given up on is left out this long (ticks: 5 minutes), so it tries the next (review R20-82). */
    private static final int LEAVE = 6000;

    private final T animal;
    private final double speed;
    @Nullable
    private Mob mate;
    private int courted;
    private int walked, planned;
    /** The mates it gave up on, and till when (its tick) each is left out. */
    private final Map<UUID, Integer> left = new HashMap<>();

    public SeekMateGoal(T animal, double speed) {
        this.animal = animal;
        this.speed = speed;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if ((animal.tickCount + animal.getId()) % LOOK_EVERY != 0 || !animal.seeksMate() || !animal.life().readyToBreed()) {
            return false;
        }
        if (!RoomToBreed.here(animal, animal.life().numbers().localLimit())) {
            return false;
        }
        mate = findMate();
        return mate != null;
    }

    @Override
    public boolean canContinueToUse() {
        return mate != null && mate.isAlive() && walked < GIVE_UP && animal.life().readyToBreed()
                && mate instanceof HasLife other && other.life().readyToBreed() && other.takesMate();
    }

    @Override
    public void start() {
        courted = 0;
        walked = 0;
        if (mate != null) {
            animal.life().setPartner(mate.getUUID());
            ((HasLife) mate).life().setPartner(animal.getUUID());
        }
    }

    @Override
    public void stop() {
        if (mate != null && walked >= GIVE_UP) {
            left.values().removeIf(until -> animal.tickCount >= until);
            left.put(mate.getUUID(), animal.tickCount + LEAVE);
        }
        if (mate instanceof HasLife other && animal.getUUID().equals(other.life().partner())) {
            other.life().setPartner(null);
        }
        animal.life().setPartner(null);
        mate = null;
        animal.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (mate == null) {
            return;
        }
        animal.getLookControl().setLookAt(mate, 30, 30);
        double touch = animal.courtingReach(mate, (animal.getBbWidth() + mate.getBbWidth()) * 0.5 + 0.5);
        if (animal.distanceTo(mate) > touch) {
            walked++;
            // A new route every second, or when the route has run out, but then at most twice a second (review R10-15:
            // with a mate it cannot reach, the route "runs out" at once and a full failed search was made every tick).
            if (walked % 20 == 0 || animal.getNavigation().isDone() && (walked == 1 || walked - planned >= 10)) {
                planned = walked;
                GoExactly.to(animal, mate.getX(), mate.getY(), mate.getZ(), speed);
            }
            if (animal.getNavigation().isDone()) {
                // in the mate's block and still not touching: the last bit straight in
                animal.getMoveControl().setWantedPosition(mate.getX(), mate.getY(), mate.getZ(), speed);
            }
            return;
        }
        if (courted == 0) {
            animal.getNavigation().stop();      // once: a species' courtship may move the pair about after
        }
        animal.courting(mate, courted);
        if (++courted >= animal.life().numbers().courtshipTicks()) {
            Mob partner = mate;
            HasLife other = (HasLife) partner;
            mate = null;
            if (!animal.life().readyToBreed() || !other.life().readyToBreed()) {
                return;                         // both were courting each other and the other's courtship ended it first
            }
            animal.life().bred();
            other.life().bred();
            animal.mated(partner);
            other.mated(animal);
        }
    }

    /** The nearest ready mate within reach that is not courting another, nor one it gave up on lately. */
    @Nullable
    private Mob findMate() {
        LifeNumbers numbers = animal.life().numbers();
        Sex sex = animal.life().sex();
        List<Mob> near = animal.level().getEntitiesOfClass(Mob.class, animal.getBoundingBox().inflate(numbers.mateReach()),
                m -> m != animal && m.getType() == animal.getType() && m instanceof HasLife other
                        && animal.tickCount >= left.getOrDefault(m.getUUID(), Integer.MIN_VALUE)
                        && other.life().readyToBreed() && other.takesMate() && sex.matesWith(other.life().sex())
                        && (other.life().partner() == null || other.life().partner().equals(animal.getUUID())));
        Mob best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Mob m : near) {
            double d = animal.distanceToSqr(m);
            if (d < bestDistance) {
                bestDistance = d;
                best = m;
            }
        }
        return best;
    }
}
