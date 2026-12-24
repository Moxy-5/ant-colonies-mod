package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.animal.PlayersOwn;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaSounds;
import com.antcolonies.savanna.watch.WildTally;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A clan's hunt of one impala ({@code docs/plans/spotted-hyena.md}; every number my pick): real hyenas run their prey till it
 * tires, and so do these. With no carcass to smell and three grown ones together they make for the nearest impala in sight, by
 * night when a part of the clan would eat, by day too when it is truly hungry; a hungry clan of two, or one alone, tries it as
 * well, with worse odds. From {@link #FLUSH} blocks they run, and the herd bursts. (Prey out of sight: {@link SpottedHyenaSearch}.)
 * <ul>
 * <li><b>The chase.</b> An impala gallops faster than they do, but it tires ({@link #spent}): each impala has its own staying
 * power, so some are run down and some are not. After {@link #CHASE_TICKS} they give up.</li>
 * <li><b>The running bite.</b> The one nearest to its prey's right hind leg draws level with it, just where the clip
 * {@code run_bite} was made for (she bites to her left), and only then bites. A few bites bring the impala down.</li>
 * <li><b>Standing prey</b> (cornered, or worn to a stop) is bitten with the plain bite.</li>
 * </ul>
 * The impala dies its own death and its body stays: their meal, by the way they already eat. One hunt is shared by all who
 * run in it, and none of it is saved: after a load they are simply hungry again.
 */
final class SpottedHyenaHunt {
    /** They look for prey this far off (blocks), start running from here, and have lost it past this. */
    static final double SIGHT = 40.0, FLUSH = 18.0, LOST = 44.0;
    /** How long they may take to come up to the herd, and to run after it (ticks). */
    static final int NEAR_TICKS = 1200, CHASE_TICKS = 800;
    /** The clan's rest after a hunt, whichever way it went (ticks: 3 minutes); after a kill whoever got little of it is still hungry. */
    static final int TRY_AGAIN = 3600;
    /** Their run (blocks a second), and a little more to draw level; their sprint clip's paws keep to the ground up to about 6.3. */
    static final double CHASE_PACE = 6.2, LEVEL_PACE = 6.7;
    /** An impala tires from the first to the second of these (ticks of the chase), down to its own share of its gallop between these; each bite takes this off. */
    static final int TIRES_FROM = 40, TIRES_TO = 200;
    static final double WEAKEST = 0.58, TOUGHEST = 0.74, BITE_TIRES = 0.08;
    /** Fewer than three wear it down less: this much more of its gallop is left to it for each one short. */
    static final double ONE_SHORT = 0.06;
    /** Where she runs as she bites, from her prey's middle at size 1 (the clip's own: 29.5 px behind it, 10.7 px to its right). */
    static final double BEHIND = 29.5 / 16.0, RIGHT = 10.7 / 16.0;
    /** Near enough to that place to bite (blocks along, blocks across, degrees), and the slowest prey that is still running (blocks a second). */
    private static final double NEAR_ALONG = 0.55, NEAR_ACROSS = 0.45, STILL_RUNS = 2.2;
    private static final float NEAR_TURN = 25.0F;
    /** The running bite: her teeth close this many ticks after it starts, and it is over after this many; the next bite, any one's, comes this much later. */
    static final int TEETH = 10, BITE_TICKS = 26, NEXT_BITE = 30;
    /** What a bite takes (health: two and a half hearts; an impala has six or seven). */
    static final float HURT = 5.0F;

    final List<SpottedHyenaEntity> pack = new ArrayList<>();
    final ImpalaEntity prey;
    private final long begun;
    private long flushed = -1, last = -1, bittenAt = Long.MIN_VALUE / 2;
    /** Whose turn it is at the hind leg, and the game time her running bite began (-1: none now). */
    @Nullable
    private SpottedHyenaEntity biter;
    private long biteFrom = -1;
    private int bites, most;
    private boolean over;
    /** The way its prey runs, eased (a unit step), and how fast (blocks a second). */
    private Vec3 way = Vec3.ZERO;
    private double speed;

    private SpottedHyenaHunt(ImpalaEntity prey) {
        this.prey = prey;
        begun = prey.level().getGameTime();
    }

    // --- who hunts, and whom ------------------------------------------------------------------------------------------

    /** Whether this one may run in a hunt at all. */
    private static boolean may(SpottedHyenaEntity h) {
        return h.free() && !h.isCub() && !h.frightened() && h.rival == null && h.foe == null && h.tug == null && h.food == null
                && !h.isInWater();
    }

    /** The hunt this one joins (a clan mate's) or begins, or null. */
    @Nullable
    private static SpottedHyenaHunt of(SpottedHyenaEntity h) {
        if (!may(h)) {
            return null;
        }
        for (SpottedHyenaEntity o : h.clan()) {
            if (o.hunt != null && !o.hunt.over && h.distanceToSqr(o.hunt.prey) < LOST * LOST) {
                return o.hunt;
            }
        }
        Hunger.Mood from = h.restTime() ? Hunger.Mood.HUNGRY : Hunger.Mood.PECKISH;
        if (h.mood().compareTo(from) < 0 || h.level().getGameTime() < h.huntAfter || !h.clanIs(from) || !enough(h)) {
            return null;
        }
        ImpalaEntity at = null;
        for (ImpalaEntity i : h.level().getEntitiesOfClass(ImpalaEntity.class, h.getBoundingBox().inflate(SIGHT, 12.0, SIGHT))) {
            // (the nearest is the one at the herd's edge; the box's corners reach past their sight, and past where a hunt is lost)
            if (h.distanceToSqr(i) < SIGHT * SIGHT && (at == null || h.distanceToSqr(i) < h.distanceToSqr(at)) && mayTake(i) && !LiveLand.tooNear(i)) {
                at = i;
            }
        }
        if (at == null || SpottedHyenaGoals.FeedGoal.carcass(h) != null) {
            return null;                                     // (meat that lies there comes first)
        }
        SavannaMod.LOGGER.info("[hyena] {} leads a hunt from {}: an impala {} blocks off", h.getId(), h.blockPosition().toShortString(), Math.round(h.distanceTo(at)));
        WildTally.note(h, "hunt begun");
        return new SpottedHyenaHunt(at);
    }

    /** Whether they are enough to try: three together; a hungry clan that has fewer, all of it; a starving one, whoever is there. */
    private static boolean enough(SpottedHyenaEntity h) {
        int n = h.strength();
        return n >= SpottedHyenaEntity.BOLD_CLAN || h.mood() == Hunger.Mood.STARVING
                || h.mood() == Hunger.Mood.HUNGRY && n >= h.grownInClan();
    }

    /** Whether they may take this impala: alive and grown, no player's own, on dry ground, in nobody's jaws. */
    static boolean mayTake(ImpalaEntity i) {
        return i.isAlive() && i.grownUp() && !i.caught() && !i.isInWater() && !PlayersOwn.is(i);
    }

    // --- the hunt as a whole ------------------------------------------------------------------------------------------

    /** Once a tick, by whichever of them thinks first. */
    private void tick() {
        long now = prey.level().getGameTime();
        if (over || now == last) {
            return;
        }
        last = now;
        pack.removeIf(h -> !h.isAlive() || h.isRemoved() || h.hunt != this);
        if (pack.isEmpty() || prey.isRemoved() || !prey.isAlive()) {
            end(!prey.isAlive() && bites > 0, prey.isAlive() ? "its prey is gone" : "its prey is dead");
            return;
        }
        most = Math.max(most, pack.size());
        SpottedHyenaEntity nearest = nearestTo(prey.position());
        double off = nearest.distanceTo(prey);
        if (off > LOST || prey.isInWater()) {
            end(false, prey.isInWater() ? "its prey is in water" : "its prey is off");
            return;
        }
        double dx = prey.getX() - prey.xo, dz = prey.getZ() - prey.zo, step = Math.sqrt(dx * dx + dz * dz);
        speed += (step * 20.0 - speed) * 0.4;
        double yaw = Math.toRadians(prey.yBodyRot);
        Vec3 to = step > 0.05 ? new Vec3(dx / step, 0.0, dz / step) : new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        Vec3 eased = way.add(to.subtract(way).scale(0.35));
        way = eased.lengthSqr() < 1.0E-3 ? to : eased.normalize();
        if (flushed < 0) {
            if (off < FLUSH || prey.fleeing() && off < FLUSH * 1.5) {
                flushed = now;
                prey.flee(nearest, null);
                nearest.playSound(SavannaSounds.HYENA_LAUGH.get(), 2.0F, nearest.getVoicePitch());
            } else if (now - begun > NEAR_TICKS) {
                end(false, "no way to the herd");
            }
            return;
        }
        long run = now - flushed;
        if (run > CHASE_TICKS && biteFrom < 0) {
            end(false, "it ran them out, " + bites + " bites");
            return;
        }
        if (run % 10 == 0 && biteFrom < 0 && LiveLand.leaving(nearest, LiveLand.BREAK_OFF)) {
            end(false, "the edge of the running land");
            return;
        }
        prey.tire(1.0 - (1.0 - spent()) * Mth.clamp((run - TIRES_FROM) / (double) (TIRES_TO - TIRES_FROM), 0.0, 1.0) - BITE_TIRES * bites);
        if (biteFrom >= 0) {
            bite(now);
            return;                                          // (the one that bites keeps her place)
        }
        // the one nearest to the hind leg goes for it; another takes over only when clearly nearer
        Vec3 leg = leg(1.0);
        SpottedHyenaEntity best = nearestTo(leg);
        if (biter == null || !pack.contains(biter) || best.position().distanceTo(leg) < biter.position().distanceTo(leg) - 1.0) {
            biter = best;
        }
        prey.fright = biter;
        if (!prey.fleeing()) {
            prey.flee(biter, null);                          // (it had stopped with its herd again: they are still coming)
        }
    }

    /** The share of its gallop this impala is worn down to: its own, always the same one's, and more of it before fewer than three. */
    private double spent() {
        return Mth.lerp(Math.floorMod(prey.getUUID().hashCode(), 1000) / 999.0, WEAKEST, TOUGHEST)
                + ONE_SHORT * Math.max(0, SpottedHyenaEntity.BOLD_CLAN - most);
    }

    private SpottedHyenaEntity nearestTo(Vec3 at) {
        SpottedHyenaEntity best = pack.get(0);
        for (SpottedHyenaEntity h : pack) {
            if (h.distanceToSqr(at) < best.distanceToSqr(at)) {
                best = h;
            }
        }
        return best;
    }

    /** Where a hyena of this size runs to bite its hind leg: behind it and to its right. */
    private Vec3 leg(double size) {
        return prey.position().add(way.scale(-BEHIND * size)).add(-way.z * RIGHT * size, 0.0, way.x * RIGHT * size);
    }

    /** Her running bite goes on: the teeth close at their tick, if the leg is still there. */
    private void bite(long now) {
        long t = now - biteFrom;
        if (biter == null || !pack.contains(biter) || biter.doing() != SpottedHyenaEntity.RUN_BITE) {
            biteFrom = -1;                                   // (she was hurt, or has left)
        } else if (t == TEETH) {
            wound(biter, 3.0);
        } else if (t >= BITE_TICKS) {
            biteFrom = -1;
            biter.setDoing(SpottedHyenaEntity.CALM);
        }
    }

    /** Teeth in it, if it is still within reach: hurt, never knocked off its feet or its way; the last bite leaves a body. */
    private void wound(SpottedHyenaEntity h, double reach) {
        bittenAt = h.level().getGameTime();
        if (!prey.isAlive() || h.distanceTo(prey) > reach) {
            return;
        }
        Vec3 going = prey.getDeltaMovement();
        if (prey.getHealth() <= HURT) {
            prey.preyOf();
        }
        if (prey.hurt(h.damageSources().mobAttack(h), HURT)) {
            bites++;
        }
        prey.setDeltaMovement(going);
    }

    /** Over for all of them: the clan's next hunt waits. */
    private void end(boolean killed, String why) {
        over = true;
        SavannaMod.LOGGER.info("[hyena] a hunt of {} ends: {} ({})", pack.size(), killed ? "an impala down" : "it got away", why);
        long wait = prey.level().getGameTime() + TRY_AGAIN;
        for (SpottedHyenaEntity h : List.copyOf(pack)) {
            WildTally.note(h, killed ? "hunt: a kill" : "hunt: it got away");
            h.huntAfter = Math.max(h.huntAfter, wait);
            for (SpottedHyenaEntity o : h.clan()) {
                o.huntAfter = Math.max(o.huntAfter, wait);
            }
        }
    }

    // --- one of them in it --------------------------------------------------------------------------------------------

    /** Its part in the hunt: up to the herd at a lope, then at the run, to the leg if it is its turn, else on its prey's heels. */
    static final class HuntGoal extends SpottedHyenaGoals.HyenaGoal {
        private static final int LOOK_EVERY = 60;

        HuntGoal(SpottedHyenaEntity h) {
            super(h);
        }

        @Override
        public boolean canUse() {
            if ((h.tickCount + h.getId()) % (h.clan().stream().anyMatch(o -> o.hunt != null) ? 10 : LOOK_EVERY) != 0) {
                return false;
            }
            h.hunt = of(h);
            return h.hunt != null;
        }

        @Override
        public boolean canContinueToUse() {
            return h.hunt != null && !h.hunt.over && may(h);
        }

        @Override
        public void start() {
            h.hunt.pack.add(h);
        }

        @Override
        public void stop() {
            super.stop();
            if (h.doing() == SpottedHyenaEntity.RUN_BITE) {
                h.setDoing(SpottedHyenaEntity.CALM);
            }
            if (h.hunt != null) {
                h.hunt.pack.remove(h);
                h.hunt = null;
            }
        }

        @Override
        public void tick() {
            SpottedHyenaHunt hunt = h.hunt;
            if (hunt == null) {
                return;
            }
            hunt.tick();
            if (hunt.over) {
                return;
            }
            ImpalaEntity prey = hunt.prey;
            if (h.doing() == SpottedHyenaEntity.RUN_BITE) {
                keepLevel(hunt, hunt.leg(h.getScale()));
                return;
            }
            if (busy(SpottedHyenaEntity.BITE)) {
                h.getNavigation().stop();
                face(prey.getX(), prey.getZ());
                if (h.clipTick() == SpottedHyenaEntity.SNAP_AT) {
                    hunt.wound(h, 2.6);
                }
                return;
            }
            if (busy(SpottedHyenaEntity.HURT) || !h.onFeet()) {
                return;
            }
            if (hunt.flushed < 0) {
                follow(prey.position(), SpottedHyenaEntity.LOPE_PACE, 10);
                return;
            }
            long now = h.level().getGameTime();
            boolean bite = hunt.biteFrom < 0 && now - hunt.bittenAt >= NEXT_BITE;
            if (hunt.speed < STILL_RUNS && h.distanceTo(prey) < 5.0F) {
                // it stands, or can hardly run: from where she is
                if (!reaches(prey, 0.7)) {
                    follow(prey.position(), SpottedHyenaEntity.TROT_PACE, 5);
                } else {
                    h.getNavigation().stop();
                    if (face(prey.getX(), prey.getZ()) && bite) {
                        hunt.bittenAt = now;
                        h.setDoing(SpottedHyenaEntity.BITE);
                    }
                }
                return;
            }
            if (hunt.biter == h) {
                Vec3 leg = hunt.leg(h.getScale());
                if (h.position().distanceTo(leg) > 6.0) {
                    follow(prey.position().add(hunt.way.scale(3.0)), CHASE_PACE, 5);
                } else if (keepLevel(hunt, leg) && bite && hunt.speed >= STILL_RUNS) {
                    hunt.biteFrom = now;
                    h.setDoing(SpottedHyenaEntity.RUN_BITE);
                }
                return;
            }
            // the others on its heels, to its left and its right by turns, each a little farther back
            int rank = Math.max(0, hunt.pack.indexOf(h));
            double side = rank % 2 == 0 ? 1.7 : -1.7;
            Vec3 at = prey.position().add(hunt.way.scale(-3.4 - 1.1 * rank)).add(-hunt.way.z * side, 0.0, hunt.way.x * side);
            if (h.position().distanceTo(at) > 6.0) {
                follow(at.add(hunt.way.scale(3.0)), CHASE_PACE, 5);
            } else {
                run(hunt, at, CHASE_PACE);
            }
        }

        /** A route to a place that moves, worked out again every few ticks. */
        private void follow(Vec3 to, double pace, int every) {
            if (h.getNavigation().isDone() || h.tickCount % every == 0) {
                go(to, own(pace));
            }
        }

        /** Straight on beside its prey, faster while behind its place and slower while past it. */
        private void run(SpottedHyenaHunt hunt, Vec3 at, double most) {
            h.getNavigation().stop();
            Vec3 off = at.subtract(h.position());
            double along = off.x * hunt.way.x + off.z * hunt.way.z;
            Vec3 aim = at.add(hunt.way.scale(2.5));
            h.getMoveControl().setWantedPosition(aim.x, hunt.prey.getY(), aim.z, h.speedFor(own(Mth.clamp(hunt.speed + 2.0 * along, 1.5, most))));
        }

        /** Runs to the leg and with it; true while she is level with it and turned its way. */
        private boolean keepLevel(SpottedHyenaHunt hunt, Vec3 leg) {
            run(hunt, leg, LEVEL_PACE);
            Vec3 off = leg.subtract(h.position());
            double along = off.x * hunt.way.x + off.z * hunt.way.z, across = -off.x * hunt.way.z + off.z * hunt.way.x;
            float heading = (float) (Mth.atan2(hunt.way.z, hunt.way.x) * Mth.RAD_TO_DEG) - 90.0F;
            return Math.abs(along) < NEAR_ALONG && Math.abs(across) < NEAR_ACROSS && Math.abs(Mth.wrapDegrees(heading - h.yBodyRot)) < NEAR_TURN;
        }
    }
}
