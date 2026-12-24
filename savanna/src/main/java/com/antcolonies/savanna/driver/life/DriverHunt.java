package com.antcolonies.savanna.driver.life;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.nav.Route;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.entity.DriverAntEntity;

import net.minecraft.tags.BlockTags;
import net.minecraft.core.BlockPos;
import com.antcolonies.savanna.registry.TreeBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The hunt at dusk ({@code docs/plans/driver-ants-game/nest-plan.md}, 4.5): the colony part {@code driver_hunt}. One
 * trail, planned once: a short leg from each open hole to a joining point before the tree, and one leg on to where they
 * search. Everybody walks that same way out, and the same way back with a crumb ({@link DriverTrailGoal} is one ant's part).
 * Not saved: after a load whoever is out walks home by herself, and if it is still night a new hunt sets out.
 */
public final class DriverHunt {
    /** Out from this time of day, home from that (Minecraft's day of 24,000 ticks; dusk to first light, still in light at the start). */
    static final int OUT_FROM = 11000, HOME_FROM = 22300;
    /** So many stay at home besides the diggers, and in a colony of 20 (my picks). */
    private static final int STAY = 12, STAY_SMALL = 8;
    /** The joining point lies this far before the tree, the search 8 to 12 blocks beyond (blocks). */
    private static final int JOIN = 3, NEAR = 8, FAR = 12;
    /** Within so many blocks of the end they search. */
    static final int SEARCH = 3;
    /** An ant sets out every so many ticks. */
    private static final int EVERY = 5;
    /** No place or way found: they look again after this long (seconds). */
    private static final int LOOK_AGAIN = 30;
    /** The trail's ground lies at most so far over or under the nest's (blocks). */
    private static final int RISES = 5;
    /** Another colony's middle is left at least this far away (blocks). */
    private static final int FOES = 24;
    /** An ant not heard of for this long (ticks) is out of the hunt. */
    private static final int FORGET = 100;

    /** The ways of one hole: out to the search, and home from it. */
    record Ways(Route out, Route home) {
    }

    private final Colony colony;
    /** Who is out, and when she was last heard of. */
    private final Map<UUID, Long> out = new HashMap<>();
    private final Map<Integer, Ways> ways = new HashMap<>();
    @Nullable
    private BlockPos search;
    private long nextOut, planAgain;
    private int turn, brought, holesOpen;
    private boolean on;
    /** Why there is no trail, for whoever looks. */
    private String whyNot = "";

    public DriverHunt(Colony colony) {
        this.colony = colony;
    }

    public static Optional<DriverHunt> of(Colony colony) {
        return colony.part(SavannaParts.DRIVER_HUNT);
    }

    public boolean isOut(UUID ant) {
        return out.containsKey(ant);
    }

    /** From the first ant out to the last one home. */
    public boolean isOn() {
        return on || !out.isEmpty();
    }

    /** Whether they still go out and search; else everybody heads home. */
    boolean goesOut() {
        return on;
    }

    @Nullable
    BlockPos search() {
        return search;
    }

    @Nullable
    Ways ways(int hole) {
        return ways.get(hole);
    }

    /** The open hole whose way home is the shortest. */
    int homeHole() {
        return ways.entrySet().stream().min(java.util.Comparator.comparingDouble(way -> way.getValue().home().cost())).map(Map.Entry::getKey).orElse(-1);
    }

    public void tick(ServerLevel level) {
        long now = level.getGameTime();
        out.values().removeIf(heard -> now - heard > FORGET);
        DriverHome home = DriverHome.of(colony).orElse(null);
        DriverPlan plan = home == null ? null : home.plan();
        long time = colony.timeOfDay(level) % 24000L;
        boolean may = plan != null && home.roomReady() && time >= OUT_FROM && time < HOME_FROM;
        int open = plan == null ? 0 : (home.holeOpen(DriverPlan.LEFT) ? 1 : 0) | (home.holeOpen(DriverPlan.RIGHT) ? 2 : 0);
        if (!may) {
            on = false;
            if (out.isEmpty()) {
                ways.clear();
                search = null;
                planAgain = 0;
            }
            return;
        }
        if ((ways.isEmpty() || open != holesOpen) && now >= planAgain) {
            holesOpen = open;
            planAgain = now + LOOK_AGAIN * 20L;
            ways.clear(); // (no way any more: everybody heads home, and they look again a little later)
            lay(level, home, plan);
        }
        on = !ways.isEmpty();
    }

    /** One ant asks to set out: the hole she takes, -1 if not now. */
    int setOut(ServerLevel level, DriverAntEntity ant, DriverHome home) {
        long now = level.getGameTime();
        if (!on || now < nextOut || isOut(ant.getUUID())) {
            return -1;
        }
        List<AbstractAntEntity> members = colony.population().realMembers(level);
        int real = members.size(), digging = (int) members.stream().filter(member -> home.isWorking(member.getUUID())).count();
        if (real - digging - out.size() <= (real <= 25 ? STAY_SMALL : STAY)) {
            return -1;
        }
        nextOut = now + EVERY;
        out.put(ant.getUUID(), now);
        return nextHole();
    }

    /** The holes in turn. */
    int nextHole() {
        List<Integer> holes = new ArrayList<>(ways.keySet());
        return holes.isEmpty() ? -1 : holes.get(turn++ % holes.size());
    }

    void heard(DriverAntEntity ant) {
        out.computeIfPresent(ant.getUUID(), (id, before) -> ant.level().getGameTime());
    }

    void isHome(DriverAntEntity ant) {
        out.remove(ant.getUUID());
    }

    void brought() {
        brought++;
    }

    // --- the trail ---

    /** Looks for a place to search and plans the ways there and back. */
    private void lay(ServerLevel level, DriverHome home, DriverPlan plan) {
        RandomSource random = colony.random();
        for (int attempt = 0; attempt < 8; attempt++) {
            BlockPos to = search;
            if (to == null || attempt > 0) {
                double angle = Math.toRadians(plan.front().toYRot() + (random.nextDouble() - 0.5) * 120.0), far = JOIN + NEAR + random.nextDouble() * (FAR - NEAR);
                int x = (int) Math.floor(plan.ground().getX() + 0.5 - Math.sin(angle) * far), z = (int) Math.floor(plan.ground().getZ() + 0.5 + Math.cos(angle) * far);
                if (!LandReady.at(level, x, z)) {
                    continue;
                }
                to = groundAt(level, new BlockPos(x, plan.ground().getY(), z));
            }
            if (to == null || foeNear(level, to)) {
                whyNot = to == null ? "no ground to search on" : to.toShortString() + " is near another colony";
                continue;
            }
            Map<Integer, Ways> found = ways(level, home, plan, to);
            if (!found.isEmpty()) {
                ways.putAll(found);
                search = to;
                whyNot = "";
                SavannaMod.LOGGER.debug("[driver-hunt] {} holes, the trail goes to {}", found.size(), to.toShortString());
                return;
            }
        }
    }

    /** The ground in this column, near the height given: never a branch of the tree over it. Null: none to stand on. */
    @Nullable
    static BlockPos groundAt(Level level, BlockPos at) {
        LevelCellMap map = new LevelCellMap(level);
        for (int y = RISES; y >= -RISES; y--) {
            BlockPos cell = at.above(y);
            if (isGround(level, map, cell)) {
                return cell;
            }
        }
        return null;
    }

    /** The same, but the one nearest to the height given: under a roof the floor, not the roof. */
    @Nullable
    public static BlockPos groundNear(Level level, BlockPos at) {
        LevelCellMap map = new LevelCellMap(level);
        for (int y = 0; y <= RISES; y++) {
            if (isGround(level, map, at.above(y))) {
                return at.above(y);
            }
            if (isGround(level, map, at.below(y))) {
                return at.below(y);
            }
        }
        return null;
    }

    private static boolean isGround(Level level, LevelCellMap map, BlockPos cell) {
        return map.isOpen(cell) && map.isSolidFace(cell.below(), Direction.UP) && !level.getBlockState(cell.below()).is(TreeBlocks.TREE_WOOD)
                && !level.getBlockState(cell.below()).is(BlockTags.LOGS) && !level.getBlockState(cell.below()).is(BlockTags.LEAVES);
    }

    private boolean foeNear(ServerLevel level, BlockPos to) {
        return ColonyManager.get(level).getColonies().stream().anyMatch(other -> other != colony && other.getCenter().distSqr(to) < FOES * FOES);
    }

    private Map<Integer, Ways> ways(ServerLevel level, DriverHome home, DriverPlan plan, BlockPos to) {
        LevelCellMap map = new LevelCellMap(level);
        BlockPos before = plan.cell(0, 0, 1 + JOIN);
        BlockPos join = groundAt(level, before);
        if (join == null) {
            whyNot = "no ground before the tree at " + before.toShortString();
            return Map.of();
        }
        Route far = leg(map, join, to, Set.of()), back = far == null ? null : leg(map, to, join, Set.copyOf(far.cells()));
        Map<Integer, Ways> found = new HashMap<>();
        if (back == null) {
            whyNot = "no way " + (far == null ? "out" : "back") + " between " + join.toShortString() + " and " + to.toShortString();
            return found;
        }
        for (int hole : new int[] {DriverPlan.LEFT, DriverPlan.RIGHT}) {
            if (!home.holeOpen(hole)) {
                continue;
            }
            Route from = leg(map, plan.door(hole), join, Set.of());
            Route in = from == null ? null : leg(map, join, plan.door(hole), Set.copyOf(from.cells()));
            if (in == null) {
                whyNot = "no way " + (from == null ? "out" : "home") + " between " + plan.door(hole).toShortString() + " and " + join.toShortString();
            } else {
                found.put(hole, new Ways(joined(from, far), joined(back, in)));
            }
        }
        return found;
    }

    /** A way over floors only, along {@code trail} where it can. */
    @Nullable
    private static Route leg(LevelCellMap map, BlockPos from, BlockPos to, Set<BlockPos> trail) {
        AntPathFinder.StepCosts costs = (a, b, kind) -> !b.isFloor() ? 4.0 : trail.isEmpty() || trail.contains(b.cell()) ? 0.0 : 2.0;
        List<Foothold> starts = AntPathFinder.footholdsIn(map, from).stream().filter(Foothold::isFloor).collect(Collectors.toList());
        return starts.isEmpty() ? null : AntPathFinder.find(map, starts, at -> at.isFloor() && at.cell().equals(to), to, AntPathFinder.DEFAULT_MAX_EXPANSIONS, costs);
    }

    private static Route joined(Route first, Route then) {
        List<Route.Step> steps = new ArrayList<>(first.steps());
        steps.addAll(then.steps().subList(1, then.size()));
        return new Route(steps, first.cost() + then.cost());
    }

    /** Where the trail runs now, for whoever looks (tests, films): the first open hole's way out. */
    public List<BlockPos> trail() {
        return ways.values().stream().findFirst().map(way -> way.out().cells()).orElse(List.of());
    }

    public String describe() {
        return (isOn() ? out.size() + " out hunting" + (on ? "" : ", heading home") + (search == null ? "" : ", searching round " + search.toShortString()) : "nobody hunting" + (whyNot.isEmpty() ? "" : " (" + whyNot + ")"))
                + ", " + brought + " crumbs brought home";
    }
}
