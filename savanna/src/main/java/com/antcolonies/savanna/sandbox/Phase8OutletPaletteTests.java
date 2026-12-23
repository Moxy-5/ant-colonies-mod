package com.antcolonies.savanna.sandbox;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Side;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Direct arena-authority controls. Not evidence of free crew attendance or departure. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8OutletPaletteTests {
    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 120, batch = "p8_outlet_palette")
    public static void phase8OutletLidSurvivesNeighborAndPreservesOwnership(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
        var c = session.lineageColony(level, false);
        var host = session.activeFlight();
        var side = Side.EAST;
        var at = Phase8FlankTrial.flank(c.getCenter(), side).plug();
        var legacy = SavannaBlocks.TERMITE_MOUND.get().defaultBlockState();
        var expected = legacy.setValue(TermiteMoundBlock.LAYERS, TermiteMoundBlock.FINISHED)
                .setValue(TermiteMoundBlock.AGE, TermiteMoundBlock.OLDEST);
        var initial = session.save(new CompoundTag(), level.registryAccess());
        h.assertTrue(initial.getCompound("flight").getInt("format") == 3
                && level.getBlockState(at) == expected && expected.canSurvive(level, at)
                && host.ownsFlank(level, c, side) && !host.outletOpen(level, c, side)
                && host.matchesCell(at, expected) && !host.matchesCell(at, legacy), "Not an exact stable closed lid");

        // Real neighbour updates; the original unfinished unsupported lid fell to air here.
        level.setBlockAndUpdate(at.above(), Blocks.EMERALD_BLOCK.defaultBlockState());
        h.assertTrue(level.getBlockState(at) == expected && !host.writeOutlet(level, c, side, true)
                && level.getBlockState(at.above()).is(Blocks.EMERALD_BLOCK), "Covered opening or destroyed lid/cover");
        level.setBlockAndUpdate(at.above(), Blocks.AIR.defaultBlockState());
        h.assertTrue(host.writeOutlet(level, c, side, true) && host.outletOpen(level, c, side)
                && level.isEmptyBlock(at) && !host.matchesCell(at, expected), "Cannot open after relief, or reset accepts new lid");
        var opened = session.save(new CompoundTag(), level.registryAccess());
        var read = TermiteSandboxSession.load(opened, level.registryAccess());
        h.assertTrue(opened.equals(read.save(new CompoundTag(), level.registryAccess()))
                && !read.activeFlight().matchesCell(at, expected), "Open receipt was lost across reload");
        level.setBlockAndUpdate(at, expected);
        h.assertTrue(!host.writeOutlet(level, c, side, false) && !host.ownsFlank(level, c, side)
                && !host.matchesCell(at, expected) && level.getBlockState(at) == expected, "Claimed a replacement in an open aperture");
        level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        h.assertTrue(host.writeOutlet(level, c, side, false) && host.matchesCell(at, expected)
                && level.getBlockState(at) == expected, "Did not restore the exact original stable checkpoint");
        level.setBlockAndUpdate(at, Blocks.GOLD_BLOCK.defaultBlockState());
        h.assertTrue(!host.ownsFlank(level, c, side) && !host.writeOutlet(level, c, side, true)
                && level.getBlockState(at).is(Blocks.GOLD_BLOCK), "Removed or adopted a foreign replacement");

        // Deliberately synthesize the old wire dialect and explicitly place the old physical state.
        var old = initial.copy();
        old.getCompound("flight").putInt("format", 2);
        old.getCompound("flight").remove("outletPalette");
        var earlier = TermiteSandboxSession.load(old, level.registryAccess());
        h.assertTrue(old.equals(earlier.save(new CompoundTag(), level.registryAccess()))
                && earlier.activeFlight().matchesCell(at, legacy) && !earlier.activeFlight().matchesCell(at, expected),
                "Legacy dialect or its sole closed-state witness changed");
        level.setBlock(at, legacy, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        h.assertTrue(earlier.activeFlight().ownsFlank(level, c, side) && !host.ownsFlank(level, c, side),
                "A legacy replacement granted modern authority or lost its own");
        level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        h.assertTrue(!earlier.activeFlight().ownsFlank(level, c, side)
                && !earlier.activeFlight().writeOutlet(level, c, side, true), "Inferred a missing old lid");
        for (int change = 0; change < 5; change++) {
            var malformed = initial.copy();
            var flight = malformed.getCompound("flight");
            switch (change) {
                case 0 -> flight.remove("outletPalette");
                case 1 -> flight.putInt("outletPalette", 1);
                case 2 -> flight.putString("outletPalette", "unrecognized");
                case 3 -> flight.putInt("format", 2);
                case 4 -> flight.putInt("format", 4);
            }
            var held = TermiteSandboxSession.load(malformed, level.registryAccess());
            h.assertTrue(held.scene() == null && held.activeFlight() == null
                    && malformed.equals(held.save(new CompoundTag(), level.registryAccess())), "Malformed lid dialect activated or changed");
        }
        SavannaMod.LOGGER.info("[p8-lids] age={} layers={} directNeighbor=true relieved=true openReplacementHeld=true "
                + "closedForeignHeld=true legacyExact=true badDialects=5", TermiteMoundBlock.OLDEST, TermiteMoundBlock.FINISHED);
        h.succeed();
    }
}
