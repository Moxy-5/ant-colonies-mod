package com.antcolonies.savanna.gametest;

import com.antcolonies.animal.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.GiantWaterBugEntity;
import com.antcolonies.savanna.animal.GiantWaterBugEntity.Hang;
import com.antcolonies.savanna.animal.GiantWaterBugEntity.Phase;
import com.antcolonies.savanna.block.ReedBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.MobSpawnType;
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
 * clock (nothing it does in step 1 goes by the time of day).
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
            helper.assertTrue(Math.abs(out - 0.30) < 0.01, "its feet are " + String.format("%.3f", out) + " out from the bank's face: " + b.about());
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
