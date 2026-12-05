package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.savanna.animal.SpiderDig;
import com.antcolonies.savanna.block.burrow.SpiderSpoilBlock;
import com.antcolonies.savanna.registry.BurrowBlocks;
import com.antcolonies.savanna.registry.SpiderBurrowBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The spider's dig, its blocks (the dig plan's step 4, part A, {@code docs/plans/spider-dig.md}): each of its 16 stages
 * laid as the page drew it and read back from its blocks, a dig broken filled back, the balls of soil crumbling. Each test
 * lays its own deep field ({@link WarthogBurrowTests#deepField}) with a still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SpiderDigTests {
    static final int FEET = WarthogBurrowTests.FEET;

    /** Whether anything is solid in a small box round a point. */
    private static boolean solidAt(ServerLevel level, double x, double y, double z, double r) {
        return !level.noBlockCollision(null, new AABB(x - r, y - r, z - r, x + r, y + r, z + r));
    }

    /**
     * Every stage one after another, then back down and jumping about (the command's ways), with the chamber east and
     * north: the stage read back from the blocks; the mouth, shaft and chamber each the stage's block; the guard from the
     * first trip; the balls of soil on their 3 blocks as the trips flicked them (the grass tufts there gone); the silk
     * only on the finished burrow, which is the burrow {@link SpiderBurrow#lay} lays. And the shapes: the hole's floor
     * where the stage puts it (a quarter block a trip, the mouth then the shaft), the chamber dug in from the shaft a
     * quarter block a trip.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aSpiderDigIsLaidStageByStageAndReadBack(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 30, 30, 6);
        WarthogBurrowTests.tufts(helper, 0, 0, 30, 30);
        ServerLevel level = helper.getLevel();
        Direction[] ways = {Direction.EAST, Direction.NORTH};
        BlockPos[] feet = {new BlockPos(8, FEET, 8), new BlockPos(22, FEET, 22)};
        for (int k = 0; k < ways.length; k++) {
            SpiderBurrow.Site site = SpiderBurrow.Site.under(helper.absolutePos(feet[k]), ways[k]);
            helper.assertTrue(SpiderDig.stage(level, site) == 0, ways[k] + ": the plain spot should read as stage 0");
            for (int stage = 1; stage <= SpiderDig.DONE; stage++) {
                SpiderDig.lay(level, site, stage, Block.UPDATE_CLIENTS);
                checkStage(helper, site, stage);
            }
            for (int stage : new int[] {5, 13, 0, 12, 15, 9, 0}) {
                SpiderDig.lay(level, site, stage, Block.UPDATE_CLIENTS);
                checkStage(helper, site, stage);
            }
        }
        helper.succeed();
    }

    private static void checkStage(GameTestHelper helper, SpiderBurrow.Site site, int stage) {
        ServerLevel level = helper.getLevel();
        String at = site.chamber() + ", stage " + stage + ": ";
        int read = SpiderDig.stage(level, site);
        helper.assertTrue(read == stage, at + "read back as stage " + read);
        BlockState mouth = level.getBlockState(site.mouth()), shaft = level.getBlockState(site.shaft()), room = level.getBlockState(site.room());
        helper.assertTrue(mouth == SpiderDig.mouthAt(stage), at + "the mouth is " + mouth);
        helper.assertTrue(shaft == SpiderDig.shaftAt(stage, site.chamber()), at + "the shaft is " + shaft);
        helper.assertTrue(stage >= 13 ? room.is(BurrowBlocks.BURROW_AIR.get()) : room == SpiderDig.roomAt(stage, site.chamber(), level, site.room()),
                at + "the chamber is " + room);
        Block guard = SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get();
        boolean guarded = level.getBlockState(site.guardAt()).is(guard) && level.getBlockState(site.guardTop()).is(guard);
        boolean anyGuard = level.getBlockState(site.guardAt()).is(guard) || level.getBlockState(site.guardTop()).is(guard);
        helper.assertTrue(stage >= 1 ? guarded : !anyGuard, at + (stage >= 1 ? "the guard should stand over the mouth" : "a guard left on the plain spot"));
        int balls = Math.min(stage, SpiderDig.TRIPS);
        for (int i = 0; i < 3; i++) {
            BlockPos p = SpiderDig.spoilBlock(site, i);
            BlockState s = level.getBlockState(p);
            int n = s.is(SpiderBurrowBlocks.SPIDER_SPOIL.get()) ? s.getValue(SpiderSpoilBlock.BALLS) : 0;
            helper.assertTrue(n == SpiderDig.ballsOn(balls, i), at + "the soil's block " + i + " holds " + n + " balls, not "
                    + SpiderDig.ballsOn(balls, i) + " (" + s + ")");
        }
        int silk = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (level.getBlockState(site.guardAt().offset(dx, 0, dz)).is(SpiderBurrowBlocks.SPIDER_SILK.get())) {
                    silk++;
                }
            }
        }
        helper.assertTrue(silk == (stage == SpiderDig.DONE ? 8 : 0), at + silk + " silk blocks round the mouth");
        if (stage == SpiderDig.DONE) {
            helper.assertTrue(SpiderBurrow.whole(level, site), at + "the finished dig should be a whole burrow");
        }
        // the hole's floor: the mouth's top at 0, down a quarter block a trip, through the mouth at 4, the shaft's floor at 8
        double cx = site.mouth().getX() + 0.5, cz = site.mouth().getZ() + 0.5, y = site.mouth().getY();
        double floor = y + (stage <= 4 ? 1.0 - stage * 0.25 : Math.max(-1.0, -(stage - 4) * 0.25));
        helper.assertTrue(solidAt(level, cx, floor - 0.04, cz, 0.03), at + "no floor under the hole at " + (floor - y));
        if (stage >= 1) {
            helper.assertTrue(!level.noBlockCollision(null, new AABB(cx - 0.15, floor - 0.06, cz - 0.15, cx + 0.15, floor - 0.01, cz + 0.15))
                    && level.noBlockCollision(null, new AABB(cx - 0.15, floor + 0.01, cz - 0.15, cx + 0.15, y + 0.98, cz + 0.15)),
                    at + "the hole should be open from its floor at " + (floor - y) + " up");
        }
        // the chamber dug in from the shaft's side, a quarter block a trip from trip 10, hollow at 13
        Direction c = site.chamber();
        double mid = y - 0.5, in = stage <= 9 ? 0.0 : stage >= 13 ? 1.0 : (stage - 9) * 0.25;
        double nx = cx + c.getStepX() * (0.5 + 0.1), nz = cz + c.getStepZ() * (0.5 + 0.1);
        helper.assertTrue(solidAt(level, nx, mid, nz, 0.03) == (stage <= 9), at + "the chamber's earth by the shaft should be "
                + (stage <= 9 ? "whole" : "dug"));
        if (stage >= 10 && stage <= 12) {
            double fx = cx + c.getStepX() * (0.5 + in + 0.1), fz = cz + c.getStepZ() * (0.5 + in + 0.1);
            helper.assertTrue(solidAt(level, fx, mid, fz, 0.03), at + "the chamber dug too far: earth wanted " + in + " in");
        }
    }

    /**
     * A dig broken, by its mouth, its shaft or its chamber, or its finished shaft under the mouth not yet lined: the rest
     * of it goes back to the ground (the mouth grass, the shaft and chamber earth), the guard goes and the broken block
     * stays as its breaker left it; the soil flicked out stays. And the guard comes back over a dig's mouth when the air
     * over it is emptied.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aBrokenDigIsFilledBack(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 42, 12, 6);
        ServerLevel level = helper.getLevel();
        int[] stages = {3, 7, 11, 13};
        SpiderBurrow.Site[] sites = new SpiderBurrow.Site[stages.length];
        for (int k = 0; k < stages.length; k++) {
            sites[k] = SpiderBurrow.Site.under(helper.absolutePos(new BlockPos(5 + 10 * k, FEET, 6)), Direction.EAST);
            SpiderDig.lay(level, sites[k], stages[k], Block.UPDATE_CLIENTS);
            helper.assertTrue(SpiderDig.stage(level, sites[k]) == stages[k], "stage " + stages[k] + " should be laid");
        }
        Block guard = SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get();
        level.setBlock(sites[0].guardTop(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(sites[0].guardTop()).is(guard), "the guard's top should come back over a dig's mouth");

        level.destroyBlock(sites[0].mouth(), false);
        helper.assertTrue(level.getBlockState(sites[0].mouth()).isAir(), "the broken mouth stays broken");
        level.destroyBlock(sites[1].shaft(), false);
        helper.assertTrue(level.getBlockState(sites[1].mouth()).is(Blocks.GRASS_BLOCK), "a broken shaft's dig: the mouth should be grass again");
        helper.assertTrue(level.getBlockState(sites[1].shaft()).isAir(), "the broken shaft stays broken");
        level.destroyBlock(sites[2].room(), false);
        helper.assertTrue(level.getBlockState(sites[2].mouth()).is(Blocks.GRASS_BLOCK)
                && level.getBlockState(sites[2].shaft()).is(Blocks.DIRT), "a broken chamber's dig: the mouth grass again, the shaft earth");
        level.destroyBlock(sites[3].shaft(), false);
        helper.assertTrue(level.getBlockState(sites[3].mouth()).is(Blocks.GRASS_BLOCK)
                && level.getBlockState(sites[3].room()).is(Blocks.DIRT), "a broken finished shaft under the dig's mouth: the mouth grass, the chamber earth, "
                + level.getBlockState(sites[3].room()));
        for (int k = 0; k < stages.length; k++) {
            helper.assertTrue(!level.getBlockState(sites[k].guardAt()).is(guard) && !level.getBlockState(sites[k].guardTop()).is(guard),
                    "stage " + stages[k] + ": the guard should go with the dig");
            helper.assertTrue(level.getBlockState(SpiderDig.spoilBlock(sites[k], 0)).is(SpiderBurrowBlocks.SPIDER_SPOIL.get()),
                    "stage " + stages[k] + ": the soil flicked out should stay");
            helper.assertTrue(SpiderDig.stage(level, sites[k]) == 0, "stage " + stages[k] + ": nothing of the dig should be left");
        }
        helper.succeed();
    }

    /**
     * The balls of soil: nothing to bump into; a ball landing buries a tuft and adds to the ones there; they crumble one at
     * a time, the last taking the block; and they need ground under them.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theSoilCrumblesAndNeedsGround(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 10, 10, 6);
        ServerLevel level = helper.getLevel();
        SpiderSpoilBlock spoil = SpiderBurrowBlocks.SPIDER_SPOIL.get();
        BlockPos p = helper.absolutePos(new BlockPos(4, FEET, 4));
        level.setBlock(p, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_ALL);
        SpiderDig.addBall(level, p);
        SpiderDig.addBall(level, p);
        SpiderDig.addBall(level, p);
        helper.assertTrue(level.getBlockState(p).is(spoil) && level.getBlockState(p).getValue(SpiderSpoilBlock.BALLS) == 3,
                "three balls should lie where the tuft was, " + level.getBlockState(p));
        helper.assertTrue(level.noBlockCollision(null, new AABB(p).deflate(0.01)), "nothing to bump into");
        for (int n = 2; n >= 0; n--) {
            SpiderSpoilBlock.crumble(level, p, level.getBlockState(p));
            BlockState s = level.getBlockState(p);
            helper.assertTrue(n == 0 ? s.isAir() : s.is(spoil) && s.getValue(SpiderSpoilBlock.BALLS) == n,
                    "after a crumble " + n + " balls should be left, " + s);
        }
        level.setBlock(p, spoil.with(2), Block.UPDATE_ALL);
        level.setBlock(p.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(p).isAir(), "with no ground under it the soil should go, " + level.getBlockState(p));
        helper.succeed();
    }
}
