package com.antcolonies.savanna.gametest;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.GiantWaterBugEntity;
import com.antcolonies.savanna.animal.GiantWaterBugEntity.Hang;
import com.antcolonies.savanna.animal.GiantWaterBugEntity.Phase;
import com.antcolonies.savanna.animal.SnailEntity;
import com.antcolonies.savanna.animal.TadpoleEntity;
import com.antcolonies.savanna.animal.TilapiaEntity;
import com.antcolonies.savanna.block.ReedBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The giant water bug, step 1 ({@code docs/plans/giant-water-bug-game.md}): it swims to a hang spot near its home, best a
 * reed, then a floating pad's edge, then the bank, and hangs there head down with its breathing straps' tips at the
 * surface, facing out over the water; it never leaves the water swimming, never drowns and never sinks while it lives;
 * dead, it sinks to the bed; after three empty minutes it moves to another spot; hit, it darts off along the bottom and
 * hangs again there; put on land it drops and keeps still. Each test lays its own basin ({@link #basin}: a silt bed, stone
 * walls) under open sky (it finds the water's top from the sky, as in the world; a test's barrier roof hid it) and needs no
 * clock (nothing it does in steps 1 and 2 goes by the time of day).
 * <p>
 * Step 2, the hunt: prey that comes into reach of its claws is struck and caught, held while it feeds, and eaten, leaving
 * it full; a full bug lets prey pass; a strike at prey gone by its hold misses and it goes back to its spot; slow prey near
 * it is stalked; hit, it drops its catch, dead once the venom has worked; moving on, it heads for prey it sees; prey too big
 * or named is left alone. Prey is put down still ({@link #prey}: no will of its own, so it stays where it is put).
 * <p>
 * Step 3, danger: a player wading near sends it darting off to hang out of their reach; a crouching player 1.5 blocks off
 * is left be, standing up there sends it off; a survival player's feet at its claws are bitten once (a creative player's
 * struck, never hurt); a catfish near sends it off; on land a player near makes it play dead, then bite them if still near
 * and crawl off, and a hit from afar makes it play dead and crawl off unbitten. Players are mock players held where they are
 * put ({@link #put}); a survival one is parked out of reach till then ({@link #survivor}).
 * <p>
 * Step 4, night flights (each test with its own still clock): a light on the bank pulls a bug out of its pool at 21:00, it
 * comes down on the grass by the light, crawls in beside it and flies back to the pool at 4:30; by day, or having left its
 * water last night, a light does not pull it; hungry a day with no meal it flies to another pool; put on the grass at night
 * it flies to water, and hit in flight it comes down and plays dead first. In the air its body is always in open air.
 * <p>
 * Step 5, in the world: the spawning check list's test (its own group, the world's own checks round a basin, set down on
 * its spot), and the pond soak {@code stressWaterBugPond} (run only when named: a game day, catches and cost).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class GiantWaterBugTests {
    /**
     * A basin of still water {@code deep} blocks deep from x0, z0 to x1, z1 (relative): stone at y 0, a silt bed at y 1
     * (reeds root in it), water from y 2 to 1 + deep, stone walls round it as high as the water, air over all to y 8.
     */
    static void basin(GameTestHelper helper, int x0, int z0, int x1, int z1, int deep) {
        ServerLevel level = helper.getLevel();
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                boolean wall = x < x0 || x > x1 || z < z0 || z > z1;
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, 1, z)), (wall ? Blocks.STONE : SavannaBlocks.SILT.get()).defaultBlockState(), 2);
                for (int y = 2; y <= 8; y++) {
                    BlockState s = y < 2 + deep ? (wall ? Blocks.STONE : Blocks.WATER).defaultBlockState() : Blocks.AIR.defaultBlockState();
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), s, 2);
                }
            }
        }
    }

    /** A reed column rooted on the bed at x, z (relative): in the water, then two blocks over it. */
    static void reeds(GameTestHelper helper, int x, int z, int deep) {
        ServerLevel level = helper.getLevel();
        BlockState reed = SavannaBlocks.REEDS.get().defaultBlockState();
        for (int y = 2; y <= 3 + deep; y++) {
            boolean wet = y < 2 + deep;
            level.setBlock(helper.absolutePos(new BlockPos(x, y, z)),
                    reed.setValue(ReedBlock.WATERLOGGED, wet).setValue(ReedBlock.TOP, y == 3 + deep), 2);
        }
    }

    /** The water's surface (absolute y) of a basin this deep. */
    static double surface(GameTestHelper helper, int deep) {
        return helper.absolutePos(new BlockPos(0, 1 + deep, 0)).getY() + 8.0 / 9.0;
    }

    /** A grown female of size 1 put down at x, y, z (relative; its mind on), as a spawn egg puts one. */
    static GiantWaterBugEntity bug(GameTestHelper helper, double x, double y, double z) {
        ServerLevel level = helper.getLevel();
        GiantWaterBugEntity b = SavannaEntities.GIANT_WATER_BUG.get().create(level);
        Vec3 abs = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(x, y, z);
        b.moveTo(abs.x, abs.y, abs.z, -90.0F, 0.0F);
        b.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(abs)), MobSpawnType.SPAWN_EGG, null);
        b.life().setUp(false, Sex.FEMALE, level.getRandom());
        b.life().setOwnSize(1.0F);
        b.life().apply();
        b.setPersistenceRequired();
        level.addFreshEntity(b);
        return b;
    }

    /**
     * The checks every water test keeps each tick while it lives: its feet in water, its air full (it never drowns), never
     * faster than its dart. {@code last} holds its last place.
     */
    static void keepsToTheWater(GameTestHelper helper, GiantWaterBugEntity b, Vec3[] last) {
        if (!b.isAlive()) {
            return;
        }
        ServerLevel level = helper.getLevel();
        helper.assertTrue(level.getFluidState(BlockPos.containing(b.getX(), b.getY() + 0.05, b.getZ())).is(FluidTags.WATER),
                "the bug's feet are out of the water: " + b.about());
        helper.assertTrue(b.getAirSupply() == b.getMaxAirSupply(), "the bug is short of air (" + b.getAirSupply() + "): " + b.about());
        if (last[0] != null) {
            double moved = b.position().distanceTo(last[0]);
            helper.assertTrue(moved <= GiantWaterBugEntity.DART_SPEED + 0.01, "the bug jumped " + String.format("%.3f", moved) + " in a tick: " + b.about());
        }
        last[0] = b.position();
    }

    /** Whether it hangs now (its spot reached, turned to face out, playing its hang). */
    static boolean hanging(GiantWaterBugEntity b) {
        return b.phaseForTests() == Phase.HANG && b.doing() == GiantWaterBugEntity.HANG && b.hangForTests() != null;
    }

    /** Its straps' tips at the surface and the water ahead of it (the way it faces). */
    static void hangsRight(GameTestHelper helper, GiantWaterBugEntity b, double surface) {
        ServerLevel level = helper.getLevel();
        double straps = b.getY() + GiantWaterBugEntity.STRAPS_UP * b.getScale();
        helper.assertTrue(Math.abs(straps - surface) < 0.01, "its straps' tips are " + String.format("%.3f", straps - surface)
                + " blocks from the surface: " + b.about());
        Vec3 ahead = b.position().add(Vec3.directionFromRotation(0.0F, b.getYRot()).scale(0.75));
        helper.assertTrue(level.getFluidState(BlockPos.containing(ahead.x, b.getY(), ahead.z)).is(FluidTags.WATER),
                "it faces out of the water (yaw " + b.getYRot() + "): " + b.about());
    }

    /** Put on the bed of a pond, it swims to the reed (a better spot than the nearer bank) and hangs in it, head down, facing out. */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void waterBugSwimsToAReedAndHangsAtTheSurface(GameTestHelper helper) {
        basin(helper, 2, 2, 12, 8, 1);
        reeds(helper, 10, 6, 1);
        GiantWaterBugEntity b = bug(helper, 6.5, 2.02, 4.5);
        double surface = surface(helper, 1);
        Vec3[] last = new Vec3[1];
        boolean[] swam = {false};
        helper.onEachTick(() -> {
            keepsToTheWater(helper, b, last);
            swam[0] |= b.phaseForTests() == Phase.SWIM && b.doing() == GiantWaterBugEntity.SWIM;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(swam[0] && hanging(b), "it should have swum and be hanging: " + b.about());
            Hang h = b.hangForTests();
            helper.assertTrue(h.kind() == GiantWaterBugEntity.REED, "it hangs at a spot of kind " + h.kind() + ", not the reed: " + b.about());
            helper.assertTrue(BlockPos.containing(h.at()).equals(helper.absolutePos(new BlockPos(10, 2, 6))),
                    "it hangs in " + BlockPos.containing(h.at()).toShortString() + ", not the reed's block: " + b.about());
            hangsRight(helper, b, surface);
        });
    }

    /** With lily pads over part of the pond (and no reeds) it hangs under the pads' edge, its head out over open water. */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void waterBugHangsUnderAPadsEdge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        basin(helper, 2, 2, 12, 8, 1);
        for (int x = 9; x <= 12; x++) {
            for (int z = 2; z <= 8; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 3, z)), Blocks.LILY_PAD.defaultBlockState(), 2);
            }
        }
        GiantWaterBugEntity b = bug(helper, 6.5, 2.02, 5.5);
        double surface = surface(helper, 1);
        Vec3[] last = new Vec3[1];
        helper.onEachTick(() -> keepsToTheWater(helper, b, last));
        helper.succeedWhen(() -> {
            helper.assertTrue(hanging(b), "it should be hanging: " + b.about());
            Hang h = b.hangForTests();
            helper.assertTrue(h.kind() == GiantWaterBugEntity.COVER, "it hangs at a spot of kind " + h.kind() + ", not a pad's edge: " + b.about());
            Direction f = Direction.fromYRot(h.yaw());
            BlockPos in = BlockPos.containing(h.at().subtract(f.getStepX() * 0.05, 0.0, f.getStepZ() * 0.05));   // its tail's block
            helper.assertTrue(level.getBlockState(in.above()).is(Blocks.LILY_PAD), "no pad over its tail at " + in.toShortString() + ": " + b.about());
            helper.assertTrue(!level.getBlockState(in.relative(f).above()).is(Blocks.LILY_PAD), "a pad over its head too: " + b.about());
            hangsRight(helper, b, surface);
        });
    }

    /** In a pond with no plants it hangs by the bank, its back to it, its tail just off the bank's face. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void waterBugHangsByTheBankWithNoPlants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        basin(helper, 2, 2, 8, 6, 1);
        GiantWaterBugEntity b = bug(helper, 5.5, 2.02, 4.5);
        double surface = surface(helper, 1);
        Vec3[] last = new Vec3[1];
        helper.onEachTick(() -> keepsToTheWater(helper, b, last));
        helper.succeedWhen(() -> {
            helper.assertTrue(hanging(b), "it should be hanging: " + b.about());
            Hang h = b.hangForTests();
            helper.assertTrue(h.kind() == GiantWaterBugEntity.BANK, "it hangs at a spot of kind " + h.kind() + ", not the bank: " + b.about());
            Direction f = Direction.fromYRot(h.yaw());
            BlockPos in = BlockPos.containing(h.at());
            helper.assertTrue(level.getBlockState(in.relative(f.getOpposite())).is(Blocks.STONE), "no bank behind it: " + b.about());
            Vec3 middle = Vec3.atCenterOf(in);
            double out = (h.at().x - middle.x) * f.getStepX() + (h.at().z - middle.z) * f.getStepZ() + 0.5;
            helper.assertTrue(Math.abs(out - GiantWaterBugEntity.BANK_OUT) < 0.01, "its feet are " + String.format("%.3f", out) + " out from the bank's face: " + b.about());
            hangsRight(helper, b, surface);
        });
    }

    /**
     * Put on the bed of water 4 deep, it swims up to hang at the surface, and hanging there 20 seconds (its eyes under the
     * water, where any other animal runs out of air in 15) it keeps its air and its health and never sinks or drifts.
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void waterBugNeverDrownsOrSinks(GameTestHelper helper) {
        basin(helper, 3, 3, 5, 5, 4);
        GiantWaterBugEntity b = bug(helper, 4.5, 2.02, 4.5);
        double surface = surface(helper, 4);
        Vec3[] last = new Vec3[1];
        int[] hungSince = {-1};
        Vec3[] hungAt = new Vec3[1];
        helper.onEachTick(() -> {
            keepsToTheWater(helper, b, last);
            if (hungSince[0] < 0 && hanging(b)) {
                hungSince[0] = (int) helper.getTick();
                hungAt[0] = b.position();
                hangsRight(helper, b, surface);
            }
            if (hungAt[0] != null) {
                helper.assertTrue(b.position().distanceTo(hungAt[0]) < 1.0E-4, "it moved off its spot: " + b.about());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hungSince[0] >= 0 && helper.getTick() - hungSince[0] >= 400, "not hanging 20 seconds yet: " + b.about());
            helper.assertTrue(b.isAlive() && b.getHealth() == b.getMaxHealth(), "it was hurt: health " + b.getHealth());
        });
    }

    /** Killed hanging at the surface of water 4 deep, its body sinks to the bed before it goes. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void deadWaterBugSinksToTheBed(GameTestHelper helper) {
        basin(helper, 3, 3, 5, 5, 4);
        GiantWaterBugEntity b = bug(helper, 4.5, 2.02, 4.5);
        double bed = helper.absolutePos(new BlockPos(0, 2, 0)).getY();
        boolean[] killed = {false};
        helper.onEachTick(() -> {
            if (!killed[0] && hanging(b)) {
                killed[0] = true;
                b.kill();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(killed[0] && !b.isAlive(), "not killed yet: " + b.about());
            helper.assertTrue(!b.isRemoved() && b.getY() < bed + 0.05, "its body is at " + String.format("%.2f", b.getY() - bed)
                    + " over the bed" + (b.isRemoved() ? ", gone" : "") + ": " + b.about());
        });
    }

    /** After three empty minutes hanging it swims to another spot and hangs there. */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void waterBugMovesToAnotherSpotAfterThreeEmptyMinutes(GameTestHelper helper) {
        basin(helper, 2, 2, 12, 8, 1);
        reeds(helper, 4, 4, 1);
        reeds(helper, 9, 6, 1);
        GiantWaterBugEntity b = bug(helper, 4.5, 2.02, 5.5);
        Vec3[] last = new Vec3[1];
        Vec3[] first = new Vec3[1];
        boolean[] swamOn = {false};
        helper.onEachTick(() -> {
            keepsToTheWater(helper, b, last);
            if (first[0] == null && hanging(b)) {
                first[0] = b.hangForTests().at();
                b.setPhaseTicksForTests(GiantWaterBugEntity.MOVE_ON);
            }
            swamOn[0] |= first[0] != null && b.phaseForTests() == Phase.SWIM;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(swamOn[0] && hanging(b) && b.hangForTests().at().distanceTo(first[0]) >= 0.8,
                    "it should have moved on from " + first[0] + " and hang elsewhere: " + b.about());
        });
    }

    /** Hit by a player, it darts off along the bottom away from them (its fast swim), then hangs at a spot there. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void hitWaterBugDartsOffAndHangsAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        basin(helper, 2, 2, 16, 12, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 7.5);
        Vec3[] last = new Vec3[1];
        Vec3[] hitAt = new Vec3[1];
        Vec3[] from = new Vec3[1];
        boolean[] fast = {false};
        double[] lowest = {99};
        helper.onEachTick(() -> {
            keepsToTheWater(helper, b, last);
            if (hitAt[0] == null && hanging(b)) {
                hitAt[0] = b.position();
                from[0] = b.position().add(-1.5, 0.5, 0.0);
                ServerPlayer p = helper.makeMockServerPlayerInLevel();
                p.moveTo(from[0].x, from[0].y, from[0].z);
                b.hurt(level.damageSources().playerAttack(p), 0.5F);
                return;
            }
            if (hitAt[0] != null && b.phaseForTests() == Phase.SWIM) {
                fast[0] |= b.doing() == GiantWaterBugEntity.SWIM_FAST;
                lowest[0] = Math.min(lowest[0], b.getY() - hitAt[0].y);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hitAt[0] != null && fast[0] && hanging(b), "it should have darted and hang again: " + b.about());
            double off = Math.hypot(b.getX() - from[0].x, b.getZ() - from[0].z) - Math.hypot(hitAt[0].x - from[0].x, hitAt[0].z - from[0].z);
            helper.assertTrue(off >= 1.5, "it hangs only " + String.format("%.2f", off) + " blocks farther from the player: " + b.about());
            helper.assertTrue(lowest[0] <= -0.4, "its dart never went down to the bottom (" + String.format("%.2f", lowest[0]) + "): " + b.about());
        });
    }

    /** Prey of this kind put down still (no will of its own) with its middle at x, y, z (absolute). */
    static <T extends Mob> T prey(GameTestHelper helper, net.minecraft.world.entity.EntityType<T> type, Vec3 middle) {
        ServerLevel level = helper.getLevel();
        T e = type.create(level);
        e.setNoAi(true);
        e.setPersistenceRequired();
        e.moveTo(middle.x, middle.y - e.getBbHeight() * 0.5, middle.z, 0.0F, 0.0F);
        level.addFreshEntity(e);
        return e;
    }

    /** A place this far straight ahead of its claws (the way it faces). */
    static Vec3 aheadOfClaws(GiantWaterBugEntity b, double far) {
        return b.claws().add(Vec3.directionFromRotation(0.0F, b.getYRot()).scale(far));
    }

    /**
     * Hanging hungry at its reed, a tadpole put just in front of its claws is struck and caught: it holds it (the tadpole
     * its rider, kept from harm, its will off) and feeds; its meal over, the tadpole is gone and it is full, hanging again.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void waterBugStrikesATadpoleInReachAndFeeds(GameTestHelper helper) {
        basin(helper, 2, 2, 12, 8, 1);
        reeds(helper, 10, 6, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 4.5);
        Vec3[] last = new Vec3[1];
        TadpoleEntity[] tadpole = new TadpoleEntity[1];
        boolean[] struck = {false}, fed = {false};
        int[] stage = {0};
        helper.onEachTick(() -> {
            keepsToTheWater(helper, b, last);
            if (stage[0] == 0 && hanging(b)) {
                tadpole[0] = prey(helper, SavannaEntities.TADPOLE.get(), aheadOfClaws(b, 0.2));
                helper.assertTrue(GiantWaterBugEntity.takes(tadpole[0]), "a tadpole should be its prey: " + tadpole[0]);
                stage[0] = 1;
                return;
            }
            struck[0] |= stage[0] >= 1 && b.doing() == GiantWaterBugEntity.STRIKE;
            if (stage[0] == 1 && b.holding() == tadpole[0] && tadpole[0] != null) {
                helper.assertTrue(tadpole[0].getVehicle() == b && tadpole[0].isInvulnerable() && tadpole[0].isNoAi(),
                        "its catch should ride it, kept from harm, its will off: " + tadpole[0]);
                stage[0] = 2;
            }
            if (stage[0] == 2 && b.phaseForTests() == Phase.FEED && b.doing() == GiantWaterBugEntity.FEED) {
                fed[0] = true;
                b.setFedForTests(GiantWaterBugEntity.FEED_TICKS - 5);   // (its 40 s meal cut short)
                stage[0] = 3;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(struck[0] && fed[0], "it should have struck, caught and fed: stage " + stage[0] + ", " + b.about());
            helper.assertTrue(tadpole[0].isRemoved() && b.holding() == null, "its meal should be eaten: " + b.about());
            helper.assertTrue(!b.hungry() && hanging(b), "it should be full and hanging again: " + b.about());
        });
    }

    /** Full, it lets a tadpole in front of its claws be: no strike in 5 seconds. */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void aFullWaterBugLetsPreyPass(GameTestHelper helper) {
        basin(helper, 2, 2, 12, 8, 1);
        reeds(helper, 10, 6, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 4.5);
        b.setFullForTests(GiantWaterBugEntity.SMALL_FULL);
        TadpoleEntity[] tadpole = new TadpoleEntity[1];
        int[] since = {-1};
        helper.onEachTick(() -> {
            if (since[0] < 0 && hanging(b)) {
                tadpole[0] = prey(helper, SavannaEntities.TADPOLE.get(), aheadOfClaws(b, 0.2));
                since[0] = 0;
                return;
            }
            if (since[0] >= 0) {
                since[0]++;
                helper.assertTrue(b.doing() != GiantWaterBugEntity.STRIKE && b.holding() == null && b.targetForTests() == null,
                        "a full bug should let its prey be: " + b.about());
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(since[0] >= 100 && tadpole[0].isAlive() && !tadpole[0].isPassenger(),
                "the tadpole should be left alone 5 s: " + b.about()));
    }

    /** A strike at prey that is gone by the strike's hold misses: it holds nothing and swims back to its own spot. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aWaterBugsMissedStrikeTakesItBackToItsSpot(GameTestHelper helper) {
        basin(helper, 2, 2, 12, 8, 1);
        reeds(helper, 10, 6, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 4.5);
        Vec3[] last = new Vec3[1];
        TadpoleEntity[] tadpole = new TadpoleEntity[1];
        Hang[] spot = new Hang[1];
        boolean[] struck = {false};
        double[] lunged = {0};
        helper.onEachTick(() -> {
            keepsToTheWater(helper, b, last);
            if (spot[0] == null && hanging(b)) {
                spot[0] = b.hangForTests();
                tadpole[0] = prey(helper, SavannaEntities.TADPOLE.get(), aheadOfClaws(b, 0.45));
                return;
            }
            if (spot[0] != null && b.doing() == GiantWaterBugEntity.STRIKE) {
                if (!struck[0]) {
                    tadpole[0].discard();                 // gone before its claws close
                }
                struck[0] = true;
                lunged[0] = Math.max(lunged[0], b.position().distanceTo(spot[0].at()));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(struck[0] && b.holding() == null && hanging(b), "it should have struck, missed and hang again: " + b.about());
            helper.assertTrue(b.position().distanceTo(spot[0].at()) < 0.02, "it should be back at its own spot: " + b.about());
            helper.assertTrue(lunged[0] > 0.1, "its strike never lunged (" + String.format("%.2f", lunged[0]) + "): " + b.about());
        });
    }

    /**
     * A young snail still on the bed near it: it lets go of its spot and stalks it, strikes from the swim, then drifts up
     * with its catch to feed with its straps at the surface.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void waterBugStalksASnailOnTheBedAndFeedsAtTheSurface(GameTestHelper helper) {
        basin(helper, 2, 2, 12, 8, 2);
        reeds(helper, 10, 6, 2);
        GiantWaterBugEntity b = bug(helper, 9.5, 3.02, 4.5);
        double surface = surface(helper, 2);
        Vec3[] last = new Vec3[1];
        SnailEntity[] snail = new SnailEntity[1];
        boolean[] stalked = {false};
        int[] stage = {0};
        helper.onEachTick(() -> {
            keepsToTheWater(helper, b, last);
            if (stage[0] == 0 && hanging(b)) {
                Vec3 bed = Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(8, 2, 5))).add(0.5, 0.0, 0.5);
                SnailEntity s = SavannaEntities.SNAIL.get().create(helper.getLevel());
                s.setNoAi(true);
                s.setPersistenceRequired();
                s.life().setUp(true, helper.getLevel().getRandom());
                s.life().setAge(0);
                s.life().apply();
                s.moveTo(bed.x, bed.y, bed.z, 0.0F, 0.0F);
                helper.getLevel().addFreshEntity(s);
                snail[0] = s;
                helper.assertTrue(GiantWaterBugEntity.takes(s), "a newborn snail (" + s.getScale() + ") should be its prey");
                stage[0] = 1;
                return;
            }
            stalked[0] |= b.phaseForTests() == Phase.STALK;
            if (stage[0] == 1 && b.holding() == snail[0] && snail[0] != null) {
                stage[0] = 2;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(stalked[0] && stage[0] == 2, "it should have stalked and caught the snail: " + b.about());
            helper.assertTrue(b.phaseForTests() == Phase.FEED && b.hangForTests() != null
                    && b.position().distanceTo(b.hangForTests().at()) < 0.01, "it should feed at its feeding place: " + b.about());
            double straps = b.getY() + GiantWaterBugEntity.STRAPS_UP * b.getScale();
            helper.assertTrue(Math.abs(straps - surface) < 0.01, "it should feed with its straps at the surface ("
                    + String.format("%.3f", straps - surface) + "): " + b.about());
        });
    }

    /** Hit while it feeds and the venom has worked: it drops its catch dead and darts off. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void hitWaterBugDropsItsCatchDead(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        basin(helper, 2, 2, 16, 12, 1);
        reeds(helper, 10, 6, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 4.5);
        TadpoleEntity[] tadpole = new TadpoleEntity[1];
        int[] heldFor = {-1};
        boolean[] hit = {false};
        helper.onEachTick(() -> {
            if (tadpole[0] == null && hanging(b)) {
                tadpole[0] = prey(helper, SavannaEntities.TADPOLE.get(), aheadOfClaws(b, 0.2));
                return;
            }
            if (tadpole[0] != null && b.holding() == tadpole[0]) {
                heldFor[0]++;
            }
            if (!hit[0] && heldFor[0] > GiantWaterBugEntity.VENOM_TICKS + 5) {
                helper.assertTrue(b.venomTook(), "the venom should have worked by now: " + b.about());
                ServerPlayer p = helper.makeMockServerPlayerInLevel();
                p.moveTo(b.getX() - 1.5, b.getY() + 0.5, b.getZ());
                b.hurt(level.damageSources().playerAttack(p), 0.5F);
                hit[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hit[0] && b.holding() == null, "it should have been hit and let go: " + b.about());
            helper.assertTrue(!tadpole[0].isPassenger() && (tadpole[0].isDeadOrDying() || tadpole[0].isRemoved()),
                    "its catch should be dead: " + tadpole[0]);
            helper.assertTrue(b.phaseForTests() == Phase.SWIM && b.doing() == GiantWaterBugEntity.SWIM_FAST,
                    "it should dart off: " + b.about());
        });
    }

    /** Moving on hungry, it heads for the spot nearest the prey it sees (a tadpole 9 blocks off, still). */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void hungryWaterBugMovesOnTowardPrey(GameTestHelper helper) {
        basin(helper, 2, 2, 16, 10, 1);
        reeds(helper, 3, 3, 1);
        GiantWaterBugEntity b = bug(helper, 4.5, 2.02, 4.5);
        TadpoleEntity[] tadpole = new TadpoleEntity[1];
        Hang[] first = new Hang[1];
        Hang[] next = new Hang[1];
        helper.onEachTick(() -> {
            if (first[0] == null && hanging(b)) {
                first[0] = b.hangForTests();
                Vec3 at = Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(13, 2, 8))).add(0.5, 0.5, 0.5);
                tadpole[0] = prey(helper, SavannaEntities.TADPOLE.get(), at);
                helper.assertTrue(b.position().distanceTo(at) > GiantWaterBugEntity.STALK_FROM + 1, "the tadpole is too near to test moving on");
                b.setPhaseTicksForTests(GiantWaterBugEntity.MOVE_ON);
                return;
            }
            if (first[0] != null && next[0] == null && b.phaseForTests() == Phase.SWIM && b.hangForTests() != null) {
                next[0] = b.hangForTests();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(next[0] != null, "it should have moved on: " + b.about());
            double d = next[0].at().distanceTo(tadpole[0].position());
            helper.assertTrue(d <= GiantWaterBugEntity.STALK_FROM, "it went to a spot " + String.format("%.2f", d)
                    + " blocks from the tadpole, not the one nearest it: " + b.about());
        });
    }

    /** Prey too big for its claws (a grown tilapia) or named (a pet tadpole) in front of it is left alone 5 seconds. */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void waterBugLeavesBigOrNamedPreyAlone(GameTestHelper helper) {
        basin(helper, 2, 2, 12, 8, 1);
        reeds(helper, 10, 6, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 4.5);
        LivingEntity[] left = new LivingEntity[2];
        int[] since = {-1};
        helper.onEachTick(() -> {
            if (since[0] < 0 && hanging(b)) {
                TilapiaEntity big = prey(helper, SavannaEntities.TILAPIA.get(), aheadOfClaws(b, 0.3));
                big.life().setUp(false, helper.getLevel().getRandom());
                big.life().setOwnSize(1.0F);
                big.life().apply();
                TadpoleEntity pet = prey(helper, SavannaEntities.TADPOLE.get(), aheadOfClaws(b, 0.15));
                pet.setCustomName(Component.literal("Pet"));
                left[0] = big;
                left[1] = pet;
                helper.assertFalse(GiantWaterBugEntity.takes(big), "a grown tilapia (" + big.getScale() + ") is too big for it");
                helper.assertFalse(GiantWaterBugEntity.takes(pet), "a named tadpole is never its prey");
                since[0] = 0;
                return;
            }
            if (since[0] >= 0) {
                since[0]++;
                helper.assertTrue(b.doing() != GiantWaterBugEntity.STRIKE && b.holding() == null && b.targetForTests() == null,
                        "it should leave them alone: " + b.about());
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(since[0] >= 100 && left[0].isAlive() && left[1].isAlive(),
                "both should be left alone 5 s: " + b.about()));
    }

    /** Put on land it drops to the ground and keeps still (its crawl comes later). */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void waterBugPutOnLandDropsAndKeepsStill(GameTestHelper helper) {
        SmallCreatureTests.field(helper, 0, 0, 6, 6);
        GiantWaterBugEntity b = bug(helper, 3.5, SmallCreatureTests.FEET + 2.0, 3.5);
        double feet = helper.absolutePos(new BlockPos(0, SmallCreatureTests.FEET, 0)).getY();
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(b.isAlive() && b.phaseForTests() == Phase.OUT && b.doing() == GiantWaterBugEntity.CALM,
                    "it should keep still out of the water: " + b.about());
            helper.assertTrue(Math.abs(b.getY() - feet) < 0.01, "it is at " + String.format("%.2f", b.getY() - feet) + " over the ground: " + b.about());
            helper.succeed();
        });
    }

    // --- step 3, danger ------------------------------------------------------------------------------------------------------

    /** The bed of the basins (absolute y): where a wading player stands. */
    static double bedY(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(0, 2, 0)).getY();
    }

    /** A survival player (never creative; {@link MatabeleDefenceTests#survivalPlayer}), parked in the air over the arena's corner, out of every bug's reach till the test puts them. */
    static ServerPlayer survivor(GameTestHelper helper) {
        ServerPlayer p = MatabeleDefenceTests.survivalPlayer(helper);
        Vec3 park = Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(0, 9, 0)));
        put(p, park, false);
        return p;
    }

    /** Holds a player where they are put (absolute), standing or crouching (a mock player never moves on its own). */
    static void put(ServerPlayer p, Vec3 at, boolean crouching) {
        p.moveTo(at.x, at.y, at.z, p.getYRot(), 0.0F);
        p.setDeltaMovement(Vec3.ZERO);
        p.setShiftKeyDown(crouching);
        p.setPose(crouching ? Pose.CROUCHING : Pose.STANDING);
    }

    /** The player gone from the world at the test's end. */
    static void gone(GameTestHelper helper, ServerPlayer p) {
        helper.getLevel().getServer().getPlayerList().remove(p);
    }

    /** The harm a player takes from a mob's attack of this much at the level's difficulty (Minecraft's own scaling). */
    static float scaled(GameTestHelper helper, float harm) {
        return switch (helper.getLevel().getDifficulty()) {
            case PEACEFUL -> 0.0F;
            case EASY -> Math.min(harm / 2.0F + 1.0F, harm);
            case NORMAL -> harm;
            case HARD -> harm * 1.5F;
        };
    }

    /** A place this far to its side (to its left, square to the way it faces) at the bed. */
    static Vec3 besideOnTheBed(GameTestHelper helper, GiantWaterBugEntity b, double far) {
        Vec3 side = Vec3.directionFromRotation(0.0F, b.getYRot() + 90.0F).scale(far);
        return new Vec3(b.getX() + side.x, bedY(helper), b.getZ() + side.z);
    }

    /**
     * A player wading 1.6 blocks beside it (its feet 1.7 from its own, inside the 2 a player alarms it from): it darts off
     * (its fast swim), never striking at them, and hangs again at a spot out of their reach.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aPlayerWadingNearMakesTheWaterBugDartAndHangElsewhere(GameTestHelper helper) {
        basin(helper, 2, 2, 16, 12, 1);
        reeds(helper, 9, 7, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 4.5);
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        Vec3[] last = new Vec3[1];
        Vec3[] wade = new Vec3[1];
        Hang[] first = new Hang[1];
        boolean[] fast = {false};
        helper.onEachTick(() -> {
            keepsToTheWater(helper, b, last);
            if (wade[0] == null) {
                put(p, Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(0, 9, 0))), false);
                if (hanging(b)) {
                    first[0] = b.hangForTests();
                    wade[0] = besideOnTheBed(helper, b, 1.6);
                }
                return;
            }
            put(p, wade[0], false);
            helper.assertTrue(b.doing() != GiantWaterBugEntity.STRIKE, "it struck at a player beside it: " + b.about());
            fast[0] |= b.doing() == GiantWaterBugEntity.SWIM_FAST;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(fast[0] && hanging(b) && b.hangForTests() != first[0], "it should have darted off and hang again: " + b.about());
            double d = b.position().distanceTo(wade[0]);
            helper.assertTrue(d > GiantWaterBugEntity.PLAYER_NEAR, "it hangs " + String.format("%.2f", d) + " from the player: " + b.about());
            gone(helper, p);
        });
    }

    /**
     * A player crouching 1.5 blocks beside it (1.6 from its feet, past the 1 a crouching player alarms it from) is left be 5
     * seconds: it hangs on where it is. Standing up there, they send it off.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aCrouchingPlayerBesideTheWaterBugIsLeftBeStandingUpSendsItOff(GameTestHelper helper) {
        basin(helper, 2, 2, 16, 12, 1);
        reeds(helper, 9, 7, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 4.5);
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        Vec3[] at = new Vec3[1];
        Vec3[] spot = new Vec3[1];
        int[] since = {-1};
        boolean[] fast = {false};
        helper.onEachTick(() -> {
            if (at[0] == null) {
                put(p, Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(0, 9, 0))), false);
                if (hanging(b)) {
                    spot[0] = b.position();
                    at[0] = besideOnTheBed(helper, b, 1.5);
                    since[0] = 0;
                }
                return;
            }
            since[0]++;
            boolean crouching = since[0] <= 100;
            put(p, at[0], crouching);
            if (crouching) {
                helper.assertTrue(hanging(b) && b.position().distanceTo(spot[0]) < 1.0E-4,
                        "a player crouching 1.5 blocks off should be left be: " + b.about());
            } else {
                fast[0] |= b.doing() == GiantWaterBugEntity.SWIM_FAST;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(since[0] > 100 && fast[0], "standing up, the player should send it off: " + b.about());
            gone(helper, p);
        });
    }

    /**
     * A survival player's feet put just in front of its claws (wading on the bed): it strikes at them, bites once for 1.5
     * hearts (at the level's difficulty), darts off and hangs again out of their reach, never biting again.
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true)
    public static void aSurvivalPlayersFeetAtTheWaterBugsClawsAreBittenOnce(GameTestHelper helper) {
        basin(helper, 2, 2, 16, 12, 1);
        reeds(helper, 9, 7, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 4.5);
        ServerPlayer p = survivor(helper);
        float full = p.getHealth();
        float want = scaled(helper, GiantWaterBugEntity.TOE_BITE);
        Vec3[] last = new Vec3[1];
        Vec3[] at = new Vec3[1];
        boolean[] struck = {false}, fast = {false};
        helper.onEachTick(() -> {
            keepsToTheWater(helper, b, last);
            if (at[0] == null) {
                if (hanging(b)) {
                    Vec3 ahead = Vec3.directionFromRotation(0.0F, b.getYRot());
                    Vec3 c = b.claws();                  // its feet's front 0.1 ahead of the claws (its body 0.6 wide)
                    at[0] = new Vec3(c.x + ahead.x * 0.4, bedY(helper), c.z + ahead.z * 0.4);
                } else {
                    return;
                }
            }
            put(p, at[0], false);
            struck[0] |= b.doing() == GiantWaterBugEntity.STRIKE;
            fast[0] |= struck[0] && b.doing() == GiantWaterBugEntity.SWIM_FAST;
            helper.assertTrue(p.getHealth() >= full - want - 1.0E-3, "bitten more than once: health " + p.getHealth() + ", " + b.about());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(struck[0] && fast[0] && hanging(b), "it should have struck, darted off and hang again: " + b.about());
            helper.assertTrue(Math.abs(full - p.getHealth() - want) < 1.0E-3, "the bite took " + (full - p.getHealth()) + ", not " + want);
            helper.assertTrue(b.position().distanceTo(at[0]) > GiantWaterBugEntity.PLAYER_NEAR, "it hangs within the player's reach: " + b.about());
            gone(helper, p);
        });
    }

    /** A creative player's feet in front of its claws: it strikes at them all the same, never hurts them, and darts off. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aCreativePlayerIsStruckByTheWaterBugButNeverHurt(GameTestHelper helper) {
        basin(helper, 2, 2, 16, 12, 1);
        reeds(helper, 9, 7, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 4.5);
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(p.isCreative(), "the mock player should count as creative");
        float full = p.getHealth();
        Vec3[] at = new Vec3[1];
        boolean[] struck = {false}, fast = {false};
        helper.onEachTick(() -> {
            if (at[0] == null) {
                put(p, Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(0, 9, 0))), false);
                if (hanging(b)) {
                    Vec3 ahead = Vec3.directionFromRotation(0.0F, b.getYRot());
                    Vec3 c = b.claws();
                    at[0] = new Vec3(c.x + ahead.x * 0.4, bedY(helper), c.z + ahead.z * 0.4);
                }
                return;
            }
            put(p, at[0], false);
            struck[0] |= b.doing() == GiantWaterBugEntity.STRIKE;
            fast[0] |= struck[0] && b.doing() == GiantWaterBugEntity.SWIM_FAST;
            helper.assertTrue(p.getHealth() == full, "a creative player was hurt: " + p.getHealth());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(struck[0] && fast[0], "it should have struck at the feet and darted off: " + b.about());
            gone(helper, p);
        });
    }

    /** A catfish lying 2 blocks beside it (within the 3 a hunter alarms it from): it darts off and hangs out of its reach. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aCatfishNearSendsTheWaterBugOff(GameTestHelper helper) {
        basin(helper, 2, 2, 16, 12, 1);
        reeds(helper, 9, 7, 1);
        GiantWaterBugEntity b = bug(helper, 9.5, 2.02, 4.5);
        Vec3[] last = new Vec3[1];
        Mob[] catfish = new Mob[1];
        boolean[] fast = {false};
        helper.onEachTick(() -> {
            keepsToTheWater(helper, b, last);
            if (catfish[0] == null && hanging(b)) {
                Vec3 at = besideOnTheBed(helper, b, 2.0);
                catfish[0] = prey(helper, SavannaEntities.CATFISH.get(), at.add(0.0, 0.2, 0.0));
                catfish[0].moveTo(at.x, at.y, at.z);
                return;
            }
            fast[0] |= catfish[0] != null && b.doing() == GiantWaterBugEntity.SWIM_FAST;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(fast[0] && hanging(b), "it should have darted off and hang again: " + b.about());
            double d = b.position().distanceTo(catfish[0].position());
            helper.assertTrue(d > GiantWaterBugEntity.HUNTER_NEAR, "it hangs " + String.format("%.2f", d) + " from the catfish: " + b.about());
        });
    }

    /**
     * On land, a survival player stepping up 1 block from it: it plays dead (down, still on its back, up again 6 to 12 s
     * later), then with the player still within 1.5 it bites them once for a heart (at the level's difficulty) and crawls
     * off away from them.
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void onLandTheWaterBugPlaysDeadThenBitesANearPlayerAndCrawlsOff(GameTestHelper helper) {
        SmallCreatureTests.field(helper, 0, 0, 9, 6);
        GiantWaterBugEntity b = bug(helper, 5.5, SmallCreatureTests.FEET + 0.5, 3.5);
        ServerPlayer p = survivor(helper);
        float full = p.getHealth();
        float want = scaled(helper, GiantWaterBugEntity.LAND_BITE);
        Vec3[] at = new Vec3[1];
        Vec3[] still = new Vec3[1];
        double[] startOff = {0};
        boolean[] in = {false}, dead = {false}, out = {false}, bit = {false}, crawled = {false};
        helper.onEachTick(() -> {
            if (at[0] == null) {
                if (helper.getTick() > 20 && b.phaseForTests() == Phase.OUT && b.onGround()) {
                    at[0] = b.position().add(1.0, 0.0, 0.0);
                    startOff[0] = 1.0;
                } else {
                    return;
                }
            }
            put(p, at[0], false);
            Phase ph = b.phaseForTests();
            byte d = b.doing();
            if (ph == Phase.PLAY_DEAD) {
                in[0] |= d == GiantWaterBugEntity.DEAD_IN;
                dead[0] |= in[0] && d == GiantWaterBugEntity.DEAD;
                out[0] |= dead[0] && d == GiantWaterBugEntity.DEAD_OUT;
                if (still[0] == null) {
                    still[0] = b.position();
                }
                helper.assertTrue(Math.hypot(b.getX() - still[0].x, b.getZ() - still[0].z) < 0.01, "it moved playing dead: " + b.about());
            }
            bit[0] |= out[0] && ph == Phase.BITE && d == GiantWaterBugEntity.BITE;
            crawled[0] |= bit[0] && ph == Phase.CRAWL && d == GiantWaterBugEntity.CRAWL;
            helper.assertTrue(p.getHealth() >= full - want - 1.0E-3, "bitten more than once: health " + p.getHealth() + ", " + b.about());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(in[0] && dead[0] && out[0], "it should have played dead and got up: " + b.about());
            helper.assertTrue(bit[0] && Math.abs(full - p.getHealth() - want) < 1.0E-3,
                    "it should have bitten once for " + want + ": took " + (full - p.getHealth()) + ", " + b.about());
            double off = Math.hypot(b.getX() - at[0].x, b.getZ() - at[0].z);
            helper.assertTrue(crawled[0] && off >= startOff[0] + 0.3, "it should crawl off away (now " + String.format("%.2f", off) + " off): " + b.about());
            gone(helper, p);
        });
    }

    /**
     * On land, hit by a player 4 blocks off: it plays dead, and getting up with nobody within its bite's reach it crawls off
     * away from them, biting nobody.
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void hitOnLandTheWaterBugPlaysDeadAndCrawlsOffUnbitten(GameTestHelper helper) {
        SmallCreatureTests.field(helper, 0, 0, 11, 6);
        GiantWaterBugEntity b = bug(helper, 5.5, SmallCreatureTests.FEET + 0.5, 3.5);
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        Vec3[] at = new Vec3[1];
        double[] hitOff = {0};
        boolean[] dead = {false}, crawled = {false};
        helper.onEachTick(() -> {
            if (at[0] == null) {
                put(p, Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(0, 9, 0))), false);
                if (b.phaseForTests() == Phase.OUT && b.onGround() && helper.getTick() > 20) {
                    at[0] = b.position().add(4.0, 0.0, 0.0);
                    put(p, at[0], false);
                    b.hurt(helper.getLevel().damageSources().playerAttack(p), 0.5F);
                }
                return;
            }
            put(p, at[0], false);
            if (b.phaseForTests() == Phase.PLAY_DEAD) {
                dead[0] = true;
                hitOff[0] = Math.hypot(b.getX() - at[0].x, b.getZ() - at[0].z);
            }
            helper.assertTrue(b.phaseForTests() != Phase.BITE, "it bit with nobody near: " + b.about());
            crawled[0] |= dead[0] && b.phaseForTests() == Phase.CRAWL && b.doing() == GiantWaterBugEntity.CRAWL;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(at[0] != null, "not hit yet: " + b.about());
            double off = Math.hypot(b.getX() - at[0].x, b.getZ() - at[0].z);
            helper.assertTrue(dead[0] && crawled[0] && off >= hitOff[0] + 0.3,
                    "it should have played dead and crawled off away (now " + String.format("%.2f", off) + " off): " + b.about());
            gone(helper, p);
        });
    }

    /**
     * On the grass beside a pond (level with the water's top), hurt with nobody behind the blow (no knockback: a player's
     * punch flings it a block or two, here into the pond): it plays dead, then crawls into the pond (water within 4
     * blocks), and in the water it swims to a spot and hangs.
     */
    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true)
    public static void hitOnLandBesideAPondTheWaterBugCrawlsBackIntoTheWater(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        basin(helper, 6, 2, 12, 8, 1);
        for (int x = 0; x <= 4; x++) {                   // the bank: grass level with the basin's walls
            for (int z = 1; z <= 9; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, 2, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
        GiantWaterBugEntity b = bug(helper, 4.5, 3.2, 5.5);
        boolean[] hit = {false}, dead = {false}, crawled = {false};
        helper.onEachTick(() -> {
            if (!hit[0]) {
                if (b.phaseForTests() == Phase.OUT && b.onGround() && helper.getTick() > 20) {
                    b.hurt(level.damageSources().generic(), 0.5F);
                    hit[0] = true;
                }
                return;
            }
            dead[0] |= b.phaseForTests() == Phase.PLAY_DEAD;
            crawled[0] |= dead[0] && b.phaseForTests() == Phase.CRAWL;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(dead[0] && crawled[0], "it should have played dead and crawled: " + b.about());
            helper.assertTrue(hanging(b), "it should be back in the water, hanging: " + b.about());
        });
    }

    // --- step 4, night flights -----------------------------------------------------------------------------------------------

    /** Grass level with the basins' walls (its top at y 3) from x0, z0 to x1, z1 (relative), over stone. */
    static void bank(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        ServerLevel level = helper.getLevel();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, 2, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = 3; y <= 8; y++) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    /**
     * The checks a flight test keeps each tick: in the air its body is in open air (never in a block or the water), and it
     * never flies faster than its flight. {@code last} holds its last place; {@code seen} gathers the phases it has been in.
     */
    static void fliesClear(GameTestHelper helper, GiantWaterBugEntity b, Vec3[] last, java.util.Set<Phase> seen) {
        if (!b.isAlive()) {
            return;
        }
        Phase p = b.phaseForTests();
        seen.add(p);
        if (p == Phase.FLY) {
            helper.assertTrue(GiantWaterBugEntity.FLY_WINGS.room(helper.getLevel(), GiantWaterBugEntity.FLY_WINGS.body(b.position())),
                    "flying, its body is in a block or the water: " + b.about());
            if (last[0] != null) {
                double moved = b.position().distanceTo(last[0]);
                helper.assertTrue(moved <= GiantWaterBugEntity.FLY_WINGS.cruise() + 0.01,
                        "it flew " + String.format("%.3f", moved) + " in a tick: " + b.about());
            }
        }
        helper.assertTrue(b.getAirSupply() == b.getMaxAirSupply(), "the bug is short of air (" + b.getAirSupply() + "): " + b.about());
        last[0] = b.position();
    }

    /**
     * At 21:00 a glowstone on the grass 12 blocks from a pool's edge pulls a bug hanging in the pool: it swims up to the
     * surface, takes off, flies to it in open air, comes down on the dry grass within 2 blocks of the light and crawls in
     * to beside it; at 4:30 it takes off again, flies back to the pool, comes down on the water and hangs.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void atNightAWaterBugFliesToALightAndBackToWaterBeforeDawn(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 21.0);
        ServerLevel level = helper.getLevel();
        basin(helper, 2, 2, 10, 12, 1);
        bank(helper, 12, 1, 28, 13);
        BlockPos light = helper.absolutePos(new BlockPos(22, 3, 7));
        level.setBlock(light, Blocks.GLOWSTONE.defaultBlockState(), 3);
        GiantWaterBugEntity b = bug(helper, 6.5, 2.02, 7.5);
        double ground = helper.absolutePos(new BlockPos(0, 3, 0)).getY();
        Vec3 c = Vec3.atCenterOf(light);
        Vec3[] last = new Vec3[1];
        java.util.Set<Phase> out = java.util.EnumSet.noneOf(Phase.class), home = java.util.EnumSet.noneOf(Phase.class);
        int[] under = {0}, skipped = {-1};
        helper.onEachTick(() -> {
            fliesClear(helper, b, last, skipped[0] < 0 ? out : home);
            if (skipped[0] >= 0 || b.phaseForTests() != Phase.OUT || b.lightForTests() == null) {
                return;
            }
            double flat = Math.hypot(b.getX() - c.x, b.getZ() - c.z);
            helper.assertTrue(flat <= GiantWaterBugEntity.LIGHT_GROUND + 0.75, "it came down " + String.format("%.2f", flat)
                    + " blocks from the light: " + b.about());
            helper.assertTrue(!b.isInWater(), "at the light it is in water: " + b.about());
            if (b.onGround() && Math.abs(b.getY() - ground) < 0.01 && flat <= 1.0 + GiantWaterBugEntity.LIGHT_NEAR + 0.05
                    && ++under[0] >= 20) {
                clock.skipTo(4.5);                       // in beside it: dawn comes near
                skipped[0] = (int) helper.getTick();
                SavannaMod.LOGGER.info("[water bug] under the light {} blocks from it at tick {}", String.format("%.2f", flat), helper.getTick());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(skipped[0] >= 0 && out.containsAll(java.util.List.of(Phase.RISE, Phase.TAKEOFF, Phase.FLY, Phase.LAND)),
                    "it should rise, take off, fly and come down by the light, then sit by it: phases " + out + ", " + b.about());
            helper.assertTrue(home.containsAll(java.util.List.of(Phase.TAKEOFF, Phase.FLY, Phase.LAND)) && hanging(b) && b.isInWater()
                    && b.lightForTests() == null, "at 4:30 it should fly back to the pool and hang: phases " + home + ", " + b.about());
            BlockPos at = b.blockPosition();
            BlockPos lo = helper.absolutePos(new BlockPos(2, 2, 2)), hi = helper.absolutePos(new BlockPos(10, 2, 12));
            helper.assertTrue(at.getX() >= lo.getX() && at.getX() <= hi.getX() && at.getZ() >= lo.getZ() && at.getZ() <= hi.getZ(),
                    "it should be back in the pool: " + b.about());
        });
    }

    /**
     * By day a light on the bank does not pull it; at 21:00, having left its water last night, still not; once it last left
     * 4 nights ago, it sets off (swimming up first).
     */
    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true)
    public static void aLightPullsTheWaterBugOnlyAtNightAndAtMostOnceInFourNights(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        basin(helper, 2, 2, 10, 12, 1);
        bank(helper, 12, 1, 28, 13);
        level.setBlock(helper.absolutePos(new BlockPos(22, 3, 7)), Blocks.GLOWSTONE.defaultBlockState(), 3);
        GiantWaterBugEntity b = bug(helper, 6.5, 2.02, 7.5);
        int[] stage = {0};
        helper.onEachTick(() -> {
            boolean off = b.phaseForTests() == Phase.RISE || b.phaseForTests().aloft();
            long t = helper.getTick();
            if (stage[0] < 2) {
                helper.assertTrue(!off, (stage[0] == 0 ? "by day" : "having left its water last night") + " it set off: " + b.about());
            }
            if (stage[0] == 0 && t >= 220) {
                clock.skipTo(21.0);
                b.setLeftNightsAgoForTests(1);
                stage[0] = 1;
            } else if (stage[0] == 1 && t >= 520) {
                b.setLeftNightsAgoForTests(GiantWaterBugEntity.NIGHTS_BETWEEN);
                stage[0] = 2;
            } else if (stage[0] == 2 && off) {
                stage[0] = 3;
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(stage[0] == 3, "4 nights on, the light should pull it: " + b.about()));
    }

    /**
     * Put on the grass at 21:00 with a pool 12 blocks off and no light, it takes off for the pool; hit over the grass in
     * flight it comes down (its landing) and plays dead, then gets up, flies on to the pool and hangs there.
     */
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void onLandAtNightTheWaterBugFliesToWaterHitInFlightItDropsAndPlaysDead(GameTestHelper helper) {
        TestClock.still(helper, 21.0);
        ServerLevel level = helper.getLevel();
        basin(helper, 2, 2, 8, 12, 1);
        bank(helper, 10, 1, 26, 13);
        GiantWaterBugEntity b = bug(helper, 22.5, 3.2, 7.5);
        double ground = helper.absolutePos(new BlockPos(0, 3, 0)).getY();
        int edge = helper.absolutePos(new BlockPos(12, 0, 0)).getX();
        Vec3[] last = new Vec3[1];
        java.util.Set<Phase> seen = java.util.EnumSet.noneOf(Phase.class);
        boolean[] hit = {false}, dead = {false};
        helper.onEachTick(() -> {
            fliesClear(helper, b, last, seen);
            if (!hit[0] && b.phaseForTests() == Phase.FLY && b.getY() > ground + 1.0 && b.getX() > edge) {
                b.hurt(level.damageSources().generic(), 0.5F);
                hit[0] = true;
                helper.assertTrue(b.phaseForTests() == Phase.LAND, "hit in flight it should come down: " + b.about());
            }
            dead[0] |= hit[0] && b.phaseForTests() == Phase.PLAY_DEAD;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hit[0] && dead[0], "hit in flight it should come down and play dead: " + b.about());
            helper.assertTrue(hanging(b) && b.isInWater() && b.getX() < edge, "then it should be in the pool, hanging: " + b.about());
        });
    }

    // --- step 5, in the world -------------------------------------------------------------------------------------------------

    /**
     * The spawning check list (CLAUDE.md): the water bugs' own group (cap 2, friendly, tried every tick, gone past 64 like
     * the insects) with no other kind in it, one at a spot, every savanna water biome listing it at weight 10 one at a time.
     * In a basin 3 deep the world's own checks pass it at every height of the water within 3 blocks of a bank, never in
     * the bed, over the water, 4 or more blocks from any hang spot, or under a stone lid; a reed column in the middle makes
     * the middle a place too. Spawned the world's way beside the reed it is set down on the reed's spot and hangs there.
     * The share of the basin's heights it passes at is logged.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void giantWaterBugsSpawnByThemselvesInStillWaterBesideHangSpots(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var group = com.antcolonies.savanna.registry.SavannaMobCategories.waterBug();
        var kind = SavannaEntities.GIANT_WATER_BUG.get();
        helper.assertTrue(group.getMaxInstancesPerChunk() == 2 && group.getDespawnDistance() == 64 && group.isFriendly()
                && !group.isPersistent(), "the water bugs' group should be cap 2, friendly, tried every tick and gone past 64, is "
                + group.getName() + " cap " + group.getMaxInstancesPerChunk() + " gone past " + group.getDespawnDistance()
                + (group.isPersistent() ? ", tried every 20 seconds" : ""));
        helper.assertTrue(kind.getCategory() == group, "the water bug is in group " + kind.getCategory().getName());
        GiantWaterBugEntity one = kind.create(level);
        helper.assertTrue(one.getMaxSpawnClusterSize() == 1, "the spawner should put water bugs down one at a spot, puts up to "
                + one.getMaxSpawnClusterSize());
        one.discard();
        var biomes = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        int[] waters = {0};
        biomes.holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(group).unwrap();
            helper.assertTrue(list.stream().allMatch(d -> d.type == kind), b.key().location() + " spawns another kind in the water bugs' group");
            if (b.is(com.antcolonies.savanna.worldgen.RiverBankFeature.WATERS)) {
                waters[0]++;
                helper.assertTrue(list.stream().anyMatch(d -> d.type == kind && d.getWeight().asInt() == 10 && d.minCount == 1 && d.maxCount == 1),
                        b.key().location() + " does not list the water bug at weight 10 one at a time");
            }
        });
        helper.assertTrue(waters[0] > 0, "no savanna water biome found");
        basin(helper, 2, 2, 16, 16, 3);
        level.setBlock(helper.absolutePos(new BlockPos(3, 5, 3)), Blocks.STONE.defaultBlockState(), 2);   // a lid over one column
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        java.util.function.BiConsumer<int[][], Boolean> heights = (columns, water) -> {
            for (int[] c : columns) {
                for (int y = 0; y <= 6; y++) {
                    boolean passes = RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(c[0], y, c[1])));
                    boolean want = water && y >= 2 && y <= 4;
                    helper.assertTrue(passes == want, "at " + c[0] + ", " + y + ", " + c[1] + " the world " + (passes ? "would" : "would not")
                            + " spawn the water bug");
                }
            }
        };
        heights.accept(new int[][] {{2, 9}, {5, 9}, {9, 16}, {9, 13}}, true);       // by a bank and up to 3 blocks off it
        heights.accept(new int[][] {{9, 9}, {6, 6}, {6, 9}, {3, 3}, {0, 9}}, false); // 4 or more off, under the lid, outside
        int spots = 0, tried = 0;
        for (int x = 2; x <= 16; x++) {
            for (int y = 1; y <= 5; y++) {
                tried++;
                spots += RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(x, y, 9))) ? 1 : 0;
            }
        }
        reeds(helper, 9, 9, 3);
        heights.accept(new int[][] {{9, 9}, {11, 9}, {6, 9}}, true);                // the reed's own column and 2 and 3 off
        heights.accept(new int[][] {{6, 6}, {12, 12}}, false);
        int withReed = 0;
        for (int x = 2; x <= 16; x++) {
            for (int y = 1; y <= 5; y++) {
                withReed += RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(x, y, 9))) ? 1 : 0;
            }
        }
        SavannaMod.LOGGER.info("[water bug spawns] across a 15-block basin 3 deep the world would spawn it at {} of {} heights, {} with a reed in the middle",
                spots, tried, withReed);
        GiantWaterBugEntity b = kind.spawn(level, helper.absolutePos(new BlockPos(11, 2, 9)), MobSpawnType.NATURAL);
        helper.assertTrue(b != null, "the world's way made no water bug");
        b.setPersistenceRequired();
        Vec3 reed = Vec3.atCenterOf(helper.absolutePos(new BlockPos(9, 4, 9)));
        helper.assertTrue(Math.hypot(b.getX() - reed.x, b.getZ() - reed.z) < 0.75 && level.getFluidState(b.blockPosition()).is(FluidTags.WATER),
                "spawned the world's way it should be set down at the reed's spot, is at " + b.position() + ": " + b.about());
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(hanging(b) && Math.hypot(b.getX() - reed.x, b.getZ() - reed.z) < 0.75,
                    "it should hang at the reed: " + b.about());
            hangsRight(helper, b, surface(helper, 3));
            b.discard();
            helper.succeed();
        });
    }

    /**
     * The pond soak (run only when named: {@code ANTCOLONIES_TESTS==stressWaterBugPond}): a game day from 6:00 in a pond 19
     * blocks across and 2 deep with five reed columns, 2 water bugs (the group's cap), a school of 8 tadpoles and 10 barbs
     * kept topped up a minute after each is eaten (as the spawner refills them). Counts the catches (each bug's start of a
     * meal) by hour and kind, the longest a player watching the pond waits between catches, and times the two bugs' own
     * ticks. Logged; it fails only with no catch in the day or the bugs past 1 ms a tick.
     */
    @GameTest(template = "arena", timeoutTicks = 24600, skyAccess = true)
    public static void stressWaterBugPond(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.moving(helper, 6.0);
        basin(helper, 4, 4, 22, 22, 2);
        int[][] reedAt = {{8, 8}, {9, 8}, {16, 12}, {12, 18}, {20, 6}};
        for (int[] r : reedAt) {
            reeds(helper, r[0], r[1], 2);
        }
        List<GiantWaterBugEntity> bugs = List.of(bug(helper, 8.5, 2.02, 12.5), bug(helper, 18.5, 2.02, 16.5));
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(19L);
        List<Mob> tadpoles = new ArrayList<>(), barbs = new ArrayList<>();
        java.util.function.Function<net.minecraft.world.entity.EntityType<? extends Mob>, Mob> free = type -> {
            BlockPos at = helper.absolutePos(new BlockPos(5 + random.nextInt(17), 2, 5 + random.nextInt(17)));
            Mob m = type.spawn(level, at, MobSpawnType.SPAWN_EGG);
            if (m != null) {
                m.setPersistenceRequired();
            }
            return m;
        };
        for (int i = 0; i < 8; i++) {
            tadpoles.add(free.apply(SavannaEntities.TADPOLE.get()));
        }
        for (int i = 0; i < 10; i++) {
            barbs.add(free.apply(SavannaEntities.BARB.get()));
        }
        java.util.Set<net.minecraft.world.entity.Entity> ours = new java.util.HashSet<>(bugs);
        long[] began = {0L}, spent = {0L};
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Pre> pre = e -> {
            if (ours.contains(e.getEntity())) {
                began[0] = System.nanoTime();
            }
        };
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Post> post = e -> {
            if (began[0] != 0L && ours.contains(e.getEntity())) {
                spent[0] += System.nanoTime() - began[0];
                began[0] = 0L;
            }
        };
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Pre.class, pre);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Post.class, post);
        final int day = 24000, refill = 1200;
        Phase[] was = new Phase[bugs.size()];
        List<int[]> catches = new ArrayList<>();                // {tick, bug, kind: 0 tadpole, 1 barb, 2 other}
        int[] tick = {0}, short_ = {-1, -1};                     // ticks since the tadpoles and barbs fell short
        helper.onEachTick(() -> {
            int t = ++tick[0];
            for (int i = 0; i < bugs.size(); i++) {
                GiantWaterBugEntity b = bugs.get(i);
                Phase now = b.isAlive() ? b.phaseForTests() : null;
                if (now == Phase.FEED && was[i] != Phase.FEED) {
                    net.minecraft.world.entity.Entity held = b.getFirstPassenger();
                    catches.add(new int[] {t, i, held != null && held.getType() == SavannaEntities.TADPOLE.get() ? 0
                            : held != null && held.getType() == SavannaEntities.BARB.get() ? 1 : 2});
                }
                was[i] = now;
            }
            tadpoles.removeIf(m -> m == null || !m.isAlive() || m.getType() != SavannaEntities.TADPOLE.get());
            barbs.removeIf(m -> m == null || !m.isAlive());
            short_[0] = tadpoles.size() < 8 ? short_[0] + 1 : -1;
            short_[1] = barbs.size() < 10 ? short_[1] + 1 : -1;
            if (short_[0] >= refill) {
                tadpoles.add(free.apply(SavannaEntities.TADPOLE.get()));
                short_[0] = -1;
            }
            if (short_[1] >= refill) {
                barbs.add(free.apply(SavannaEntities.BARB.get()));
                short_[1] = -1;
            }
            if (t < day) {
                return;
            }
            bus.unregister(pre);
            bus.unregister(post);
            int[] byKind = new int[3], byBug = new int[bugs.size()], byHour = new int[24];
            int longest = 0, last = 0;
            for (int[] c : catches) {
                byKind[c[2]]++;
                byBug[c[1]]++;
                byHour[(6 + c[0] / 1000) % 24]++;
                longest = Math.max(longest, c[0] - last);
                last = c[0];
            }
            longest = Math.max(longest, day - last);
            double cost = spent[0] / 1.0e6 / day;
            StringBuilder hours = new StringBuilder();
            for (int h = 0; h < 24; h++) {
                hours.append(byHour[h]);
            }
            SavannaMod.LOGGER.info("[water bug pond] {} catches in a game day ({} tadpoles, {} barbs, {} other; {} and {} by each bug), "
                    + "by hour from 0:00 {}; the first after {} s, the longest wait between catches {} s ({} min); the two bugs cost {} ms a tick; "
                    + "{} of 2 bugs alive at the end, {} tadpoles and {} barbs in the pond",
                    catches.size(), byKind[0], byKind[1], byKind[2], byBug[0], byBug[1], hours,
                    catches.isEmpty() ? "-" : String.format("%.0f", catches.get(0)[0] / 20.0), String.format("%.0f", longest / 20.0),
                    String.format("%.1f", longest / 1200.0), String.format("%.4f", cost),
                    bugs.stream().filter(GiantWaterBugEntity::isAlive).count(), tadpoles.size(), barbs.size());
            helper.assertTrue(!catches.isEmpty(), "no catch in a whole game day: " + bugs.get(0).about() + " / " + bugs.get(1).about());
            helper.assertTrue(cost < 1.0, "two water bugs should cost well under 1 ms a tick, cost " + cost);
            bugs.forEach(net.minecraft.world.entity.Entity::discard);
            tadpoles.forEach(net.minecraft.world.entity.Entity::discard);
            barbs.forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /**
     * A pool in the shade of a tall crown of our own leaves is water as any other (they stop Minecraft's height map 20
     * blocks up): the world may spawn a bug there, under a floating mat too, it can come down on it, and a lamp on the
     * ground under the crown is sensed from 17 blocks off.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aPoolUnderACrownIsWaterToTheWaterBug(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        basin(helper, 2, 2, 12, 8, 1);
        reeds(helper, 10, 6, 1);
        BlockPos mat = helper.absolutePos(new BlockPos(4, 3, 4));
        level.setBlock(mat, SavannaBlocks.HIPPO_GRASS.get().defaultBlockState(), 2);
        List<BlockPos> crown = new ArrayList<>();
        for (int x = 1; x <= 55; x = x == 13 ? 42 : x + 1) {   // over the pool, and over the lamp
            for (int z = 1; z <= 9; z++) {
                BlockPos p = helper.absolutePos(new BlockPos(x, 23, z));
                level.setBlock(p, com.antcolonies.savanna.registry.TreeBlocks.UMBRELLA_THORN.leaves().get().defaultBlockState(), 2);
                crown.add(p);
            }
        }
        BlockPos lamp = helper.absolutePos(new BlockPos(51, 3, 5));
        level.setBlock(lamp, Blocks.GLOWSTONE.defaultBlockState(), 3);
        helper.runAfterDelay(40, () -> {                 // (the lamp's light spread by then)
            String wrong = "";
            for (int x : new int[] {4, 9}) {             // under the mat, and by the reed
                BlockPos w = helper.absolutePos(new BlockPos(x, 2, 4));
                if (level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, w.getX(), w.getZ()) < w.getY() + 20) {
                    wrong += "; the crown should stop the height map over " + x;
                }
                if (!w.equals(GiantWaterBugEntity.topWater(level, w.getX(), w.getZ()))) {
                    wrong += "; no top water at " + x;
                }
                if (!GiantWaterBugEntity.canSpawn(SavannaEntities.GIANT_WATER_BUG.get(), level, MobSpawnType.NATURAL, w, level.random)) {
                    wrong += "; the world may spawn none at " + x;
                }
            }
            BlockPos found = com.antcolonies.savanna.animal.LightSense.find(level, Vec3.atCenterOf(helper.absolutePos(new BlockPos(34, 3, 5))));   // (far from the test frame's own beacon)
            if (!lamp.equals(found)) {
                wrong += "; the lamp under the crown is not sensed (" + found + ")";
            }
            crown.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));   // (over the arena: nobody else clears it)
            helper.assertTrue(wrong.isEmpty(), "under a crown" + wrong);
            helper.succeed();
        });
    }

    /** About 35 in 100 wear the mahogany coat, the rest the olive-tan. */
    @GameTest(template = "arena", timeoutTicks = 20, skyAccess = true)
    public static void waterBugCoatsAreMostlyOliveSomeMahogany(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int mahogany = 0, n = 400;
        for (int i = 0; i < n; i++) {
            GiantWaterBugEntity b = SavannaEntities.GIANT_WATER_BUG.get().create(level);
            b.moveTo(helper.absolutePos(new BlockPos(1, 2, 1)), 0.0F, 0.0F);
            b.finalizeSpawn(level, level.getCurrentDifficultyAt(b.blockPosition()), MobSpawnType.SPAWN_EGG, null);
            if (b.coat() == GiantWaterBugEntity.MAHOGANY) {
                mahogany++;
            }
            b.discard();
        }
        helper.assertTrue(mahogany >= 100 && mahogany <= 180, mahogany + " of " + n + " wear the mahogany, should be about 140");
        helper.succeed();
    }
}
