package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestAnts;
import com.antcolonies.gametest.TestWatch;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaEntities;
import java.util.List;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.Route;
import com.antcolonies.nav.StepKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The legs, walked by savanna insects (the harvester removal, 2026-11-23: these were the harvester worker's
 * {@code NavigationTests}; the rules are the shared navigator's and path finder's, so they moved here whole). A Matabele
 * minor walks every scene; where a rule depends on the body's size (pits, edges, walls, ceilings) a termite worker, a
 * third as long, walks it too; the queen's walk is the Matabele queen's, the biggest and slowest body.
 *
 * <p>The ground is a ready-made nest: a 3-deep shaft in the middle of the test area, then four levels joined by a
 * spiral staircase, each a tunnel going east and a room at the end. Over its hole some scenes pile a stepped heap of
 * soil (the shape of the harvester's hill, kept as ground to climb: three blocks high next to the hole, falling to
 * one at its rim).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class LegsTests {
    private static final int SURFACE = 12;
    private static final int MIDDLE = 12;
    /** The stepped heap over the nest's hole reaches this far from it. */
    private static final int HEAP_RADIUS = 3;

    /** How high the heap is this far from the hole (0: no heap there; the hole itself stays open). */
    private static int heapHeightAt(int dx, int dz) {
        int distanceSquared = dx * dx + dz * dz;
        if (distanceSquared == 0) {
            return 0;
        }
        if (distanceSquared <= 2) {
            return 3;
        }
        return distanceSquared <= 5 ? 2 : distanceSquared <= 10 ? 1 : 0;
    }

    /**
     * The test kit's {@code TestIsolation.relative} is the true opposite of {@code helper.absolutePos} (BUGS 642): a block
     * set at a relative place is found there again, while Minecraft's own {@code relativePos} gives its mirror about the
     * test's corner in our unturned tests (checked too, so a Minecraft update that fixes it shows here).
     */
    @GameTest(template = "arena", timeoutTicks = 20)
    public static void relativePlacesComeBackWhereTheyWerePut(GameTestHelper helper) {
        for (BlockPos rel : List.of(new BlockPos(3, SURFACE + 1, 5), new BlockPos(17, SURFACE + 2, 2), new BlockPos(0, 1, 0))) {
            helper.setBlock(rel, Blocks.GOLD_BLOCK);
            BlockPos world = helper.absolutePos(rel);
            helper.assertTrue(helper.getLevel().getBlockState(world).is(Blocks.GOLD_BLOCK), "no block where absolutePos said " + rel);
            helper.assertTrue(com.antcolonies.gametest.TestIsolation.relative(helper, world).equals(rel),
                    rel + " came back as " + com.antcolonies.gametest.TestIsolation.relative(helper, world));
            helper.assertTrue(helper.absolutePos(com.antcolonies.gametest.TestIsolation.relative(helper, world)).equals(world),
                    "absolutePos(relative(" + world + ")) is not " + world);
            BlockPos minecrafts = helper.relativePos(world); // only here, to show the fault BUGS 642 works round
            helper.assertTrue(minecrafts.equals(new BlockPos(-rel.getX(), rel.getY(), -rel.getZ())),
                    "Minecraft's relativePos no longer mirrors " + rel + " (gives " + minecrafts + "): BUGS 642's note may be out of date");
        }
        helper.succeed();
    }

    /** The queen (bigger and slower than a worker) walks from the seed store up the shaft to the surface and back down. */
    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true)
    public static void queenWalksFromTheRoomUpToTheSurfaceAndBackDown(GameTestHelper helper) {
        buildNest(helper);
        AbstractAntEntity ant = helper.spawnWithNoFreeWill(SavannaEntities.MATABELE_QUEEN.get(), MIDDLE + 8, SURFACE - 3, MIDDLE + 2);
        BlockPos up = helper.absolutePos(new BlockPos(MIDDLE + 3, SURFACE, MIDDLE + 2));
        BlockPos down = helper.absolutePos(new BlockPos(MIDDLE + 8, SURFACE - 3, MIDDLE - 2));
        boolean[] wentUp = {false};
        helper.runAfterDelay(10, () -> ant.getNavigator().moveTo(up, 1.0));
        watch(helper, ant);
        helper.succeedWhen(() -> {
            if (!wentUp[0] && helper.getTick() > 20 && ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && ant.blockPosition().equals(up)) {
                wentUp[0] = true;
                ant.getNavigator().moveTo(down, 1.0);
            }
            helper.assertTrue(wentUp[0], "the queen has not reached the surface yet");
            helper.assertTrue(ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && ant.blockPosition().equals(down),
                    "the queen has not gone back down to the room yet");
        });
    }

    /**
     * Regression test for a crash: the route was only the cell the ant already stood in, and the ant then left that cell.
     * And (the navigator tidy-up, 2026-10-16) an ant walking a route a mind handed it ({@code follow}, later a trail or a
     * marching column) that is moved off it gets back onto it where it left it and goes on along it, instead of walking
     * straight to its end: the route goes round three sides of a square, and the ant is moved far off half way along.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void antToldToGoToItsOwnCellSurvivesBeingMovedAway(GameTestHelper helper) {
        antToldToGoToItsOwnCellSurvivesBeingMovedAway(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    private static void antToldToGoToItsOwnCellSurvivesBeingMovedAway(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        AbstractAntEntity ant = TestAnts.lone(helper, body, MIDDLE + 5, SURFACE, MIDDLE + 5);
        BlockPos goal = helper.absolutePos(new BlockPos(MIDDLE + 5, SURFACE, MIDDLE + 5));
        helper.runAfterDelay(10, () -> {
            ant.getNavigator().moveTo(ant.blockPosition(), 1.0);
            ant.setPos(ant.getX() + 1.6, ant.getY(), ant.getZ()); // out of the cell before the first step
        });
        // Three sides of a square: 3 east, 3 south, 3 west.
        int x0 = MIDDLE - 7;
        int z0 = MIDDLE + 6;
        List<Route.Step> steps = new java.util.ArrayList<>();
        steps.add(new Route.Step(Foothold.floor(helper.absolutePos(new BlockPos(x0, SURFACE, z0))), StepKind.START));
        int[][] moves = {{1, 0}, {1, 0}, {1, 0}, {0, 1}, {0, 1}, {0, 1}, {-1, 0}, {-1, 0}, {-1, 0}};
        int x = x0;
        int z = z0;
        for (int[] move : moves) {
            x += move[0];
            z += move[1];
            steps.add(new Route.Step(Foothold.floor(helper.absolutePos(new BlockPos(x, SURFACE, z))), StepKind.WALK));
        }
        Route square = new Route(steps, 9.0);
        BlockPos farCorner = helper.absolutePos(new BlockPos(x0 + 3, SURFACE, z0 + 3));
        AbstractAntEntity follower = TestAnts.lone(helper, body, x0, SURFACE, z0);
        boolean[] movedOff = {false};
        boolean[] atFarCorner = {false};
        helper.runAfterDelay(10, () -> helper.assertTrue(follower.getNavigator().follow(square, 1.0), "no way onto the route " + square));
        helper.onEachTick(() -> {
            if (!movedOff[0] && helper.getTick() > 10 && follower.getNavigator().getNextWaypoint() == 2) {
                // Half way along the first side: put it 4 blocks west of the route's start, nearer the end than the far corner.
                BlockPos off = helper.absolutePos(new BlockPos(x0 - 4, SURFACE, z0 + 2));
                follower.setPos(off.getX() + 0.5, off.getY(), off.getZ() + 0.5);
                movedOff[0] = true;
            }
            if (movedOff[0] && follower.blockPosition().equals(farCorner)) {
                atFarCorner[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && ant.blockPosition().equals(goal) && helper.getTick() > 20,
                    "the ant has not walked back to its cell yet");
            helper.assertTrue(movedOff[0], "the follower was not moved off its route yet");
            helper.assertTrue(follower.getNavigator().isDone(), "the follower has not finished its route yet");
            helper.assertTrue(!follower.getNavigator().hasFailed() && follower.blockPosition().equals(square.end().cell()),
                    "the follower did not get to the end of its route");
            helper.assertTrue(atFarCorner[0], "the follower walked straight to the end of its route instead of back onto it");
        });
    }

    /**
     * Two one-block pits in the ground: an ant at the bottom of one must climb out over its wall, and an ant that plans
     * its route while still in the air above the other falls in on its way and climbs out too.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void antsClimbOutOfAOneBlockPit(GameTestHelper helper) {
        antsClimbOutOfAOneBlockPit(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    /** The same with a termite worker (a body a third as long: the edges, walls and ceilings must hold for both). */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void antsClimbOutOfAOneBlockPitAsATermiteWorker(GameTestHelper helper) {
        antsClimbOutOfAOneBlockPit(helper, SavannaEntities.TERMITE_WORKER.get());
    }

    private static void antsClimbOutOfAOneBlockPit(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        helper.setBlock(MIDDLE + 6, SURFACE - 1, MIDDLE + 9, Blocks.AIR);
        helper.setBlock(MIDDLE - 6, SURFACE - 1, MIDDLE + 9, Blocks.AIR);
        AbstractAntEntity inPit = TestAnts.lone(helper, body, MIDDLE + 6.5F, (float) (SURFACE - 1), MIDDLE + 9.5F);
        AbstractAntEntity abovePit = TestAnts.lone(helper, body, MIDDLE - 5.5F, (float) SURFACE, MIDDLE + 9.5F);
        BlockPos goal = helper.absolutePos(new BlockPos(MIDDLE + 3, SURFACE, MIDDLE + 9));
        BlockPos otherGoal = helper.absolutePos(new BlockPos(MIDDLE - 3, SURFACE, MIDDLE + 9));
        helper.runAfterDelay(1, () -> abovePit.getNavigator().moveTo(otherGoal, 1.0));
        helper.runAfterDelay(10, () -> inPit.getNavigator().moveTo(goal, 1.0));
        watch(helper, inPit);
        TestWatch.watch(helper, abovePit, false);
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 20, "not started yet");
            helper.assertTrue(inPit.getNavigator().isDone() && !inPit.getNavigator().hasFailed() && inPit.blockPosition().equals(goal),
                    "the ant has not climbed out of the pit yet");
            helper.assertTrue(abovePit.getNavigator().isDone() && !abovePit.getNavigator().hasFailed() && abovePit.blockPosition().equals(otherGoal),
                    "the ant that fell in has not climbed out of the pit yet");
        });
    }

    /**
     * One ant on every surface cell (flat ground and every step of the hill) around the finished hill, each somewhere
     * inside its cell, all sent into the food store at the same time: every one of them must get there, and none may
     * take much longer than the others.
     */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true)
    public static void antsFromAllAroundTheHillReachTheFoodStore(GameTestHelper helper) {
        antsFromAllAroundTheHillReachTheFoodStore(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    private static void antsFromAllAroundTheHillReachTheFoodStore(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        scan(helper, body, 2L, true, false, false);
    }

    /**
     * The same on bumpy ground (single blocks piled on the grass and single grass blocks missing) with a hill that is
     * only partly built (some blocks of its top layers are missing).
     */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true)
    public static void antsOnBumpyGroundOverAHalfBuiltHillReachTheFoodStore(GameTestHelper helper) {
        antsOnBumpyGroundOverAHalfBuiltHillReachTheFoodStore(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    private static void antsOnBumpyGroundOverAHalfBuiltHillReachTheFoodStore(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        scan(helper, body, 3L, true, true, true);
    }

    /** The cell an ant stands in on top of the highest solid block in this column. */
    private static int standingY(GameTestHelper helper, int x, int z) {
        for (int y = SURFACE + 4; y > 0; y--) {
            if (!helper.getBlockState(new BlockPos(x, y - 1, z)).getCollisionShape(helper.getLevel(), BlockPos.ZERO).isEmpty()) {
                return y;
            }
        }
        return 1;
    }

    private static void scan(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body, long seed, boolean anywhereInCell, boolean bumpy, boolean gappyHill) {
        helper.getLevel().getServer().tickRateManager().setTickRate(2000.0F);
        buildNest(helper);
        java.util.Random random = new java.util.Random(seed);
        if (bumpy) {
            for (int dx = -11; dx <= 11; dx++) {
                for (int dz = -11; dz <= 11; dz++) {
                    if (Math.abs(dx) <= HEAP_RADIUS + 1 && Math.abs(dz) <= HEAP_RADIUS + 1) {
                        continue; // the hill keeps flat ground around it
                    }
                    double roll = random.nextDouble();
                    if (roll < 0.12) {
                        helper.setBlock(MIDDLE + dx, SURFACE, MIDDLE + dz, Blocks.DIRT);
                    } else if (roll < 0.20) {
                        helper.setBlock(MIDDLE + dx, SURFACE - 1, MIDDLE + dz, Blocks.AIR);
                    }
                }
            }
        }
        buildHill(helper);
        if (gappyHill) {
            for (int dx = -HEAP_RADIUS; dx <= HEAP_RADIUS; dx++) {
                for (int dz = -HEAP_RADIUS; dz <= HEAP_RADIUS; dz++) {
                    int height = heapHeightAt(dx, dz);
                    if (height > 1 && random.nextDouble() < 0.35) {
                        helper.setBlock(MIDDLE + dx, SURFACE + height - 1, MIDDLE + dz, Blocks.AIR);
                    }
                }
            }
        }
        NestPlan.Chamber store = chambers(helper).get(0);
        BlockPos goal = store.center();
        // An insect with a real size keeps a gap to the others (no stacking), so 440 of them cannot all end in the one goal
        // cell: once it is full the navigator ends a walk on the nearest free spot round it (the crowd spills into the
        // room). Arrived is: the walk done, standing in the store room or the end of its tunnel.
        java.util.Set<BlockPos> storeRoom = new java.util.HashSet<>(store.cells());
        storeRoom.addAll(store.room());
        storeRoom.add(store.tunnelEnd());
        List<AbstractAntEntity> ants = new java.util.ArrayList<>();
        List<String> starts = new java.util.ArrayList<>();
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                if (dx == 0 && dz == 0) {
                    continue; // the hole itself
                }
                int y = standingY(helper, MIDDLE + dx, MIDDLE + dz);
                float fx = MIDDLE + dx + (anywhereInCell ? 0.2F + 0.6F * random.nextFloat() : 0.5F);
                float fz = MIDDLE + dz + (anywhereInCell ? 0.2F + 0.6F * random.nextFloat() : 0.5F);
                ants.add(TestAnts.lone(helper, body, fx, (float) y, fz));
                starts.add(dx + "," + dz + " y" + y);
            }
        }
        long[] arrived = new long[ants.size()];
        helper.runAfterDelay(10, () -> {
            for (AbstractAntEntity ant : ants) {
                ant.getNavigator().moveTo(goal, 1.0);
            }
        });
        helper.onEachTick(() -> {
            if (helper.getTick() <= 10) {
                return;
            }
            for (int i = 0; i < ants.size(); i++) {
                AbstractAntEntity ant = ants.get(i);
                if (arrived[i] == 0 && ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && storeRoom.contains(ant.blockPosition())) {
                    arrived[i] = helper.getTick();
                }
            }
        });
        helper.runAfterDelay(3000, () -> {
            long slowest = 0;
            int late = 0;
            for (int i = 0; i < ants.size(); i++) {
                if (arrived[i] == 0 || arrived[i] > 700) {
                    late++;
                    SavannaMod.LOGGER.info("[scan {}] ant from {} {} (arrived at tick {}, now at {}, route failed {})", seed, starts.get(i),
                            arrived[i] == 0 ? "NEVER ARRIVED" : "was slow", arrived[i],
                            ants.get(i).position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO))),
                            ants.get(i).getNavigator().hasFailed());
                    var navigator = ants.get(i).getNavigator();
                    SavannaMod.LOGGER.info("[scan {}]   cell {} next waypoint {} climbing {} route {}", seed,
                            ants.get(i).blockPosition().subtract(helper.absolutePos(BlockPos.ZERO)).toShortString(), navigator.getNextWaypoint(),
                            navigator.isClimbing(), navigator.getRoute() == null ? "none" : relative(helper, navigator.getRoute()));
                }
                slowest = Math.max(slowest, arrived[i]);
            }
            SavannaMod.LOGGER.info("[scan {}] {} ants, {} late or lost, slowest arrival at tick {}", seed, ants.size(), late, slowest);
            helper.assertTrue(late == 0, late + " of " + ants.size() + " ants were late or never arrived");
            helper.succeed();
        });
    }

    /** The complete ant hill around the entrance (the hole at MIDDLE, MIDDLE stays open). */
    private static void buildHill(GameTestHelper helper) {
        for (int dx = -HEAP_RADIUS; dx <= HEAP_RADIUS; dx++) {
            for (int dz = -HEAP_RADIUS; dz <= HEAP_RADIUS; dz++) {
                for (int h = 0; h < heapHeightAt(dx, dz); h++) {
                    helper.setBlock(MIDDLE + dx, SURFACE + h, MIDDLE + dz, Blocks.DIRT);
                }
            }
        }
    }

    private static void buildNest(GameTestHelper helper) {
        for (int x = 0; x < 25; x++) {
            for (int z = 0; z < 25; z++) {
                for (int y = 0; y < SURFACE - 1; y++) {
                    helper.setBlock(x, y, z, Blocks.DIRT);
                }
                helper.setBlock(x, SURFACE - 1, z, Blocks.GRASS_BLOCK);
            }
        }
        for (int y = SURFACE - 3; y < SURFACE; y++) {
            helper.setBlock(MIDDLE, y, MIDDLE, Blocks.AIR); // shaft
        }
        for (NestPlan.Chamber chamber : chambers(helper)) {
            for (BlockPos cell : chamber.cells()) {
                helper.setBlock(cell.subtract(helper.absolutePos(BlockPos.ZERO)), Blocks.AIR); // tunnels and rooms
            }
        }
    }

    /** The four levels of the ready-made nest: the food store (east of the shaft), the nursery, the queen's room and the refuse chamber. */
    private static List<NestPlan.Chamber> chambers(GameTestHelper helper) {
        BlockPos bottom = helper.absolutePos(new BlockPos(MIDDLE, SURFACE - 3, MIDDLE));
        return NestPlan.chambers(bottom, Direction.EAST, NestPlan.MAX_LEVELS);
    }

    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void antWalksFromTheSurfaceDownToTheDeepestRoom(GameTestHelper helper) {
        antWalksFromTheSurfaceDownToTheDeepestRoom(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    private static void antWalksFromTheSurfaceDownToTheDeepestRoom(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        AbstractAntEntity ant = TestAnts.lone(helper, body, MIDDLE - 3, SURFACE, MIDDLE + 3);
        BlockPos goal = chambers(helper).get(3).center();
        helper.runAfterDelay(10, () -> ant.getNavigator().moveTo(goal, 1.0));
        watch(helper, ant);
        helper.succeedWhen(() -> helper.assertTrue(
                ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && ant.blockPosition().equals(goal) && helper.getTick() > 20,
                "the ant has not reached the deepest room yet"));
    }

    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void antWalksFromTheQueensRoomDownToTheRefuseChamberAndBack(GameTestHelper helper) {
        antWalksFromTheQueensRoomDownToTheRefuseChamberAndBack(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    private static void antWalksFromTheQueensRoomDownToTheRefuseChamberAndBack(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        BlockPos start = chambers(helper).get(2).center().subtract(helper.absolutePos(BlockPos.ZERO));
        AbstractAntEntity ant = TestAnts.lone(helper, body, start.getX(), start.getY(), start.getZ());
        BlockPos deep = chambers(helper).get(3).center();
        BlockPos back = chambers(helper).get(2).center();
        boolean[] wentDown = {false};
        helper.runAfterDelay(10, () -> ant.getNavigator().moveTo(deep, 1.0));
        watch(helper, ant);
        helper.succeedWhen(() -> {
            if (!wentDown[0] && ant.getNavigator().isDone() && ant.blockPosition().equals(deep)) {
                wentDown[0] = true;
                ant.getNavigator().moveTo(back, 1.0);
            }
            helper.assertTrue(wentDown[0] && ant.getNavigator().isDone() && !ant.getNavigator().hasFailed()
                    && ant.blockPosition().equals(back), "the ant has not been down and back yet");
        });
    }

    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void antWalksFromTheDeepestRoomUpToTheSurface(GameTestHelper helper) {
        antWalksFromTheDeepestRoomUpToTheSurface(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    private static void antWalksFromTheDeepestRoomUpToTheSurface(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        BlockPos start = chambers(helper).get(3).center().subtract(helper.absolutePos(BlockPos.ZERO));
        AbstractAntEntity ant = TestAnts.lone(helper, body, start.getX(), start.getY(), start.getZ());
        BlockPos goal = helper.absolutePos(new BlockPos(MIDDLE + 3, SURFACE, MIDDLE + 2));
        helper.runAfterDelay(10, () -> ant.getNavigator().moveTo(goal, 1.0));
        watch(helper, ant);
        helper.succeedWhen(() -> helper.assertTrue(
                ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && ant.blockPosition().equals(goal) && helper.getTick() > 20,
                "the ant has not climbed out of the deepest room yet"));
    }

    /**
     * Climbs from the middle of every room out through the finished hill, four ants from each room at once, each to a
     * place on another side of it (so every side the hill can be left over is tried): the whole way up must be steady,
     * with no stalls and no hanging in mid-air.
     */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void antsClimbFromEveryRoomThroughTheFinishedHill(GameTestHelper helper) {
        antsClimbFromEveryRoomThroughTheFinishedHill(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    private static void antsClimbFromEveryRoomThroughTheFinishedHill(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        buildHill(helper);
        int[][] goals = {{5, 0}, {-5, 0}, {0, 5}, {0, -5}};
        List<AbstractAntEntity> ants = new java.util.ArrayList<>();
        List<BlockPos> targets = new java.util.ArrayList<>();
        List<String> rooms = new java.util.ArrayList<>();
        for (int level = 0; level < NestPlan.MAX_LEVELS; level++) {
            BlockPos start = chambers(helper).get(level).center().subtract(helper.absolutePos(BlockPos.ZERO));
            for (int[] goal : goals) {
                ants.add(TestAnts.lone(helper, body, start.getX(), start.getY(), start.getZ()));
                targets.add(helper.absolutePos(new BlockPos(MIDDLE + goal[0], SURFACE, MIDDLE + goal[1])));
                rooms.add("room " + level);
            }
        }
        helper.runAfterDelay(10, () -> {
            for (int i = 0; i < ants.size(); i++) {
                boolean found = ants.get(i).getNavigator().moveTo(targets.get(i), 1.0);
                SavannaMod.LOGGER.info("[nav-test] #{} route found: {} -> {}", ants.get(i).getId(), found,
                        ants.get(i).getNavigator().getRoute() == null ? "none" : relative(helper, ants.get(i).getNavigator().getRoute()));
            }
        });
        for (AbstractAntEntity ant : ants) {
            TestWatch.watch(helper, ant, ant == ants.get(0));
            trackSteadiness(helper, ant);
        }
        helper.succeedWhen(() -> {
            for (int i = 0; i < ants.size(); i++) {
                // Four ants share each place, and an insect with a real size keeps a gap: one that finds the cell full ends
                // its walk on the nearest free spot beside it (the same height, at most one cell off).
                BlockPos at = ants.get(i).blockPosition();
                BlockPos to = targets.get(i);
                helper.assertTrue(ants.get(i).getNavigator().isDone() && !ants.get(i).getNavigator().hasFailed()
                        && at.getY() == to.getY() && Math.abs(at.getX() - to.getX()) <= 1 && Math.abs(at.getZ() - to.getZ()) <= 1 && helper.getTick() > 20,
                        "ant " + i + " (from " + rooms.get(i) + ") has not climbed out yet");
            }
        });
    }

    /**
     * Two ants from the nursery that stay on the shaft wall: one whose walk ends in the shaft (no floor there) hangs on
     * to the wall where it is and must not fall to the bottom; one that is stopped half way up the shaft on its way out
     * (another goal takes over) keeps clinging to the wall.
     */
    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void antsStayOnTheShaftWallWhenTheirWalkEndsOrIsStopped(GameTestHelper helper) {
        antsStayOnTheShaftWallWhenTheirWalkEndsOrIsStopped(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    /** The same with a termite worker (a body a third as long: the edges, walls and ceilings must hold for both). */
    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void antsStayOnTheShaftWallWhenTheirWalkEndsOrIsStoppedAsATermiteWorker(GameTestHelper helper) {
        antsStayOnTheShaftWallWhenTheirWalkEndsOrIsStopped(helper, SavannaEntities.TERMITE_WORKER.get());
    }

    private static void antsStayOnTheShaftWallWhenTheirWalkEndsOrIsStopped(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        buildHill(helper);
        BlockPos start = chambers(helper).get(1).center().subtract(helper.absolutePos(BlockPos.ZERO));
        AbstractAntEntity ant = TestAnts.lone(helper, body, start.getX(), start.getY(), start.getZ());
        AbstractAntEntity stopped = TestAnts.lone(helper, body, start.getX(), start.getY(), start.getZ());
        BlockPos goal = helper.absolutePos(new BlockPos(MIDDLE, SURFACE - 1, MIDDLE));
        BlockPos out = helper.absolutePos(new BlockPos(MIDDLE - 5, SURFACE, MIDDLE - 2));
        long[] arrived = {-1};
        double[] stoppedAt = {Double.NaN};
        long[] stoppedTick = {0};
        helper.runAfterDelay(10, () -> ant.getNavigator().moveTo(goal, 1.0));
        helper.runAfterDelay(10, () -> stopped.getNavigator().moveTo(out, 1.0));
        TestWatch.watch(helper, ant, false);
        TestWatch.watch(helper, stopped, false);
        helper.onEachTick(() -> {
            double y = stopped.getY() - helper.absolutePos(BlockPos.ZERO).getY();
            if (Double.isNaN(stoppedAt[0]) && stopped.getNavigator().isClimbing() && y > SURFACE - 1.5 && y < SURFACE + 1) {
                stopped.getNavigator().stop();
                stoppedAt[0] = stopped.getY();
                stoppedTick[0] = helper.getTick();
            }
            if (arrived[0] < 0 && ant.getNavigator().isDone() && ant.blockPosition().equals(goal)) {
                arrived[0] = helper.getTick();
            }
            if (!Double.isNaN(stoppedAt[0])) {
                helper.assertTrue(stopped.getY() >= stoppedAt[0] - 0.05, "the stopped ant fell (from " + stoppedAt[0] + " to " + stopped.getY() + ")");
            }
            if (arrived[0] >= 0) {
                helper.assertTrue(ant.getY() >= goal.getY() - 0.01, "the ant fell out of its cell (y " + ant.getY() + ")");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(arrived[0] >= 0, "the ant has not reached the top of the shaft yet");
            helper.assertTrue(!Double.isNaN(stoppedAt[0]), "the other ant has not climbed up the shaft yet");
            helper.assertTrue(helper.getTick() >= arrived[0] + 80 && helper.getTick() >= stoppedTick[0] + 80, "waiting to see whether the ants stay up");
            helper.assertTrue(ant.getNavigator().isClimbing(), "the ant is not clinging to the wall");
        });
    }

    /**
     * Two ants hanging on a wall of the shaft, one at its top and one a cell lower (then the way out starts with a
     * straight climb), each get a new job on the far side (they have to climb out over the opposite wall): they crawl
     * over the walls and round the corners to it, and never let go to drift across the open shaft.
     */
    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void antsHangingInTheShaftCrawlRoundToTheOtherWall(GameTestHelper helper) {
        antsHangingInTheShaftCrawlRoundToTheOtherWall(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    private static void antsHangingInTheShaftCrawlRoundToTheOtherWall(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        BlockPos start = chambers(helper).get(1).center().subtract(helper.absolutePos(BlockPos.ZERO));
        int[] depths = {1, 2};
        AbstractAntEntity[] ants = new AbstractAntEntity[depths.length];
        BlockPos[] hangs = new BlockPos[depths.length];
        BlockPos[] goals = new BlockPos[depths.length];
        Direction[] clung = new Direction[depths.length];
        long[] arrived = {-1, -1};
        for (int k = 0; k < depths.length; k++) {
            ants[k] = TestAnts.lone(helper, body, start.getX(), start.getY(), start.getZ());
            hangs[k] = helper.absolutePos(new BlockPos(MIDDLE, SURFACE - depths[k], MIDDLE));
            int which = k;
            // The second waits a little, so the two are not on the same stretch of wall at once.
            helper.runAfterDelay(10 + 100 * k, () -> ants[which].getNavigator().moveTo(hangs[which], 1.0));
            TestWatch.watch(helper, ants[k], k == 0);
        }
        helper.onEachTick(() -> {
            for (int k = 0; k < depths.length; k++) {
                AbstractAntEntity ant = ants[k];
                if (arrived[k] < 0 && helper.getTick() > 12 + 100 * k && ant.getNavigator().isDone() && ant.blockPosition().equals(hangs[k])) {
                    arrived[k] = helper.getTick();
                }
                if (goals[k] == null && arrived[k] >= 0 && helper.getTick() >= arrived[k] + 30) {
                    // The wall it hangs on is the side its body is pushed furthest toward; send it out over the opposite one.
                    double dx = ant.getX() - (hangs[k].getX() + 0.5);
                    double dz = ant.getZ() - (hangs[k].getZ() + 0.5);
                    clung[k] = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
                    Direction out = clung[k].getOpposite();
                    goals[k] = helper.absolutePos(new BlockPos(MIDDLE + out.getStepX() * 4, SURFACE, MIDDLE + out.getStepZ() * 4));
                    boolean found = ant.getNavigator().moveTo(goals[k], 1.0);
                    SavannaMod.LOGGER.info("[nav-test] #{} hangs on the {} wall, sent out to the {}: route found {} -> {}", ant.getId(),
                            clung[k], out, found, ant.getNavigator().getRoute() == null ? "none" : relative(helper, ant.getNavigator().getRoute()));
                }
            }
        });
        helper.succeedWhen(() -> {
            for (int k = 0; k < depths.length; k++) {
                helper.assertTrue(goals[k] != null, "ant " + k + " has not reached its spot in the shaft yet");
                helper.assertTrue(ants[k].getNavigator().isDone() && !ants[k].getNavigator().hasFailed() && ants[k].blockPosition().equals(goals[k]),
                        "ant " + k + " (from the " + clung[k] + " wall) has not climbed out over the opposite side yet");
            }
        });
    }

    /**
     * Round the outside edge of a block standing on the ground (like the edge of a hill block), in every direction and
     * both ways round: an ant holding one side of the block goes round its vertical edge onto the next side. It must get
     * there without ever being blocked (no new plans) and without floating.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void antsGoRoundTheOutsideEdgeOfABlock(GameTestHelper helper) {
        antsGoRoundTheOutsideEdgeOfABlock(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    /** The same with a termite worker (a body a third as long: the edges, walls and ceilings must hold for both). */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void antsGoRoundTheOutsideEdgeOfABlockAsATermiteWorker(GameTestHelper helper) {
        antsGoRoundTheOutsideEdgeOfABlock(helper, SavannaEntities.TERMITE_WORKER.get());
    }

    private static void antsGoRoundTheOutsideEdgeOfABlock(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        List<AbstractAntEntity> ants = new java.util.ArrayList<>();
        List<BlockPos> ends = new java.util.ArrayList<>();
        int i = 0;
        for (Direction wall : Direction.Plane.HORIZONTAL) {
            for (Direction side : new Direction[] {wall.getClockWise(), wall.getCounterClockWise()}) {
                BlockPos block = new BlockPos(3 + (i % 4) * 5, SURFACE, 3 + (i / 4) * 16);
                helper.setBlock(block, Blocks.DIRT);
                BlockPos start = block.relative(wall.getOpposite());
                BlockPos end = start.relative(side).relative(wall);
                Route route = new Route(List.of(
                        new Route.Step(new Foothold(helper.absolutePos(start), wall), StepKind.START),
                        new Route.Step(new Foothold(helper.absolutePos(end), side.getOpposite()), StepKind.ROUND_EDGE)), 1.2);
                AbstractAntEntity ant = TestAnts.lone(helper, body, start.getX(), start.getY(), start.getZ());
                helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().follow(route, 1.0), "no way onto the route " + route));
                TestWatch.watch(helper, ant, false);
                ants.add(ant);
                ends.add(helper.absolutePos(end));
                i++;
            }
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 20, "not started yet");
            for (int k = 0; k < ants.size(); k++) {
                AbstractAntEntity ant = ants.get(k);
                helper.assertTrue(ant.getNavigator().getReplans() == 0, "ant " + k + " had to plan again (it was blocked)");
                helper.assertTrue(ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && ant.blockPosition().equals(ends.get(k)),
                        "ant " + k + " has not gone round the edge yet");
            }
        });
    }

    /**
     * An ant in the corner of the seed store climbs the wall, turns over onto the ceiling and crawls upside down to the
     * middle of the room, where it hangs on (pressed against the ceiling, not falling) after its walk ends.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void antCrawlsUpsideDownToTheMiddleOfTheRoomCeilingAndHangsThere(GameTestHelper helper) {
        antCrawlsUpsideDownToTheMiddleOfTheRoomCeilingAndHangsThere(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    /** The same with a termite worker (a body a third as long: the edges, walls and ceilings must hold for both). */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void antCrawlsUpsideDownToTheMiddleOfTheRoomCeilingAndHangsThereAsATermiteWorker(GameTestHelper helper) {
        antCrawlsUpsideDownToTheMiddleOfTheRoomCeilingAndHangsThere(helper, SavannaEntities.TERMITE_WORKER.get());
    }

    private static void antCrawlsUpsideDownToTheMiddleOfTheRoomCeilingAndHangsThere(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        NestPlan.Chamber store = chambers(helper).get(0);
        BlockPos corner = store.room().get(store.room().size() - 1).subtract(helper.absolutePos(BlockPos.ZERO));
        AbstractAntEntity ant = TestAnts.lone(helper, body, corner.getX(), corner.getY(), corner.getZ());
        Foothold goal = Foothold.ceiling(store.center());
        long[] arrived = {-1};
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(goal, 1.0), "no route to the ceiling"));
        TestWatch.watch(helper, ant, false);
        helper.succeedWhen(() -> {
            if (arrived[0] < 0 && helper.getTick() > 12 && ant.getNavigator().isDone()) {
                helper.assertTrue(!ant.getNavigator().hasFailed(), "the walk to the ceiling failed");
                arrived[0] = helper.getTick();
            }
            helper.assertTrue(arrived[0] >= 0, "the ant has not reached the middle of the ceiling yet");
            helper.assertTrue(ant.blockPosition().equals(goal.cell()), "the ant is not in the middle of the room");
            helper.assertTrue(ant.getNavigator().getSurface() == Direction.UP, "the ant is not on the ceiling");
            helper.assertTrue(!helper.getLevel().noCollision(ant, ant.getBoundingBox().move(0.0, 0.05, 0.0)),
                    "the ant is not pressed against the ceiling (y " + ant.getY() + ")");
            helper.assertTrue(helper.getTick() >= arrived[0] + 60, "waiting to see whether the ant stays up");
        });
    }

    /**
     * A block sticking out sideways from the top of a two-block pillar, in every direction: an ant on its far face goes
     * down round its bottom edge onto its underside (upside down), and from there round the side edge and up its side
     * face, without being blocked and without floating.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void antsGoUnderAnOverhangAndOutTheOtherSide(GameTestHelper helper) {
        antsGoUnderAnOverhangAndOutTheOtherSide(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    /** The same with a termite worker (a body a third as long: the edges, walls and ceilings must hold for both). */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void antsGoUnderAnOverhangAndOutTheOtherSideAsATermiteWorker(GameTestHelper helper) {
        antsGoUnderAnOverhangAndOutTheOtherSide(helper, SavannaEntities.TERMITE_WORKER.get());
    }

    private static void antsGoUnderAnOverhangAndOutTheOtherSide(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        List<AbstractAntEntity> ants = new java.util.ArrayList<>();
        List<BlockPos> ends = new java.util.ArrayList<>();
        BlockPos[] pillars = {new BlockPos(4, SURFACE, 4), new BlockPos(4, SURFACE, 20), new BlockPos(20, SURFACE, 4), new BlockPos(20, SURFACE, 20)};
        int i = 0;
        for (Direction out : Direction.Plane.HORIZONTAL) {
            BlockPos pillar = pillars[i++];
            BlockPos overhang = pillar.above().relative(out);
            helper.setBlock(pillar, Blocks.DIRT);
            helper.setBlock(pillar.above(), Blocks.DIRT);
            helper.setBlock(overhang, Blocks.DIRT);
            Direction side = out.getClockWise();
            BlockPos start = overhang.relative(out);
            BlockPos end = overhang.relative(side);
            Route route = new Route(List.of(
                    new Route.Step(new Foothold(helper.absolutePos(start), out.getOpposite()), StepKind.START),
                    new Route.Step(Foothold.ceiling(helper.absolutePos(overhang.below())), StepKind.UNDER_EDGE),
                    new Route.Step(new Foothold(helper.absolutePos(end), side.getOpposite()), StepKind.OUT_FROM_UNDER)), 4.0);
            BlockPos ground = start.below();
            AbstractAntEntity ant = TestAnts.lone(helper, body, ground.getX(), ground.getY(), ground.getZ());
            helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().follow(route, 1.0), "no way onto the route " + route));
            TestWatch.watch(helper, ant, false);
            ants.add(ant);
            ends.add(helper.absolutePos(end));
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 20, "not started yet");
            for (int k = 0; k < ants.size(); k++) {
                AbstractAntEntity ant = ants.get(k);
                helper.assertTrue(ant.getNavigator().getReplans() == 0, "ant " + k + " had to plan again (it was blocked)");
                helper.assertTrue(ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && ant.blockPosition().equals(ends.get(k)),
                        "ant " + k + " has not come out from under the overhang yet");
            }
        });
    }

    /**
     * Two ants hanging on when the world is saved, one on the shaft wall and one from the seed store's ceiling: after it
     * is loaded again each is still where it was, holding on.
     */
    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true)
    public static void antsOnTheShaftWallAndTheCeilingAreStillThereAfterAReload(GameTestHelper helper) {
        antsOnTheShaftWallAndTheCeilingAreStillThereAfterAReload(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    private static void antsOnTheShaftWallAndTheCeilingAreStillThereAfterAReload(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        BlockPos start = chambers(helper).get(1).center().subtract(helper.absolutePos(BlockPos.ZERO));
        AbstractAntEntity onWall = TestAnts.lone(helper, body, start.getX(), start.getY(), start.getZ());
        BlockPos wall = helper.absolutePos(new BlockPos(MIDDLE, SURFACE - 1, MIDDLE));
        helper.runAfterDelay(10, () -> onWall.getNavigator().moveTo(wall, 1.0));
        NestPlan.Chamber store = chambers(helper).get(0);
        BlockPos corner = store.room().get(0).subtract(helper.absolutePos(BlockPos.ZERO));
        AbstractAntEntity onCeiling = TestAnts.lone(helper, body, corner.getX(), corner.getY(), corner.getZ());
        Foothold ceiling = Foothold.ceiling(store.center());
        helper.runAfterDelay(10, () -> onCeiling.getNavigator().moveTo(ceiling, 1.0));
        java.util.function.Supplier<String> wallCheck = reloadOnceUp(helper, onWall,
                () -> onWall.getNavigator().isDone() && onWall.blockPosition().equals(wall));
        java.util.function.Supplier<String> ceilingCheck = reloadOnceUp(helper, onCeiling, () -> onCeiling.getNavigator().isDone()
                && onCeiling.blockPosition().equals(ceiling.cell()) && onCeiling.getNavigator().getSurface() == Direction.UP);
        helper.succeedWhen(() -> {
            String wallTrouble = wallCheck.get();
            helper.assertTrue(wallTrouble == null, "on the shaft wall: " + wallTrouble);
            String ceilingTrouble = ceilingCheck.get();
            helper.assertTrue(ceilingTrouble == null, "on the ceiling: " + ceilingTrouble);
        });
    }

    /**
     * Waits until the ant is up ({@code isUp}) and has hung there for 20 ticks, then saves it and puts a copy loaded from
     * that save in its place (what happens when its chunk is saved and loaded again). The copy must not drop. The check
     * it gives back says what is still wrong, or null once the copy has stayed up long enough.
     */
    private static java.util.function.Supplier<String> reloadOnceUp(GameTestHelper helper, AbstractAntEntity ant, java.util.function.BooleanSupplier isUp) {
        long[] upSince = {-1};
        AbstractAntEntity[] copy = {null};
        double[] savedY = {0.0};
        long[] loadedAt = {0};
        TestWatch.watch(helper, ant, false);
        helper.onEachTick(() -> {
            if (copy[0] != null) {
                return;
            }
            if (upSince[0] < 0 && helper.getTick() > 12 && isUp.getAsBoolean()) {
                upSince[0] = helper.getTick();
            }
            if (upSince[0] >= 0 && helper.getTick() >= upSince[0] + 20) {
                net.minecraft.nbt.CompoundTag tag = ant.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                tag.remove("UUID");
                savedY[0] = ant.getY();
                ant.discard();
                AbstractAntEntity loaded = (AbstractAntEntity) ant.getType().create(helper.getLevel());
                loaded.load(tag);
                // Like the ant it replaces: no mind of its own (no job or stroll may move it) and no colony.
                loaded.removeFreeWill();
                loaded.keepOutOfColonies();
                helper.getLevel().addFreshEntity(loaded);
                copy[0] = loaded;
                loadedAt[0] = helper.getTick();
            }
        });
        return () -> {
            if (copy[0] == null) {
                return "the ant has not got up there yet";
            }
            AbstractAntEntity loaded = copy[0];
            if (loaded.getY() < savedY[0] - 0.05) {
                return "the ant dropped after the reload (from " + savedY[0] + " to " + loaded.getY() + ")";
            }
            if (!loaded.getNavigator().isClimbing()) {
                return "the ant let go after the reload";
            }
            return helper.getTick() >= loadedAt[0] + 80 ? null : "waiting to see whether the reloaded ant stays up";
        };
    }

    /**
     * Review R2-41: an insect saved while it climbs a wall (its land going as the player walks away) is saved with the
     * wall it holds, though the world answers "not ready" at that moment (Minecraft saves a chunk's insects after the
     * chunk itself has gone): the hold is kept as the walk goes, never read from the world to save. Loaded again it
     * holds the wall where it was. Before, no hold was found and the climber lay at the wall's foot afterwards.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void anInsectSavedWhileItClimbsAWallHoldsItAfterTheReload(GameTestHelper helper) {
        anInsectSavedWhileItClimbsAWallHoldsItAfterTheReload(helper, SavannaEntities.MATABELE_MINOR.get());
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void anInsectSavedWhileItClimbsAWallHoldsItAfterTheReloadAsATermiteWorker(GameTestHelper helper) {
        anInsectSavedWhileItClimbsAWallHoldsItAfterTheReload(helper, SavannaEntities.TERMITE_WORKER.get());
    }

    private static void anInsectSavedWhileItClimbsAWallHoldsItAfterTheReload(GameTestHelper helper, EntityType<? extends AbstractAntEntity> body) {
        buildNest(helper);
        int x = MIDDLE - 6;
        int z = MIDDLE + 8;
        for (int y = 0; y < 6; y++) {
            helper.setBlock(x, SURFACE + y, z, Blocks.STONE);
        }
        AbstractAntEntity ant = TestAnts.lone(helper, body, x - 3, SURFACE, z);
        BlockPos top = helper.absolutePos(new BlockPos(x, SURFACE + 6, z));
        double halfWay = helper.absolutePos(new BlockPos(x, SURFACE + 2, z)).getY() + 0.5;
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(top, 1.0), "no way up the pillar"));
        AbstractAntEntity[] copy = {null};
        double[] savedY = {0.0};
        long[] loadedAt = {0};
        helper.onEachTick(() -> {
            if (copy[0] != null || helper.getTick() <= 12 || ant.getNavigator().isDone() || !ant.getNavigator().isClimbing()
                    || ant.getY() < halfWay) {
                return;
            }
            // Saved in the middle of a climbing step, the land "not ready" as when its chunk is going.
            net.minecraft.nbt.CompoundTag tag;
            com.antcolonies.colony.LandReady.pretendNotReadyForTests(ant.blockPosition(), 1, true);
            try {
                tag = ant.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            } finally {
                com.antcolonies.colony.LandReady.pretendNotReadyForTests(ant.blockPosition(), 1, false);
            }
            helper.assertTrue(tag.contains("HoldCell"), "saved in the middle of its climb with no hold, at " + ant.position());
            tag.remove("UUID");
            savedY[0] = ant.getY();
            ant.discard();
            AbstractAntEntity loaded = (AbstractAntEntity) ant.getType().create(helper.getLevel());
            loaded.load(tag);
            loaded.removeFreeWill();
            loaded.keepOutOfColonies();
            helper.getLevel().addFreshEntity(loaded);
            copy[0] = loaded;
            loadedAt[0] = helper.getTick();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(copy[0] != null, "the insect has not climbed half way up yet");
            // (Loaded between two cells of the wall, it is drawn into the nearer one: less than a block, never a drop.)
            helper.assertTrue(copy[0].getY() > savedY[0] - 0.7, "it dropped after the reload (from " + savedY[0] + " to " + copy[0].getY() + ")");
            helper.assertTrue(helper.getTick() < loadedAt[0] + 5 || copy[0].getNavigator().isClimbing(), "it let go of the wall after the reload");
            helper.assertTrue(helper.getTick() >= loadedAt[0] + 60, "waiting to see whether the reloaded insect stays up");
        });
    }

    /**
     * Review R2-43: a walker flung by a blow into a dip beside its way (less than the 3 blocks that count as "off the
     * route") plans again from where it comes down and climbs out. Before, nothing told the legs: it pushed at the
     * dip's side until the step's clock ran out, 6 seconds, and only then planned.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void anInsectKnockedIntoADipBesideItsWayPlansAgainWhenItLands(GameTestHelper helper) {
        buildNest(helper);
        int x0 = MIDDLE - 9;
        int z = MIDDLE + 8;
        helper.setBlock(x0 + 3, SURFACE - 1, z + 1, Blocks.AIR); // a dip one block deep beside its way
        BlockPos dip = helper.absolutePos(new BlockPos(x0 + 3, SURFACE - 1, z + 1));
        BlockPos goal = helper.absolutePos(new BlockPos(x0 + 7, SURFACE, z));
        AbstractAntEntity ant = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), x0, SURFACE, z);
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(goal, 1.0), "no way along the ground"));
        Route[] before = {null};
        long[] knockedAt = {-1};
        long[] plannedAt = {-1};
        helper.onEachTick(() -> {
            if (knockedAt[0] < 0) {
                if (helper.getTick() > 12 && !ant.getNavigator().isDone() && ant.blockPosition().getX() == dip.getX()) {
                    before[0] = ant.getNavigator().getPlannedRoute();
                    // A blow as a player's or an animal's (the game's own knock), made to come down in the dip: straight
                    // up over its middle.
                    ant.knockback(0.4, 0.0, -1.0);
                    ant.setPos(dip.getX() + 0.5, dip.getY(), dip.getZ() + 0.5);
                    ant.setDeltaMovement(0.0, ant.getDeltaMovement().y, 0.0);
                    knockedAt[0] = helper.getTick();
                }
            } else if (plannedAt[0] < 0 && ant.getNavigator().getPlannedRoute() != before[0]) {
                plannedAt[0] = helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(knockedAt[0] >= 0, "the walker has not come past the dip yet");
            helper.assertTrue(plannedAt[0] >= 0, "in the dip it has not planned again yet");
            helper.assertTrue(plannedAt[0] - knockedAt[0] <= 40, "it was " + (plannedAt[0] - knockedAt[0]) + " ticks in the dip before it planned again");
            helper.assertTrue(ant.getNavigator().isDone() && !ant.getNavigator().hasFailed() && ant.blockPosition().equals(goal),
                    "it has not climbed out of the dip and walked on to its goal yet");
        });
    }

    /** Fails if a climbing ant stands still for 12 ticks or more, or slides sideways away from the wall it hugs. */
    private static void trackSteadiness(GameTestHelper helper, AbstractAntEntity ant) {
        Vec3[] last = {null};
        int[] still = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() < 12 || ant.getNavigator().isDone()) {
                last[0] = null;
                return;
            }
            Vec3 now = ant.position();
            if (last[0] != null && now.distanceToSqr(last[0]) < 0.004 * 0.004) {
                still[0]++;
            } else {
                still[0] = 0;
            }
            last[0] = now;
            helper.assertTrue(still[0] < 12, "the ant stood still for " + still[0] + " ticks at cell "
                    + ant.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO)).toShortString());
        });
    }

    /**
     * Review R2-2, R2-39: a walk the legs give up part way (its goal walled in while it walks there) is heard by the
     * mind: the shared walking helper ({@code Errand}) answers "no way there" once, without another route search, and
     * leaves the thing alone, instead of setting off on the same walk again a tick later; a walk to somewhere else
     * sets off as ever.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aWalkTheLegsGaveUpIsNoWayToTheMindWithoutAnotherSearch(GameTestHelper helper) {
        buildNest(helper);
        int c = MIDDLE - 7;
        BlockPos goal = helper.absolutePos(new BlockPos(c, SURFACE, c));
        BlockPos elsewhere = helper.absolutePos(new BlockPos(MIDDLE + 5, SURFACE, MIDDLE + 5));
        AbstractAntEntity ant = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), MIDDLE + 5, SURFACE, MIDDLE + 5);
        com.antcolonies.entity.goal.Errand<BlockPos> errand = new com.antcolonies.entity.goal.Errand<>(ant);
        long[] gaveUpAt = {-1};
        boolean[] set = {false};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (now == 10) {
                helper.assertTrue(ant.getNavigator().moveTo(goal, 1.0), "no way over open ground to the goal");
            }
            if (now == 30) {
                // the goal is walled in and roofed over while the ant is on its way
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = 0; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dx != 0 || dy != 0 || dz != 0) {
                                helper.setBlock(new BlockPos(c + dx, SURFACE + dy, c + dz), Blocks.STONE);
                            }
                        }
                    }
                }
                set[0] = true;
            }
            if (!set[0]) {
                return;
            }
            if (gaveUpAt[0] < 0) {
                if (goal.equals(ant.getNavigator().gaveUpOn())) {
                    gaveUpAt[0] = now;
                    helper.assertTrue(ant.getNavigator().isDone() && ant.getNavigator().hasFailed(), "the legs gave the walk up but do not say it failed");
                } else {
                    helper.assertTrue(now < 500, "the legs never gave up the walk to a goal walled in on the way; walking "
                            + !ant.getNavigator().isDone() + ", failed " + ant.getNavigator().hasFailed());
                }
                return;
            }
            if (now < gaveUpAt[0] + 15) {
                return; // (past the legs' own half-second memory of "no way": only the mind's hearing saves the search now)
            }
            int before = com.antcolonies.nav.AntPathFinder.searchesRunForTests();
            helper.assertFalse(errand.goTo(goal, goal, 1.0), "the errand set off again on the walk the legs had just given up");
            helper.assertTrue(com.antcolonies.nav.AntPathFinder.searchesRunForTests() == before, "hearing of the give-up cost "
                    + (com.antcolonies.nav.AntPathFinder.searchesRunForTests() - before) + " route search(es)");
            helper.assertTrue(errand.isLeftAlone(goal), "the thing whose walk was given up is not left alone");
            helper.assertTrue(ant.getNavigator().gaveUpOn() == null, "the give-up is told more than once");
            helper.assertTrue(errand.walkOn(elsewhere, 1.0), "after a give-up, a walk to somewhere else does not set off");
            helper.succeed();
        });
    }

    /**
     * Review round 2 (R2-1, R2-16, R2-20, R2-37): a walk with no way to it costs one route search, not one each time the
     * mind asks again (the care goals asked every tick), not two for an insect with walk habits when no habit had a say,
     * and none for a goal cell in mid-air. The goal is the inside of a shut stone box on open ground: open, with a floor,
     * and no way in.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void askingAgainAfterNoWayCostsNoSearch(GameTestHelper helper) {
        buildNest(helper);
        int c = MIDDLE - 7;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 1 || dz != 0) {
                        helper.setBlock(new BlockPos(c + dx, SURFACE + dy, c + dz), Blocks.STONE);
                    }
                }
            }
        }
        BlockPos inBox = helper.absolutePos(new BlockPos(c, SURFACE + 1, c));
        BlockPos inTheAir = helper.absolutePos(new BlockPos(MIDDLE + 5, SURFACE + 6, MIDDLE - 6));
        AbstractAntEntity ant = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), MIDDLE + 5, SURFACE, MIDDLE + 5);
        AbstractAntEntity withHabits = TestAnts.lone(helper, SavannaEntities.TERMITE_WORKER.get(), MIDDLE + 7, SURFACE, MIDDLE + 5);
        withHabits.setWalkHabitsForTests(com.antcolonies.nav.Doorway.avoidMouths(helper.getLevel(), withHabits));
        helper.runAfterDelay(10, () -> {
            int before = com.antcolonies.nav.AntPathFinder.searchesRunForTests();
            helper.assertFalse(ant.getNavigator().moveTo(inBox, 1.0), "there is a way into the shut box");
            helper.assertTrue(com.antcolonies.nav.AntPathFinder.searchesRunForTests() == before + 1, "the first ask did not search once: "
                    + (com.antcolonies.nav.AntPathFinder.searchesRunForTests() - before));
            for (int i = 0; i < 5; i++) {
                helper.assertFalse(ant.getNavigator().moveTo(inBox, 1.0), "there is a way into the shut box");
            }
            helper.assertTrue(ant.getNavigator().hasFailed() && ant.getNavigator().isDone(), "asked in vain, the legs do not say the walk failed");
            helper.assertTrue(com.antcolonies.nav.AntPathFinder.searchesRunForTests() == before + 1, "asking again at once searched again: "
                    + (com.antcolonies.nav.AntPathFinder.searchesRunForTests() - before) + " searches");
            helper.assertFalse(ant.getNavigator().moveTo(inTheAir, 1.0), "there is a way to a cell in mid-air");
            helper.assertTrue(com.antcolonies.nav.AntPathFinder.searchesRunForTests() == before + 1, "a goal cell in mid-air was searched for");
            int habitsBefore = com.antcolonies.nav.AntPathFinder.searchesRunForTests();
            helper.assertFalse(withHabits.getNavigator().moveTo(inBox, 1.0), "there is a way into the shut box");
            helper.assertTrue(com.antcolonies.nav.AntPathFinder.searchesRunForTests() == habitsBefore + 1,
                    "with habits that ruled nothing out, no way cost " + (com.antcolonies.nav.AntPathFinder.searchesRunForTests() - habitsBefore) + " searches");
        });
        helper.runAfterDelay(30, () -> {
            // Half a second on the question is asked afresh (the box may have been opened): a search again.
            int before = com.antcolonies.nav.AntPathFinder.searchesRunForTests();
            helper.assertFalse(ant.getNavigator().moveTo(inBox, 1.0), "there is a way into the shut box");
            helper.assertTrue(com.antcolonies.nav.AntPathFinder.searchesRunForTests() == before + 1, "a second later the legs still answered from memory");
            // Measured, not asserted (review R2-17): a search that finds no way, with and without its memory of blocks.
            List<Foothold> from = List.of(Foothold.floor(ant.blockPosition()));
            com.antcolonies.nav.CellMap map = new com.antcolonies.nav.LevelCellMap(helper.getLevel(), ant);
            long[] best = {Long.MAX_VALUE, Long.MAX_VALUE};
            for (int round = 0; round < 6; round++) {
                for (int memo = 0; memo < 2; memo++) {
                    com.antcolonies.nav.AntPathFinder.memoOffForTests = memo == 0;
                    long started = System.nanoTime();
                    com.antcolonies.nav.AntPathFinder.find(map, from, inBox, com.antcolonies.nav.AntPathFinder.DEFAULT_MAX_EXPANSIONS,
                            com.antcolonies.nav.AntPathFinder.StepCosts.NONE);
                    best[memo] = Math.min(best[memo], System.nanoTime() - started);
                }
            }
            com.antcolonies.nav.AntPathFinder.memoOffForTests = false;
            SavannaMod.LOGGER.info("[r2] a search that finds no way: {} ms without the memory of blocks, {} ms with it",
                    String.format("%.2f", best[0] / 1.0e6), String.format("%.2f", best[1] / 1.0e6));
            // And a way that is there is found at once after a "no" to another question.
            BlockPos near = helper.absolutePos(new BlockPos(MIDDLE + 3, SURFACE, MIDDLE + 5));
            helper.assertTrue(ant.getNavigator().moveTo(near, 1.0), "no way to a cell on open ground beside it");
            helper.succeed();
        });
    }

    /**
     * Review round 2 (R2-28): an insect frozen while it holds a wall (here paralysed by a sting) lets go and falls to
     * the floor like any body. Before, its legs went on saying "on a wall" while they did not run: the game slid it
     * down like on a ladder and it was drawn as climbing, at the wall's foot too.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void anInsectParalysedOnAWallLetsGoAndFalls(GameTestHelper helper) {
        buildNest(helper);
        int x = MIDDLE + 6;
        int z = MIDDLE - 6;
        for (int dy = 0; dy < 5; dy++) {
            helper.setBlock(new BlockPos(x, SURFACE + dy, z), Blocks.STONE);
        }
        AbstractAntEntity ant = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), x + 3, SURFACE, z);
        Foothold high = new Foothold(helper.absolutePos(new BlockPos(x + 1, SURFACE + 3, z)), Direction.WEST);
        boolean[] stung = {false};
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(high, 1.0), "no way up the pillar's side"));
        helper.onEachTick(() -> {
            if (!stung[0] && helper.getTick() > 10 && ant.getNavigator().isDone() && ant.getNavigator().isClimbing()
                    && ant.getY() > helper.absolutePos(new BlockPos(x, SURFACE + 2, z)).getY()) {
                ant.paralyseForTests();
                stung[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(stung[0], "the ant has not climbed the pillar yet");
            helper.assertTrue(!ant.getNavigator().isClimbing() && !ant.getNavigator().isAttached() && !ant.isClimbing(),
                    "paralysed on a wall, its legs still say it holds the wall");
            helper.assertTrue(ant.onGround() && ant.getY() < helper.absolutePos(new BlockPos(x, SURFACE, z)).getY() + 0.1,
                    "paralysed on a wall, it has not fallen to the floor (at height " + ant.getY() + ")");
        });
    }

    /**
     * Review round 2 (R2-30, the user's call 2026-11-26): a blow that flings an insect (a player's, here the game's
     * own knockback) tears it off the wall it climbs: it falls to the floor and, not hurt in its legs, sets out again.
     * Before, the legs put their own motion back the next tick and it snapped back to its hold.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void anInsectHitOnAWallFallsOffIt(GameTestHelper helper) {
        buildNest(helper);
        int x = MIDDLE + 6;
        int z = MIDDLE + 6;
        for (int dy = 0; dy < 5; dy++) {
            helper.setBlock(new BlockPos(x, SURFACE + dy, z), Blocks.STONE);
        }
        AbstractAntEntity ant = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), x + 3, SURFACE, z);
        Foothold high = new Foothold(helper.absolutePos(new BlockPos(x + 1, SURFACE + 3, z)), Direction.WEST);
        int[] hitAt = {-1};
        boolean[] landed = {false};
        double floor = helper.absolutePos(new BlockPos(x, SURFACE, z)).getY();
        helper.runAfterDelay(10, () -> helper.assertTrue(ant.getNavigator().moveTo(high, 1.0), "no way up the pillar's side"));
        helper.onEachTick(() -> {
            if (hitAt[0] < 0 && helper.getTick() > 10 && ant.getNavigator().isDone() && ant.getNavigator().isClimbing() && ant.getY() > floor + 2) {
                ant.knockback(0.4, -1.0, 0.0); // pushed toward the wall, as a player facing it would
                hitAt[0] = (int) helper.getTick();
            }
            landed[0] |= hitAt[0] >= 0 && ant.onGround() && ant.getY() < floor + 0.1;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hitAt[0] >= 0, "the ant has not climbed the pillar yet");
            helper.assertTrue(landed[0], "hit on a wall, it has not fallen to the floor (at height " + ant.getY() + ")");
            helper.assertTrue(helper.getTick() > hitAt[0] + 45 && ant.getNavigator().moveTo(high, 1.0), "after its fall it finds no way up again");
        });
    }

    /**
     * Review round 2 (R2-38): an insect whose feet are in a block's own cell, on a top that is no floor to the route
     * planner (a path block, 15 pixels tall: a shovel on the grass under it, a village path), with solid ground all
     * round at its own height, still finds a start for a walk: up onto the ground beside it. Before, it never planned
     * a route again and stood there for good.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void anInsectOnAPathBlockWalksOffIt(GameTestHelper helper) {
        buildNest(helper);
        int x = MIDDLE - 6;
        int z = MIDDLE + 6;
        helper.setBlock(new BlockPos(x, SURFACE - 1, z), Blocks.DIRT_PATH);
        AbstractAntEntity ant = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), x, SURFACE, z);
        BlockPos goal = helper.absolutePos(new BlockPos(x + 4, SURFACE, z));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(ant.blockPosition().getY() == goal.getY() - 1, "the ant's feet are not in the path block's cell: " + ant.position());
            helper.assertTrue(ant.getNavigator().moveTo(goal, 1.0), "no way off the path block");
        });
        helper.succeedWhen(() -> helper.assertTrue(helper.getTick() > 20 && ant.getNavigator().isDone() && !ant.getNavigator().hasFailed()
                && ant.blockPosition().equals(goal), "the ant has not walked off the path block to its goal"));
    }

    /**
     * Review round 2 (R2-38's last half, BUGS 411): an insect out in a pond level with its banks, three blocks from the
     * nearest one, paddles to the bank, and a walk asked for then takes it out and on to its goal. Before, a route had
     * no start out there and it bobbed in the pond for good.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void anInsectOutInAPondPaddlesToTheBankAndWalksOn(GameTestHelper helper) {
        buildNest(helper);
        int x = MIDDLE - 7;
        int z = MIDDLE - 7;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                helper.setBlock(new BlockPos(x + dx, SURFACE - 2, z + dz), Blocks.STONE);
                helper.setBlock(new BlockPos(x + dx, SURFACE - 1, z + dz), Blocks.WATER);
            }
        }
        AbstractAntEntity ant = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), x, SURFACE - 1, z);
        BlockPos goal = helper.absolutePos(new BlockPos(x + 7, SURFACE, z));
        boolean[] inWater = {false};
        helper.onEachTick(() -> {
            inWater[0] |= ant.isInWater();
            if (helper.getTick() > 20 && helper.getTick() % 10 == 0 && ant.getNavigator().isDone() && !ant.blockPosition().equals(goal)) {
                ant.getNavigator().moveTo(goal, 1.0);
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(inWater[0] && ant.getNavigator().isDone() && ant.blockPosition().equals(goal),
                "the ant in the pond has not come out and walked to its goal (it is at " + ant.position() + ", in water " + ant.isInWater() + ")"));
    }

    /**
     * Review round 2 (R2-21, the user's call 2026-11-26: plain ground): an insect in the middle of a path three wide
     * plans a walk, and its way goes straight over farmland, a slab set into the ground, a carpet and a slab lying on
     * the ground. Before, each of these was a gap no route crossed.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void pathsFarmlandSlabsAndCarpetsArePlainGround(GameTestHelper helper) {
        buildNest(helper);
        int z = MIDDLE + 8;
        net.minecraft.world.level.block.Block slab = Blocks.OAK_SLAB;
        for (int dz = -4; dz <= 4; dz++) {
            for (int x = 4; x <= 6; x++) {
                helper.setBlock(new BlockPos(x, SURFACE - 1, z + dz), Blocks.DIRT_PATH);
            }
            helper.setBlock(new BlockPos(8, SURFACE - 1, z + dz), Blocks.FARMLAND);
            helper.setBlock(new BlockPos(9, SURFACE - 1, z + dz), slab);
            helper.setBlock(new BlockPos(11, SURFACE, z + dz), Blocks.WHITE_CARPET);
            helper.setBlock(new BlockPos(12, SURFACE, z + dz), slab);
        }
        AbstractAntEntity ant = TestAnts.lone(helper, SavannaEntities.MATABELE_MINOR.get(), 5, SURFACE, z);
        BlockPos goal = helper.absolutePos(new BlockPos(15, SURFACE, z));
        BlockPos lowSlab = helper.absolutePos(new BlockPos(9, SURFACE - 1, z));
        BlockPos topSlab = helper.absolutePos(new BlockPos(12, SURFACE, z));
        boolean[] stoodOn = new boolean[2];
        helper.onEachTick(() -> {
            BlockPos at = ant.blockPosition();
            stoodOn[0] |= at.getX() == lowSlab.getX() && at.getY() == lowSlab.getY() && ant.onGround();
            stoodOn[1] |= at.getX() == topSlab.getX() && at.getY() == topSlab.getY() && ant.onGround();
        });
        helper.runAfterDelay(20, () -> helper.assertTrue(ant.getNavigator().moveTo(goal, 1.0), "no way from the middle of a path three wide"));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 20 && ant.getNavigator().isDone() && !ant.getNavigator().hasFailed()
                    && ant.blockPosition().equals(goal), "the ant has not reached its goal past the part-blocks, it is at " + ant.position());
            helper.assertTrue(stoodOn[0], "the ant never stood on the slab set into the ground");
            helper.assertTrue(stoodOn[1], "the ant never stood on the slab lying on the ground");
        });
    }

    private static void watch(GameTestHelper helper, AbstractAntEntity ant) {
        TestWatch.watch(helper, ant, true);
    }

    private static List<String> relative(GameTestHelper helper, List<BlockPos> route) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        return route.stream().map(pos -> pos.subtract(origin).toShortString()).toList();
    }
}
