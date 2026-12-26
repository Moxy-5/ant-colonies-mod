package com.antcolonies.savanna.driver.trail;

import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.savanna.driver.DriverGround;
import com.antcolonies.savanna.driver.life.DriverRaid;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;

import org.jetbrains.annotations.Nullable;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * One trip of one ant along her trail of smell ({@link SmellTrail}): out as far as it smells, on into new land,
 * and home again; then she rests a moment and goes once more. With no nest she goes a little way on and turns home. On her colony's raid
 * (docs/plans/driver-ants-behaviour.md, step 4) she stays at the front for a while, always a little back along the smell and on again, and goes
 * home when she carries something or her turn is over; so there is one long road with a fan at its end, and a stream both ways. She knows only what her feelers tell her where she stands, so
 * where the smell ends or something new lies on it she stops, feels about ({@code feel}) and looks for it close by.
 */
public class SmellTrailGoal extends Goal {
    private enum Leg { OUT, NEW_LAND, BACK, HOME }

    /** She plans so many blocks of the trail at a time, and the next ones when she is this near their end. */
    private static final int AHEAD = 8, NEXT = 1;
    /** With no nest: nobody goes on into new land from this far out (blocks of trail), and one who does goes so far (blocks). My picks. */
    static final int LONGEST = 24;
    private static final int LEAST_ON = 2, MOST_ON = 4;
    /** At most this far from the way she came she turns off into new land (degrees, to either side). */
    private static final float TURNS_OFF = 55.0F;
    /** The way to that spot in new land may be this long at most (steps): never right round a pond. */
    private static final int MOST_STEPS = 10;
    /** Round something that was put across the trail she goes this many steps at most, to where it smells again. */
    private static final int MOST_ROUND = 32;
    /**
     * Coming back from an end that led nowhere she spoils the smell of so many blocks, where else she would add to it: else a
     * dead end smells of all who tried it and calls them for ever. (Pharaoh's ants mark such a branch; how much is my pick.)
     */
    private static final int SPOILS = 4;
    /** With no smell left near by she heads for home by so many blocks at a time. */
    private static final int HOPS = 6;
    /** Lost, she looks this far for the smell (blocks), so many times; then she gives up for a while (ticks). */
    private static final double SNIFFS = 8.0;
    private static final int LOOKS = 4, GIVES_UP = 100;
    /** At home between two trips (ticks, from and to), and how near home a trip begins and ends (blocks of trail). */
    private static final int RESTS_FROM = 40, RESTS_TO = 200, AT_HOME = 1;
    /** Within this of home she knows where she is (blocks). */
    private static final double NEAR_HOME = 4.0;
    /** Off the trail this costs her more a block, so she keeps to it. */
    private static final double BESIDE_IT = 1.5;
    /** Into new land she keeps to the straight line there: what a block costs her more for each block she is off it. */
    private static final double OFF_THE_LINE = 0.6;
    // On a raid (all of it my picks; how far out: DriverRaid.reaches):
    /** So long she stays at the front before she goes home (ticks, from and to). */
    private static final int TURN_FROM = 500, TURN_TO = 1300;
    /** The fan reaches this far to each side of the way the trail heads (blocks); past water or a cliff they go farther round. */
    private static final double WIDE = 6.0;
    /** One goes on so far at a time (blocks), and back along the smell so far before she goes on again (blocks of trail). */
    private static final int ON_LEAST = 3, ON_MOST = 6, BACK_LEAST = 2, BACK_MOST = 6;
    /** A branch that leads nowhere she goes back at most so far (blocks of trail). */
    private static final int BRANCH = 24;
    /** At the front one in so many blocks she turns off the trail on her way out, but not this near home (blocks of trail). */
    private static final int TURNS_OFF_ONE_IN = 8, TURNS_OFF_FROM = 4;
    /** She tries so many ways on, each time up to so much farther from the trail's heading (degrees); from this one on also where it smells already. */
    private static final int WAYS = 6, ALSO_KNOWN = 3;
    private static final double STRAYS_FIRST = 30.0, STRAYS_MORE = 15.0;
    /** She stops to feel at something new at most once in so many ticks. */
    private static final int FEELS_AGAIN = 100;

    private final DriverAntEntity ant;
    @Nullable
    private SmellTrail trail;
    /** Her colony's raid she is out on; null: she is a plain ant. */
    @Nullable
    private DriverRaid raid;
    private Leg leg = Leg.OUT;
    private int restsUntil, gaveUpUntil, feltAt = -FEELS_AGAIN, lost, replans, spoils;
    private boolean done, wentRound, setsOut;
    /** On a raid: when her turn at the front is over (her ticks); 0: she has not come there yet. */
    private int turnEnds;
    /** The farthest from home she got since she was last there (steps of the trail): only a real trip brings a cropful. */
    private int went;
    @Nullable
    private BlockPos last;
    /** Where she last turned back ({@link #goesBack}). */
    @Nullable
    private BlockPos turnedBackAt;
    /** How far from home she was at her last hop with no smell ({@link #towardHome}). */
    private double hoppedFrom;

    public SmellTrailGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Nullable
    private SmellTrail trail() {
        UUID id = ant.trail();
        return id != null && ant.level() instanceof ServerLevel level ? SmellTrails.get(level).trail(level, id) : null;
    }

    @Override
    public boolean canUse() {
        if (ant.trail() == null || ant.tickCount < gaveUpUntil || ant.tickCount < restsUntil && !ant.hasFullMandibles() || ant.isActing() || !ant.onGround() && !ant.isClimbing() && !ant.isInWater()) {
            return false;
        }
        trail = trail();
        if (trail == null) {
            ant.setTrail(null); // it was ended: she is an ant like any other again
            return false;
        }
        raid = DriverRaid.of(ant.getColony()).orElse(null);
        if (raid != null) {
            if (!raid.goesOut() && !ant.hasFullMandibles() && ant.blockPosition().closerThan(trail.home(), NEAR_HOME)) {
                ant.setTrail(null); // (home, and it is over: now she goes in)
                return false;
            }
            // in the nest she knows her way (DriverSetOutGoal; its mouth counts as inside, but there the smell begins)
            if (ant.blockPosition().distManhattan(trail.home()) > AT_HOME && ant.getColony().nest().isInside(ant.level(), ant.blockPosition())) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void start() {
        done = false;
        wentRound = false;
        spoils = 0;
        hoppedFrom = Double.MAX_VALUE;
        replans = 0;
        last = null;
        ant.setStrays(false);
        int far = trail.far(ant.blockPosition());
        boolean atHome = ant.blockPosition().closerThan(trail.home(), NEAR_HOME);
        lost = atHome ? 1 : 0; // (pushed off the smell by the others who rest there, she need not feel for it)
        if (atHome) {
            turnEnds = 0;
            went = 0; // (with a load others end her trip for her: LayPartGoal)
        }
        // (broken off far out, by a blow or a save: she goes home first, but on a raid she goes on with her turn)
        leg = !ant.hasFullMandibles() && (raid != null ? !turnIsOver() : atHome || far <= AHEAD) ? Leg.OUT : Leg.HOME;
        setsOut = atHome && leg == Leg.OUT;
        ant.getNavigator().stop();
    }

    @Override
    public boolean canContinueToUse() {
        return !done;
    }

    @Override
    public void stop() {
        if (ant.acts().startsWith("feel")) {
            ant.stopActing();
        }
        ant.getNavigator().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        trail = trail();
        if (trail == null) {
            done = true;
            return;
        }
        BlockPos here = ant.blockPosition();
        boolean inside = inNest(here);
        if (!here.equals(last) && (ant.onGround() || ant.isClimbing())) {
            if (inside && !here.equals(trail.home())) {
                trail.clear(here); // (the trail begins at the mouth: a smell on the slope would lead them back in)
            } else if (spoils > 0) {
                spoils--;
                trail.spoil(here, ant.level().getGameTime());
            } else {
                trail.lay(here, ant.level().getGameTime());
            }
            last = here.immutable();
            int out = trail.far(here);
            went = out == SmellTrail.CUT_OFF ? went : Math.max(went, out);
            if (raid != null && leg == Leg.OUT && !ant.isActing() && !ant.isClimbing() && ant.getRandom().nextInt(TURNS_OFF_ONE_IN) == 0
                    && out != SmellTrail.CUT_OFF && out >= TURNS_OFF_FROM && trail.atFront(here) && onIntoNewLand(here)) {
                leg = Leg.NEW_LAND;
                return;
            }
        }
        if (ant.isActing()) {
            return;
        }
        var legs = ant.getNavigator();
        if (ant.hasFullMandibles()) {
            leg = Leg.HOME;
            legs.setPace(ant.loadPace());
        } else if (raid != null && !raid.goesOut() && leg != Leg.HOME) {
            leg = Leg.HOME; // (first light)
            legs.stop();
        } else if (raid != null && leg == Leg.OUT && turnIsOver()) {
            leg = Leg.HOME;
        }
        // something new in her way: the legs plan round it, but first she stops and feels what it is
        boolean changed = legs.getReplans() > replans;
        replans = legs.getReplans();
        if (changed && ant.onGround() && !ant.isClimbing() && ant.tickCount - feltAt >= FEELS_AGAIN) {
            feel();
            return;
        }
        if (leg == Leg.NEW_LAND || leg == Leg.BACK) {
            if (legs.isDone()) {
                boolean on = raid != null && !turnIsOver();
                // (still in a branch that leads nowhere, for it is a long one or something stopped her: farther back, else she walks to its end again)
                if (on && leg == Leg.BACK && !here.equals(turnedBackAt) && trail.far(here) != SmellTrail.CUT_OFF && !trail.atFront(here) && !trail.leadsOn(here) && goesBack(here)) {
                    return;
                }
                spoils = 0;
                leg = on ? Leg.OUT : Leg.HOME;
            }
            return;
        }
        if (!legs.isDone() && (legs.getGoal().distManhattan(here) > NEXT || trail.far(legs.getGoal()) == SmellTrail.CUT_OFF)) {
            return; // (to where nothing smells, or to a piece that was cut off, she goes all the way)
        }
        // she plans on from where she is walking to, not from where she is on the way there
        boolean walks = !legs.isDone() && trail.far(legs.getGoal()) != SmellTrail.CUT_OFF;
        BlockPos from = walks ? legs.getGoal() : here;
        if (inside && !walks) {
            from = trail.home(); // (on the top steps she is as good as at the mouth)
        }
        int far = trail.far(from);
        if (far == SmellTrail.CUT_OFF) {
            if (legs.isDone()) {
                search(here);
            }
            return;
        }
        if (leg == Leg.HOME && far <= AT_HOME) {
            if (walks) {
                return;
            }
            if (raid != null && !ant.hasFullMandibles() && ant.level() instanceof ServerLevel level) {
                raid.cameHome(level, went);
            }
            went = 0;
            turnEnds = 0;
            rest(Mth.nextInt(ant.getRandom(), RESTS_FROM, RESTS_TO));
            return;
        }
        if (setsOut && far <= AT_HOME) {
            // she rests beside home, but takes her pick of all the ways that leave it, not only of those on her side
            from = trail.home();
        }
        setsOut = false;
        List<BlockPos> way = trail.along(from, leg == Leg.OUT, AHEAD, ant.level().getGameTime(), ant.getRandom());
        if (way.isEmpty()) {
            if (walks) {
                return; // (first she gets there)
            }
            if (leg == Leg.OUT && !wentRound && roundIt(here)) {
                return;
            }
            // the smell ends: on into new land, or far enough out, home
            if (raid != null && leg == Leg.OUT) {
                leg = trail.atFront(here) && onIntoNewLand(here) ? Leg.NEW_LAND : goesBack(here) ? Leg.BACK : Leg.HOME;
                return;
            }
            boolean goesOn = leg == Leg.OUT && far < LONGEST;
            leg = goesOn && onIntoNewLand(here) ? Leg.NEW_LAND : Leg.HOME;
            if (goesOn && leg == Leg.HOME) {
                spoils = SPOILS;
                trail.spoil(here, ant.level().getGameTime());
            }
            return;
        }
        if (leg == Leg.HOME && way.size() > 1 && way.getLast().equals(trail.home())) {
            way.removeLast(); // (beside it is home too: something may stand on the spot itself)
        }
        if (keepsTo(way.getLast())) {
            lost = 0;
        } else {
            search(here);
        }
    }

    private void rest(int ticks) {
        restsUntil = ant.tickCount + ticks;
        done = true;
    }

    private void feel() {
        feltAt = ant.tickCount;
        ant.getNavigator().stop();
        replans = 0;
        ant.act(ant.getRandom().nextBoolean() ? "feel" : "feel_r");
    }

    /** She has lost the smell: she feels about once, then goes to where it smells closest by. */
    private void search(BlockPos here) {
        if (lost == 0 && ant.onGround() && !ant.isClimbing() && ant.tickCount - feltAt >= FEELS_AGAIN) {
            lost++;
            feel();
            return;
        }
        List<BlockPos> near = trail.near(here, SNIFFS, false);
        near.remove(here);
        if (++lost > LOOKS || !(near.isEmpty() ? towardHome(here) : ant.getNavigator().moveTo(near, 1.0))) {
            ant.setStrays(true); // (she strolls a while, and may come upon it again)
            gaveUpUntil = ant.tickCount + GIVES_UP; // (also with a part in her jaws: looking for the way home costs much)
            done = true;
        }
    }

    /**
     * Nothing smells here any more, as when nobody walked for a long time: a piece of the way straight home. (Ants also keep in
     * mind which way they came from.)
     */
    private boolean towardHome(BlockPos here) {
        leg = Leg.HOME;
        BlockPos home = trail.home();
        double x = home.getX() - here.getX(), z = home.getZ() - here.getZ(), far = Math.sqrt(x * x + z * z);
        if (far < hoppedFrom - 1.0) {
            hoppedFrom = far;
            lost = 1; // (it brings her nearer: she goes on)
        }
        BlockPos to = far <= HOPS ? null
                : DriverGround.nearest(ant.level(), BlockPos.containing(here.getX() + 0.5 + x / far * HOPS, here.getY(), here.getZ() + 0.5 + z / far * HOPS));
        // (water or a trunk just there: the whole way at once)
        return to != null && ant.getNavigator().moveTo(to, 1.0) || ant.getNavigator().moveTo(home, 1.0);
    }

    /** The trail was cut here and smells on over there: once a trip she looks for the way round what is between. */
    private boolean roundIt(BlockPos here) {
        wentRound = true;
        List<BlockPos> beyond = trail.near(here, SNIFFS, true);
        var legs = ant.getNavigator();
        if (beyond.isEmpty() || !legs.moveTo(beyond, 1.0)) {
            return false;
        }
        if (legs.getPlannedRoute() == null || legs.getPlannedRoute().size() > MOST_ROUND) {
            legs.stop();
            return false;
        }
        return true;
    }

    /** Whether that is in her nest, the hole's mouth too. */
    private boolean inNest(BlockPos at) {
        return raid != null && ant.getColony() != null && ant.getColony().nest().isInside(ant.level(), at);
    }

    /** On a raid: whether she has been at the front for as long as one stays there. */
    private boolean turnIsOver() {
        return turnEnds != 0 && ant.tickCount >= turnEnds;
    }

    /** She is at the front: from the first time on her turn runs. */
    private void turnBegins() {
        if (turnEnds == 0) {
            turnEnds = ant.tickCount + Mth.nextInt(ant.getRandom(), TURN_FROM, TURN_TO);
        }
    }

    /** At the front: a little way back along the smell, to go on again from there. Where it led nowhere: back to the fork, and she spoils that whole branch. */
    private boolean goesBack(BlockPos here) {
        long now = ant.level().getGameTime();
        boolean front = trail.atFront(here);
        turnedBackAt = here.immutable();
        if (front) {
            turnBegins();
        }
        List<BlockPos> way = trail.along(here, false, front ? Mth.nextInt(ant.getRandom(), BACK_LEAST, BACK_MOST) : BRANCH, now, ant.getRandom());
        if (!front) {
            int fork = 0;
            while (fork < way.size() - 1 && !trail.leadsOn(way.get(fork))) {
                fork++;
            }
            way = way.subList(0, Math.min(fork + 1, way.size()));
            spoils = fork;
            trail.spoil(here, now);
        }
        return !way.isEmpty() && keepsTo(way.getLast());
    }

    /** There along the smell. */
    private boolean keepsTo(BlockPos to) {
        SmellTrail smells = trail;
        return ant.getNavigator().moveTo(to, 1.0, (a, b, kind) -> smells.smellsAt(b.cell()) ? 0.0 : BESIDE_IT);
    }

    /** What it costs to be beside the line between the two: without it the legs go along one side of the blocks and then the other. */
    private static AntPathFinder.StepCosts straight(BlockPos a, BlockPos b) {
        double x = b.getX() - a.getX(), z = b.getZ() - a.getZ(), long_ = Math.max(1.0, Math.sqrt(x * x + z * z));
        return (from, to, kind) -> OFF_THE_LINE * Math.abs((to.cell().getX() - a.getX()) * z - (to.cell().getZ() - a.getZ()) * x) / long_;
    }

    /** A little way on, more or less the way the trail brought her here; on a raid the way the raid heads. False if she finds no ground to go to. */
    private boolean onIntoNewLand(BlockPos stands) {
        if (raid != null) {
            turnBegins();
            return onWithTheRaid(inNest(stands) ? trail.home() : stands);
        }
        List<BlockPos> back = trail.along(stands, false, AHEAD, ant.level().getGameTime(), ant.getRandom());
        BlockPos from = back.isEmpty() ? stands : back.getLast();
        double way = from.getX() == stands.getX() && from.getZ() == stands.getZ() ? ant.getRandom().nextDouble() * Math.PI * 2.0
                : Math.atan2(stands.getZ() - from.getZ(), stands.getX() - from.getX());
        for (int i = 0; i < 4; i++) {
            BlockPos to = strays(stands, way, TURNS_OFF * (1.0 + 0.5 * i), LEAST_ON, MOST_ON);
            if (to != null && !trail.smellsAt(to)) {
                return goTo(stands, to); // (one search that led nowhere is enough)
            }
        }
        return false;
    }

    /** The same on a raid: within the fan, no farther than the raid reaches, and best where nobody was. */
    private boolean onWithTheRaid(BlockPos here) {
        double heading = trail.heading(), beside = Math.abs(trail.beside(here, heading));
        int noGround = 0;
        for (int i = 0; i < WAYS; i++) {
            BlockPos to = strays(here, heading, STRAYS_FIRST + STRAYS_MORE * i, ON_LEAST, ON_MOST);
            if (to == null || raid.foeNear((ServerLevel) ant.level(), to)) {
                noGround++;
                continue;
            }
            double wide = Math.abs(trail.beside(to, heading));
            if (trail.from(to) <= raid.reachesNow(ant.level().getGameTime()) && (wide <= WIDE || wide < beside || noGround > 2) && (i >= ALSO_KNOWN || !trail.smellsAt(to))) {
                return goTo(here, to);
            }
        }
        return false;
    }

    /** Some spot from here, at most so far off that way (degrees); null: no ground there, or none on the way. */
    @Nullable
    private BlockPos strays(BlockPos here, double way, double degrees, int least, int most) {
        double angle = way + Math.toRadians(Mth.nextDouble(ant.getRandom(), -degrees, degrees)), far = Mth.nextDouble(ant.getRandom(), least, most);
        BlockPos to = DriverGround.nearest(ant.level(), BlockPos.containing(here.getX() + 0.5 + Math.cos(angle) * far, here.getY(), here.getZ() + 0.5 + Math.sin(angle) * far));
        return to == null || Math.abs(to.getY() - here.getY()) > 2 || !DriverGround.between(ant.level(), here, to) ? null : to;
    }

    private boolean goTo(BlockPos here, BlockPos to) {
        var legs = ant.getNavigator();
        if (legs.moveTo(to, 1.0, straight(here, to)) && legs.getPlannedRoute() != null && legs.getPlannedRoute().size() <= MOST_STEPS) {
            return true;
        }
        legs.stop();
        return false;
    }
}
