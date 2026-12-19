package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestScenes;
import static com.antcolonies.gametest.TestScenes.*;
import static com.antcolonies.gametest.TestScenes.MIDDLE;
import static com.antcolonies.gametest.TestScenes.SURFACE;

import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;


/**
 * The brain, part 1 ({@link Population}): most of the colony is numbers inside the nest, a few are real mobs. Game tests
 * have no players, so each test says where pretend players' eyes are ({@link Population#setViewersForTests}).
 * The termites' scenes; the crew, coming out unseen, old age and growing up into the numbers were the red harvester
 * ant's tests until it left the mod (2026-11-23) and run on a termite colony since: the rules are the shared brain's.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermitePopulationTests {
    /**
     * A big termite colony: 200 workers, minors and majors in the numbers, a player near. Real termites come out, never
     * more than the cap of 50, and no more soldiers than they have posts for (plus none outside by day); some of the real
     * ones are termite workers. The headcount stays.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aBigTermiteColonyShowsNoMoreThanTheCap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] counted = {0};
        TermiteScenes.colony(helper, List.of(), colony -> {
            helper.assertTrue(colony != null, "no termite colony");
            digNestAtOnce(level, colony);
            TestClock.still(helper, 12.0); // midday: the foragers stay in
            colony.population().setOnForTests(true);
            colony.population().setViewersForTests(List.of(Vec3.atCenterOf(helper.absolutePos(new BlockPos(MIDDLE + 20, SURFACE + 2, MIDDLE)))));
            long now = level.getGameTime();
            colony.population().addNewMembers(Caste.WORKER, now - 100000, 200);
            colony.population().addNewMembers(TermiteSoldierEntity.Rank.MINOR.caste(), now, 15);
            colony.population().addNewMembers(TermiteSoldierEntity.Rank.MAJOR.caste(), now, 5);
            counted[0] = colony.getMemberCount();
        });
        helper.onEachTick(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            if (colony != null && counted[0] > 0) {
                int real = real(helper, colony).size();
                helper.assertTrue(real <= colony.profile().colony().realCap(), real + " real termites, more than the cap");
            }
        });
        helper.runAfterDelay(1500, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            List<AbstractAntEntity> real = real(helper, colony);
            SavannaMod.LOGGER.info("[population-test] big termite colony: {} | {}", colony.population().describe(level), colony.part(SavannaParts.SOLDIERS).orElseThrow().describe(level));
            long workers = real.stream().filter(mob -> mob instanceof TermiteWorkerEntity).count();
            for (TermiteSoldierEntity.Rank rank : TermiteSoldierEntity.Rank.values()) {
                long soldiers = real.stream().filter(mob -> mob instanceof TermiteSoldierEntity s && s.getRank() == rank).count();
                int posts = colony.part(SavannaParts.SOLDIERS).orElseThrow().posts(level, rank).size();
                helper.assertTrue(soldiers <= posts, soldiers + " real " + rank + " soldiers for " + posts + " posts");
            }
            helper.assertTrue(workers >= 20, "only " + workers + " real termite workers came out: " + colony.population().describe(level));
            int inside = colony.population().inside(Caste.WORKER);
            helper.assertTrue(colony.getCount(Caste.WORKER) == inside + workers, "the headcount " + colony.getCount(Caste.WORKER)
                    + " is not the " + inside + " inside and the " + workers + " real workers");
            helper.succeed();
        });
    }

    // --- the shared brain's rules, on a termite colony (the harvester's tests until 2026-11-23) -----------------------

    /** A termite colony with its nest dug at once, no hunger, the brain on and nobody watching, at a still midday (the foragers stay in). */
    private static void dugNest(GameTestHelper helper, java.util.function.Consumer<Colony> then) {
        TermiteScenes.colony(helper, List.of(), colony -> {
            helper.assertTrue(colony != null, "no termite colony");
            digNestAtOnce(helper.getLevel(), colony);
            TestClock.still(helper, 12.0);
            colony.setHungerOn(false);
            colony.population().setOnForTests(true);
            colony.population().setViewersForTests(List.of());
            then.accept(colony);
        });
    }

    /**
     * With a small crew (10, set for the test) and nobody near, 10 real workers come out of the 40 in the numbers, two a
     * second, and the headcount stays 40. A player near (eyes 20 blocks off, above ground): all 40 come out (fewer than
     * the cap of 50). The player gone: they go back in down to the crew again. Then the species' own crew (the whole cap,
     * the user's decision: a loaded colony works as before the brain): all 40 come out with nobody near. Nothing is lost.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aCrewWorksWhileNobodyIsNearAndMoreComeOutWhenAPlayerIs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony[] found = {null};
        long[] start = {-1};
        dugNest(helper, colony -> {
            colony.population().setCrewForTests(10);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime(), 40);
            found[0] = colony;
            start[0] = helper.getTick();
        });
        boolean[] done = new boolean[4];
        helper.onEachTick(() -> {
            Colony colony = found[0];
            if (colony == null) {
                return;
            }
            long since = helper.getTick() - start[0];
            int real = (int) real(helper, colony).stream().filter(mob -> mob instanceof TermiteWorkerEntity).count();
            if (!done[0] && since >= 250) {
                done[0] = true;
                SavannaMod.LOGGER.info("[population-test] nobody near: {}", colony.population().describe(level));
                helper.assertTrue(real == 10, "with nobody near the crew should be out: " + real + " real, " + colony.population().describe(level));
                helper.assertTrue(colony.getCount(Caste.WORKER) == 40 && colony.population().inside(Caste.WORKER) == 30,
                        "40 workers, 30 inside expected: " + colony.getCount(Caste.WORKER) + ", " + colony.population().inside(Caste.WORKER));
                colony.population().setViewersForTests(List.of(Vec3.atCenterOf(helper.absolutePos(new BlockPos(MIDDLE + 20, SURFACE + 2, MIDDLE)))));
            } else if (!done[1] && since >= 990) {
                done[1] = true;
                SavannaMod.LOGGER.info("[population-test] a player near: {}", colony.population().describe(level));
                helper.assertTrue(real == 40 && colony.population().inside(Caste.WORKER) == 0,
                        "with a player near all 40 should be out: " + real + " real, " + colony.population().describe(level));
                colony.population().setViewersForTests(List.of());
            } else if (!done[2] && since >= 2290) {
                done[2] = true;
                SavannaMod.LOGGER.info("[population-test] the player gone: {}", colony.population().describe(level));
                helper.assertTrue(real == 10, "the player gone, back to the crew expected: " + real + " real, " + colony.population().describe(level));
                helper.assertTrue(colony.getCount(Caste.WORKER) == 40 && colony.population().inside(Caste.WORKER) + real == 40,
                        "nobody should be lost: " + colony.getCount(Caste.WORKER) + " counted, " + colony.population().inside(Caste.WORKER)
                                + " inside, " + real + " real");
                colony.population().setCrewForTests(null);
            } else if (!done[3] && since >= 2790) {
                done[3] = true;
                SavannaMod.LOGGER.info("[population-test] the species' crew, nobody near: {}", colony.population().describe(level));
                helper.assertTrue(real == 40 && colony.population().inside(Caste.WORKER) == 0 && colony.getCount(Caste.WORKER) == 40,
                        "with the species' crew all 40 should be out with nobody near: " + real + " real, " + colony.population().describe(level));
                helper.succeed();
            }
        });
    }

    /**
     * Insects come out only where no player can see: a player's eyes in the middle of the nest's first room and one up
     * on the surface. Every new real worker must appear out of both players' sight.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void insectsComeOutOnlyWhereNoPlayerCanSee(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        java.util.Set<java.util.UUID> seen = new java.util.HashSet<>();
        List<Vec3> eyes = new java.util.ArrayList<>();
        int[] cameOut = {0};
        Colony[] found = {null};
        long[] start = {-1};
        dugNest(helper, colony -> {
            com.antcolonies.colony.NestPlan.Chamber first = colony.nest().getPlannedChambers(level).get(0);
            eyes.add(Vec3.atCenterOf(first.center()));
            eyes.add(Vec3.atCenterOf(helper.absolutePos(new BlockPos(MIDDLE + 3, SURFACE + 1, MIDDLE + 3))));
            colony.population().setViewersForTests(eyes);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime(), 20);
            found[0] = colony;
            start[0] = helper.getTick();
        });
        helper.onEachTick(() -> {
            Colony colony = found[0];
            if (colony == null) {
                return;
            }
            for (AbstractAntEntity mob : real(helper, colony)) {
                if (mob instanceof TermiteWorkerEntity && seen.add(mob.getUUID())) {
                    cameOut[0]++;
                    helper.assertTrue(com.antcolonies.colony.Population.outOfSight(level, mob.position().add(0, 0.2, 0), eyes),
                            "a worker came out where a player can see it, at " + mob.blockPosition().toShortString());
                }
            }
            if (helper.getTick() - start[0] >= 700) {
                SavannaMod.LOGGER.info("[population-test] {} came out unseen", cameOut[0]);
                helper.assertTrue(cameOut[0] >= 10, "only " + cameOut[0] + " came out");
                helper.succeed();
            }
        });
    }

    /**
     * Workers in the numbers grow old and die like real ones: 20 grew up longer ago than any worker lives, 10 not long
     * ago. Within a few seconds the 20 are dead (the headcount drops to 10), the 10 live on. And the numbers with their
     * ages are saved with the colony.
     */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void workersInTheNumbersDieOfOldAgeAndAreSaved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony[] found = {null};
        long[] start = {-1};
        dugNest(helper, colony -> {
            colony.population().setOnForTests(false); // only the numbers, no swapping
            long lifespan = colony.profile().worker().lifespanTicks();
            helper.assertTrue(lifespan > 0, "termite workers should die of old age");
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - Math.round(lifespan * 1.2), 20);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - 2400, 10);
            Colony copy = Colony.load(colony.save());
            helper.assertTrue(copy.population().inside(Caste.WORKER) == 30 && copy.getCount(Caste.WORKER) == 30,
                    "after a reload the numbers are " + copy.population().inside(Caste.WORKER));
            found[0] = colony;
            start[0] = helper.getTick();
        });
        helper.onEachTick(() -> {
            Colony colony = found[0];
            if (colony != null && helper.getTick() - start[0] >= 110) {
                helper.assertTrue(colony.getCount(Caste.WORKER) == 10 && colony.population().inside(Caste.WORKER) == 10,
                        "the 20 old workers should have died: " + colony.getCount(Caste.WORKER) + " counted, "
                                + colony.population().inside(Caste.WORKER) + " inside");
                helper.succeed();
            }
        });
    }

    /**
     * A nymph that has eaten its fill grows into a worker in the numbers when the colony has all the real workers it
     * wants (a crew of 10, set for the test, nobody near) and nobody can see it; with the brain off it comes out as a
     * real worker as before.
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true)
    public static void aYoungOneGrowsUpIntoTheNumbersWhenNoMoreRealOnesAreWanted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony[] found = {null};
        long[] start = {-1};
        dugNest(helper, colony -> {
            colony.population().setCrewForTests(10);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime(), 12);
            found[0] = colony;
            start[0] = helper.getTick();
        });
        helper.onEachTick(() -> {
            Colony colony = found[0];
            if (colony == null || helper.getTick() - start[0] < 290) {
                return;
            }
            java.util.function.IntSupplier realWorkers = () -> (int) real(helper, colony).stream().filter(mob -> mob instanceof TermiteWorkerEntity).count();
            helper.assertTrue(realWorkers.getAsInt() == 10, "the crew is not out: " + colony.population().describe(level));
            BlockPos spot = java.util.Objects.requireNonNull(colony.brood().pickEggSpot(level, level.getRandom()), "no room for a nymph");
            com.antcolonies.entity.AntLarvaEntity larva = colony.brood().spawnLarva(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            int before = realWorkers.getAsInt();
            helper.assertTrue(colony.brood().hatchLarva(level, larva), "the nymph did not grow up");
            helper.assertTrue(colony.getCount(Caste.WORKER) == 13 && colony.population().inside(Caste.WORKER) == 3
                    && realWorkers.getAsInt() == before, "the new worker should be one of the numbers: " + colony.population().describe(level));
            colony.population().setOnForTests(false);
            com.antcolonies.entity.AntLarvaEntity second = colony.brood().spawnLarva(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            helper.assertTrue(colony.brood().hatchLarva(level, second), "the second nymph did not grow up");
            helper.assertTrue(realWorkers.getAsInt() == before + 1 && colony.getCount(Caste.WORKER) == 14,
                    "with the brain off it should come out real: " + realWorkers.getAsInt() + " real");
            helper.succeed();
        });
    }

    /**
     * docs/BUGS.md 95: the game crashed when a worker put forage on a comb whose floor was gone (dug away by a block
     * change that told nobody): the new layer's block update took the comb next to it away, which took this one away
     * too, and the squelch read the comb's height off air. Now a comb with no floor takes no forage, and nothing crashes.
     */
    private static void combWithNoFloorTakesNoForage(GameTestHelper helper, net.minecraft.server.level.ServerLevel level,
            com.antcolonies.colony.Colony colony) {
        com.antcolonies.savanna.block.FungusCombBlock combBlock = com.antcolonies.savanna.registry.SavannaBlocks.FUNGUS_COMB.get();
        java.util.Set<BlockPos> young = colony.brood().getBroodCells(level);
        BlockPos a = null;
        BlockPos b = null;
        for (BlockPos cell : colony.nest().getGardenCells(level)) {
            if (young.contains(cell) || !level.getBlockState(cell.below()).isFaceSturdy(level, cell.below(), net.minecraft.core.Direction.UP)) {
                continue;
            }
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos next = cell.relative(side);
                var there = level.getBlockState(next);
                if (!young.contains(next) && (there.isAir() || there.is(combBlock))
                        && level.getBlockState(next.below()).isFaceSturdy(level, next.below(), net.minecraft.core.Direction.UP)) {
                    a = cell;
                    b = next;
                    break;
                }
            }
            if (a != null) {
                break;
            }
        }
        helper.assertTrue(a != null, "no two garden cells side by side to check a comb with no floor");
        int quiet = net.minecraft.world.level.block.Block.UPDATE_CLIENTS; // (a change that tells no neighbour, as some building does)
        var oneLayer = combBlock.defaultBlockState().setValue(com.antcolonies.block.SeedPileBlock.LAYERS, 1);
        var wasA = level.getBlockState(a);
        var wasB = level.getBlockState(b);
        var floorA = level.getBlockState(a.below());
        var floorB = level.getBlockState(b.below());
        level.setBlock(a, oneLayer, quiet);
        level.setBlock(b, oneLayer, quiet);
        level.setBlock(a.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), quiet);
        level.setBlock(b.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), quiet);
        int food = colony.food().getFood();
        boolean put = colony.food().depositSeed(level, a); // (crashed the game before the fix)
        helper.assertTrue(!put, "forage was put on a comb with no floor under it at " + a);
        helper.assertTrue(colony.food().getFood() == food, "forage counted into the store though nothing was put down");
        helper.assertTrue(!colony.food().foodSpots(level, level.getRandom()).contains(a), "a comb with no floor is still offered as a place for forage");
        level.setBlock(a.below(), floorA, quiet);
        level.setBlock(b.below(), floorB, quiet);
        level.setBlock(a, wasA, quiet);
        level.setBlock(b, wasB, quiet);
    }
}
