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
    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 250, batch = "last_ramp")
    public static void phase85LastRamp(GameTestHelper h) {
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
        // Supply the allowance and all but one piece. Let ordinary stage checks decide when to advance.
        mound.buildInstantly(level, 4);
        mound.setStage(level, 5);
        var tunnel = center.west().above();
        var target = tunnel.west();
        h.assertTrue(mound.partsNow(level).get(target) == MoundPlan.Part.RAMP, "Missing west ramp");
        level.setBlockAndUpdate(target, Blocks.AIR.defaultBlockState());
        var aperture = TermiteTunnelBlock.OPEN.get(Direction.WEST);
        var wall = level.getBlockState(tunnel).setValue(aperture, false);
        level.setBlockAndUpdate(tunnel, Blocks.AIR.defaultBlockState());
        h.assertTrue(TermiteSandboxSession.press(level, colony, tunnel, wall)
                && TermiteSandboxSession.ownsWorkWall(level, colony, tunnel), "Missing ramp tunnel receipt");
        mound.tick(level);
        h.assertTrue(mound.getStage(level) == 4 && mound.getEarnedStage(level) >= 5, "Skipped missing ramp");
        builder.setPos(Vec3.atCenterOf(tunnel));
        builder.getNavigator().restoreHold(Foothold.channel(tunnel), 0);
        builder.setCarriedBlock(Blocks.DIRT.defaultBlockState());
        // Exercise the goal itself. Reassign the job while the builder holds a window.
        var goal = new com.antcolonies.savanna.entity.goal.BuildMoundGoal(builder);
        boolean acquired = false;
        for (int tries = 0; tries < 512 && !acquired; tries++) acquired = goal.canUse();
        h.assertTrue(acquired, "Builder could not acquire ramp");
        goal.start();
        builder.getNavigator().stop(); // already at the channel
        builder.getNavigator().restoreHold(Foothold.channel(tunnel), 0);
        goal.tick();
        h.assertTrue(!mound.phase6OpenWindow(level, rival, tunnel, Direction.WEST, 120), "Missing initial window claim");
        mound.releaseBuildSpot(builder.getUUID());
        h.assertTrue(target.equals(mound.pickBuildSpot(level, rival)), "Rival could not take vacant spot");
        goal.tick();
        h.assertTrue(builder.isCarrying() && !builder.getNavigator().isDone() && level.isEmptyBlock(target)
                && !level.getBlockState(tunnel).getValue(aperture), "Displaced worker did not withdraw with the pellet");
        h.assertTrue(mound.phase6OpenWindow(level, rival, tunnel, Direction.WEST, 120), "Stale builder held the window");
        goal.stop();
        mound.phase6ReleaseWindow(level, rival, tunnel, Direction.WEST);
        mound.releaseBuildSpot(rival.getUUID());
        builder.getNavigator().restoreHold(Foothold.channel(tunnel), 0);
        h.assertTrue(target.equals(mound.pickBuildSpot(level, builder))
                && mound.phase6OpenWindow(level, builder, tunnel, Direction.WEST, 120), "No ramp claim");
        h.assertTrue(!level.getBlockState(tunnel).getValue(aperture), "Ramp wind-up advertised an exit");
        rival.setPos(Vec3.atCenterOf(tunnel));
        h.assertTrue(mound.phase6Press(level, builder, target, tunnel, Direction.WEST) == null
                && builder.isCarrying() && level.isEmptyBlock(target), "Built over traffic");
        h.assertTrue(!level.getBlockState(tunnel).getValue(aperture), "Crowded ramp leaked a window");
        rival.setPos(placedAside);
        int[] opened = {0};
        Consumer<BlockEvent.NeighborNotifyEvent> interrupt = event -> {
            if (event.getLevel() == level && event.getPos().equals(tunnel)
                    && level.getBlockState(tunnel).getValue(aperture) && opened[0]++ == 0)
                mound.releaseBuildSpot(builder.getUUID());
        };
        NeoForge.EVENT_BUS.addListener(interrupt);
        try {
            h.assertTrue(mound.phase6Press(level, builder, target, tunnel, Direction.WEST) == null
                    && opened[0] > 0 && builder.isCarrying() && level.isEmptyBlock(target)
                    && !level.getBlockState(tunnel).getValue(aperture), "Interrupted ramp leaked a window or spent soil");
        } finally {
            NeoForge.EVENT_BUS.unregister(interrupt);
        }
        mound.phase6ReleaseWindow(level, builder, tunnel, Direction.WEST);
        h.assertTrue(target.equals(mound.pickBuildSpot(level, builder))
                && mound.phase6OpenWindow(level, builder, tunnel, Direction.WEST, 120), "No renewed ramp claim");
        h.assertTrue(mound.phase6Press(level, builder, target, tunnel, Direction.WEST) != null
                && !builder.isCarrying() && level.getBlockState(target).is(SavannaBlocks.TERMITE_RAMP.get()),
                "No paid ramp after traffic cleared");
        mound.phase6ReleaseWindow(level, builder, tunnel, Direction.WEST);
        h.runAfterDelay(110, () -> {
            mound.tick(level);
            h.assertTrue(mound.getStage(level) == 5, "Stage four failed to advance");
            h.succeed();
        });
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 250, batch = "paid_roof")
    public static void phase85PaidRoofContact(GameTestHelper h) {
        paidFace(h, Direction.UP);
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 250, batch = "paid_east")
    public static void phase85PaidEastContact(GameTestHelper h) {
        paidFace(h, Direction.EAST);
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 250, batch = "paid_west")
    public static void phase85PaidWestContact(GameTestHelper h) {
        paidFace(h, Direction.WEST);
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 250, batch = "paid_north")
    public static void phase85PaidNorthContact(GameTestHelper h) {
        paidFace(h, Direction.NORTH);
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 250, batch = "paid_south")
    public static void phase85PaidSouthContact(GameTestHelper h) {
        paidFace(h, Direction.SOUTH);
    }

    private static void paidFace(GameTestHelper h, Direction side) {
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
        var tunnel = center.relative(side);
        var target = tunnel.relative(side);
        var aperture = TermiteTunnelBlock.OPEN.get(side);
        int height = side == Direction.UP ? 3 : 4;
        for (; height <= 13; ++height) {
            mound.setWorkStage(level, height);
            var parts = mound.partsNow(level);
            if (parts.get(tunnel) == MoundPlan.Part.TUNNEL
                    && (parts.get(target) == MoundPlan.Part.WALL || parts.get(target) == MoundPlan.Part.TUNNEL)) break;
        }
        h.assertTrue(height <= 13, "Missing expected work face on " + side);
        mound.buildInstantly(level, height);
        level.setBlockAndUpdate(target, Blocks.AIR.defaultBlockState());
        var wall = level.getBlockState(tunnel).setValue(aperture, false);
        level.setBlockAndUpdate(tunnel, Blocks.AIR.defaultBlockState());
        var first = SavannaBlocks.TERMITE_MOUND.get().defaultBlockState();
        h.assertTrue(TermiteSandboxSession.press(level, colony, tunnel, wall)
                && TermiteSandboxSession.press(level, colony, target, first)
                && TermiteSandboxSession.ownsWorkFace(level, colony, tunnel, side)
                && !level.getBlockState(tunnel).getValue(aperture), "Missing commissioned work face");
        builder.setPos(Vec3.atCenterOf(tunnel));
        builder.getNavigator().restoreHold(Foothold.channel(tunnel), 0);
        builder.setCarriedBlock(Blocks.DIRT.defaultBlockState());
        var picked = mound.pickBuildSpot(level, builder);
        h.assertTrue(mound.mayOpenWindows(level) && target.equals(picked)
                && mound.phase6OpenWindow(level, builder, tunnel, side, 120)
                && !mound.phase6OpenWindow(level, rival, tunnel, side, 120),
                "No exclusive reservation, stage=" + height + " picked=" + picked + " night=" + mound.mayOpenWindows(level));
        rival.setPos(Vec3.atCenterOf(target));
        h.assertTrue(mound.phase6Press(level, builder, target, tunnel, side) == null
                && builder.isCarrying() && level.getBlockState(target) == first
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
            h.assertTrue(mound.phase6Press(level, builder, target, tunnel, side) == null && touched[0] == 1
                    && builder.isCarrying() && level.getBlockState(target) == first
                    && !level.getBlockState(tunnel).getValue(aperture), "Lost claim at actual slit escaped recheck");
        } finally {
            NeoForge.EVENT_BUS.unregister(interrupt);
        }
        mound.phase6ReleaseWindow(level, builder, tunnel, side);
        h.assertTrue(target.equals(mound.pickBuildSpot(level, builder)) && mound.phase6OpenWindow(level, builder, tunnel, side, 120),
                "Lost ability to reserve again");
        var route = mound.phase6Press(level, builder, target, tunnel, side);
        var second = level.getBlockState(target);
        h.assertTrue(route != null && !builder.isCarrying() && second.getValue(TermiteMoundBlock.LAYERS) == 2
                && !level.getBlockState(tunnel).getValue(aperture)
                && TermiteSandboxSession.ownsWorkFace(level, colony, tunnel, side),
                "Did not pay once and close with a route: " + level.getBlockState(tunnel) + " target=" + second);
        // Interrupt after layer two and independently decode both saved witnesses before reclaiming.
        mound.phase6ReleaseWindow(level, builder, tunnel, side);
        mound.releaseBuildSpot(builder.getUUID());
        var readColony = com.antcolonies.colony.Colony.load(colony.save().copy());
        var receipt = readColony.part(SavannaParts.MOUND).orElseThrow().masonry();
        var savedScene = session.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
        var household = Phase8Household.load(savedScene.getList("households", 10).getCompound(0), center);
        var closed = level.getBlockState(tunnel);
        h.assertTrue(household != null && household.masonry.matches(tunnel, closed)
                && household.masonry.matches(target, second) && receipt.matches(tunnel, closed)
                && receipt.matches(target, second), "Lost saved work receipts after layer two");
        for (int layers = 3; layers <= 5; layers++) {
            mound.phase6ReleaseWindow(level, builder, tunnel, side);
            mound.releaseBuildSpot(builder.getUUID());
            builder.setCarriedBlock(Blocks.DIRT.defaultBlockState());
            h.assertTrue(target.equals(mound.pickBuildSpot(level, builder))
                    && mound.phase6OpenWindow(level, builder, tunnel, side, 120)
                    && mound.phase6Press(level, builder, target, tunnel, side) != null && !builder.isCarrying()
                    && level.getBlockState(target).getValue(TermiteMoundBlock.LAYERS) == layers
                    && !level.getBlockState(tunnel).getValue(aperture), "Paid layer or closure failed at " + layers);
        }
        mound.phase6ReleaseWindow(level, builder, tunnel, side);
        mound.releaseBuildSpot(builder.getUUID());
        builder.setCarriedBlock(Blocks.DIRT.defaultBlockState());
        h.assertTrue(!TermiteSandboxSession.ownsWorkFace(level, colony, tunnel, side)
                && !mound.phase6OpenWindow(level, builder, tunnel, side, 120), "Opened against completed face");

        // Recreate controlled unfinished target; deliberately suppress neighbor shape updates during
        // the foreign edit so that cleanup cannot rely on automatic aperture closure.
        level.setBlockAndUpdate(target, Blocks.AIR.defaultBlockState());
        h.assertTrue(TermiteSandboxSession.press(level, colony, target, second)
                && target.equals(mound.pickBuildSpot(level, builder))
                && mound.phase6OpenWindow(level, builder, tunnel, side, 120), "Cannot reserve next paid layer");
        Consumer<BlockEvent.NeighborNotifyEvent> replace = event -> {
            if (event.getLevel() == level && event.getPos().equals(tunnel)
                    && level.getBlockState(tunnel).getValue(aperture) && touched[0] == 1) {
                touched[0]++;
                level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                level.setBlock(target, second, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        };
        NeoForge.EVENT_BUS.addListener(replace);
        try {
            h.assertTrue(mound.phase6Press(level, builder, target, tunnel, side) == null && touched[0] == 2
                    && !TermiteSandboxSession.ownsWorkFace(level, colony, tunnel, side)
                    && builder.isCarrying() && level.getBlockState(target) == second
                    && !level.getBlockState(tunnel).getValue(aperture), "Spent or leaked opening with identical foreign face: "
                    + level.getBlockState(tunnel) + " receipt=" + TermiteSandboxSession.ownsWorkFace(level, colony, tunnel, side));
        } finally {
            NeoForge.EVENT_BUS.unregister(replace);
        }
        mound.phase6ReleaseWindow(level, builder, tunnel, side);
        h.assertTrue(!mound.phase6OpenWindow(level, builder, tunnel, side, 120), "Reserved against foreign layer");
        SavannaMod.LOGGER.info("[p85-face] prepared stage={} paid=1->5 returnSteps={} occupied/rival/finished/replacement/claim denied; callbacks={}",
                height, route.size(), touched[0]);
        // A neighboring callback can leave a slit occupied after a lease expires.
        // The wall remains ours, even if a foreign block now covers its outside face.
        level.setBlock(tunnel, level.getBlockState(tunnel).setValue(aperture, true),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        rival.setPos(Vec3.atCenterOf(target));
        builder.setPos(placedAside);
        h.onEachTick(() -> {
            if (level.getGameTime() % 100 >= 20) return;
            mound.tick(level);
            h.assertTrue(level.getBlockState(tunnel).getValue(aperture), "Closed on occupant " + side);
            rival.setPos(placedAside);
            mound.tick(level);
            h.assertTrue(!level.getBlockState(tunnel).getValue(aperture)
                    && level.getBlockState(target) == second, "Stray slit or altered neighbor " + side);
            if (side == Direction.NORTH) {
                // A synchronous callback during cleanup can remove the entire block before the next side.
                level.setBlock(tunnel, level.getBlockState(tunnel).setValue(aperture, true),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                Consumer<BlockEvent.NeighborNotifyEvent> remove = event -> {
                    if (event.getLevel() == level && event.getPos().equals(tunnel)
                            && level.getBlockState(tunnel).is(SavannaBlocks.TERMITE_TUNNEL.get())
                            && !level.getBlockState(tunnel).getValue(aperture))
                        level.setBlockAndUpdate(tunnel, Blocks.STONE.defaultBlockState());
                };
                NeoForge.EVENT_BUS.addListener(remove);
                try {
                    mound.tick(level);
                    h.assertTrue(level.getBlockState(tunnel).is(Blocks.STONE), "Cleanup overwrote a replacement");
                } finally {
                    NeoForge.EVENT_BUS.unregister(remove);
                }
            }
            h.succeed();
        });
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 200, batch = "home_gallery")
    public static void phase85HomeGallery(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0);
        var session = TermiteSandboxSession.get(level);
        session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE);
        var colony = session.lineageColony(level, false);
        var nest = colony.nest();
        var hub = colony.getCenter().below(3);
        var outer = hub.offset(1, -6, -13);
        // Recreate the open space under the slab, including a usable ceiling.
        level.setBlockAndUpdate(outer.above(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(outer, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(outer.below(), Blocks.AIR.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(nest.isInside(level, outer), "Missing planned gallery control");
        h.assertTrue(!nest.isHomeDestination(level, outer), "Ceiling under the platform was selected as home");

        // A five-block fall within the excavation footprint still has a floor at the bottom.
        var ledge = hub.offset(0, -6, -13);
        for (int n = 0; n <= 5; n++) level.setBlockAndUpdate(ledge.above(n), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(ledge.below(), Blocks.STONE.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(nest.isInside(level, ledge), "Missing planned ledge control");
        h.assertTrue(!nest.isHomeDestination(level, ledge),
                "Accepted a landing below the cliff as home");
        level.setBlockAndUpdate(ledge, Blocks.STONE.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(!nest.isHomeDestination(level, ledge), "Accepted solid quarry rock as home");

        var bend = hub.below(2);
        var close = bend.east();
        var far = bend.east(2);
        for (var cell : java.util.List.of(close, far)) {
            level.setBlockAndUpdate(cell.above(), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(cell.below(), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
        }
        level.setBlockAndUpdate(hub.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(bend, Blocks.AIR.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(!nest.isHomeDestination(level, far), "Unconnected cave counted as home");
        level.setBlockAndUpdate(hub.below(), Blocks.AIR.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(nest.isHomeDestination(level, far), "Genuine underground gallery lost");
        level.setBlockAndUpdate(close, Blocks.WATER.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(!nest.isHomeDestination(level, far), "Flooded connection counted as walkable");
        level.setBlockAndUpdate(close, Blocks.AIR.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(nest.isHomeDestination(level, far), "Drained connection stayed blocked");
        level.setBlockAndUpdate(close, Blocks.STONE.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(!nest.isHomeDestination(level, far), "Stale connection behind plug");
        level.setBlockAndUpdate(close, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(far.above(), Blocks.AIR.defaultBlockState());
        nest.waysChanged();
        h.assertTrue(!nest.isHomeDestination(level, far), "Exposed shelf counted as a room");
        h.succeed();
    }
}
