package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.gametest.TestAnts;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import net.minecraft.nbt.CompoundTag;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.entity.TermiteQueenEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.entity.goal.StayWithQueenGoal;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Automatic in-game tests for the termites (M7): the royal pair founds a colony and the queen swells. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteTests {
    private static final int SURFACE = 12;
    private static final int MIDDLE = 12;
    /** The founding nest: a 3-deep shaft, a 3-long tunnel and the 3x3 royal chamber. */
    private static final int CHAMBER_CELLS = 3 + 3 + 9;

    /**
     * A queen and a king are put down near each other (and a termite worker from no colony, who must not join them). The king joins her,
     * the pair dig the shaft, tunnel and royal chamber, the king closes the entrance from inside, and they settle in
     * the chamber: she in the middle, he beside her.
     */
    @GameTest(template = "arena", timeoutTicks = 20000, skyAccess = true)
    public static void royalPairDigsTheirChamberAndSealsTheEntrance(GameTestHelper helper) {
        foundColony(helper, true);
        // (A harvester ant until the split, step S4; an ant comes back with the Matabele ant, M8 step 1.)
        TermiteWorkerEntity[] outsider = {null};
        helper.runAfterDelay(5, () -> outsider[0] = TestAnts.loneWithAMind(helper, SavannaEntities.TERMITE_WORKER.get(), MIDDLE - 3, SURFACE, MIDDLE));

        helper.succeedWhen(() -> {
            ServerLevel level = helper.getLevel();
            Colony colony = colony(helper);
            helper.assertTrue(colony != null, "no termite colony yet");
            helper.assertTrue(colony.getSpecies().equals(SavannaSpecies.MACROTERMES), "the colony is " + colony.getSpecies());
            helper.assertTrue(colony.getCount(TermiteKingEntity.CASTE) == 1, "the colony has " + colony.getCount(TermiteKingEntity.CASTE) + " kings");
            helper.assertTrue(outsider[0] != null && !colony.getId().equals(outsider[0].getColonyId()), "the worker from no colony joined the pair");
            helper.assertTrue(colony.nest().getPlannedChambers(level).size() == 1, "the founding nest should have 1 level");
            helper.assertTrue(colony.nest().findDigTarget(level) == null, "still digging: " + airBelowSurface(helper) + " of " + CHAMBER_CELLS);
            helper.assertTrue(airBelowSurface(helper) == CHAMBER_CELLS, airBelowSurface(helper) + " open cells, expected " + CHAMBER_CELLS);
            helper.assertBlockPresent(SavannaBlocks.TERMITE_MOUND.get(), new BlockPos(MIDDLE, SURFACE, MIDDLE));
            TermiteQueenEntity queen = (TermiteQueenEntity) colony.getQueen(level);
            BlockPos room = colony.nest().getFinishedRoomCenter(level);
            helper.assertTrue(queen.blockPosition().equals(room), "the queen is not in the middle of the chamber");
            var kings = TestIsolation.insectsOf(helper, TermiteKingEntity.class);
            helper.assertTrue(kings.size() == 1 && colony.getId().equals(kings.get(0).getColonyId()), "the king is missing or not in her colony");
            BlockPos beside = StayWithQueenGoal.spotBesideQueen(level, colony);
            helper.assertTrue(kings.get(0).blockPosition().equals(beside), "the king is not beside the queen: " + kings.get(0).blockPosition().subtract(beside));
        });
    }

    /**
     * Review R1-20: where no nest plan fits (one block of soil over rock), the founders dig nothing. Before, they dug the
     * start of a shaft with no plan to give its depth and sat at the foot of the hole for good.
     */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void whereNoNestFitsTheFoundersDigNoShaft(GameTestHelper helper) {
        foundColony(helper, false);
        for (int x = MIDDLE - 9; x <= MIDDLE + 9; x++) {
            for (int z = MIDDLE - 9; z <= MIDDLE + 9; z++) {
                for (int y = 0; y <= SURFACE - 2; y++) {
                    helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
                }
            }
        }
        helper.runAfterDelay(1500, () -> {
            Colony colony = colony(helper);
            helper.assertTrue(colony != null, "no termite colony was founded on the thin soil");
            helper.assertTrue(colony.nest().getPlannedChambers(helper.getLevel()).isEmpty(), "a nest plan fits in one block of soil over rock");
            helper.assertTrue(airBelowSurface(helper) == 0, "with no nest plan the founders dug " + airBelowSurface(helper) + " blocks");
            helper.succeed();
        });
    }

    /** A queen without a king digs alone and closes the entrance herself. */
    @GameTest(template = "arena", timeoutTicks = 20000, skyAccess = true)
    public static void aQueenWithoutAKingSealsTheEntranceHerself(GameTestHelper helper) {
        foundColony(helper, false);
        helper.succeedWhen(() -> {
            ServerLevel level = helper.getLevel();
            Colony colony = colony(helper);
            helper.assertTrue(colony != null && colony.nest().findDigTarget(level) == null, "still digging");
            helper.assertBlockPresent(SavannaBlocks.TERMITE_MOUND.get(), new BlockPos(MIDDLE, SURFACE, MIDDLE));
            helper.assertTrue(colony.getQueen(level).blockPosition().equals(colony.nest().getFinishedRoomCenter(level)),
                    "the queen is not in the middle of the chamber");
        });
    }

    /**
     * The founding batch: once the pair have sealed themselves in, the queen lays 5 eggs in the chamber, they hatch into
     * nymphs, the pair feed the nymphs on their own fat until they grow into the first 5 workers, and the workers dig
     * the entrance open again (at night, when termites go out: on a moving test clock from 18:30).
     */
    @GameTest(template = "arena", timeoutTicks = 45000, skyAccess = true)
    public static void theFoundingBatchGrowsIntoWorkersWhoOpenTheEntrance(GameTestHelper helper) {
        firstFive(helper, false);
    }

    @GameTest(template = "arena", timeoutTicks = 45000, skyAccess = true)
    public static void trialFirstFiveOpenTheEntrance(GameTestHelper helper) {
        firstFive(helper, true);
    }

    @GameTest(template = "arena", timeoutTicks = 45000, skyAccess = true)
    public static void trialFirstFiveRecoveryOnlyOnce(GameTestHelper helper) {
        TestClock.moving(helper, 18.5);
        foundColony(helper, true, true);
        ServerLevel level = helper.getLevel();
        int[] batch = {1};
        helper.onEachTick(() -> {
            Colony colony = colony(helper);
            if (colony == null || batch[0] > 2) return;
            var brood = colony.brood();
            if (batch[0] == 1 && colony.queenCare().getEggsLaid() == 5) {
                helper.assertTrue(brood.countBrood(level) == 5, "lost brood before the interruption");
                brood.getEggs(level).forEach(egg -> egg.discard());
                brood.getLarvae(level).forEach(larva -> larva.discard());
                batch[0]++;
            } else if (batch[0] == 2 && colony.queenCare().getEggsLaid() == 7) {
                var eggs = brood.getEggs(level);
                helper.assertTrue(eggs.size() == 2 && eggs.stream().map(e -> e.commitment().path()).distinct().count() == 2,
                        "recovery should have one egg of each form");
                eggs.forEach(egg -> egg.discard());
                batch[0]++;
                helper.runAfterDelay(1400, () -> {
                    helper.assertTrue(colony.queenCare().isSpent(level) && colony.queenCare().getEggsLaid() == 7
                            && brood.countBrood(level) == 0, "the founders laid a third batch");
                    helper.succeed();
                });
            }
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void trialFirstFiveWaitAtWorkerCap(GameTestHelper helper) {
        ground(helper);
        trialQueen(helper);
        ServerLevel level = helper.getLevel();
        Colony colony = colony(helper);
        var queen = colony.getQueen(level);
        var brood = colony.brood();
        colony.queenCare().layFoundingEgg(level, queen.getX(), queen.getY(), queen.getZ());
        var egg = brood.getEggs(level).getFirst();
        var commitment = egg.commitment();
        CompoundTag saved = egg.saveWithoutId(new CompoundTag());
        egg.setCommitment(null);
        egg.load(saved);
        helper.assertTrue(commitment.path() == Brood.WorkerPath.FEMALE_FIRST && commitment.equals(egg.commitment()),
                "first egg changed on reload");
        int cap = colony.profile().colony().maxWorkers();
        colony.setCount(Caste.WORKER, cap);
        helper.assertTrue(brood.soldierWanted(level) != null, "test needs a soldier shortage");
        brood.hatchEgg(level, egg);
        var larva = brood.getLarvae(level).getFirst();
        larva.setFed(colony.profile().brood().larvaMeal());
        saved = larva.saveWithoutId(new CompoundTag());
        larva.setCommitment(null);
        larva.setFed(0);
        larva.load(saved);
        helper.assertTrue(commitment.equals(larva.commitment()) && larva.isFull(), "lost path or meals through hatch or reload");
        helper.assertTrue(!brood.hatchLarva(level, larva) && larva.getGrowsInto(colony) == null,
                "a committed worker switched to soldier at the cap");
        colony.setCount(Caste.WORKER, cap - 1);
        helper.assertTrue(brood.hatchLarva(level, larva) && colony.getCount(Caste.WORKER) == cap,
                "the waiting worker did not use the free place");
        helper.succeed();
    }

    private static void firstFive(GameTestHelper helper, boolean trial) {
        TestClock.moving(helper, 18.5);
        foundColony(helper, true, trial);
        boolean[] sealed = {false};
        helper.onEachTick(() -> {
            if (!sealed[0] && helper.getBlockState(new BlockPos(MIDDLE, SURFACE, MIDDLE)).is(SavannaBlocks.TERMITE_MOUND.get())) {
                sealed[0] = true;
                SavannaMod.LOGGER.info("[termite-test] tick {}: sealed in", helper.getTick());
            }
            Colony colony = colony(helper);
            if (colony != null && helper.getTick() % 400 == 0) {
                SavannaMod.LOGGER.info("[termite-test] tick {}: eggs laid {}, eggs {}, nymphs {}, workers {}", helper.getTick(),
                        colony.queenCare().getEggsLaid(), colony.brood().countEggs(helper.getLevel()),
                        colony.brood().countLarvae(helper.getLevel()), colony.getCount(TermiteWorkerEntity.CASTE));
            }
        });
        helper.succeedWhen(() -> {
            ServerLevel level = helper.getLevel();
            Colony colony = colony(helper);
            helper.assertTrue(colony != null && sealed[0], "not sealed in yet");
            helper.assertTrue(colony.queenCare().getEggsLaid() == 5, colony.queenCare().getEggsLaid() + " eggs laid, expected 5");
            helper.assertTrue(colony.brood().countBrood(level) == 0, "still " + colony.brood().countBrood(level) + " eggs and nymphs");
            var workers = TestIsolation.insectsOf(helper, TermiteWorkerEntity.class);
            helper.assertTrue(workers.size() == 5 && colony.getCount(TermiteWorkerEntity.CASTE) == 5,
                    workers.size() + " termite workers, the colony counts " + colony.getCount(TermiteWorkerEntity.CASTE) + ", expected 5");
            long majors = workers.stream().filter(TermiteWorkerEntity::secondWorkerForm).count();
            helper.assertTrue(majors == (trial ? 2 : 0), "unexpected major count " + majors);
            helper.assertTrue(workers.stream().allMatch(w -> colony.getId().equals(w.getColonyId())), "a worker is not in the colony");
            helper.assertTrue(colony.nest().isEntranceOpen(level), "the entrance is still closed");
        });
    }

    /** A queen swollen past the profile's too_big_to_walk_at cannot walk any more, and her hitbox has grown. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aSwollenQueenCanNoLongerWalk(GameTestHelper helper) {
        ground(helper);
        TermiteQueenEntity queen = helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        Vec3[] start = {null};
        helper.runAfterDelay(10, () -> {
            queen.setSize(0.6F);
            start[0] = queen.position();
            queen.getNavigator().moveTo(helper.absolutePos(new BlockPos(MIDDLE + 6, SURFACE, MIDDLE)), 1.0);
        });
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(queen.isTooBigToWalk(), "a queen of size 0.6 should be too big to walk");
            helper.assertTrue(queen.position().distanceTo(start[0]) < 0.1, "the swollen queen moved " + queen.position().distanceTo(start[0]) + " blocks");
            helper.assertTrue(queen.getBbWidth() > 0.6F, "her hitbox did not grow: " + queen.getBbWidth());
            helper.succeed();
        });
    }

    private static void ground(GameTestHelper helper) {
        for (int x = 0; x < 25; x++) {
            for (int z = 0; z < 25; z++) {
                for (int y = 0; y < SURFACE - 1; y++) {
                    helper.setBlock(x, y, z, Blocks.DIRT);
                }
                helper.setBlock(x, SURFACE - 1, z, Blocks.GRASS_BLOCK);
            }
        }
    }

    static void trialQueen(GameTestHelper helper) {
        var queen = helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        queen.becomeQueenOf(ColonyManager.get(helper.getLevel()).createTrial(SavannaSpecies.MACROTERMES,
                java.util.UUID.randomUUID(), queen.getUUID(), queen.blockPosition(),
                com.antcolonies.savanna.colony.SavannaParts.TERMITE_TRIAL));
    }

    private static void foundColony(GameTestHelper helper, boolean withKing) {
        foundColony(helper, withKing, false);
    }

    private static void foundColony(GameTestHelper helper, boolean withKing, boolean trial) {
        helper.getLevel().getServer().tickRateManager().setTickRate(2000.0F);
        ground(helper);
        if (trial) trialQueen(helper);
        else helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        if (withKing) {
            helper.runAfterDelay(5, () -> helper.spawn(SavannaEntities.TERMITE_KING.get(), MIDDLE + 2, SURFACE, MIDDLE + 1));
        }
        helper.onEachTick(() -> {
            if (helper.getTick() % 400 == 0) {
                Colony colony = colony(helper);
                SavannaMod.LOGGER.info("[termite-test] tick {}: {} of {} cells dug, entrance {}", helper.getTick(),
                        airBelowSurface(helper), CHAMBER_CELLS, helper.getBlockState(new BlockPos(MIDDLE, SURFACE, MIDDLE)));
                if (colony != null) {
                    SavannaMod.LOGGER.info("[termite-test] dig target {}, home {}", colony.nest().findDigTarget(helper.getLevel()),
                            colony.nest().getFinishedRoomCenter(helper.getLevel()));
                }
            }
        });
    }

    /** This test's termite colony (one with a living queen; found by its owner, test revamp R2). */
    private static Colony colony(GameTestHelper helper) {
        return TestScenes.colony(helper, SavannaSpecies.MACROTERMES);
    }

    private static int airBelowSurface(GameTestHelper helper) {
        int air = 0;
        for (int x = 0; x < 25; x++) {
            for (int z = 0; z < 25; z++) {
                for (int y = 0; y < SURFACE; y++) {
                    if (helper.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        air++;
                    }
                }
            }
        }
        return air;
    }
}
