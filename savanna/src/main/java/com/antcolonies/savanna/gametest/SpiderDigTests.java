package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.KingBaboonSpiderEntity;
import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.savanna.animal.SpiderDen;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The spider's dig, its blocks (the dig plan's step 4, part A, {@code docs/plans/spider-dig.md}): each of its 16 stages
 * laid as the page drew it and read back from its blocks, a dig broken filled back, the balls of soil crumbling; and part B,
 * a spider digging it itself on its 45 clips ({@code animal/SpiderDigging}): the clips' marks on the right blocks, a whole
 * dig trip by trip, a dig taken up where its blocks stand, a dig broken under it. Each test lays its own deep field
 * ({@link WarthogBurrowTests#deepField}) with a still clock.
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

    // --- part B: the spider digging it ------------------------------------------------------------------------------

    /** How fast the tests' diggers play their clips (8 times: a whole dig, 6 minutes 22 seconds of clips, in 48 seconds). */
    static final float PACE = 8.0F;
    static final String[] TOSSES = {"dig_toss_straight", "dig_toss_right", "dig_toss_left"};

    /** The clips of a whole dig in order from this stage (with the pluck on the first trip when a tuft stands there). */
    static List<String> digOrder(int from, boolean tuft) {
        List<String> out = new ArrayList<>();
        for (int trip = from; trip < SpiderDig.TRIPS; trip++) {
            out.add("dig_down_" + trip);
            if (trip == 0 && tuft) {
                out.add("dig_pluck");
            }
            out.add("dig_bite_" + trip);
            out.add("dig_up_" + trip);
            out.add(TOSSES[trip % TOSSES.length]);
        }
        if (from <= SpiderDig.TRIPS) {
            out.add("line_mouth");
        }
        out.add("lay_threads");
        out.add("shaft_down");
        return out;
    }

    /** The balls on the soil's three blocks. */
    static int[] spoil(ServerLevel level, SpiderBurrow.Site site) {
        int[] n = new int[3];
        for (int i = 0; i < 3; i++) {
            BlockState b = level.getBlockState(SpiderDig.spoilBlock(site, i));
            n[i] = b.is(SpiderBurrowBlocks.SPIDER_SPOIL.get()) ? b.getValue(SpiderSpoilBlock.BALLS) : 0;
        }
        return n;
    }

    /**
     * The clips' marks fall on the right blocks, with the chamber east and with it north (a mirrored or turned frame
     * shows here): each flick's landing on the soil block its ball is counted onto ({@link SpiderDig#spoilAt}: ball 1
     * straight out, 2 to the right, 3 to the left), each of the 8 threads on its own block round the mouth, and the ball
     * let go above the ground, in front of the mouth.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theDigsMarksFallOnItsBlocks(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 30, 30, 6);
        ServerLevel level = helper.getLevel();
        Direction[] ways = {Direction.EAST, Direction.NORTH};
        BlockPos[] feet = {new BlockPos(8, FEET, 8), new BlockPos(22, FEET, 22)};
        for (int k = 0; k < ways.length; k++) {
            SpiderBurrow.Site site = SpiderBurrow.Site.under(helper.absolutePos(feet[k]), ways[k]);
            KingBaboonSpiderEntity s = KingBaboonSpiderEntity.digging(level, site, 1.0F);
            helper.assertTrue(s != null, ways[k] + ": no digger put in");
            var dig = s.den().dig();
            for (int ball = 1; ball <= SpiderDig.TRIPS; ball++) {
                String toss = TOSSES[(ball - 1) % TOSSES.length];
                Vec3 land = dig.markOf(toss, "land", false), flick = dig.markOf(toss, "flick", true);
                helper.assertTrue(land != null && flick != null, toss + " should have its flick and land marks");
                BlockPos want = SpiderDig.spoilAt(site, ball);
                BlockPos got = BlockPos.containing(land.x, want.getY(), land.z);
                helper.assertTrue(got.equals(want), ways[k] + ": ball " + ball + " (" + toss + ") lands on " + got.toShortString()
                        + ", its soil block is " + want.toShortString());
                helper.assertTrue(flick.y > site.guardAt().getY(), ways[k] + ": " + toss + "'s ball let go in the earth, at "
                        + (flick.y - site.guardAt().getY()));
                BlockPos from = BlockPos.containing(flick.x, site.guardAt().getY(), flick.z);
                helper.assertTrue(from.distManhattan(site.guardAt()) <= 2, ways[k] + ": " + toss + "'s ball let go far from the mouth, "
                        + from.toShortString());
            }
            Set<BlockPos> threads = new HashSet<>();
            for (int i = 1; i <= 8; i++) {
                Vec3 v = dig.markOf("lay_threads", "thread_" + i, false);
                helper.assertTrue(v != null, "thread_" + i + " should be a mark of lay_threads");
                BlockPos b = BlockPos.containing(v.x, site.guardAt().getY(), v.z);
                int dx = b.getX() - site.guardAt().getX(), dz = b.getZ() - site.guardAt().getZ();
                helper.assertTrue(Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && (dx != 0 || dz != 0),
                        ways[k] + ": thread " + i + " not round the mouth, at " + dx + ", " + dz);
                threads.add(b);
            }
            helper.assertTrue(threads.size() == 8, ways[k] + ": the 8 threads should lie on 8 blocks, on " + threads.size());
            s.discard();
        }
        helper.succeed();
    }

    /**
     * A spider digs a whole burrow from the plain spot (a tuft on it), its clips played 8 times as fast: every clip in
     * the page's order (the tuft plucked first; down, bite, up, flick a trip, the flicks straight, right, left in turn;
     * the lining, the threads; home down its shaft); the blocks stepping a stage at a time, never back, each at its
     * clip's mark (a trip's at its haul, the lining's at the lining, the finished burrow at the last thread); the tuft
     * gone; each ball on its soil block as it lands; and it ends living in a whole burrow, resting in its chamber by day.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aSpiderDigsAWholeBurrow(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 16, 16, 6);
        ServerLevel level = helper.getLevel();
        SpiderBurrow.Site site = SpiderBurrow.Site.under(helper.absolutePos(new BlockPos(8, FEET, 8)), Direction.EAST);
        level.setBlock(site.guardAt(), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_ALL);
        watchADig(helper, site, 0, true);
    }

    /**
     * A dig taken up where its blocks stand (laid by the command at stage 11, the chamber north): it starts on that
     * trip's way down and finishes the burrow from there, the soil's balls going on from the 11 there.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aDigIsTakenUpWhereItsBlocksStand(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 16, 16, 6);
        ServerLevel level = helper.getLevel();
        SpiderBurrow.Site site = SpiderBurrow.Site.under(helper.absolutePos(new BlockPos(8, FEET, 8)), Direction.NORTH);
        SpiderDig.lay(level, site, 11, Block.UPDATE_CLIENTS);
        watchADig(helper, site, 11, false);
    }

    /** Puts a digger at the site and watches its dig to its end (the test's checks; it succeeds when it rests at home). */
    private static void watchADig(GameTestHelper helper, SpiderBurrow.Site site, int from, boolean tuft) {
        ServerLevel level = helper.getLevel();
        KingBaboonSpiderEntity s = KingBaboonSpiderEntity.digging(level, site, PACE);
        helper.assertTrue(s != null, "no digger put in");
        List<String> want = digOrder(from, tuft);
        List<String> seen = new ArrayList<>();
        List<String> steps = new ArrayList<>();
        int[] last = {from};
        helper.onEachTick(() -> {
            if (!s.isAlive()) {
                helper.fail("the digger died: " + s.about());
            }
            SpiderDen den = s.den();
            String name = den.clipName();
            if (name == null) {
                helper.fail("it stopped digging, out of its burrow; clips so far " + seen + ", " + s.about());
            }
            if (seen.isEmpty() || !seen.get(seen.size() - 1).equals(name)) {
                seen.add(name);
            }
            int stage = SpiderDig.stage(level, site);
            if (stage != last[0]) {
                helper.assertTrue(stage == last[0] + 1, "the dig went from stage " + last[0] + " to " + stage + " in " + name);
                steps.add(stage + "@" + name);
                last[0] = stage;
                if (stage <= SpiderDig.TRIPS) {
                    helper.assertTrue(name.equals("dig_up_" + (stage - 1)), "stage " + stage + " should come at dig_up_" + (stage - 1)
                            + "'s haul, came in " + name);
                } else {
                    helper.assertTrue(name.equals(stage == SpiderDig.LINED ? "line_mouth" : "lay_threads"),
                            "stage " + stage + " came in " + name);
                }
            }
            if (name.startsWith("dig_down_")) {
                int trip = Integer.parseInt(name.substring("dig_down_".length()));
                int[] n = spoil(level, site);
                for (int i = 0; i < 3; i++) {
                    helper.assertTrue(n[i] == SpiderDig.ballsOn(trip, i), "going down on trip " + trip + " the soil's block " + i
                            + " should hold " + SpiderDig.ballsOn(trip, i) + " balls, holds " + n[i]);
                }
            }
        });
        helper.succeedWhen(() -> {
            SpiderDen den = s.den();
            helper.assertTrue(den.clip() == SpiderDen.REST, "not yet resting at home: " + den.clipName() + ", stage "
                    + SpiderDig.stage(level, site));
            List<String> got = seen.subList(0, Math.min(seen.size(), want.size()));
            helper.assertTrue(got.equals(want), "the clips should play in the page's order:\n want " + want + "\n saw  " + seen);
            helper.assertTrue(SpiderDig.stage(level, site) == SpiderDig.DONE && SpiderBurrow.whole(level, site),
                    "the dig should end in a whole burrow, stage " + SpiderDig.stage(level, site) + ", steps " + steps);
            int[] n = spoil(level, site);
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(n[i] == SpiderDig.ballsOn(SpiderDig.TRIPS, i), "the soil's block " + i + " should end with "
                        + SpiderDig.ballsOn(SpiderDig.TRIPS, i) + " balls, has " + n[i]);
            }
            helper.assertTrue(site.equals(den.site()) && BlockPos.containing(s.getBoundingBox().getCenter()).equals(site.room()),
                    "it should rest in its chamber at " + site.room().toShortString() + ", " + s.about());
            helper.assertTrue(!level.getBlockState(site.guardAt()).is(Blocks.SHORT_GRASS), "the tuft on the spot should be gone");
        });
    }

    /**
     * A dig broken under its digger (the shaft dug out by a player at stage 6): the dig's blocks go back to the ground
     * and it stops, out where it is, alive, living as one with no burrow.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aDigBrokenUnderItStopsIt(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 16, 16, 6);
        ServerLevel level = helper.getLevel();
        SpiderBurrow.Site site = SpiderBurrow.Site.under(helper.absolutePos(new BlockPos(8, FEET, 8)), Direction.EAST);
        SpiderDig.lay(level, site, 6, Block.UPDATE_CLIENTS);
        KingBaboonSpiderEntity s = KingBaboonSpiderEntity.digging(level, site, 2.0F);
        helper.assertTrue(s != null, "no digger put in");
        helper.runAfterDelay(60, () -> level.destroyBlock(site.shaft(), false));
        helper.succeedWhen(() -> {
            helper.assertTrue(s.isAlive() && !s.den().inside(), "it should stop digging, out, " + s.about());
            helper.assertTrue(SpiderDig.stage(level, site) == 0, "nothing of the dig should be left");
            helper.assertTrue(!level.noBlockCollision(null, s.getBoundingBox().move(0.0, -0.1, 0.0))
                    || s.getDeltaMovement().y < 0.0, "it should stand on the ground or fall onto it, " + s.about());
        });
    }
}
