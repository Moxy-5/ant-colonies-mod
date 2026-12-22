package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import com.antcolonies.animal.LifeNumbers;
import com.antcolonies.animal.Nearing;
import com.antcolonies.animal.RoomToBreed;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/**
 * Warthog births (step 3, {@code docs/plans/warthog-game.md}, "Step 3, births"; every number my pick, fun first,
 * inspired by the real warthog, whose sow drops her litter in her burrow and comes back to nurse it while it stays below,
 * whose boars roam to the sows, and whose young males leave to join bachelor groups while daughters stay):
 * <ul>
 * <li><b>The boar's visit</b> ({@link VisitGoal}): on an afternoon a grown boar trots over to the nearest sow ready to
 * breed ({@link #ready}) within {@link #VISIT_REACH} of another home (never his own mother); beside her both sniff and
 * she is bred. He grazes his way home after (the grazing goal walks a warthog home from beyond its range).</li>
 * <li><b>Who breeds</b> ({@link #breeder}): the family's leading sow, the one who sleeps in the chamber's doorway; a grown
 * daughter never leads while her mother lives in the family ({@link #underMother}).</li>
 * <li><b>The birth</b> ({@link #tick}, {@link #giveBirth}): she carries her life file's {@code hatch_days}, then gives
 * birth the next time she lies in the chamber (with no burrow: at home at night) to a litter of its {@code clutch}, cut to
 * the room left ({@link #room}); each piglet set lying at its place, knowing her.</li>
 * <li><b>The nursery</b> ({@link #nestling}, {@link #nursing}): the newborns stay below their first {@link #NEST_TICKS};
 * while there are some, the family comes home for the midday heat ({@link WarthogEntity#outTime}).</li>
 * <li><b>Sons leave</b> ({@link #leaveHome}): grown, a son joins the nearest home of boars only within
 * {@link #LEAVE_REACH} with fewer than {@link #BOARS_MOST} there; with none he stays with his family.</li>
 * </ul>
 * No new home is ever made, and each family stops at its life file's local limit, so births never carry the warthogs
 * near a player past a bounded number (the plan's balance check).
 */
final class WarthogBirths {
    private WarthogBirths() {
    }

    /** A boar visits a ready sow this near (blocks), from 14:00 (the midday's end) to his home time, once a day. */
    static final double VISIT_REACH = 160.0;
    static final long VISIT_FROM = WarthogEntity.MIDDAY_TO;
    /** He travels 16 blocks a leg at a trot until this near her (blocks), then walks to her side. */
    static final double VISIT_CLOSE = 10.0;
    /** No nearer to her for this long (ticks: a minute; a fence) he gives the visit up till tomorrow: he wades only 0.4 blocks a second, and she grazes on. */
    static final int VISIT_NO_NEARER = 1200;
    /** She is bred with him this near (blocks, at his size). */
    static final double MATE_NEAR = 2.5;
    /** A boar looks for a ready sow, and a grown son for a boar home, this often (ticks). */
    static final int LOOK_EVERY = 40, LEAVE_EVERY = 200;
    /** Newborns stay below this long (ticks: 2 game days). */
    static final int NEST_TICKS = 48000;
    /** A grown son joins a home of boars only this near (blocks), one of fewer than this many. */
    static final double LEAVE_REACH = 160.0;
    static final int BOARS_MOST = 3;

    // --- who breeds ---------------------------------------------------------------------------------------------------

    /** Whether it is a daughter (or son) of a grown female living in its family now. */
    static boolean underMother(WarthogEntity w) {
        if (w.motherId == null) {
            return false;
        }
        for (WarthogEntity o : w.family()) {
            if (o.isAlive() && o.grownUp() && w.motherId.equals(o.getUUID())) {
                return true;
            }
        }
        return false;
    }

    /** Whether she is the one of her family who breeds: a grown female, no daughter under her mother, her burrow's leader. */
    static boolean breeder(WarthogEntity w) {
        if (!w.grownUp() || w.life().isMale() || underMother(w)) {
            return false;
        }
        return w.burrow() == null || WarthogDen.leader(w) == w;
    }

    /**
     * Whether she is ready for a boar: the one who breeds, her life kit ready (its wait over, the season), carrying
     * nothing, and room for a litter round her ({@link #room}, the visiting boar not counted).
     */
    static boolean ready(WarthogEntity w, @Nullable WarthogEntity boar) {
        return w.isAlive() && w.carrying < 0 && breeder(w) && w.life().readyToBreed() && room(w, boar) >= w.life().numbers().clutchMin();
    }

    /**
     * How many more warthogs there is room for round her (her life file's local limit): every warthog within
     * {@link RoomToBreed#REACH} of her, herself and her family, each other sow carrying counted with her fewest litter.
     */
    static int room(WarthogEntity w, @Nullable WarthogEntity ignore) {
        if (!(w.level() instanceof ServerLevel level)) {
            return 0;
        }
        LifeNumbers n = w.life().numbers();
        Set<WarthogEntity> counted = new HashSet<>(w.family());
        counted.add(w);
        counted.addAll(level.getEntitiesOfClass(WarthogEntity.class, w.getBoundingBox().inflate(RoomToBreed.REACH),
                o -> o.isAlive() && !TestIsolation.inDifferentTests(o.blockPosition(), w.blockPosition())));
        int count = 0;
        for (WarthogEntity o : counted) {
            if (o.isAlive() && o != ignore) {
                count += 1 + (o != w && o.carrying >= 0 ? n.clutchMin() : 0);
            }
        }
        return n.localLimit() - count;
    }

    // --- carrying and the birth ---------------------------------------------------------------------------------------

    /** Its births' tick (server, every tick, on a line or inside too): a sow's carrying, the birth, a son's leaving. */
    static void tick(WarthogEntity w) {
        if (!(w.level() instanceof ServerLevel level)) {
            return;
        }
        if (w.carrying > 0) {
            w.carrying--;
        } else if (w.carrying == 0 && lyingIn(w)) {
            giveBirth(w, level);
        }
        if ((w.tickCount + w.getId()) % LEAVE_EVERY == 0 && w.free() && w.outTime() && !w.fleeing()) {
            leaveHome(w);
        }
    }

    /** Whether she lies in for the night now: in her chamber, at her place; with no whole burrow, or one another sow sleeps in, at home at night lying down; with no way home, where she lies. */
    static boolean lyingIn(WarthogEntity w) {
        WarthogBurrow.Site site = w.burrow();
        if (site != null && w.den.whole(w) && !w.den.sleepsOut && WarthogDen.sleepsIn(w)) {
            return w.den() == WarthogDen.INSIDE && w.den.line == null;
        }
        return w.free() && !w.outTime() && w.doing() == WarthogEntity.REST && w.home() != null
                && (w.den.sleepsOut || HomeGroup.flat(w.position(), w.home()) <= 3.0);
    }

    /**
     * Her litter is born: its life file's {@code clutch}, cut to the room left round her; each young (its age 0) of her
     * family and burrow, knowing her; in the chamber each set lying at its own place, below for its first
     * {@link #NEST_TICKS}; with no burrow, at her side.
     */
    static List<WarthogEntity> giveBirth(WarthogEntity sow, ServerLevel level) {
        sow.carrying = -1;
        LifeNumbers n = sow.life().numbers();
        int litter = n.clutchMin() + level.getRandom().nextInt(Math.max(1, n.clutchMax() - n.clutchMin() + 1));
        litter = Math.min(litter, Math.max(0, room(sow, null)));
        WarthogBurrow.Site site = sow.burrow();
        boolean inside = site != null && sow.den() == WarthogDen.INSIDE && sow.den.whole(sow);
        List<WarthogEntity> born = new ArrayList<>();
        for (int i = 0; i < litter; i++) {
            WarthogEntity p = com.antcolonies.savanna.registry.SavannaEntities.WARTHOG.get().create(level);
            if (p == null) {
                break;
            }
            float yaw = sow.getYRot() + (i - litter / 2.0F) * 40.0F;
            p.moveTo(sow.getX(), sow.getY(), sow.getZ(), yaw, 0.0F);
            p.setYBodyRot(yaw);
            p.setYHeadRot(yaw);
            p.life().setUp(true, level.getRandom());
            p.life().setAge(0);
            p.life().apply();
            p.fitHealth();
            p.setHealth(p.getMaxHealth());
            if (site != null) {
                p.setBurrow(site);
            } else if (sow.home() != null) {
                p.setHome(sow.home());
            }
            p.motherId = sow.getUUID();
            p.nestUntil = inside ? level.getGameTime() + NEST_TICKS : -1L;
            level.addFreshEntity(p);
            born.add(p);
        }
        if (inside) {
            for (WarthogEntity p : born) {
                p.refreshFamily();
                p.den.settle(p, site);
            }
            // the places go by their ids: an older one lying there may have a new place too (review R21-24)
            sow.refreshFamily();
            for (WarthogEntity o : sow.family()) {
                if (!born.contains(o) && site.equals(o.burrow()) && o.den() == WarthogDen.INSIDE && !o.den.onLine() && !o.den.hiding
                        && !o.den.placeOnLoad && WarthogDen.leader(o) != o) {
                    o.refreshFamily();
                    o.den.settle(o, site);
                }
            }
        }
        if (!born.isEmpty()) {
            SavannaMod.LOGGER.info("[warthog] a sow at {} gave birth to {} piglet{}{}", sow.blockPosition().toShortString(), born.size(),
                    born.size() == 1 ? "" : "s", inside ? " in her burrow" : "");
        }
        return born;
    }

    // --- the nursery --------------------------------------------------------------------------------------------------

    /** Whether it is a newborn still kept below (its first days in the burrow). */
    static boolean nestling(WarthogEntity w) {
        return w.nestUntil >= 0 && !w.grownUp() && w.level().getGameTime() < w.nestUntil;
    }

    /** Whether its burrow holds newborns kept below now (its family comes home for the midday heat); looked at once a second. */
    static boolean nursing(WarthogEntity w) {
        if (w.burrow() == null) {
            return false;
        }
        if (w.nurseryAt < 0 || w.tickCount - w.nurseryAt >= 20 || w.tickCount < w.nurseryAt) {
            w.nurseryAt = w.tickCount;
            boolean any = nestling(w);
            for (WarthogEntity o : w.family()) {
                if (!any && w.burrow().equals(o.burrow()) && nestling(o)) {
                    any = true;
                }
            }
            w.nursery = any;
        }
        return w.nursery;
    }

    // --- sons leaving -------------------------------------------------------------------------------------------------

    /** A grown son of a family (a grown male living with a grown female) moves to the nearest boar home with room; else stays. */
    static void leaveHome(WarthogEntity w) {
        if (!w.grownUp() || !w.life().isMale() || w.home() == null || !hasGrownFemale(w)) {
            return;
        }
        WarthogEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (WarthogEntity o : w.level().getEntitiesOfClass(WarthogEntity.class, w.getBoundingBox().inflate(LEAVE_REACH, 32.0, LEAVE_REACH),
                o -> o.isAlive() && o.grownUp() && o.life().isMale() && o.home() != null && !o.home().equals(w.home())
                        && !TestIsolation.inDifferentTests(o.blockPosition(), w.blockPosition()))) {
            double d = w.distanceToSqr(o);
            if (d < bestD && d <= LEAVE_REACH * LEAVE_REACH && !hasGrownFemale(o) && o.family().size() + 1 < BOARS_MOST) {
                bestD = d;
                best = o;
            }
        }
        if (best == null) {
            return;
        }
        BlockPos from = w.home();
        if (best.burrow() != null) {
            w.setBurrow(best.burrow());
        } else {
            w.setHome(best.home());
            w.burrow = null;
        }
        w.refreshFamily();
        SavannaMod.LOGGER.info("[warthog] a young boar left his family at {} for the boars at {} ({} blocks)", from.toShortString(),
                w.home().toShortString(), Math.round(Math.sqrt(bestD)));
    }

    /** Whether a grown female lives in its family (itself counted). */
    static boolean hasGrownFemale(WarthogEntity w) {
        if (w.grownUp() && !w.life().isMale()) {
            return true;
        }
        for (WarthogEntity o : w.family()) {
            if (o.grownUp() && !o.life().isMale()) {
                return true;
            }
        }
        return false;
    }

    // --- the boar's visit ---------------------------------------------------------------------------------------------

    /**
     * A grown boar's afternoon visit to the nearest ready sow of another home within {@link #VISIT_REACH} (never his
     * mother) standing in live land (where animals move: never one standing still out past it, whom he could only reach
     * by walking out of it himself and standing still there too, BUGS 646): 16 blocks a leg at a trot, the last
     * {@link #VISIT_CLOSE} at a walk to her side; within {@link #MATE_NEAR} both sniff and she is bred (carrying her life
     * file's {@code hatch_days}). One try a day: setting off is the day's visit, so one that stops short (she is no longer
     * ready, he runs, he finds no way to her, the day ends) is given up till tomorrow, never begun again at once (my pick).
     */
    static final class VisitGoal extends Goal {
        private final WarthogEntity w;
        @Nullable
        private WarthogEntity sow;
        private int checked;
        private final Nearing way = new Nearing();
        private boolean noWay;

        VisitGoal(WarthogEntity w) {
            this.w = w;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));     // never the jump: WarthogGoals.register
        }

        /** Whether it may be on a visit now: a grown boar, free and calm, in the afternoon. */
        private boolean mayGo() {
            return w.grownUp() && w.life().isMale() && w.free() && !w.fleeing() && w.foe == null && w.outTime()
                    && w.dayTime() >= VISIT_FROM;
        }

        @Override
        public boolean canUse() {
            if ((w.tickCount + w.getId()) % LOOK_EVERY != 0 || w.visitedDay == w.day() || !mayGo()) {
                return false;
            }
            sow = find();
            return sow != null;
        }

        /** The nearest ready sow of another home within reach, never his mother (null: none). */
        @Nullable
        private WarthogEntity find() {
            WarthogEntity best = null;
            double bestD = Double.MAX_VALUE;
            for (WarthogEntity o : w.level().getEntitiesOfClass(WarthogEntity.class, w.getBoundingBox().inflate(VISIT_REACH, 32.0, VISIT_REACH),
                    o -> o.isAlive() && o.grownUp() && !o.life().isMale() && o.home() != null && !o.home().equals(w.home())
                            && !o.getUUID().equals(w.motherId) && !TestIsolation.inDifferentTests(o.blockPosition(), w.blockPosition())
                            && w.level() instanceof ServerLevel level && level.isPositionEntityTicking(o.blockPosition()))) {
                double d = w.distanceToSqr(o);
                if (d < bestD && d <= VISIT_REACH * VISIT_REACH && ready(o, w)) {
                    bestD = d;
                    best = o;
                }
            }
            return best;
        }

        @Override
        public boolean canContinueToUse() {
            if (sow == null || noWay || !sow.isAlive() || !mayGo()) {
                return false;
            }
            if (w.tickCount - checked >= 20) {
                checked = w.tickCount;
                return ready(sow, w);
            }
            return true;
        }

        @Override
        public void start() {
            checked = w.tickCount;
            way.reset();
            noWay = false;
            w.visitedDay = w.day();                          // the day's one try
            if (sow != null) {
                SavannaMod.LOGGER.info("[warthog] a boar at {} sets off to visit a sow {} blocks off", w.blockPosition().toShortString(),
                        Math.round(w.distanceTo(sow)));
            }
        }

        @Override
        public void tick() {
            WarthogEntity s = sow;
            if (s == null) {
                return;
            }
            double off = HomeGroup.flat(s.position(), w.getX(), w.getZ());
            if (off <= MATE_NEAR * Math.max(1.0F, w.getScale())) {
                w.getNavigation().stop();
                if (!w.standStill()) {
                    return;
                }
                w.getLookControl().setLookAt(s, 30.0F, 30.0F);
                w.setDoing(WarthogEntity.SNIFF_GRUNT);
                if (s.free() && !s.down()) {
                    s.getLookControl().setLookAt(w, 30.0F, 30.0F);
                    s.setDoing(WarthogEntity.SNIFF_GRUNT);
                }
                s.life().bred();
                s.carrying = s.life().numbers().hatchTicks();
                SavannaMod.LOGGER.info("[warthog] a boar visited a sow at {}: she carries {} days", s.blockPosition().toShortString(),
                        s.carrying / LifeNumbers.DAY);
                sow = null;
                return;
            }
            if (!w.onFeet()) {
                return;
            }
            if (way.notFor(w, s.position()) > VISIT_NO_NEARER) {
                noWay = true;
                return;
            }
            if (off <= VISIT_CLOSE) {
                if (way.lookAgain(w, 20)) {                  // to her side, after her as she grazes on
                    w.getNavigation().moveTo(s, w.speedFor(WarthogEntity.WALK_PACE));
                }
                return;
            }
            if (way.lookAgain(w, w.getNavigation().isDone() ? 20 : 200)) {
                Vec3 to = LandRandomPos.getPosTowards(w, 16, 4, s.position());
                if (to == null) {
                    to = s.position();
                }
                w.getNavigation().moveTo(to.x, to.y, to.z, w.speedFor(WarthogEntity.TROT_PACE));
            }
        }

        @Override
        public void stop() {
            if (sow != null) {                               // stopped short: given up till tomorrow
                SavannaMod.LOGGER.info("[warthog] a boar at {} gave up his visit to a sow {} blocks off till tomorrow ({})",
                        w.blockPosition().toShortString(), Math.round(w.distanceTo(sow)), !sow.isAlive() ? "she is gone" : noWay ? "he found no way to her"
                                : !ready(sow, w) ? "she is not ready" : !w.outTime() ? "his day is over" : "he had to stop");
            }
            w.getNavigation().stop();
            sow = null;
        }
    }
}
