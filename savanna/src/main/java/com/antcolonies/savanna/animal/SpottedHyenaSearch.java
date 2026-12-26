package com.antcolonies.savanna.animal;

import java.util.HashMap;
import java.util.Map;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.watch.WildTally;

import net.minecraft.core.BlockPos;

/**
 * A hungry clan goes out to prey it cannot see yet ({@code docs/plans/real-hunger.md}): its leader, hungry herself or not,
 * leads the way to the nearest impala within {@link PreySearch#FAR} at a lope, by day too, and the rest get up and keep up with
 * her ({@link SpottedHyenaGoals.FollowGoal}). She slows to a walk while one is behind. Whoever smells a carcass, sees the prey
 * or meets a lion on the way ends it for all: their meal, their hunt and their stand come first. It is the clan's hunger that
 * counts ({@link SpottedHyenaEntity#clanIs}), and only the leader looks, so a clan looks once in ten seconds at most.
 * <p>
 * Nothing of it is saved: after a load, or when she dies, whoever leads looks again. Every number my pick.
 */
final class SpottedHyenaSearch extends SpottedHyenaGoals.HyenaGoal {
    /** This near their prey they stand and gather, till the hunt begins (blocks; inside the hunt's sight, outside its rush), this long at most (ticks). */
    private static final double NEAR = 24.0;
    private static final int GATHER = 300;
    /** One of them this far behind her, and she walks (blocks). */
    private static final double BEHIND = 14.0;
    /** The longest they are on their way to one prey (ticks). */
    private static final int OUT_MOST = 4800;
    /** A herd they cannot get at is left out this long, all of it: every impala within so many blocks of the one they went for (ticks, blocks). */
    private static final int LEFT_FOR = 2400;
    private static final double HERD = 32.0;

    private final PreySearch<ImpalaEntity> search;
    private final Map<BlockPos, Integer> left = new HashMap<>();
    private int since, gathered;

    SpottedHyenaSearch(SpottedHyenaEntity h) {
        super(h);
        search = new PreySearch<>(h, ImpalaEntity.class, i -> SpottedHyenaHunt.mayTake(i) && !leftOut(i));
    }

    /** Whether she would lead them out, or on: hungry enough as a clan, rested from the last hunt, and nothing else in hand. */
    private boolean may() {
        if (!h.free() || h.isCub() || h.leader() != h || h.level().getGameTime() < h.huntAfter || busyWithMore(h) || h.frightened()) {
            return false;
        }
        for (SpottedHyenaEntity o : h.clan()) {
            if (o.isAlive() && busyWithMore(o)) {
                return false;
            }
        }
        return h.clanIs(Hunger.Mood.HUNGRY);
    }

    private static boolean busyWithMore(SpottedHyenaEntity e) {
        return e.food != null || e.hunt != null || e.tug != null || e.rival != null || e.foe != null;
    }

    @Override
    public boolean canUse() {
        return (h.tickCount + h.getId()) % 20 == 0 && may() && search.look();
    }

    @Override
    public boolean canContinueToUse() {
        return search.prey() != null && may();
    }

    @Override
    public void start() {
        since = h.tickCount;
        gathered = 0;
        h.out = true;
        h.outPace = SpottedHyenaEntity.LOPE_PACE;
        SavannaMod.LOGGER.info("[hyena] {} leads {} out from {}: an impala {} blocks off", h.getId(), h.clan().size(), h.blockPosition().toShortString(),
                Math.round(h.distanceTo(search.prey())));
        WildTally.note(h, "sets out for prey");
    }

    @Override
    public void stop() {
        super.stop();
        h.out = false;
        search.drop();
    }

    @Override
    public void tick() {
        ImpalaEntity prey = search.prey();
        if (prey == null || !h.onFeet()) {
            return;
        }
        if (h.tickCount % 20 == 0) {
            h.outPace = h.clan().stream().anyMatch(o -> o.isAlive() && o.free() && h.distanceToSqr(o) > BEHIND * BEHIND)
                    ? SpottedHyenaEntity.WALK_PACE : SpottedHyenaEntity.LOPE_PACE;
        }
        if (search.walk(h.speedFor(own(h.outPace)), NEAR)) {
            face(prey.getX(), prey.getZ());
            if (++gathered > GATHER) {
                leave(prey, "no hunt came of it");
            }
        } else if (search.prey() == null) {
            if (SpottedHyenaHunt.mayTake(prey)) {
                leave(prey, "no way to it");
            }
        } else if (h.tickCount - since > OUT_MOST) {
            leave(prey, "too long on the way");
        }
    }

    private void leave(ImpalaEntity prey, String why) {
        SavannaMod.LOGGER.info("[hyena] {} leaves a herd at {} be: {}", h.getId(), prey.blockPosition().toShortString(), why);
        left.values().removeIf(t -> h.tickCount >= t);
        left.put(prey.blockPosition(), h.tickCount + LEFT_FOR);
        search.drop();
    }

    private boolean leftOut(ImpalaEntity i) {
        for (Map.Entry<BlockPos, Integer> e : left.entrySet()) {
            if (h.tickCount < e.getValue() && HomeGroup.flat(i.position(), e.getKey()) < HERD) {
                return true;
            }
        }
        return false;
    }
}
