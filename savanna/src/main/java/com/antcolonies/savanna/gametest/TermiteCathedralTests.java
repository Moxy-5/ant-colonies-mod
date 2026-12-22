package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestScenes;
import java.util.Map;
import java.util.TreeMap;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.block.TermiteMouthBlock;
import com.antcolonies.savanna.block.TermiteSpireBlock;
import com.antcolonies.savanna.block.TermiteTunnelBlock;
import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.colony.MoundGrowth;
import com.antcolonies.savanna.colony.MoundPlan;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Termites build the cathedral mound from inside (tunnel plan step 4): a real colony grows its mound up to the young
 * cathedral (stage 5: a low dome with a small spire, its chimney mouth and ramps), one stage after the other, carving
 * the plan's tunnels, putting up and reshaping the pieces, and working on the outside through windows it plugs again.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteCathedralTests {
    private static final int YOUNG = 5;

    /** What is still to do on the colony's mound at the stage it builds now, by kind (empty when it is all done). */
    static Map<String, Integer> jobsLeft(ServerLevel level, Colony colony) {
        Map<String, Integer> left = new TreeMap<>();
        for (Map.Entry<BlockPos, MoundPlan.Part> entry : colony.part(SavannaParts.MOUND).orElseThrow().getParts(level).entrySet()) {
            MoundGrowth.Job job = colony.part(SavannaParts.MOUND).orElseThrow().jobAt(level, entry.getKey(), entry.getValue());
            if (job != null) {
                left.merge(job.name().toLowerCase(), 1, Integer::sum);
            }
        }
        return left;
    }

    /** Sides of the mound's tunnel blocks open to the air outside (windows not plugged again): there must be none. */
    static int openWindows(ServerLevel level, Colony colony) {
        Map<BlockPos, MoundPlan.Part> parts = colony.part(SavannaParts.MOUND).orElseThrow().getParts(level);
        int open = 0;
        for (Map.Entry<BlockPos, MoundPlan.Part> entry : parts.entrySet()) {
            BlockState state = level.getBlockState(entry.getKey());
            if (!(state.getBlock() instanceof TermiteTunnelBlock)) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos beside = entry.getKey().relative(side);
                if (state.getValue(TermiteTunnelBlock.OPEN.get(side)) && parts.get(beside) != MoundPlan.Part.OPEN
                        && level.getBlockState(beside).getCollisionShape(level, beside).isEmpty()) {
                    open++;
                }
            }
        }
        return open;
    }

    /** Logs every job left (where, what, what stands there) and what every worker is up to: for working out a stall. */
    static void describe(GameTestHelper helper, ServerLevel level, Colony colony) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (Map.Entry<BlockPos, MoundPlan.Part> entry : colony.part(SavannaParts.MOUND).orElseThrow().getParts(level).entrySet()) {
            MoundGrowth.Job job = colony.part(SavannaParts.MOUND).orElseThrow().jobAt(level, entry.getKey(), entry.getValue());
            if (job != null) {
                SavannaMod.LOGGER.info("[cathedral-test]   left: {} {} at {} (from the entrance {}), now {}", job, entry.getValue(),
                        entry.getKey().subtract(origin).toShortString(), entry.getKey().subtract(colony.getCenter()).toShortString(), level.getBlockState(entry.getKey()));
            }
        }
        for (com.antcolonies.savanna.entity.TermiteWorkerEntity worker : TestIsolation.insectsOf(helper, 8, com.antcolonies.savanna.entity.TermiteWorkerEntity.class)) {
            SavannaMod.LOGGER.info("[cathedral-test]   worker {} at {} on {}, carrying {}, goals {}, walking {}", worker.getId(),
                    worker.blockPosition().subtract(origin).toShortString(), worker.getNavigator().getFoothold(), worker.getCarriedBlock(),
                    worker.goalSelector.getAvailableGoals().stream().filter(g -> g.isRunning()).map(g -> g.getGoal().getClass().getSimpleName()).toList(),
                    !worker.getNavigator().isDone());
        }
    }

    /**
     * A queen, a king and 8 workers on deep ground; the colony earns stage 5 at once and its termites build up to it
     * (it is always night here, so they may bite windows; wet soil sets at once). In the end every cell of the young
     * cathedral is as the plan has it (soil, tunnels carved, ramps, spire pieces and the mouth), and no window is left
     * open to the outside.
     */
    @GameTest(template = "arena", timeoutTicks = 120000, skyAccess = true, batch = "cathedral")
    public static void termitesBuildTheYoungCathedralFromInside(GameTestHelper helper) {
        helper.getLevel().getServer().tickRateManager().setTickRate(2000.0F);
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), TermiteMoundTests.MIDDLE, TermiteMoundTests.SURFACE, TermiteMoundTests.MIDDLE);
        helper.runAfterDelay(5, () -> {
            helper.spawn(SavannaEntities.TERMITE_KING.get(), TermiteMoundTests.MIDDLE + 2, TermiteMoundTests.SURFACE, TermiteMoundTests.MIDDLE + 1);
            for (int i = 0; i < 8; i++) {
                helper.spawn(SavannaEntities.TERMITE_WORKER.get(), TermiteMoundTests.MIDDLE - 3 + i % 4, TermiteMoundTests.SURFACE,
                        TermiteMoundTests.MIDDLE - 3 + i / 4);
            }
        });
        int[] lastStage = {0};
        TestClock.still(helper, 0.0); // midnight: the mound is built at foraging time
        helper.onEachTick(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            if (colony == null || colony.isFounding()) {
                return;
            }
            ServerLevel level = helper.getLevel();
            if (colony.part(SavannaParts.MOUND).orElseThrow().getEarnedStage(level) != YOUNG) {
                colony.part(SavannaParts.MOUND).orElseThrow().setStage(level, YOUNG);
            }
            // Wet soil sets at once.
            for (var entry : colony.part(SavannaParts.MOUND).orElseThrow().getParts(level).entrySet()) {
                BlockState state = level.getBlockState(entry.getKey());
                if (state.getBlock() instanceof TermiteMoundBlock && TermiteMoundBlock.isFinished(state) && state.getValue(TermiteMoundBlock.AGE) == 0) {
                    level.setBlockAndUpdate(entry.getKey(), state.setValue(TermiteMoundBlock.AGE, 1));
                }
            }
            int stage = colony.part(SavannaParts.MOUND).orElseThrow().getStage(level);
            if (stage != lastStage[0] || helper.getTick() % 2000 == 0) {
                SavannaMod.LOGGER.info("[cathedral-test] tick {}: building stage {}, left {}, windows open {}", helper.getTick(), stage,
                        jobsLeft(level, colony), openWindows(level, colony));
                lastStage[0] = stage;
                if (helper.getTick() % 10000 == 0) {
                    describe(helper, level, colony);
                }
            }
        });
        helper.succeedWhen(() -> {
            ServerLevel level = helper.getLevel();
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null && !colony.isFounding(), "no colony with workers yet");
            int stage = colony.part(SavannaParts.MOUND).orElseThrow().getStage(level);
            helper.assertTrue(stage == YOUNG, "still building stage " + stage + " (left " + jobsLeft(level, colony) + ")");
            Map<String, Integer> left = jobsLeft(level, colony);
            helper.assertTrue(left.isEmpty(), "stage " + YOUNG + " is not finished: " + left);
            helper.assertTrue(openWindows(level, colony) == 0, openWindows(level, colony) + " windows are still open to the outside");
        });
    }

    /** Puts the user's own half-built stage 14 mound (dumped from their save) round the colony's entrance. */
    private static void putUpTheUsersMound(ServerLevel level, Colony colony) {
        try (var in = TermiteCathedralTests.class.getResourceAsStream("/data/antcolonies/gametest_user_mound_14.txt")) {
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\\R")) {
                if (line.isBlank()) {
                    continue;
                }
                String[] f = line.trim().split(" ", 4);
                BlockPos pos = colony.getCenter().offset(Integer.parseInt(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2]));
                BlockState state = net.minecraft.commands.arguments.blocks.BlockStateParser
                        .parseForBlock(net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), f[3], false).blockState();
                level.setBlock(pos, state, 2);
            }
        } catch (Exception e) {
            throw new RuntimeException("could not put up the user's mound", e);
        }
    }

    /**
     * The user's report, with their own mound (stage 14 half built, dumped from their save, same shape seed): the
     * termites all stood at the top where the bottom of the main spire goes and nothing more was built. Night and day
     * take turns and wet soil sets at its own pace, as in their world. The termites must finish stage 14. On the test
     * clock (roadmap 3a): real nights and days from 18:30 (they took turns every 12,000 ticks before).
     */
    @GameTest(template = "arena", timeoutTicks = 240000, skyAccess = true, batch = "usermound")
    public static void termitesFinishTheUsersHalfBuiltStageFourteen(GameTestHelper helper) {
        helper.getLevel().getServer().tickRateManager().setTickRate(4000.0F);
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), TermiteMoundTests.MIDDLE, TermiteMoundTests.SURFACE, TermiteMoundTests.MIDDLE);
        helper.runAfterDelay(5, () -> {
            helper.spawn(SavannaEntities.TERMITE_KING.get(), TermiteMoundTests.MIDDLE + 2, TermiteMoundTests.SURFACE, TermiteMoundTests.MIDDLE + 1);
            for (int i = 0; i < 12; i++) {
                helper.spawn(SavannaEntities.TERMITE_WORKER.get(), TermiteMoundTests.MIDDLE - 3 + i % 4, TermiteMoundTests.SURFACE,
                        TermiteMoundTests.MIDDLE - 3 + i / 4);
            }
        });
        TestClock clock = TestClock.moving(helper, 18.5); // a whole night first
        int[] lastLeft = {-1};
        boolean[] built = {false};
        java.util.Map<java.util.UUID, Integer> royalDigTicks = new java.util.HashMap<>();
        helper.onEachTick(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            if (colony == null || colony.isFounding()) {
                return;
            }
            ServerLevel level = helper.getLevel();
            if (!built[0]) {
                if (colony.nest().isEntrancePlugged(level)) {
                    return;
                }
                colony.part(SavannaParts.MOUND).orElseThrow().setSeedForTests(-1005795587942992884L);
                colony.part(SavannaParts.MOUND).orElseThrow().setWorkStage(level, 14);
                putUpTheUsersMound(level, colony);
                built[0] = true;
                SavannaMod.LOGGER.info("[user-mound-test] tick {}: the user's mound put up", helper.getTick());
            }
            // The royal pair dig only while they found the colony (the full run of 2026-10-16: here the king, with workers
            // round him and no finished room, tried to dig the shaft for ever, 29 ms a tick of failed route searches).
            // A dig begun while founding may run on a tick or two after the workers join: the game checks a running goal
            // only every other tick (the run of 2026-10-17 caught that gap), so only longer counts.
            for (com.antcolonies.entity.AbstractAntEntity royal : TestIsolation.insectsOf(level, colony, com.antcolonies.entity.AbstractAntEntity.class)) {
                if (royal instanceof com.antcolonies.savanna.entity.TermiteKingEntity || royal instanceof com.antcolonies.savanna.entity.TermiteQueenEntity) {
                    boolean digs = royal.goalSelector.getAvailableGoals().stream()
                            .anyMatch(g -> g.isRunning() && g.getGoal() instanceof com.antcolonies.entity.goal.DigGoal);
                    int ticks = digs ? royalDigTicks.merge(royal.getUUID(), 1, Integer::sum) : 0;
                    if (!digs) {
                        royalDigTicks.remove(royal.getUUID());
                    }
                    helper.assertTrue(ticks <= 3, "the " + royal.getType().getDescription().getString() + " digs, though the colony has workers");
                }
            }
            // The test world has no random ticks: wet soil sets here at about the game's pace (a finished block in about 20
            // minutes at normal speed, see TermiteMoundBlock).
            for (BlockPos pos : colony.part(SavannaParts.MOUND).orElseThrow().getParts(level).keySet()) {
                BlockState state = level.getBlockState(pos);
                if (state.hasProperty(com.antcolonies.savanna.block.MoundSoil.AGE) && state.getValue(com.antcolonies.savanna.block.MoundSoil.AGE) == 0
                        && (!(state.getBlock() instanceof TermiteMoundBlock) || TermiteMoundBlock.isFinished(state))
                        && level.getRandom().nextInt(24000) == 0) {
                    level.setBlockAndUpdate(pos, state.setValue(com.antcolonies.savanna.block.MoundSoil.AGE, 1));
                }
            }
            if (helper.getTick() % 3000 == 0) {
                long outside = TestIsolation.insectsOf(helper, 8, com.antcolonies.savanna.entity.TermiteWorkerEntity.class).stream()
                        .filter(w -> !colony.nest().isInside(level, w.blockPosition())).count();
                SavannaMod.LOGGER.info("[user-mound-test]   workers outside: {}", outside);
                Map<String, Integer> left = jobsLeft(level, colony);
                int total = left.values().stream().mapToInt(Integer::intValue).sum();
                SavannaMod.LOGGER.info("[user-mound-test] tick {} ({}): building stage {}, left {}, windows open {}", helper.getTick(),
                        clock.describe(), colony.part(SavannaParts.MOUND).orElseThrow().getStage(level), left, openWindows(level, colony));
                if (helper.getTick() % 12000 == 9000) {
                    describe(helper, level, colony);
                }
                lastLeft[0] = total;
            }
        });
        helper.succeedWhen(() -> {
            ServerLevel level = helper.getLevel();
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(built[0], "the user's mound is not put up yet");
            Map<String, Integer> left = jobsLeft(level, colony);
            helper.assertTrue(left.isEmpty(), "stage 14 is not finished: " + left);
        });
    }
}
