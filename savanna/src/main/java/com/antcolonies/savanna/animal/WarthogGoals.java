package com.antcolonies.savanna.animal;

import com.antcolonies.animal.Nearing;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.body.Duets;

import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.savanna.block.SavannaMudBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The warthog's day (2026-12-03, {@code docs/plans/warthog-game.md}; every number my pick, fun first, inspired by the real
 * warthog): it watches (every few ticks, {@link #look}), runs tail up with its family, turns its tusks on a player who
 * hurts it or a piglet, and by day grazes on its knees, wallows or lies in the shade at midday and drinks; its young keep
 * to their mother and do what she does. Highest first: swimming, the flight, the tusks, watching, the night, the young
 * with their mother, midday, a boar's afternoon visit to a sow ({@link WarthogBirths}), drinking, grazing.
 */
final class WarthogGoals {
    private WarthogGoals() {
    }

    /** How far from its home it grazes before it walks back (blocks), and how far it looks for mud, water and shade. */
    static final double HOME_RANGE = 40.0;
    static final int MUD_REACH = 40, WATER_REACH = 40, SHADE_REACH = 24;
    /** A flight ends this far from what it ran from (blocks), each leg about this far. */
    static final double FLEE_FROM = 24.0;
    static final int LEG = 14;
    /** Its watch is looked at this often (ticks). */
    static final int LOOK_EVERY = 4;
    /** Flies within this many blocks make it flick its ears, every this many ticks while they stay. */
    static final double FLIES_NEAR = 4.0;
    static final int FLICK_EVERY = 60;
    /** A wallow lasts this long rolling (ticks: 6 s, and up to 6 more), a drink this long (5 s, and up to 3 more). */
    static final int WALLOW_TICKS = 120, WALLOW_MORE = 120, DRINK_TICKS = 100, DRINK_MORE = 60;
    /**
     * Running for its burrow it gives up when it has come no nearer for this long (ticks), and runs for it again only after
     * so long (a fence or a wall between: it would run at it for good); walking home for the night it gives up after this
     * long and lies down where it is, looking for a way this often.
     */
    static final int RUN_NO_NEARER = 100, NO_WAY_FOR = 1200, WALK_NO_NEARER = 300, LOOK_FOR_WAY = 20;
    /**
     * A grown one's route ends up to 1.7 blocks past its spot's edge (Minecraft aims so wide an animal at the corner between
     * blocks): from this near it walks straight onto the spot's middle, for at most this many of a goal's ticks (5 s).
     */
    static final double STRAIGHT_FROM = 2.5;
    static final int STRAIGHT_MOST = 50;
    /** Rolling in mud, a step more mud on it this often (ticks), up to a whole coat. */
    static final int MUD_EVERY = 20;

    /**
     * Its goals. None of them takes the jump ({@code Flag.JUMP}): Minecraft's swim goal ({@link FloatGoal}, the jump only)
     * runs beside whatever it is doing in water over 0.4 deep, as with Minecraft's own animals. (Each of them taking the
     * jump too froze a warthog in such water: the swim goal stopped its goal and its route every time it bobbed up, and
     * the goal began again a moment later, BUGS 646.)
     */
    static void register(WarthogEntity w, GoalSelector goals) {
        goals.addGoal(0, new FloatGoal(w));
        goals.addGoal(1, new FleeGoal(w));
        goals.addGoal(1, new LureGoal(w));
        goals.addGoal(2, new TusksGoal(w));
        goals.addGoal(3, new WatchGoal(w));
        goals.addGoal(4, new NightGoal(w));
        goals.addGoal(5, new KeepToMotherGoal(w));
        goals.addGoal(6, new MiddayGoal(w));
        goals.addGoal(6, new WarthogBirths.VisitGoal(w));
        goals.addGoal(7, new DrinkGoal(w));
        goals.addGoal(8, new GrazeGoal(w));
    }

    /** Whether it acts on its own (grown, or a young one with no mother left or cut off from her): the day's goals are its own. */
    static boolean onItsOwn(WarthogEntity w) {
        return w.grownUp() || w.keeping.aside(w) || w.mother() == null;
    }

    /**
     * Its watch (the server, every {@link #LOOK_EVERY} ticks): the danger nearest for its reach that it notices
     * ({@link WarthogEntity#noticeReach}) is what it is wary of; any danger inside its flight reach sends its family
     * running. Its ears flick at flies near it and at rain starting on it.
     */
    static void look(WarthogEntity w) {
        boolean rained = w.isInWaterOrRain() && !w.isInWater();
        if (rained && !w.wasRainedOn && w.doing() == WarthogEntity.CALM && !w.walking()) {
            w.setDoing(WarthogEntity.EAR_FLICK);
        }
        w.wasRainedOn = rained;
        if ((w.tickCount + w.getId()) % LOOK_EVERY != 0) {
            return;
        }
        Entity nearest = null;
        double best = Double.MAX_VALUE;
        Entity runFrom = null;
        double runBest = Double.MAX_VALUE;
        for (Entity e : w.level().getEntities(w, w.getBoundingBox().inflate(24.0, 8.0, 24.0), WarthogEntity::danger)) {
            double d = w.distanceTo(e);
            double notice = w.noticeReach(e);
            if (d < notice && d / notice < best) {
                best = d / notice;
                nearest = e;
            }
            double flee = w.fleeReach(e);
            if (d < flee && d < runBest && e != w.foe) {
                runBest = d;
                runFrom = e;
            }
        }
        if (nearest != null) {
            w.waryLast = w.tickCount;
        }
        w.wary = nearest;
        if (w.foe != null && (!w.foe.isAlive() || w.tickCount >= w.foeUntil)) {
            w.foe = null;
        }
        if (runFrom != null && w.foe == null) {
            if (!w.fleeing()) {
                w.flee(runFrom, null);
            } else {
                if (w.fright == null) {
                    w.fright = runFrom;                      // ran from a hit: now from what it sees
                }
                w.fleeUntil = Math.max(w.fleeUntil, w.tickCount + LOOK_EVERY * 5);   // still on its heels: it keeps running
            }
        }
        // flies about it: its ears flick them off, every few seconds while they stay (standing still only)
        if ((w.tickCount + w.getId()) % FLICK_EVERY == 0 && w.doing() == WarthogEntity.CALM && !w.walking()
                && !w.level().getEntitiesOfClass(FlyCloudEntity.class, w.getBoundingBox().inflate(FLIES_NEAR)).isEmpty()) {
            w.setDoing(WarthogEntity.EAR_FLICK);
        }
    }

    // --- drawn onto a python's spot -----------------------------------------------------------------------------------

    /**
     * Drawn onto its start spot by a rock python lying in wait (2026-12-10, {@code docs/plans/python-hunt.md}): it has
     * not seen the still snake; it walks straight to the duet's start spot for it, just off the python's snout, and turns
     * its way home there, and the python begins the duet ({@link RockPythonHunt}). Anything sending it running ends it.
     */
    static final class LureGoal extends Goal {
        private final WarthogEntity w;

        LureGoal(WarthogEntity w) {
            this.w = w;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return w.free() && w.lure() != null && w.lureStage != null && !w.fleeing();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Duets.Duet d = w.lureDuet;
            Duets.Stage st = w.lureStage;
            if (d == null || st == null) {
                return;
            }
            Vec3 at = st.spot(d, true);
            double dx = at.x - w.getX(), dz = at.z - w.getZ(), near = Duets.READY * st.size();
            if (dx * dx + dz * dz > near * near) {
                if (!w.onFeet()) {
                    return;
                }
                w.getNavigation().stop();
                w.getMoveControl().setWantedPosition(at.x, w.getY(), at.z, w.speedFor(WarthogEntity.WALK_PACE));
                return;
            }
            w.getNavigation().stop();
            w.setDeltaMovement(w.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            float yaw = Mth.approachDegrees(w.getYRot(), st.firstFacing(d, true), 20.0F);
            w.setYRot(yaw);
            w.yBodyRot = yaw;
            w.yHeadRot = yaw;
        }

        @Override
        public void stop() {
            w.getNavigation().stop();
        }
    }

    // --- the flight ---------------------------------------------------------------------------------------------------

    /**
     * The flight: up off the ground at once and away, tail up, straight from the danger leg after leg till it is
     * {@link #FLEE_FROM} off; a young one runs at its mother's heels while she runs.
     */
    static final class FleeGoal extends Goal {
        private final WarthogEntity w;
        private double runTo;
        private int legs, repath;
        private final Nearing home = new Nearing();

        FleeGoal(WarthogEntity w) {
            this.w = w;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return w.free() && w.fleeing() && w.foe == null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            runTo = FLEE_FROM + w.getRandom().nextDouble() * 6.0;
            legs = 0;
            repath = 0;
            home.reset();
            w.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (!w.onFeet()) {
                return;                                      // up first
            }
            Vec3 from = from();
            if (from == null) {
                w.fleeUntil = w.tickCount;
                return;
            }
            WarthogBurrow.Site site = w.burrow();
            if (site != null && WarthogDen.runsHome(w)) {
                // its burrow near: it runs for it (the piglets dive in head first, the sow spins round and reverses in)
                if (WarthogDen.runHome(w, site)) {
                    return;
                }
                Vec3 to = w.grownUp() ? site.point(WarthogDen.SPIN_X, 0, WarthogDen.SPIN_Z) : WarthogDen.entry(site);
                if (home.notFor(w, to) > RUN_NO_NEARER) {
                    w.den.noWayUntil = w.tickCount + NO_WAY_FOR;             // no way there: away from the danger instead
                    w.fleeUntil = Math.max(w.fleeUntil, w.tickCount + WarthogEntity.FLEE_TICKS);
                    w.getNavigation().stop();
                    return;
                }
                w.fleeUntil = Math.max(w.fleeUntil, w.tickCount + 20);   // it runs till it is in
                if (--repath <= 0 || w.getNavigation().isDone()) {
                    repath = 10;
                    w.getNavigation().moveTo(to.x, to.y, to.z, w.speedFor(WarthogEntity.RUN_PACE));
                }
                return;
            }
            WarthogEntity mother = w.grownUp() ? null : w.mother();
            if (mother != null && mother.fleeing() && mother.distanceTo(w) < 24.0) {
                if (--repath <= 0) {                         // at her heels
                    repath = 5;
                    w.getNavigation().moveTo(mother, w.speedFor(WarthogEntity.RUN_PACE));
                }
                return;
            }
            if (w.getNavigation().isDone()) {
                if (w.position().distanceTo(from) >= runTo || legs >= 5) {
                    w.fleeUntil = w.tickCount;               // far enough: it stops and looks back
                } else {
                    nextLeg(from);
                }
            }
        }

        @Override
        public void stop() {
            w.getNavigation().stop();
            w.watchUntil = w.tickCount + WarthogEntity.WATCH_AFTER;
            w.fleeUntil = Math.min(w.fleeUntil, w.tickCount);
        }

        @Nullable
        private Vec3 from() {
            return w.fright != null && w.fright.isAlive() ? w.fright.position() : w.frightFrom;
        }

        private void nextLeg(Vec3 from) {
            legs++;
            Vec3 to = LandRandomPos.getPosAway(w, LEG, 4, from);
            if (to == null) {
                to = DefaultRandomPos.getPosAway(w, LEG, 4, from);
            }
            if (to == null) {
                Vec3 away = w.position().subtract(from).multiply(1, 0, 1);
                away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
                to = w.position().add(away.scale(LEG));
            }
            w.getNavigation().moveTo(to.x, to.y, to.z, w.speedFor(WarthogEntity.RUN_PACE));
        }
    }

    // --- the tusks ----------------------------------------------------------------------------------------------------

    /**
     * Its tusks on a foe (a player who hurt it, or hurt a piglet of its family): it gets up, faces it and paws and feints
     * ({@code threat_charge}), dashes at it, hooks it ({@code tusk_gore}, landing at the clip's tick) and runs.
     */
    static final class TusksGoal extends Goal {
        private final WarthogEntity w;
        private static final int PAW = 0, DASH = 1, GORE = 2;
        private int phase, phaseSince, repath;

        TusksGoal(WarthogEntity w) {
            this.w = w;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return w.free() && w.grownUp() && w.foe != null && w.foe.isAlive() && w.tickCount < w.foeUntil;
        }

        @Override
        public boolean canContinueToUse() {
            return w.free() && w.foe != null && w.foe.isAlive() && (w.tickCount < w.foeUntil || phase == GORE);
        }

        @Override
        public void start() {
            w.getNavigation().stop();
            phase = PAW;
            phaseSince = w.tickCount;
            pawed = false;
        }

        @Override
        public void tick() {
            var foe = w.foe;
            if (foe == null) {
                return;
            }
            w.getLookControl().setLookAt(foe, 40.0F, 40.0F);
            switch (phase) {
                case PAW -> {
                    if (!w.onFeet()) {
                        return;                              // up first (and its paw plays out)
                    }
                    face(w, foe.position());
                    if (pawed) {
                        go(DASH);
                    } else {
                        w.setDoing(WarthogEntity.THREAT_CHARGE);
                        pawed = true;
                    }
                }
                case DASH -> {
                    if (w.distanceTo(foe) <= w.goreReach() * 0.8 + foe.getBbWidth() * 0.5) {
                        w.getNavigation().stop();
                        face(w, foe.position());
                        w.setDoing(WarthogEntity.TUSK_GORE);
                        go(GORE);
                    } else if (w.tickCount - phaseSince > 60) {
                        w.flee(foe, null);                   // it could not reach it: off it goes
                    } else if (--repath <= 0) {
                        repath = 5;
                        w.getNavigation().moveTo(foe, w.speedFor(WarthogEntity.RUN_PACE * 0.9));
                    }
                }
                default -> {
                    if (w.doing() != WarthogEntity.TUSK_GORE || w.playedOut()) {
                        w.flee(foe, null);                   // the hook landed (or not): it runs
                    }
                }
            }
        }

        private boolean pawed;

        @Override
        public void stop() {
            pawed = false;
            w.getNavigation().stop();
            if (w.foe != null && !w.fleeing()) {
                w.foe = null;
            }
        }

        private void go(int next) {
            phase = next;
            phaseSince = w.tickCount;
            repath = 0;
        }
    }

    // --- watching -----------------------------------------------------------------------------------------------------

    /**
     * Watching: something it has noticed, or the look back after a flight. It gets up and stands tail up and mane raised
     * ({@code mood_alert}) facing it; a young one goes to its mother's side first.
     */
    static final class WatchGoal extends Goal {
        private final WarthogEntity w;

        WatchGoal(WarthogEntity w) {
            this.w = w;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return w.free() && !w.fleeing() && w.foe == null && (w.wary != null || w.tickCount < w.watchUntil);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            w.getNavigation().stop();
        }

        @Override
        public void tick() {
            WarthogEntity mother = w.grownUp() ? null : w.mother();
            if (mother != null && !w.keeping.aside(w) && mother.distanceTo(w) > 3.5 * Math.max(0.7, mother.getScale())) {
                if (w.onFeet() && w.keeping.lookAgain(w, 20)) {
                    w.getNavigation().moveTo(mother, w.speedFor(WarthogEntity.TROT_PACE));
                }
                return;
            }
            w.getNavigation().stop();
            if (!w.standUp()) {
                return;
            }
            Vec3 at = w.wary != null ? w.wary.position() : w.fright != null && w.fright.isAlive() ? w.fright.position() : w.frightFrom;
            if (at != null) {
                w.getLookControl().setLookAt(at.x, at.y + 1.0, at.z, 30.0F, 30.0F);   // its body turns to face it, a little at a time
            }
            w.setDoing(WarthogEntity.MOOD_ALERT);
        }

        @Override
        public void stop() {
            if (w.doing() == WarthogEntity.MOOD_ALERT) {
                w.setDoing(WarthogEntity.CALM);
            }
        }
    }

    // --- the night ----------------------------------------------------------------------------------------------------

    /**
     * Out of its hours (17:30 to 7:00), one on its own goes home and lies down there till morning; its young lie beside it
     * ({@link KeepToMotherGoal}). With a whole burrow (step 2, part B, {@link WarthogDen}) the leader (the sow, or a lone
     * boar) walks to the trench's top and waits beside it while her young go in, each walking to the top and going down
     * once the one before has had a second; then she backs in herself. Other grown ones still sleep out at the top. One
     * that finds no way home lies down where it is.
     */
    static final class NightGoal extends Goal {
        private final WarthogEntity w;
        private int tries, lookAt;
        private final Nearing home = new Nearing();

        NightGoal(WarthogEntity w) {
            this.w = w;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return w.free() && !w.outTime() && w.home != null && (onItsOwn(w) || goesIn(w));
        }

        /** A young one of a family going in: its leader waits at the top or is in. */
        private static boolean goesIn(WarthogEntity w) {
            if (!WarthogDen.sleepsIn(w) || !w.den.whole(w)) {
                return false;
            }
            WarthogEntity lead = WarthogDen.leader(w);
            return lead != null && (lead.den.waiting || lead.den() != WarthogDen.OUT);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            tries = 0;
            lookAt = 0;
            home.reset();
        }

        @Override
        public void tick() {
            WarthogBurrow.Site site = w.burrow();
            if (site != null && WarthogDen.sleepsIn(w) && w.den.whole(w) && !w.den.sleepsOut) {
                toBurrow(site);
                return;
            }
            w.den.sleepsOut |= tries > 3;
            if (HomeGroup.flat(w.position(), w.home) <= 2.5 || w.den.sleepsOut) {
                w.getNavigation().stop();
                w.want(WarthogEntity.REST);
                return;
            }
            if (!w.onFeet()) {
                return;
            }
            if (w.getNavigation().isDone()) {
                tries++;
                w.getNavigation().moveTo(w.home.getX() + 0.5, w.home.getY(), w.home.getZ() + 0.5, w.speedFor(WarthogEntity.WALK_PACE));
            }
        }

        /** The leader to its wait beside the top; a young one to the top and in when its turn comes. */
        private void toBurrow(WarthogBurrow.Site site) {
            boolean lead = w.grownUp();
            if (lead && w.den.waiting) {
                w.getNavigation().stop();
                if (w.standStill()) {
                    Vec3 e = WarthogDen.entry(site);
                    w.getLookControl().setLookAt(e.x, e.y + 0.5, e.z, 10.0F, 10.0F);
                }
                return;
            }
            Vec3 goal = lead ? WarthogDen.waitSpot(site) : WarthogDen.entry(site);
            double off = HomeGroup.flat(goal, w.getX(), w.getZ());
            if (off <= WarthogDen.THERE || (tries > 4 && off <= 4.0)) {
                w.getNavigation().stop();
                if (lead) {
                    w.den.waiting = true;
                    w.den.waitSince = w.tickCount;
                } else if (WarthogDen.mayGoIn(w) && w.onFeet()) {
                    w.den.start(w, site, WarthogDen.pigletIn(w));
                } else {
                    w.standStill();
                }
                return;
            }
            if (!w.onFeet()) {
                return;
            }
            int not = home.notFor(w, goal);
            if (w.getNavigation().isDone() && w.tickCount >= lookAt) {
                if (not > WALK_NO_NEARER) {
                    w.den.sleepsOut = true;                  // no way there: it lies down where it is tonight
                    return;
                }
                tries++;
                lookAt = w.tickCount + LOOK_FOR_WAY;
                w.getNavigation().moveTo(goal.x, goal.y, goal.z, w.speedFor(WarthogEntity.WALK_PACE));
            }
        }

        @Override
        public void stop() {
            w.getNavigation().stop();
            w.den.sleepsOut = false;
        }
    }

    // --- the young with their mother ----------------------------------------------------------------------------------

    /**
     * A young one with its mother: it keeps to its own spot at her side (its place among her young by the golden angle,
     * 1.6 blocks out), trotting to catch up when it falls behind, and does what she does: grazing (a piglet standing, a
     * teen on its knees), wallowing in the mud beside her, drinking, lying down, standing. Cut off from her (a fence between)
     * it steps aside for a while and has its own day where it is ({@link Nearing}).
     */
    static final class KeepToMotherGoal extends Goal {
        /** Its body this near its mother's (blocks) is beside her. */
        private static final double BESIDE = 0.3;
        private final WarthogEntity w;
        @Nullable
        private WarthogEntity mother;
        private int lookedMud;
        @Nullable
        private BlockPos mudSpot;

        KeepToMotherGoal(WarthogEntity w) {
            this.w = w;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!w.free() || w.grownUp() || w.keeping.aside(w)) {
                return false;
            }
            mother = w.mother();
            return mother != null;
        }

        @Override
        public boolean canContinueToUse() {
            if ((w.tickCount + w.getId()) % 20 == 0) {
                mother = w.mother();
            }
            return w.free() && !w.grownUp() && !w.keeping.aside(w) && mother != null && mother.isAlive();
        }

        @Override
        public void start() {
            w.keeping.reset();
            mudSpot = null;
        }

        @Override
        public void tick() {
            WarthogEntity m = mother;
            if (m == null) {
                return;
            }
            Vec3 spot = spotBy(m);
            String hers = m.clipMap.startsIn(WarthogEntity.DOING_CLIPS[m.doing()]);
            String into = m.clipMap.endsIn(WarthogEntity.DOING_CLIPS[m.doing()]);
            boolean wallowing = into.equals("wallowing") || hers.equals("wallowing");
            if (wallowing && mudSpot == null && w.tickCount - lookedMud > 100) {
                lookedMud = w.tickCount;                     // wet mud by its own place at her side, clear of her body
                mudSpot = nearestSoftMud(w.level(), BlockPos.containing(spot), 3, w.blockPosition().getY(), m.position(),
                        0.5 * (m.getBbWidth() + w.getBbWidth()) + 0.1);
            }
            if (!wallowing) {
                mudSpot = null;
            }
            Vec3 goal = wallowing && mudSpot != null ? Vec3.atBottomCenterOf(mudSpot) : spot;
            double off = HomeGroup.flat(goal, w.getX(), w.getZ());
            boolean moving = m.walking();
            // at her flank: with her body between it and its place it can come no nearer, and it is with her all the same
            // (it pushed at her side for 10 s, took itself for cut off and strayed up to 20 blocks, 2026-12-22)
            boolean beside = w.getBoundingBox().inflate(BESIDE).intersects(m.getBoundingBox());
            boolean there = wallowing && mudSpot != null ? inSoftMud(w) && off < 1.0 : off <= (moving ? 1.2 : 2.5) || beside && !moving;
            if (!there) {
                if (!w.onFeet()) {
                    return;
                }
                if (!beside && w.keeping.givesUp(w, goal)) {
                    return;                                  // no way to her: its own day for a while
                }
                if (w.keeping.lookAgain(w, 20)) {
                    // her real pace (blocks a second) and a little more to close up, asked at its own size (speedFor
                    // scales a pace by the walker's size, so hers is undone here); far behind, a trot
                    double herPace = m.stride() * 20.0 * 1.15 / Mth.clamp(w.getScale(), 0.7, 1.1);
                    double pace = off > 8.0 ? WarthogEntity.TROT_PACE : Math.max(WarthogEntity.WALK_PACE, herPace);
                    if (wallowing && mudSpot != null) {
                        w.getNavigation().moveTo(w.getNavigation().createPath(mudSpot, 0), w.speedFor(pace));
                    } else {
                        w.getNavigation().moveTo(goal.x, m.getY(), goal.z, w.speedFor(pace));
                    }
                }
                return;
            }
            w.keeping.reset();
            w.getNavigation().stop();
            // beside her: what she does
            if (wallowing) {
                if (inSoftMud(w)) {
                    if (w.want(WarthogEntity.WALLOW_ROLL)) {
                        coat(w);
                    }
                } else {
                    w.standStill();
                }
            } else if (hers.equals("lying") || into.equals("lying")) {
                w.want(WarthogEntity.REST);
            } else if (hers.equals("kneeling") || into.equals("kneeling")) {
                w.want(w.look() == WarthogEntity.Look.PIGLET ? WarthogEntity.GRAZE_STAND : WarthogEntity.KNEEL_GRAZE);
            } else if (m.doing() == WarthogEntity.DRINK && waterAtJaws(w)) {
                w.want(WarthogEntity.DRINK);
            } else if (w.standStill() && !m.walking()) {
                w.getLookControl().setLookAt(m.getX(), m.getEyeY(), m.getZ(), 10.0F, 10.0F);
            }
        }

        @Override
        public void stop() {
            w.getNavigation().stop();
        }

        /** Its own spot at her side: its place among her young (by id) round her by the golden angle, 1.6 blocks out. */
        private Vec3 spotBy(WarthogEntity m) {
            List<WarthogEntity> family = w.family();
            int rank = 0;
            for (WarthogEntity o : family) {
                if (!o.grownUp() && o.getUUID().compareTo(w.getUUID()) < 0) {
                    rank++;
                }
            }
            Vec3 off = HomeGroup.offset(rank + 1, 2.4 * Mth.clamp(m.getScale(), 0.7, 1.1));
            return m.position().add(off);
        }
    }

    // --- midday -------------------------------------------------------------------------------------------------------

    /**
     * Midday (11:00 to 14:00): to the nearest wet mud within {@link #MUD_REACH} (sticky or soupy savanna mud) to wallow,
     * coming out coated in it, once a day; no wet mud near, it lies down in the shade under a tree within
     * {@link #SHADE_REACH} (else where it stands) till the heat is over.
     */
    static final class MiddayGoal extends Goal {
        private final WarthogEntity w;
        private static final int TO_MUD = 0, WALLOW = 1, TO_SHADE = 2, REST = 3;
        private int phase, until, tries, straight;
        @Nullable
        private BlockPos to;

        MiddayGoal(WarthogEntity w) {
            this.w = w;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return w.free() && w.outTime() && w.middayTime() && onItsOwn(w) && (w.wallowedDay != w.day() || w.shadeDay == w.day());
        }

        @Override
        public boolean canContinueToUse() {
            return w.free() && w.outTime() && w.middayTime() && onItsOwn(w) && (phase == WALLOW || w.wallowedDay != w.day() || w.shadeDay == w.day());
        }

        @Override
        public void start() {
            tries = 0;
            straight = 0;
            if (w.wallowedDay != w.day() && w.shadeDay != w.day()) {
                to = nearestSoftMud(w.level(), w.blockPosition(), MUD_REACH, w.blockPosition().getY());
                if (to != null) {
                    phase = TO_MUD;
                    return;
                }
                w.shadeDay = w.day();                        // no wet mud near today: the shade
            }
            to = shade(w.level(), w.blockPosition(), SHADE_REACH);
            phase = to != null ? TO_SHADE : REST;
        }

        @Override
        public void tick() {
            switch (phase) {
                case TO_MUD, TO_SHADE -> {
                    boolean there = phase == TO_MUD ? inSoftMud(w) && HomeGroup.flat(w.position(), to) < 1.2
                            : HomeGroup.flat(w.position(), to) < 1.0;
                    if (there) {
                        w.getNavigation().stop();
                        if (phase == TO_MUD) {
                            phase = WALLOW;
                            until = w.tickCount + WALLOW_TICKS + w.getRandom().nextInt(WALLOW_MORE + 1);
                        } else {
                            phase = REST;
                        }
                        return;
                    }
                    if (!w.onFeet()) {
                        return;
                    }
                    if (w.getNavigation().isDone()) {
                        if (HomeGroup.flat(w.position(), to) < STRAIGHT_FROM && ++straight <= STRAIGHT_MOST) {
                            w.getMoveControl().setWantedPosition(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, w.speedFor(WarthogEntity.WALK_PACE));
                            return;
                        }
                        if (++tries > 4) {
                            if (phase == TO_MUD) {
                                w.shadeDay = w.day();        // it cannot get to the mud: the shade today
                            }
                            phase = REST;                    // or it lies down where it is
                            return;
                        }
                        w.getNavigation().moveTo(w.getNavigation().createPath(to, 0), w.speedFor(WarthogEntity.WALK_PACE));
                    }
                }
                case WALLOW -> {
                    if (w.tickCount < until) {
                        if (w.want(WarthogEntity.WALLOW_ROLL)) {
                            coat(w);
                        }
                    } else if (w.onFeet()) {
                        w.wallowedDay = w.day();             // up, with its shake: done for today
                    }
                }
                default -> w.want(WarthogEntity.REST);
            }
        }

        @Override
        public void stop() {
            w.getNavigation().stop();
            if (phase == WALLOW) {
                w.wallowedDay = w.day();
            }
        }
    }

    // --- drinking -----------------------------------------------------------------------------------------------------

    /** Once a day out of the midday heat (from 9:00), to water within {@link #WATER_REACH}: a drink at the edge, ears on watch. */
    static final class DrinkGoal extends Goal {
        private final WarthogEntity w;
        @Nullable
        private BlockPos stand, water;
        private int until, tries, straight;
        private boolean drinking;

        DrinkGoal(WarthogEntity w) {
            this.w = w;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return w.free() && w.outTime() && !w.middayTime() && w.dayTime() >= DRINK_FROM && onItsOwn(w) && w.drankDay != w.day();
        }

        @Override
        public boolean canContinueToUse() {
            return w.free() && w.outTime() && onItsOwn(w) && w.drankDay != w.day();
        }

        static final long DRINK_FROM = 3000L;

        @Override
        public void start() {
            tries = 0;
            straight = 0;
            drinking = false;
            BlockPos[] found = bank(w.level(), w.blockPosition(), WATER_REACH);
            if (found == null) {
                w.drankDay = w.day();                        // no water near today
                return;
            }
            stand = found[0];
            water = found[1];
        }

        @Override
        public void tick() {
            if (stand == null || water == null) {
                return;
            }
            if (drinking) {
                face(w, Vec3.atCenterOf(water));
                if (w.want(WarthogEntity.DRINK) && w.tickCount >= until) {
                    w.drankDay = w.day();
                }
                return;
            }
            if (HomeGroup.flat(w.position(), stand) < 0.6) {
                w.getNavigation().stop();
                drinking = true;
                until = w.tickCount + DRINK_TICKS + w.getRandom().nextInt(DRINK_MORE + 1);
                return;
            }
            if (!w.onFeet()) {
                return;
            }
            if (w.getNavigation().isDone()) {
                if (HomeGroup.flat(w.position(), stand) < STRAIGHT_FROM && ++straight <= STRAIGHT_MOST) {
                    w.getMoveControl().setWantedPosition(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, w.speedFor(WarthogEntity.GRAZE_PACE));
                } else if (++tries > 4) {
                    w.drankDay = w.day();                    // it cannot get there today
                } else {
                    w.getNavigation().moveTo(w.getNavigation().createPath(stand, 0), w.speedFor(WarthogEntity.WALK_PACE));
                }
            }
        }

        @Override
        public void stop() {
            w.getNavigation().stop();
            if (w.doing() == WarthogEntity.DRINK) {
                w.setDoing(WarthogEntity.CALM);
            }
        }
    }

    // --- grazing ------------------------------------------------------------------------------------------------------

    /**
     * By day: it grazes on its front knees (a piglet on its own standing), a bite every 5 s at its snout, till the patch is
     * eaten: tall grass or a big fern 4 bites, short grass or a fern 3, bare ground 2 (rooting for the runners, as real
     * warthogs do in the dry season); 10 to 20 s a patch (my picks). Then it walks on 3 to 6 blocks to the next patch (back
     * toward home when farther than {@link #HOME_RANGE}) and sniffs and grunts as it gets there. Ripe melons within {@link
     * #MELON_REACH} blocks are its next patch before any other: it walks up to them and eats both in {@link #MELON_BITES} bites. A sow whose piglet has
     * fallen behind stands and waits for it first. Every move here has its reason (the user's rule: no dice).
     */
    static final class GrazeGoal extends Goal {
        private final WarthogEntity w;
        private static final int GRAZING = 0, WALKING = 1, STANDING = 2;
        /** Ticks between bites; a piglet this far behind its mother makes her wait, and is caught up within the second. */
        static final int BITE_EVERY = 100;
        static final double BEHIND = 6.0, CAUGHT_UP = 3.5;
        /** How far off it smells ripe melons (blocks), and how many bites they are. */
        static final int MELON_REACH = 12, MELON_BITES = 3;
        private int on, until, bites, lastBite;
        /** The melons it is on its way to (null: none), and the last it set out for and could not get to. */
        private BlockPos melons, missed;

        GrazeGoal(WarthogEntity w) {
            this.w = w;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return w.free() && w.outTime() && onItsOwn(w);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            begin(w.down() || snoutPlant(w) != null ? GRAZING : WALKING);
        }

        @Override
        public void tick() {
            switch (on) {
                case WALKING -> {
                    if (!w.onFeet() || melons != null && upToMelons()) {
                        return;
                    }
                    if (w.getNavigation().isDone() || w.tickCount >= until) {
                        w.getNavigation().stop();
                        w.setDoing(WarthogEntity.SNIFF_GRUNT);   // at the new patch: a sniff for the next bite
                        begin(GRAZING);
                    }
                }
                case GRAZING -> {
                    byte graze = w.look() == WarthogEntity.Look.PIGLET ? WarthogEntity.GRAZE_STAND : WarthogEntity.KNEEL_GRAZE;
                    if (w.doing() == WarthogEntity.SNIFF_GRUNT && !w.playedOut()) {
                        lastBite = w.tickCount;
                        return;                              // its sniff plays out first
                    }
                    if (!w.want(graze)) {
                        lastBite = w.tickCount;              // still kneeling down: the first bite comes once it is grazing
                        if (w.tickCount >= until) {
                            begin(WALKING);
                        }
                        return;
                    }
                    if (w.tickCount - lastBite >= BITE_EVERY) {
                        BlockPos plant = snoutPlant(w);
                        lastBite = w.tickCount;
                        if (--bites <= 0 || plant == null || !Grazing.fruit(w.level().getBlockState(plant))) { // (melons go with the last bite)
                            crop(w);
                        }
                        if (bites <= 0) {
                            begin(behind(w) != null ? STANDING : WALKING);
                        }
                    }
                }
                default -> {
                    WarthogEntity slow = behind(w);
                    if (slow != null) {
                        w.getLookControl().setLookAt(slow, 30.0F, 30.0F);
                    }
                    if (w.standStill() && (slow == null || w.tickCount >= until)) {
                        begin(WALKING);
                    }
                }
            }
        }

        @Override
        public void stop() {
            w.getNavigation().stop();
        }

        private void begin(int what) {
            on = what;
            switch (what) {
                case GRAZING -> {
                    BlockPos plant = snoutPlant(w);
                    var s = plant == null ? null : w.level().getBlockState(plant);
                    bites = s == null ? 2 : Grazing.fruit(s) ? MELON_BITES : Grazing.tall(s) ? 4 : 3;
                    lastBite = w.tickCount;
                    until = w.tickCount + 1200;          // (a kneel that never comes: walk on after a minute)
                }
                case WALKING -> {
                    Vec3 to = null;
                    if (w.home != null && HomeGroup.flat(w.position(), w.home) > HOME_RANGE) {
                        to = LandRandomPos.getPosTowards(w, 8, 3, Vec3.atBottomCenterOf(w.home));
                    }
                    melons = to != null ? null : Grazing.fruitNear(w.level(), w.blockPosition(), MELON_REACH);
                    if (melons != null && !melons.equals(missed)) {
                        w.getNavigation().moveTo(w.getNavigation().createPath(melons, 1), w.speedFor(WarthogEntity.WALK_PACE));
                        until = w.tickCount + 300;
                        return;
                    }
                    melons = null;
                    if (to == null) {
                        to = LandRandomPos.getPos(w, 6, 2);
                    }
                    if (to == null || to.distanceToSqr(w.position()) < 9.0) {
                        on = GRAZING;                        // nowhere to go: this patch again
                        bites = 2;
                        lastBite = w.tickCount;
                        until = w.tickCount + 1200;
                        return;
                    }
                    w.getNavigation().moveTo(to.x, to.y, to.z, w.speedFor(WarthogEntity.WALK_PACE));
                    until = w.tickCount + 200;
                }
                default -> until = w.tickCount + 200;     // waits at most 10 s for a piglet
            }
        }

        /** On its way to melons, its route walked: the last bit straight on till its snout is over them. False once there, or when it gives them up. */
        private boolean upToMelons() {
            if (w.tickCount >= until || !Grazing.fruit(w.level().getBlockState(melons))) {
                missed = w.tickCount >= until ? melons : null;
                melons = null;
                return false;
            }
            if (!w.getNavigation().isDone()) {
                return true;
            }
            Vec3 at = Vec3.atBottomCenterOf(melons), off = w.position().subtract(at).multiply(1, 0, 1);
            if (melons.equals(snoutPlant(w))) {
                melons = null;
                return false;
            }
            face(w, at);
            Vec3 to = at.add(off.lengthSqr() < 1.0E-4 ? new Vec3(snoutAhead(w), 0, 0) : off.normalize().scale(snoutAhead(w)));
            w.getMoveControl().setWantedPosition(to.x, w.getY(), to.z, w.speedFor(WarthogEntity.GRAZE_PACE));
            return true;
        }

        /** Her piglet farthest behind, past {@link #BEHIND} (or, waiting already, still past {@link #CAUGHT_UP}); else null. */
        private WarthogEntity behind(WarthogEntity mother) {
            if (!mother.grownUp() || mother.life().isMale()) {
                return null;
            }
            double past = on == STANDING ? CAUGHT_UP : BEHIND;
            WarthogEntity far = null;
            double farthest = past;
            for (WarthogEntity k : mother.family()) {
                if (k != mother && !k.grownUp() && k.mother() == mother) {
                    double d = HomeGroup.flat(k.position(), mother.blockPosition());
                    if (d > farthest) {
                        farthest = d;
                        far = k;
                    }
                }
            }
            return far;
        }
    }

    /** How far ahead of its middle its snout grazes, at its size (blocks). */
    private static double snoutAhead(WarthogEntity w) {
        return 0.75 * WarthogEntity.MODEL_SCALE * w.getScale();
    }

    /** The grass, fern or ripe melons at its snout, or null (bare ground). */
    static BlockPos snoutPlant(WarthogEntity w) {
        float yaw = w.getYRot() * Mth.DEG_TO_RAD;
        double ahead = snoutAhead(w);
        return Grazing.plantAt(w.level(), w.getX() - Mth.sin(yaw) * ahead, w.getY(), w.getZ() + Mth.cos(yaw) * ahead);
    }

    // --- shared pieces ------------------------------------------------------------------------------------------------

    /** Its snout's grass grazed (tall cropped short; a short one left: Minecraft's grass never grows back). */
    static void crop(WarthogEntity w) {
        Grazing.crop(w, snoutPlant(w), false);
    }

    /** Rolling in mud: a step more of it on its coat now and then, up to the whole body, in that mud's colour. */
    static void coat(WarthogEntity w) {
        if ((w.tickCount + w.getId()) % MUD_EVERY != 0) {
            return;
        }
        BlockState mud = softMudUnder(w);
        if (mud != null) {
            com.antcolonies.coat.MudCoat.pickUp(w, 7, mud.getValue(SavannaMudBlock.TONE).ordinal());
        }
    }

    /** Whether its feet are in sticky or soupy savanna mud. */
    static boolean inSoftMud(WarthogEntity w) {
        return softMudUnder(w) != null;
    }

    @Nullable
    private static BlockState softMudUnder(WarthogEntity w) {
        BlockPos in = BlockPos.containing(w.getX(), w.getY() + 1.0E-3, w.getZ());
        for (BlockPos p : new BlockPos[] {in, in.below()}) {
            BlockState s = w.level().getBlockState(p);
            if (s.getBlock() instanceof SavannaMudBlock && SavannaMudBlock.soft(s)) {
                return s;
            }
        }
        return null;
    }

    /** Whether water lies under its snout (a young one drinking beside its mother). */
    static boolean waterAtJaws(WarthogEntity w) {
        float yaw = w.getYRot() * Mth.DEG_TO_RAD;
        double ahead = 0.7 * WarthogEntity.MODEL_SCALE * w.getScale();
        BlockPos at = BlockPos.containing(w.getX() - Mth.sin(yaw) * ahead, w.getY() - 0.5, w.getZ() + Mth.cos(yaw) * ahead);
        return w.level().getFluidState(at).is(FluidTags.WATER) || w.level().getFluidState(at.above()).is(FluidTags.WATER);
    }

    /** Turns it toward a place, at most its turn a tick. */
    static void face(WarthogEntity w, Vec3 at) {
        float yaw = (float) (Mth.atan2(at.z - w.getZ(), at.x - w.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        yaw = Mth.approachDegrees(w.getYRot(), yaw, WarthogEntity.MAX_TURN);
        w.setYRot(yaw);
        w.setYBodyRot(yaw);
        w.setYHeadRot(yaw);
    }

    /**
     * The nearest spot of sticky or soupy savanna mud within {@code reach} columns of {@code from} (its feet cell: the
     * cell over the mud), looked for ring by ring outward in loaded land, within 6 blocks up or down of {@code y}; or null.
     */
    @Nullable
    static BlockPos nearestSoftMud(Level level, BlockPos from, int reach, int y) {
        return nearestSoftMud(level, from, reach, y, null, 0.0);
    }

    /** As {@link #nearestSoftMud(Level, BlockPos, int, int)}, but only a spot whose middle is at least {@code clear} from {@code away}. */
    @Nullable
    static BlockPos nearestSoftMud(Level level, BlockPos from, int reach, int y, @Nullable Vec3 away, double clear) {
        for (int r = 0; r <= reach; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int x = from.getX() + dx, z = from.getZ() + dz;
                    if (!LandReady.at(level, new BlockPos(x, y, z))) {
                        continue;
                    }
                    BlockPos cell = GroundTop.cell(level, x, z);
                    if (Math.abs(cell.getY() - y) > 6) {
                        continue;
                    }
                    BlockState s = level.getBlockState(cell.below());
                    if (s.getBlock() instanceof SavannaMudBlock && SavannaMudBlock.soft(s) && level.getFluidState(cell).isEmpty()
                            && (away == null || HomeGroup.flat(Vec3.atBottomCenterOf(cell), away.x, away.z) >= clear)) {
                        return cell;
                    }
                }
            }
        }
        return null;
    }

    /**
     * The nearest dry bank to drink from within {@code reach} columns: {bank stand, the water beside it}, or null. Water
     * is a column whose ground is water; its bank a dry stand beside it level with the water's top or a block up.
     */
    @Nullable
    static BlockPos[] bank(Level level, BlockPos from, int reach) {
        for (int r = 0; r <= reach; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int x = from.getX() + dx, z = from.getZ() + dz;
                    if (!LandReady.at(level, new BlockPos(x, from.getY(), z))) {
                        continue;
                    }
                    BlockPos cell = GroundTop.cell(level, x, z);
                    if (Math.abs(cell.getY() - from.getY()) > 6 || !level.getFluidState(cell.below()).is(FluidTags.WATER)) {
                        continue;
                    }
                    int top = cell.getY() - 1;
                    for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                        BlockPos stand = Grazing.bankStand(level, x + side.getStepX(), z + side.getStepZ(), top);
                        if (stand != null) {
                            return new BlockPos[] {stand, cell.below()};
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * The nearest shaded ground within {@code reach} columns: open soil under a tree's leaves (the sky's height with leaves
     * over the ground's by 2 or more), no water, within 4 up or down; or null.
     */
    @Nullable
    static BlockPos shade(Level level, BlockPos from, int reach) {
        for (int r = 0; r <= reach; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int x = from.getX() + dx, z = from.getZ() + dz;
                    if (!LandReady.at(level, new BlockPos(x, from.getY(), z))) {
                        continue;
                    }
                    BlockPos cell = GroundTop.cell(level, x, z);
                    if (Math.abs(cell.getY() - from.getY()) > 4 || !level.getFluidState(cell).isEmpty()
                            || !level.getBlockState(cell.below()).is(BlockTags.DIRT)
                            || !level.getBlockState(cell).getCollisionShape(level, cell).isEmpty()
                            || !level.getBlockState(cell.above()).getCollisionShape(level, cell.above()).isEmpty()) {
                        continue;
                    }
                    if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) > cell.getY() + 2) {
                        return cell;
                    }
                }
            }
        }
        return null;
    }
}
