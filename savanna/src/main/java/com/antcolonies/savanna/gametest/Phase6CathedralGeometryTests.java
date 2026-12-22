package com.antcolonies.savanna.gametest;

import java.util.UUID;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.nav.Doorway;
import com.antcolonies.nav.DoorwayMotion;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.nav.Route;
import com.antcolonies.nav.StepKind;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.block.MoundSoil;
import com.antcolonies.savanna.block.TermiteMouthBlock;
import com.antcolonies.savanna.block.TermiteRampBlock;
import com.antcolonies.savanna.block.TermiteSpireBlock;
import com.antcolonies.savanna.block.TermiteTunnelBlock;
import com.antcolonies.savanna.colony.Mound;
import com.antcolonies.savanna.colony.MoundPlan;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase6CathedralGeometryTests {
    private static final BlockPos FIRST_SPIRE = new BlockPos(10, 3, 10);
    private static final BlockPos COMPACT_TIP = FIRST_SPIRE.above(3);

    private static BlockState compact() {
        return SavannaBlocks.TERMITE_COMPACT_MOUTH.get().defaultBlockState().setValue(MoundSoil.AGE, 2);
    }

    private static boolean side(int mask, Direction side) {
        return (mask & (1 << side.get3DDataValue())) != 0;
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase6GeometryCompactCollisionAndLegacyMouth(GameTestHelper helper) {
        BlockPos rel = new BlockPos(10, 12, 10);
        var level = helper.getLevel();
        var abs = helper.absolutePos(rel);
        helper.setBlock(rel, compact());
        var compactBlock = SavannaBlocks.TERMITE_COMPACT_MOUTH.get();
        var legacy = SavannaBlocks.TERMITE_MOUTH.get();
        helper.assertTrue(legacy.mouthHeight() == 28.0 / 16.0 && legacy.mouthRadius() == 3.0 / 16.0,
                "legacy rim changed");
        helper.assertTrue(compactBlock.mouthHeight() == 1.0 && compactBlock.mouthRadius() == 2.0 / 16.0,
                "compact rim leaves the block or has wrong width");

        var profile = helper.getBlockState(rel);
        var shape = profile.getCollisionShape(level, abs, CollisionContext.empty());
        helper.assertTrue(shape.max(Direction.Axis.Y) == 1.0 && shape.bounds().getXsize() == .5,
                "outline/solid collision ought to fit within the 8px shoulder and one cell");
        helper.assertTrue(shape.toAabbs().stream().filter(box -> box.maxY == 1.0).allMatch(box -> box.getXsize() == .25),
                "solid collision does not taper to the 4px rim");
        helper.assertTrue(compactBlock.widthAt(profile, 0.1) == .5 && compactBlock.widthAt(profile, 0.95) == .25,
                "climb silhouette differs from collision");
        helper.assertTrue(helper.getBlockState(rel.above()).isAir(), "cap or marker occupied the air above height 13");
        helper.assertFalse(side(compactBlock.openSides(level, abs, profile), Direction.DOWN), "unsupported downward channel");
        helper.setBlock(rel.below(), SavannaBlocks.TERMITE_SPIRE.get().defaultBlockState().setValue(TermiteSpireBlock.THICKNESS, 2));
        int openings = compactBlock.openSides(level, abs, profile);
        helper.assertTrue(side(openings, Direction.UP) && side(openings, Direction.DOWN), "spire and compact mouth do not join");

        var worker = SavannaEntities.TERMITE_WORKER.get().create(level);
        var soldier = SavannaEntities.TERMITE_MINOR_SOLDIER.get().create(level);
        helper.assertTrue(new LevelCellMap(level, worker).isMouth(abs), "worker does not recognize compact doorway");
        helper.assertTrue(profile.getCollisionShape(level, abs, CollisionContext.of(worker)).isEmpty(), "worker blocked in cap");
        helper.assertFalse(new LevelCellMap(level, soldier).isMouth(abs), "soldier gained a route through compact cap");
        helper.assertFalse(profile.getCollisionShape(level, abs, CollisionContext.of(soldier)).isEmpty(), "soldier clips into cap");

        helper.setBlock(rel.east(), Blocks.STONE);
        level.setBlock(abs, Block.updateFromNeighbourShapes(profile, level, abs), 2);
        var flush = helper.getBlockState(rel);
        helper.assertFalse(flush.getValue(TermiteMouthBlock.SLIM), "cap beside rock failed to use its flush shoulder");
        helper.assertTrue(flush.getCollisionShape(level, abs).max(Direction.Axis.Y) == 1.0
                        && compactBlock.widthAt(flush, 0.95) == .25,
                "flush shape changes rim or exceeds the cell");
        helper.succeed();
    }

    /** Prepared mature geometry only: one side drops two blocks off the entrance grade. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase6GeometryMatureTrialOnSteppedGround(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(32, 14, 32));
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                int grade = x >= 2 ? -3 : -1;
                for (int y = -3; y <= 0; y++) {
                    level.setBlock(origin.offset(x, y, z), (y <= grade ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2);
                }
            }
        }
        var manager = ColonyManager.get(level);
        var id = UUID.randomUUID();
        var colony = manager.createTrial(SavannaSpecies.MACROTERMES, id, UUID.randomUUID(), origin, SavannaParts.TERMITE_TRIAL);
        try {
            colony.nest().configurePhase6Trial(true, 42L);
            Mound mound = colony.part(SavannaParts.MOUND).orElseThrow();
            mound.buildInstantly(level, 13);
            var knownDownhillWall = origin.offset(3, 0, 0);
            helper.assertTrue(level.getBlockState(knownDownhillWall).is(SavannaBlocks.TERMITE_MOUND.get())
                    && level.getBlockState(knownDownhillWall.below()).is(SavannaBlocks.TERMITE_MOUND.get())
                    && level.getBlockState(knownDownhillWall.below(2)).is(SavannaBlocks.TERMITE_MOUND.get())
                    && level.getBlockState(knownDownhillWall.below(3)).is(Blocks.DIRT),
                    "the Variant 6 foot does not meet the low side of the stepped ground");
            var ramp = level.getBlockState(origin.offset(-3, 1, 3));
            helper.assertTrue(ramp.is(SavannaBlocks.TERMITE_RAMP.get())
                            && ramp.getValue(TermiteRampBlock.FACING) == Direction.EAST
                            && ramp.getValue(TermiteRampBlock.SHAPE) == StairsShape.OUTER_LEFT,
                    "the seed-42 side ramp lost its planned orientation");
            for (int y = 0; y <= 6; y++) {
                helper.assertTrue(level.isEmptyBlock(origin.above(y)), "installed shaft is blocked at " + y);
            }
            for (int y = 7; y <= 8; y++) {
                helper.assertTrue(level.getBlockState(origin.above(y)).is(SavannaBlocks.TERMITE_TUNNEL.get()),
                        "shaft has no installed tunnel at " + y);
            }
            for (int y = 9; y <= 11; y++) {
                helper.assertTrue(level.getBlockState(origin.above(y)).is(SavannaBlocks.TERMITE_SPIRE.get())
                                && level.getBlockState(origin.above(y)).getValue(TermiteSpireBlock.THICKNESS) == y - 9,
                        "wrong installed spire piece at " + y);
            }
            int mouths = 0;
            for (var at : mound.partsNow(level).entrySet()) {
                if (at.getValue() == MoundPlan.Part.MOUTH) {
                    helper.assertTrue(level.getBlockState(at.getKey()).is(SavannaBlocks.TERMITE_COMPACT_MOUTH.get()),
                            "Variant 6 placed a legacy-height mouth");
                    mouths++;
                }
            }
            helper.assertTrue(mouths == 3 && level.getBlockState(origin.above(12)).is(SavannaBlocks.TERMITE_COMPACT_MOUTH.get())
                    && level.isEmptyBlock(origin.above(13)), "wrong cap or clearance on stepped ground");
            SavannaMod.LOGGER.info("[p6-geometry] mature seed 42 installed with 2 supporting soil cells downhill, {} compact mouths and open Y+13", mouths);
            helper.succeed();
        } finally {
            manager.removeColony(id);
        }
    }

    private static boolean has(Route route, StepKind kind) {
        return route != null && route.steps().stream().anyMatch(step -> step.kind() == kind);
    }

    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true)
    public static void phase6GeometryRealWorkerTraversesCompactMouthBothWays(GameTestHelper helper) {
        // Same real window, elbow and upward tunnel as the known legacy path; a third hollow spire segment and compact
        // cap replace the legacy top. This deliberately tests connected installed geometry, not a construction press.
        TermiteTunnelTests.lumpWithATunnel(helper);
        var level = helper.getLevel();
        helper.setBlock(COMPACT_TIP.below(), SavannaBlocks.TERMITE_SPIRE.get().defaultBlockState()
                .setValue(TermiteSpireBlock.THICKNESS, 2).setValue(MoundSoil.AGE, 2));
        helper.setBlock(COMPACT_TIP, compact());
        var cap = helper.absolutePos(COMPACT_TIP);
        var window = helper.absolutePos(TermiteTunnelTests.TUNNEL.getFirst());
        var far = helper.absolutePos(new BlockPos(16, 1, 10));
        TermiteWorkerEntity worker = SavannaTests.loneTermite(helper, 3, 1, 10);
        double rim = cap.getY() + ((Doorway) level.getBlockState(cap).getBlock()).mouthHeight();
        int[] phase = {0};
        int[] channelTicks = new int[2];
        int[] peeks = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() < 10) return;
            var nav = worker.getNavigator();
            if ((phase[0] == 1 || phase[0] == 3) && nav.isInChannel() && worker.blockPosition().getX() == cap.getX()
                    && worker.blockPosition().getZ() == cap.getZ() && worker.getY() >= cap.getY() - 3
                    && worker.getY() < cap.getY()) {
                channelTicks[phase[0] == 1 ? 0 : 1]++;
            }
            if (phase[0] == 2 && nav.isPeeking()) {
                helper.assertTrue(Math.abs(worker.getY() - (rim - DoorwayMotion.peekDepth(worker.getScale()))) < .02,
                        "exit animation does not use the actual compact rim");
                peeks[0]++;
            }
            switch (phase[0]) {
                case 0 -> {
                    helper.assertTrue(nav.moveTo(cap, 1), "no route from flank window to compact tip");
                    helper.assertTrue(has(nav.getPlannedRoute(), StepKind.CRAWL_CHANNEL), "first route bypassed the spire");
                    phase[0]++;
                }
                case 1 -> {
                    if (!nav.isDone()) return;
                    helper.assertFalse(nav.hasFailed(), "worker stalled climbing toward compact cap");
                    helper.assertTrue(Foothold.channel(cap).equals(nav.getFoothold()), "worker did not reach inside compact cap");
                    TermiteTunnelBlock.setWindow(level, window, Direction.WEST, false);
                    helper.assertTrue(nav.moveTo(far, 1), "sealed flank left no route out via compact tip");
                    helper.assertTrue(has(nav.getPlannedRoute(), StepKind.OUT_OF_MOUTH), "worker avoided the compact doorway");
                    phase[0]++;
                }
                case 2 -> {
                    if (!nav.isDone()) return;
                    helper.assertFalse(nav.hasFailed(), "worker stalled coming out over compact rim");
                    helper.assertTrue(worker.blockPosition().equals(far), "worker missed exit target");
                    helper.assertTrue(nav.moveTo(window, 1), "no route back below via compact tip");
                    helper.assertTrue(has(nav.getPlannedRoute(), StepKind.INTO_MOUTH), "worker's return bypassed compact doorway");
                    phase[0]++;
                }
                case 3 -> {
                    if (!nav.isDone()) return;
                    helper.assertFalse(nav.hasFailed(), "worker stalled descending through compact cap");
                    helper.assertTrue(worker.blockPosition().equals(window), "return did not reach the source tunnel");
                    helper.assertTrue(channelTicks[0] > 0 && channelTicks[1] > 0 && peeks[0] > 0,
                            "worker never climbed, looked out and descended: " + channelTicks[0] + "/" + peeks[0] + "/" + channelTicks[1]);
                    SavannaMod.LOGGER.info("[p6-geometry] compact cap {} up={} peek={} down={} worker={}",
                            cap, channelTicks[0], peeks[0], channelTicks[1], worker.getUUID());
                    phase[0]++;
                    helper.succeed();
                }
                default -> { }
            }
        });
    }
}
