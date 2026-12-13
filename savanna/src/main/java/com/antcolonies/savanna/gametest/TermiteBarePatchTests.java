package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.MIDDLE;
import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.UUID;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.DryGrassBlock;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Bare patches and grass growing back (the user's plan of 2026-10-14; {@link com.antcolonies.savanna.colony.BarePatches}): dry
 * grass the termites eat away by a foraging hole leaves bare ground, grass eaten farther out does not, and every eaten
 * tuft grows back green later, the bare ground turning back to grass.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteBarePatchTests {
    /**
     * A colony with its nest and foraging holes dug. Three tufts of dry grass: one 2 blocks out from the first hole, one
     * far from every hole, and one that a stone is put on after it is eaten. Each is eaten away (its pieces cut as a
     * forager would). The ground by the hole turns bare (coarse dirt), the far ground stays grass. Then they grow back:
     * green tufts where the spot is free, the bare ground grass again; none under the stone. And (review R5-53) the
     * tufts grown back dry step by step by the bare patches' own clock, with no random tick, and once dry the colony
     * knows of them again. A clipped tuft of the deadwood flats, on their pan, grows back clipped and is food at once.
     */
    @GameTest(template = "arena", timeoutTicks = 2000)
    public static void dryGrassEatenByAHoleLeavesBareGroundAndGrowsBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 25; x++) {
            for (int z = 0; z < 25; z++) {
                for (int y = 0; y < SURFACE - 1; y++) {
                    helper.setBlock(x, y, z, Blocks.DIRT);
                }
                helper.setBlock(x, SURFACE - 1, z, Blocks.GRASS_BLOCK);
            }
        }
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        helper.runAfterDelay(5, () -> helper.spawn(SavannaEntities.TERMITE_WORKER.get(), MIDDLE - 2, SURFACE, MIDDLE - 2));
        BlockPos[] tufts = new BlockPos[3]; // by the hole, far out, under a stone later
        BlockPos[] stubble = new BlockPos[1]; // a clipped tuft on the flats' pan
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null && !colony.isFounding(), "no termite colony with workers");
            TermiteScenes.digNestAtOnce(level, colony);
            NestPlan.ForagingTunnel first = colony.nest().getForagingTunnels(level).get(0);
            Direction out = first.side();
            tufts[0] = first.hole().above().relative(out, 2);
            // Far out: on the side of the nest away from every hole, past the holes' radius.
            tufts[1] = tufts[0].relative(out.getClockWise(), 9);
            tufts[2] = tufts[0].relative(out.getCounterClockWise(), 9);
            for (BlockPos tuft : tufts) {
                helper.assertTrue(level.getBlockState(tuft.below()).is(Blocks.GRASS_BLOCK), "no grass block under " + tuft.toShortString());
                for (NestPlan.ForagingTunnel tunnel : colony.nest().getForagingTunnels(level)) {
                    if (tuft != tufts[0]) {
                        helper.assertTrue(Math.max(Math.abs(tunnel.hole().getX() - tuft.getX()), Math.abs(tunnel.hole().getZ() - tuft.getZ())) > 3,
                                "the far tuft " + tuft.toShortString() + " is near a hole");
                    }
                }
                level.setBlock(tuft, SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
                UUID forager = UUID.randomUUID();
                for (int piece = 0; piece < 20 && !level.getBlockState(tuft).isAir(); piece++) {
                    colony.food().clippedGrass(level, tuft, forager);
                }
                helper.assertTrue(level.getBlockState(tuft).isAir(), "the tuft at " + tuft.toShortString() + " was not eaten away");
            }
            helper.assertTrue(level.getBlockState(tufts[0].below()).is(Blocks.COARSE_DIRT), "no bare ground by the hole");
            helper.assertTrue(level.getBlockState(tufts[1].below()).is(Blocks.GRASS_BLOCK), "bare ground far from the holes");
            helper.assertTrue(colony.part(com.antcolonies.savanna.colony.SavannaParts.BARE_PATCHES).orElseThrow().waiting() == 3, "not 3 tufts waiting: " + colony.part(com.antcolonies.savanna.colony.SavannaParts.BARE_PATCHES).orElseThrow().describe());
            level.setBlock(tufts[2], Blocks.STONE.defaultBlockState(), 3);
            stubble[0] = tufts[1].relative(out.getOpposite(), 2);
            level.setBlock(stubble[0].below(), GroundBlocks.HARDPAN_FLAT.get().defaultBlockState(), 3);
            level.setBlock(stubble[0], SavannaBlocks.DRY_GRASS.get().defaultBlockState().setValue(DryGrassBlock.GROWTH, DryGrassBlock.Growth.CLIPPED), 3);
            UUID cutter = UUID.randomUUID();
            for (int piece = 0; piece < 20 && !level.getBlockState(stubble[0]).isAir(); piece++) {
                colony.food().clippedGrass(level, stubble[0], cutter);
            }
            helper.assertTrue(level.getBlockState(stubble[0]).isAir(), "the clipped tuft was not eaten away");
            colony.part(com.antcolonies.savanna.colony.SavannaParts.BARE_PATCHES).orElseThrow().growBackSoonForTests(level);
        });
        helper.runAfterDelay(400, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            for (int i = 0; i < 2; i++) {
                helper.assertTrue(level.getBlockState(tufts[i]).is(SavannaBlocks.DRY_GRASS.get())
                        && level.getBlockState(tufts[i]).getValue(DryGrassBlock.GROWTH) == DryGrassBlock.Growth.GREEN,
                        "no green tuft grew back at " + tufts[i].toShortString() + ": " + level.getBlockState(tufts[i]));
                helper.assertTrue(level.getBlockState(tufts[i].below()).is(Blocks.GRASS_BLOCK), "the ground at " + tufts[i].toShortString() + " is not grass again");
            }
            helper.assertTrue(level.getBlockState(tufts[2]).is(Blocks.STONE), "the stone was replaced");
            helper.assertTrue(level.getBlockState(stubble[0]).is(SavannaBlocks.DRY_GRASS.get())
                    && level.getBlockState(stubble[0]).getValue(DryGrassBlock.GROWTH) == DryGrassBlock.Growth.CLIPPED,
                    "on the pan grew " + level.getBlockState(stubble[0]));
            helper.assertTrue(colony.foodMap().isKnown(stubble[0]), "the colony was not told of the clipped tuft grown back");
            helper.assertTrue(colony.part(com.antcolonies.savanna.colony.SavannaParts.BARE_PATCHES).orElseThrow().waiting() == 0, "tufts still waiting: " + colony.part(com.antcolonies.savanna.colony.SavannaParts.BARE_PATCHES).orElseThrow().describe());
            // Review R5-53: the two tufts are kept until they are food again, and dry by the part's own clock (no
            // random tick comes here: no player is near, as beside a spectator).
            var patches = colony.part(com.antcolonies.savanna.colony.SavannaParts.BARE_PATCHES).orElseThrow();
            helper.assertTrue(patches.drying() == 2, "the 2 tufts grown back should be kept until they are dry: " + patches.describe());
            helper.assertTrue(!colony.foodMap().isKnown(tufts[1]), "a green tuft is no food yet");
            patches.growBackSoonForTests(level);
        });
        helper.runAfterDelay(800, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            var patches = colony.part(com.antcolonies.savanna.colony.SavannaParts.BARE_PATCHES).orElseThrow();
            for (int i = 0; i < 2; i++) {
                helper.assertTrue(level.getBlockState(tufts[i]).is(SavannaBlocks.DRY_GRASS.get())
                        && level.getBlockState(tufts[i]).getValue(DryGrassBlock.GROWTH) == DryGrassBlock.Growth.DRYING,
                        "the tuft at " + tufts[i].toShortString() + " did not dry its first step: " + level.getBlockState(tufts[i]));
            }
            helper.assertTrue(patches.drying() == 2, "the 2 drying tufts should still be kept: " + patches.describe());
            patches.growBackSoonForTests(level);
        });
        helper.runAfterDelay(1200, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            var patches = colony.part(com.antcolonies.savanna.colony.SavannaParts.BARE_PATCHES).orElseThrow();
            for (int i = 0; i < 2; i++) {
                helper.assertTrue(level.getBlockState(tufts[i]).is(SavannaBlocks.DRY_GRASS.get())
                        && level.getBlockState(tufts[i]).getValue(DryGrassBlock.GROWTH) == DryGrassBlock.Growth.DRY,
                        "the tuft at " + tufts[i].toShortString() + " is not dry again: " + level.getBlockState(tufts[i]));
                helper.assertTrue(colony.foodMap().isKnown(tufts[i]), "the colony was not told of the tuft that is food again at " + tufts[i].toShortString());
            }
            helper.assertTrue(patches.drying() == 0, "dry tufts should be let go: " + patches.describe());
            helper.succeed();
        });
    }
}
