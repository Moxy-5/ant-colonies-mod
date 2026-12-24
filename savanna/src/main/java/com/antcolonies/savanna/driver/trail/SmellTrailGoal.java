package com.antcolonies.savanna.driver.trail;

import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.savanna.driver.DriverGround;
import com.antcolonies.savanna.driver.life.DriverRaid;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;

import org.jetbrains.annotations.Nullable;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * One trip of one ant along her trail of smell ({@link SmellTrail}): out as far as it smells, a little way on into new land,
 * and home again; then she rests a moment and goes once more. She knows only what her feelers tell her where she stands, so
 * where the smell ends or something new lies on it she stops, feels about ({@code feel}) and looks for it close by.
 */
public class SmellTrailGoal extends Goal {
    private enum Leg { OUT, NEW_LAND, HOME }

    /** She plans so many blocks of the trail at a time, and the next ones when she is this near their end. */
    private static final int AHEAD = 8, NEXT = 1;
    /** Nobody goes on into new land from this far out (blocks of trail), and one who does goes so far (blocks). My picks. */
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
    /**
     * On a raid they also turn off the trail on the way out, one in so many blocks from so far out on, and go this far into new land: so
     * the raid is a tree of ways, not one line past what lies beside it. (Swarm raids fan out; the numbers are my picks.)
     */
    private static final int TURNS_OFF_ONE_IN = 33, TURNS_OFF_FROM = 4, RAID_LEAST_ON = 3, RAID_MOST_ON = 6;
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
    /** The farthest from home she got since she was last there (steps of the trail): only a real trip brings a cropful. */
    private int went;
    @Nullable
    private BlockPos last;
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
        // (broken off far out, by a blow or a save: she goes home first)
        leg = !ant.hasFullMandibles() && (atHome || far <= AHEAD) ? Leg.OUT : Leg.HOME;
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
            went = Math.max(went, Math.min(trail.far(here), LONGEST));
            if (raid != null && leg == Leg.OUT && !ant.isActing() && !ant.isClimbing() && ant.getRandom().nextInt(TURNS_OFF_ONE_IN) == 0
                    && trail.far(here) >= TURNS_OFF_FROM && trail.far(here) < LONGEST && onIntoNewLand(here)) {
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
        }
        // something new in her way: the legs plan round it, but first she stops and feels what it is
        boolean changed = legs.getReplans() > replans;
        replans = legs.getReplans();
        if (changed && ant.onGround() && !ant.isClimbing() && ant.tickCount - feltAt >= FEELS_AGAIN) {
            feel();
            return;
        }
        if (leg == Leg.NEW_LAND) {
            if (legs.isDone()) {
                leg = Leg.HOME;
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
            if (raid != null && went >= TURNS_OFF_FROM && !ant.hasFullMandibles() && ant.level() instanceof ServerLevel level) {
                raid.cameHome(level);
            }
            went = 0;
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
        SmellTrail smells = trail;
        if (legs.moveTo(way.getLast(), 1.0, (a, b, kind) -> smells.smellsAt(b.cell()) ? 0.0 : BESIDE_IT)) {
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

    /** Ground all the way between the two, with no water and no cliff in it. */
    private boolean groundBetween(BlockPos a, BlockPos b) {
        int steps = Math.max(Math.abs(b.getX() - a.getX()), Math.abs(b.getZ() - a.getZ()));
        BlockPos at = a;
        for (int i = 1; i <= steps; i++) {
            BlockPos next = DriverGround.nearest(ant.level(), BlockPos.containing(a.getX() + 0.5 + (b.getX() - a.getX()) * i / (double) steps, at.getY(),
                    a.getZ() + 0.5 + (b.getZ() - a.getZ()) * i / (double) steps));
            if (next == null || Math.abs(next.getY() - at.getY()) > 2) {
                return false;
            }
            at = next;
        }
        return true;
    }

    /** What it costs to be beside the line between the two: without it the legs go along one side of the blocks and then the other. */
    private static AntPathFinder.StepCosts straight(BlockPos a, BlockPos b) {
        double x = b.getX() - a.getX(), z = b.getZ() - a.getZ(), long_ = Math.max(1.0, Math.sqrt(x * x + z * z));
        return (from, to, kind) -> OFF_THE_LINE * Math.abs((to.cell().getX() - a.getX()) * z - (to.cell().getZ() - a.getZ()) * x) / long_;
    }

    /** A little way on, more or less the way the trail brought her here, or straight out of the nest's hole. False if she finds no ground to go to. */
    private boolean onIntoNewLand(BlockPos stands) {
        Direction out = inNest(stands) ? raid.outward((ServerLevel) ant.level()) : null;
        BlockPos here = out == null ? stands : trail.home();
        List<BlockPos> back = trail.along(here, false, AHEAD, ant.level().getGameTime(), ant.getRandom());
        BlockPos from = back.isEmpty() ? here : back.getLast();
        double way = out != null ? Math.atan2(out.getStepZ(), out.getStepX()) : from.getX() == here.getX() && from.getZ() == here.getZ() ? ant.getRandom().nextDouble() * Math.PI * 2.0
                : Math.atan2(here.getZ() - from.getZ(), here.getX() - from.getX());
        for (int i = 0; i < 4; i++) {
            double angle = way + Math.toRadians(Mth.nextDouble(ant.getRandom(), -TURNS_OFF, TURNS_OFF) * (1.0 + 0.5 * i));
            double far = raid == null ? Mth.nextDouble(ant.getRandom(), LEAST_ON, MOST_ON) : Mth.nextDouble(ant.getRandom(), RAID_LEAST_ON, RAID_MOST_ON);
            BlockPos to = DriverGround.nearest(ant.level(), BlockPos.containing(here.getX() + 0.5 + Math.cos(angle) * far, here.getY(), here.getZ() + 0.5 + Math.sin(angle) * far));
            if (to == null || trail.smellsAt(to) || Math.abs(to.getY() - here.getY()) > 2 || !groundBetween(here, to)
                    || raid != null && raid.foeNear((ServerLevel) ant.level(), to)) {
                continue;
            }
            var legs = ant.getNavigator();
            if (legs.moveTo(to, 1.0, straight(here, to)) && legs.getPlannedRoute() != null && legs.getPlannedRoute().size() <= MOST_STEPS) {
                return true;
            }
            legs.stop();
            return false; // (one search that led nowhere is enough)
        }
        return false;
    }
}
