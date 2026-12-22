package com.antcolonies.savanna.sandbox;

import java.util.function.Consumer;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.nav.Foothold;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.block.TermiteTunnelBlock;
import com.antcolonies.savanna.colony.MoundPlan;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Disposable controlled setup, not evidence of free growth. One fresh test JVM per lineage scene. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase85PaidFaceTests {
    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 200, batch = "p85_paid_face")
    public static void phase85PaidRoofContact(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0);
        var session = TermiteSandboxSession.get(level);
        session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE);
        var colony = session.lineageColony(level, false);
        var center = colony.getCenter();
        var mound = colony.part(SavannaParts.MOUND).orElseThrow();
        var people = TestIsolation.insectsOf(level, colony, TermiteWorkerEntity.class);
        var workers = people.stream().filter(w -> !w.secondWorkerForm()).toList();
        var placedAside = Vec3.atCenterOf(center.east(10));
        for (var worker : people) {
            worker.setNoAi(true);
            worker.setPos(placedAside);
        }
        var builder = workers.getFirst();
        var rival = workers.get(1);
        var tunnel = center.above();
        var top = tunnel.above();
        var up = Direction.UP;
        var aperture = TermiteTunnelBlock.OPEN.get(up);
        int height = 3;
        for (; height <= 13; ++height) {
            mound.setWorkStage(level, height);
            var parts = mound.partsNow(level);
            if (parts.get(tunnel) == MoundPlan.Part.TUNNEL
                    && (parts.get(top) == MoundPlan.Part.WALL || parts.get(top) == MoundPlan.Part.TUNNEL)) break;
        }
        h.assertTrue(height <= 13, "Expected a stage with a center roof job");
        mound.buildInstantly(level, height);
        level.setBlockAndUpdate(top, Blocks.AIR.defaultBlockState());
        var wall = level.getBlockState(tunnel).setValue(aperture, false);
        level.setBlockAndUpdate(tunnel, Blocks.AIR.defaultBlockState());
        var first = SavannaBlocks.TERMITE_MOUND.get().defaultBlockState();
        h.assertTrue(TermiteSandboxSession.press(level, colony, tunnel, wall)
                && TermiteSandboxSession.press(level, colony, top, first)
                && TermiteSandboxSession.ownsWorkFace(level, colony, tunnel)
                && !level.getBlockState(tunnel).getValue(aperture), "Missing commissioned work face");
        builder.setPos(Vec3.atCenterOf(tunnel));
        builder.getNavigator().restoreHold(Foothold.channel(tunnel), 0);
        builder.setCarriedBlock(Blocks.DIRT.defaultBlockState());
        var picked = mound.pickBuildSpot(level, builder);
        h.assertTrue(mound.mayOpenWindows(level) && top.equals(picked)
                && mound.phase6OpenWindow(level, builder, tunnel, up, 120)
                && !mound.phase6OpenWindow(level, rival, tunnel, up, 120),
                "No exclusive reservation, stage=" + height + " picked=" + picked + " night=" + mound.mayOpenWindows(level));
        rival.setPos(Vec3.atCenterOf(top));
        h.assertTrue(mound.phase6Press(level, builder, top, tunnel, up) == null
                && builder.isCarrying() && level.getBlockState(top) == first
                && !level.getBlockState(tunnel).getValue(aperture), "Opened on body or spent occupied layer");
        rival.setPos(placedAside);
        int[] touched = {0};
        Consumer<BlockEvent.NeighborNotifyEvent> interrupt = event -> {
            if (event.getLevel() == level && event.getPos().equals(tunnel)
                    && level.getBlockState(tunnel).getValue(aperture) && touched[0] == 0) {
                touched[0]++;
                mound.releaseBuildSpot(builder.getUUID());
            }
        };
        NeoForge.EVENT_BUS.addListener(interrupt);
        try {
            h.assertTrue(mound.phase6Press(level, builder, top, tunnel, up) == null && touched[0] == 1
                    && builder.isCarrying() && level.getBlockState(top) == first
                    && !level.getBlockState(tunnel).getValue(aperture), "Lost claim at actual slit escaped recheck");
        } finally {
            NeoForge.EVENT_BUS.unregister(interrupt);
        }
        mound.phase6ReleaseWindow(level, builder, tunnel, up);
        h.assertTrue(top.equals(mound.pickBuildSpot(level, builder)) && mound.phase6OpenWindow(level, builder, tunnel, up, 120),
                "Lost ability to reserve again");
        var route = mound.phase6Press(level, builder, top, tunnel, up);
        var second = level.getBlockState(top);
        h.assertTrue(route != null && !builder.isCarrying() && second.getValue(TermiteMoundBlock.LAYERS) == 2
                && !level.getBlockState(tunnel).getValue(aperture)
                && TermiteSandboxSession.ownsWorkFace(level, colony, tunnel),
                "Did not pay once and close with a route: " + level.getBlockState(tunnel) + " above=" + second);
        for (int layers = 3; layers <= 5; layers++) {
            mound.phase6ReleaseWindow(level, builder, tunnel, up);
            mound.releaseBuildSpot(builder.getUUID());
            builder.setCarriedBlock(Blocks.DIRT.defaultBlockState());
            h.assertTrue(top.equals(mound.pickBuildSpot(level, builder))
                    && mound.phase6OpenWindow(level, builder, tunnel, up, 120)
                    && mound.phase6Press(level, builder, top, tunnel, up) != null && !builder.isCarrying()
                    && level.getBlockState(top).getValue(TermiteMoundBlock.LAYERS) == layers
                    && !level.getBlockState(tunnel).getValue(aperture), "Paid layer or closure failed at " + layers);
        }
        mound.phase6ReleaseWindow(level, builder, tunnel, up);
        mound.releaseBuildSpot(builder.getUUID());
        builder.setCarriedBlock(Blocks.DIRT.defaultBlockState());
        h.assertTrue(!TermiteSandboxSession.ownsWorkFace(level, colony, tunnel)
                && !mound.phase6OpenWindow(level, builder, tunnel, up, 120), "Opened against completed roof");

        // Recreate controlled unfinished target; deliberately suppress neighbor shape updates during
        // the foreign edit so that cleanup cannot rely on automatic aperture closure.
        level.setBlockAndUpdate(top, Blocks.AIR.defaultBlockState());
        h.assertTrue(TermiteSandboxSession.press(level, colony, top, second)
                && top.equals(mound.pickBuildSpot(level, builder))
                && mound.phase6OpenWindow(level, builder, tunnel, up, 120), "Cannot reserve next paid layer");
        Consumer<BlockEvent.NeighborNotifyEvent> replace = event -> {
            if (event.getLevel() == level && event.getPos().equals(tunnel)
                    && level.getBlockState(tunnel).getValue(aperture) && touched[0] == 1) {
                touched[0]++;
                level.setBlock(top, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                level.setBlock(top, second, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        };
        NeoForge.EVENT_BUS.addListener(replace);
        try {
            h.assertTrue(mound.phase6Press(level, builder, top, tunnel, up) == null && touched[0] == 2
                    && !TermiteSandboxSession.ownsWorkFace(level, colony, tunnel)
                    && builder.isCarrying() && level.getBlockState(top) == second
                    && !level.getBlockState(tunnel).getValue(aperture), "Spent or leaked opening with identical foreign roof: "
                    + level.getBlockState(tunnel) + " receipt=" + TermiteSandboxSession.ownsWorkFace(level, colony, tunnel));
        } finally {
            NeoForge.EVENT_BUS.unregister(replace);
        }
        mound.phase6ReleaseWindow(level, builder, tunnel, up);
        h.assertTrue(!mound.phase6OpenWindow(level, builder, tunnel, up, 120), "Reserved against foreign layer");
        SavannaMod.LOGGER.info("[p85-face] prepared stage={} paid=1->5 returnSteps={} occupied/rival/finished/replacement/claim denied; callbacks={}",
                height, route.size(), touched[0]);
        h.succeed();
    }
}
