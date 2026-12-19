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
}
