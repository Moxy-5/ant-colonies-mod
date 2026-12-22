package com.antcolonies.savanna.gametest;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.RhinocerosBeetleEntity;
import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.block.FallenBranchBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaMobCategories;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The rhinoceros beetle (2026-12-08, {@code docs/plans/prey-batch-2-game.md} step 2): its own spawn group, spawned only by
 * rotting wood; at night it flies to wood and digs at it, by day it digs itself in beside it; two males at one branch face
 * off with their horns and the smaller gives way; dug in and touched, it tosses its horn at the toucher and flies off; it
 * flies up a step and down again (it has no block moves); it walks at its clip's own pace. Each test lays its own flat grass
 * field ({@link SmallCreatureTests#field}: stone at relative y 0, grass at y 1; they stand at y 2), with sky access, and
 * keeps its own still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class RhinocerosBeetleTests {
    static final int GROUND = 1, FEET = 2;

    /** A fallen branch lying east-west from x0 to x1 at z (relative), thick end first. */
    static void branch(GameTestHelper helper, int x0, int x1, int z) {
        for (int x = x0; x <= x1; x++) {
            FallenBranchBlock.Part part = x == x0 ? FallenBranchBlock.Part.BASE : x == x1 ? FallenBranchBlock.Part.TIP : FallenBranchBlock.Part.MIDDLE;
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), SavannaBlocks.FALLEN_BRANCH.get().defaultBlockState()
                    .setValue(FallenBranchBlock.AXIS, Direction.Axis.X).setValue(FallenBranchBlock.PART, part), 2);
        }
    }

    /** A grown beetle of this sex and own size at x, z (relative), facing along x. */
    static RhinocerosBeetleEntity beetle(GameTestHelper helper, double x, double z, Sex sex, float size) {
        RhinocerosBeetleEntity b = SmallCreatureTests.creature(helper, SavannaEntities.RHINOCEROS_BEETLE.get(), x, FEET, z);
        b.life().setUp(false, sex, helper.getLevel().getRandom());
        b.life().setOwnSize(size);
        b.life().apply();
        return b;
    }

    /** Whether rotting wood lies beside this block (north, south, east or west). */
    static boolean byWood(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(p.relative(d)).is(RhinocerosBeetleEntity.WOOD)) {
                return true;
            }
        }
        return false;
    }

    // --- in the world -------------------------------------------------------------------------------------------------

    /**
     * The spawning check list (CLAUDE.md): the beetles' own group (cap 4, friendly, spawned every tick, gone past 64 like
     * the other insects) with no other kind in it, every savanna biome listing it at weight 10 in ones and twos; the
     * world's own checks pass it at the ground's top within 3 blocks of rotting wood (beside a fallen branch, on a plant,
     * 3 blocks off), never far from wood, inside the wood, over water or up in the air. The share of a column's heights it
     * passes at by a branch is logged. One is gone past 64 blocks and kept within.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void rhinocerosBeetlesSpawnByThemselvesByRottingWood(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var group = SavannaMobCategories.rhinocerosBeetle();
        var kind = SavannaEntities.RHINOCEROS_BEETLE.get();
        helper.assertTrue(group.getMaxInstancesPerChunk() == 4 && group.getDespawnDistance() == 64 && group.isFriendly()
                && !group.isPersistent(), "the beetles' group should be cap 4, friendly, spawned every tick and gone past 64, is "
                + group.getName() + " cap " + group.getMaxInstancesPerChunk() + " gone past " + group.getDespawnDistance());
        helper.assertTrue(kind.getCategory() == group, "the beetle is in group " + kind.getCategory().getName());
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        int[] savannas = {0};
        biomes.holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(group).unwrap();
            helper.assertTrue(list.stream().allMatch(d -> d.type == kind), b.key().location() + " spawns another kind in the beetles' group");
            if (b.is(BiomeTags.IS_SAVANNA)) {
                savannas[0]++;
                helper.assertTrue(list.stream().anyMatch(d -> d.type == kind && d.getWeight().asInt() == 10 && d.minCount == 1 && d.maxCount == 2),
                        b.key().location() + " does not list the beetle at weight 10 in 1 to 2");
            }
        });
        helper.assertTrue(savannas[0] > 0, "no savanna biome found");
        SmallCreatureTests.field(helper, 0, 0, 20, 20);
        branch(helper, 10, 12, 4);
        level.setBlock(helper.absolutePos(new BlockPos(11, FEET, 2)), Blocks.SHORT_GRASS.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(10, GROUND, 6)), Blocks.WATER.defaultBlockState(), 2);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int[][] yes = {{9, 4}, {11, 3}, {11, 2}, {15, 4}, {13, 7}};   // beside it, on a plant, 3 blocks off
        int[][] no = {{4, 14}, {16, 12}, {10, 6}, {10, 4}, {11, 4}};  // far, far, over water, in the wood
        for (int[] c : yes) {
            for (int y = GROUND - 1; y <= FEET + 3; y++) {
                boolean passes = RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(c[0], y, c[1])));
                helper.assertTrue(passes == (y == FEET), "at " + c[0] + ", " + y + ", " + c[1] + " the world " + (passes ? "would" : "would not")
                        + " spawn the beetle (" + level.getBlockState(helper.absolutePos(new BlockPos(c[0], FEET, c[1]))) + ")");
            }
        }
        for (int[] c : no) {
            for (int y = GROUND - 1; y <= FEET + 3; y++) {
                helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(c[0], y, c[1]))),
                        "the world would spawn the beetle at " + c[0] + ", " + y + ", " + c[1] + " in "
                                + level.getBlockState(helper.absolutePos(new BlockPos(c[0], FEET, c[1]))));
            }
        }
        // (the share of the draws it passes at round the branch's 13 by 9 blocks)
        int spots = 0, tried = 0;
        for (int x = 4; x <= 18; x++) {
            for (int z = 0; z <= 9; z++) {
                for (int y = GROUND - 1; y <= FEET + 3; y++) {
                    tried++;
                    spots += RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(x, y, z))) ? 1 : 0;
                }
            }
        }
        SavannaMod.LOGGER.info("[beetle spawns] the world would spawn the rhinoceros beetle at {} of {} spots round a 3-block branch (one height in {} of a column's)",
                spots, tried, FEET + 3 - GROUND + 2);
        RhinocerosBeetleEntity c = kind.create(level);
        helper.assertTrue(c.removeWhenFarAway(65 * 65) && !c.removeWhenFarAway(63 * 63), "a beetle should be gone past 64 blocks and kept within");
        c.discard();
        helper.succeed();
    }

    // --- its night and day --------------------------------------------------------------------------------------------

    /**
     * At 20:00 a male 4.5 blocks from a fallen branch flies to it (takeoff, flight, landing: more than a short walk) and
     * digs at it ({@code dig_push} at a spot beside the wood, facing it); at 7:00 it digs itself in beside the wood: dug,
     * calm, still for 2 s.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void theBeetleDigsAtWoodAtNightAndDigsInByDay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock clock = TestClock.still(helper, 20.0);
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        branch(helper, 8, 10, 8);
        RhinocerosBeetleEntity b = beetle(helper, 2.5, 8.5, Sex.MALE, 1.0F);
        long[] flewAt = {-1}, dugAtWood = {-1}, morningAt = {-1}, stillSince = {-1};
        Vec3[] last = {null};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (flewAt[0] < 0 && b.doing() == RhinocerosBeetleEntity.FLY) {
                flewAt[0] = t;
            }
            if (dugAtWood[0] < 0 && b.doing() == RhinocerosBeetleEntity.DIG && byWood(level, b.blockPosition())) {
                dugAtWood[0] = t;
                clock.skipTo(7.0);
                morningAt[0] = t;
            }
            if (morningAt[0] >= 0) {
                boolean still = b.dug() && b.doing() == SmallCreature.CALM && last[0] != null && b.position().distanceToSqr(last[0]) < 1.0E-6;
                stillSince[0] = still ? (stillSince[0] < 0 ? t : stillSince[0]) : -1;
            }
            last[0] = b.position();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(flewAt[0] >= 0, "the beetle has not flown to the wood: " + b.about());
            helper.assertTrue(dugAtWood[0] >= 0, "the beetle has not dug at the wood yet: " + b.about());
            helper.assertTrue(stillSince[0] >= 0 && helper.getTick() - stillSince[0] >= 40, "the beetle has not dug itself in: " + b.about());
            helper.assertTrue(byWood(level, b.blockPosition()), "the beetle dug in away from the wood: at " + SmallCreatureTests.rel(helper, b.position()));
            SavannaMod.LOGGER.info("[beetle] flew at {}, dug at the wood at {}, dug in by {}", flewAt[0], dugAtWood[0], stillSince[0]);
        });
    }

    // --- horn contests ------------------------------------------------------------------------------------------------

    /**
     * At 22:00 two males (sizes 1.1 and 0.85) beside one fallen branch a block apart, each digging at it: they face off,
     * each tossing its horn twice ({@code RhinocerosBeetleEntity.ROUNDS}), then the smaller gives way (off, 3 blocks or more
     * from where it was) and the bigger digs on; the smaller does not come back within {@code KEEP_OFF} of the bigger for the
     * next 500 ticks, though the branch is the only wood near (its film, 2026-12-08: it flew back in 7 seconds).
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void twoMalesAtOneBranchFaceOffAndTheSmallerGivesWay(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        SmallCreatureTests.field(helper, 0, 0, 20, 16);
        branch(helper, 8, 10, 8);
        RhinocerosBeetleEntity big = beetle(helper, 8.5, 7.5, Sex.MALE, 1.1F);
        RhinocerosBeetleEntity small = beetle(helper, 9.5, 7.5, Sex.MALE, 0.85F);
        Vec3 smallFrom = small.position();
        int[] tosses = {0, 0};
        long[] faced = {-1}, gone = {-1}, back = {-1};
        double keep = RhinocerosBeetleEntity.KEEP_OFF;
        helper.onEachTick(() -> {
            if (gone[0] >= 0 && back[0] < 0 && helper.getTick() > gone[0] + 40 && small.distanceToSqr(big) < keep * keep) {
                back[0] = helper.getTick();
            }
            if (gone[0] < 0) {
                tosses[0] = big.tossesForTests();
                tosses[1] = small.tossesForTests();
            }
            if (faced[0] < 0 && big.rivalForTests() == small) {
                faced[0] = helper.getTick();
            }
            if (gone[0] < 0 && tosses[1] > 0 && small.position().distanceTo(smallFrom) >= 3.0) {
                gone[0] = helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(faced[0] >= 0, "the two males never faced off: " + big.about() + " / " + small.about());
            helper.assertTrue(tosses[0] == 2 && tosses[1] == 2, "they tossed their horns " + tosses[0] + " and " + tosses[1] + " times, not twice each");
            helper.assertTrue(gone[0] >= 0, "the smaller has not given way: " + small.about());
            helper.assertTrue(back[0] < 0, "the smaller came back near the bigger at " + back[0] + " (off at " + gone[0] + "): " + small.about());
            helper.assertTrue(helper.getTick() >= gone[0] + 500, "waiting to see the smaller keep off");
            helper.assertTrue(big.rivalForTests() == null && big.doing() == RhinocerosBeetleEntity.DIG,
                    "the bigger is not digging on: " + big.about());
            SavannaMod.LOGGER.info("[beetle] faced off at {}, tosses {} and {}, the smaller off by {}, at {} still {} blocks off",
                    faced[0], tosses[0], tosses[1], gone[0], helper.getTick(), String.format("%.1f", small.distanceTo(big)));
        });
    }

    // --- poked --------------------------------------------------------------------------------------------------------

    /**
     * At noon a female beside a fallen branch digs herself in; a survival player then stands against her: she tosses her
     * horn at the player (facing them within 30 degrees at the toss's top), then flies off and lands 4 or more blocks from
     * the player.
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void aDugInBeetleTossesItsHornWhenTouchedThenFliesOff(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        SmallCreatureTests.field(helper, 0, 0, 24, 24);
        branch(helper, 12, 14, 12);
        RhinocerosBeetleEntity b = beetle(helper, 12.5, 11.5, Sex.FEMALE, 1.0F);
        ServerPlayer[] p = {null};
        long[] tossAt = {-1}, flewAt = {-1}, downAt = {-1};
        float[] off = {999.0F};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (p[0] == null && b.dug()) {
                Vec3 r = SmallCreatureTests.rel(helper, b.position());
                p[0] = SmallCreatureTests.player(helper, r.x - 0.6, r.z);
            }
            if (p[0] == null) {
                return;
            }
            if (tossAt[0] < 0 && b.doing() == RhinocerosBeetleEntity.HORN) {
                tossAt[0] = t;
            }
            if (tossAt[0] >= 0 && t == tossAt[0] + SmallCreature.BLEND + 12) {
                float want = (float) (Mth.atan2(p[0].getZ() - b.getZ(), p[0].getX() - b.getX()) * Mth.RAD_TO_DEG) - 90.0F;
                off[0] = Math.abs(Mth.wrapDegrees(want - b.getYRot()));
            }
            if (tossAt[0] >= 0 && flewAt[0] < 0 && b.doing() == RhinocerosBeetleEntity.FLY) {
                flewAt[0] = t;
            }
            if (flewAt[0] >= 0 && downAt[0] < 0 && !b.flying()) {
                downAt[0] = t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(p[0] != null, "the beetle never dug in: " + b.about());
            helper.assertTrue(tossAt[0] >= 0, "the beetle did not toss its horn at the player: " + b.about());
            helper.assertTrue(off[0] <= 30.0F, "the beetle tossed " + String.format("%.0f", off[0]) + " degrees off the player");
            helper.assertTrue(downAt[0] >= 0, "the beetle has not flown off and landed yet: " + b.about());
            helper.assertTrue(b.distanceTo(p[0]) >= 4.0, "the beetle landed " + String.format("%.2f", b.distanceTo(p[0])) + " blocks from the player");
            SavannaMod.LOGGER.info("[beetle] tossed at {} ({} degrees off), flew at {}, down at {}", tossAt[0], String.format("%.0f", off[0]), flewAt[0], downAt[0]);
            SmallCreatureTests.gone(helper, p[0]);
        });
    }

    // --- over a step and its pace -------------------------------------------------------------------------------------

    /**
     * Led along a lane with a one-block step, a beetle flies up the step and later down it again (its takeoff seen each
     * time), never climbing it on foot (never more than 0.3 blocks up in a tick on the ground), its box never in a block,
     * never hanging still in the air on its flight (at most 3 ticks running; its film's recording, 2026-12-08, showed a
     * flight down held 100 ticks over the edge).
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void theBeetleFliesUpAStepAndDownAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 22.0);
        SmallCreatureTests.field(helper, 0, 0, 24, 10);
        for (int x = 12; x <= 24; x++) {
            for (int z = 0; z <= 10; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.DIRT.defaultBlockState(), 2);
            }
        }
        RhinocerosBeetleEntity b = beetle(helper, 10.3, 5.5, Sex.MALE, 1.0F);
        b.led = true;
        int[] flights = {0};
        boolean[] up = {false}, back = {false};
        double[] worst = {0.0};
        byte[] was = {SmallCreature.CALM};
        double[] lastY = {b.getY()};
        Vec3[] lastAt = {b.position()};
        int[] still = {0, 0};
        helper.onEachTick(() -> {
            helper.assertTrue(level.noCollision(b, b.getBoundingBox().deflate(0.01)), "the beetle is inside a block at "
                    + SmallCreatureTests.rel(helper, b.position()));
            byte d = b.doing();
            still[0] = d == RhinocerosBeetleEntity.FLY && b.position().distanceToSqr(lastAt[0]) < 1.0E-6 ? still[0] + 1 : 0;
            still[1] = Math.max(still[1], still[0]);
            lastAt[0] = b.position();
            if (d == RhinocerosBeetleEntity.TAKEOFF && was[0] != RhinocerosBeetleEntity.TAKEOFF) {
                flights[0]++;
            }
            was[0] = d;
            if (!b.flying()) {
                worst[0] = Math.max(worst[0], b.getY() - lastY[0]);
            }
            lastY[0] = b.getY();
            Vec3 r = SmallCreatureTests.rel(helper, b.position());
            if (!up[0] && !b.flying() && b.onGround() && r.y > FEET + 0.9 && r.x >= 12.5) {
                up[0] = true;
                b.getNavigation().stop();
            }
            if (up[0] && !back[0] && !b.flying() && b.onGround() && r.y < FEET + 0.1 && r.x <= 11.5) {
                back[0] = true;
            }
            if (!b.flying() && b.getNavigation().isDone() && !back[0]) {
                BlockPos to = helper.absolutePos(up[0] ? new BlockPos(9, FEET, 5) : new BlockPos(14, FEET + 1, 5));
                b.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, b.speedFor(b.pace("walk")));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(up[0], "the beetle has not got up the step yet: " + b.about());
            helper.assertTrue(back[0], "the beetle has not got back down the step yet: " + b.about());
            helper.assertTrue(flights[0] >= 2, "the beetle took off only " + flights[0] + " times (one up, one down)");
            helper.assertTrue(worst[0] <= 0.3, "the beetle climbed " + String.format("%.2f", worst[0]) + " blocks in a tick on foot");
            helper.assertTrue(still[1] <= 3, "the beetle hung still in the air " + still[1] + " ticks on a flight");
            SavannaMod.LOGGER.info("[beetle] over the step and back in {} flights by tick {}, at most {} ticks still in the air",
                    flights[0], helper.getTick(), still[1]);
        });
    }

    /** Led along a flat lane at its walk, it keeps its clip's own pace within a fifth, timed over 3 blocks; it never flies on the flat. */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void theBeetleWalksAtItsClipsPace(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        SmallCreatureTests.field(helper, 0, 0, 12, 4);
        RhinocerosBeetleEntity b = beetle(helper, 2.5, 2.5, Sex.FEMALE, 1.0F);
        b.led = true;
        double pace = b.pace("walk");
        long[] at = {-1, -1};
        boolean[] flew = {false};
        helper.onEachTick(() -> {
            flew[0] |= b.flying();
            if (b.getNavigation().isDone() && at[1] < 0) {
                BlockPos to = helper.absolutePos(new BlockPos(10, FEET, 2));
                b.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, b.speedFor(pace));
            }
            double x = SmallCreatureTests.rel(helper, b.position()).x;
            if (at[0] < 0 && x >= 4.0) {
                at[0] = helper.getTick();
            }
            if (at[1] < 0 && x >= 7.0) {
                at[1] = helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(at[1] >= 0, "the beetle has not walked past x 7 yet: " + b.about());
            helper.assertFalse(flew[0], "the beetle flew on the flat");
            double bps = 3.0 / ((at[1] - at[0]) / 20.0);
            helper.assertTrue(bps >= pace * 0.8 && bps <= pace * 1.2, "the beetle walked " + String.format("%.3f", bps)
                    + " blocks a second, not its clip's " + String.format("%.3f", pace));
            SavannaMod.LOGGER.info("[beetle] walked {} blocks a second (clip {})", String.format("%.3f", bps), String.format("%.3f", pace));
        });
    }
}
