package com.antcolonies.savanna.gametest;

import java.util.List;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.DeathsHeadHawkMothEntity;
import com.antcolonies.savanna.animal.DeathsHeadHawkMothEntity.Kind;
import com.antcolonies.savanna.animal.DeathsHeadHawkMothEntity.Phase;
import com.antcolonies.savanna.animal.HoverFlight;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveDefence;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.RiverLilyBlock;
import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.antcolonies.savanna.registry.HiveBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaMobCategories;
import com.antcolonies.savanna.tree.TreeHoles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The death's-head hawk moth (2026-12-09, {@code docs/plans/prey-batch-2-game.md} step 4): its own spawn group, at night in
 * the air and by day on bark; it rests on bark by day and flies at its dusk; it sips an open river lily's nectar, feeds at
 * ripe fruit without taking it and at a living acacia's sap (never a dead one's); it circles a light, then rests by it; it
 * warns a player near it (its wings up, its squeak) and flies off; it raids a calm hive at night, the bees letting it be,
 * and now and then dies in there, its body lying to be found. By day it roosts in a free tree hole (the tree holes' plan,
 * {@code docs/plans/tree-holes.md} step 5): one a hole, never one with bees, out over the sill when disturbed. Each test
 * lays its own field ({@link SmallCreatureTests#field}: stone at relative y 0, grass at y 1) and keeps its own clock; its
 * moths look for holes only when the test says ({@link DeathsHeadHawkMothEntity#setHoleReachForTests}: every test's holes
 * are on one list).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DeathsHeadHawkMothTests {
    static final int GROUND = 1, FEET = 2;

    /** A grown one, its usual size, put down at x, y, z (relative; beside bark it clings to it, on the ground it sits, else it hovers). */
    static DeathsHeadHawkMothEntity moth(GameTestHelper helper, double x, double y, double z) {
        ServerLevel level = helper.getLevel();
        DeathsHeadHawkMothEntity m = SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get().create(level);
        Vec3 abs = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(x, y, z);
        m.moveTo(abs.x, abs.y, abs.z, -90.0F, 0.0F);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(abs)), MobSpawnType.SPAWN_EGG, null);
        m.life().setOwnSize(1.0F);
        m.life().apply();
        m.setPersistenceRequired();
        m.setHoleReachForTests(0);
        level.addFreshEntity(m);
        return m;
    }

    /**
     * A living umbrella thorn trunk 3 blocks square and {@code tall} high, its foot at (x, FEET, z), an empty tree hole in
     * the middle of its north side with its upper block {@code up} over the foot: the hole's upper block.
     */
    static BlockPos holeTree(GameTestHelper helper, int x, int z, int tall, int up) {
        ServerLevel level = helper.getLevel();
        BlockState s = AcaciaBlocks.UMBRELLA_THORN.trunk().get().defaultBlockState();
        BlockPos foot = helper.absolutePos(new BlockPos(x, FEET, z));
        for (BlockPos p : BlockPos.betweenClosed(foot.offset(-1, 0, -1), foot.offset(1, tall - 1, 1))) {
            level.setBlock(p, s, 2);
        }
        BlockPos upper = foot.offset(0, up, -1);
        TreeHoles.put(level, upper, Direction.NORTH);
        helper.assertTrue(TreeHoles.get(level).at(upper) == Direction.NORTH, "an empty tree hole listed in the trunk at " + upper.toShortString());
        return upper;
    }

    /** Whether it rests on its roost in this hole: in the hole's upper block, on the back wall, drawn its dimmest. */
    static boolean inThe(DeathsHeadHawkMothEntity m, BlockPos upper) {
        return m.inHoleForTests() && upper.equals(m.holeForTests()) && m.blockPosition().equals(upper)
                && m.holeDim() == DeathsHeadHawkMothEntity.HOLE_DIM;
    }

    /** One spawned the world's way (by day beside bark: in a free hole within 16 blocks when there is one), kept. */
    static DeathsHeadHawkMothEntity spawned(GameTestHelper helper, int x, int y, int z) {
        DeathsHeadHawkMothEntity m = SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(x, y, z)),
                MobSpawnType.NATURAL);
        helper.assertTrue(m != null, "no moth spawned");
        m.setPersistenceRequired();
        m.setFoodsOnlyForTests(true);
        return m;
    }

    /** The middle of a hole's opening on the bark (the hole faces north). */
    static Vec3 mouth(BlockPos upper) {
        return new Vec3(upper.getX() + 0.5, upper.getY() + 0.0625, upper.getZ());
    }

    /** A column of living umbrella thorn trunk from the ground up this many blocks at x, z (relative). */
    static BlockPos trunk(GameTestHelper helper, int x, int z, int tall, boolean dead) {
        ServerLevel level = helper.getLevel();
        BlockState s = (dead ? AcaciaBlocks.UMBRELLA_THORN.deadTrunk().get() : AcaciaBlocks.UMBRELLA_THORN.trunk().get()).defaultBlockState();
        for (int y = 0; y < tall; y++) {
            level.setBlock(helper.absolutePos(new BlockPos(x, FEET + y, z)), s, 2);
        }
        return helper.absolutePos(new BlockPos(x, FEET, z));
    }

    static void command(ServerLevel level, BlockPos at, String command) {
        var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput().withPosition(Vec3.atBottomCenterOf(at));
        level.getServer().getCommands().performPrefixedCommand(source, command);
    }

    /**
     * The checks every flying test keeps each tick: in the air (flying or hovering) nothing solid or wet in its box, no jump
     * past its cruise, no sudden stop. {@code last} holds its last place and its last tick's move.
     */
    static void keepsToTheAir(GameTestHelper helper, DeathsHeadHawkMothEntity m, Vec3[] last) {
        if (!m.isAlive()) {
            return;
        }
        Vec3 now = m.position();
        if (last[0] != null) {
            double moved = now.distanceTo(last[0]);
            helper.assertTrue(moved <= DeathsHeadHawkMothEntity.WINGS.cruise() + 0.05, "the moth jumped " + String.format("%.2f", moved)
                    + " blocks in a tick (" + m.about() + ")");
            if (last[1] != null) {
                helper.assertTrue(last[1].x - moved <= 0.15, "the moth stopped short: " + String.format("%.2f", last[1].x)
                        + " blocks a tick, then " + String.format("%.2f", moved) + " (" + m.about() + ")");
            }
            last[1] = new Vec3(moved, 0, 0);
        }
        last[0] = now;
        Phase ph = m.phaseForTests();
        if (ph == Phase.FLY || ph == Phase.HOLD) {
            helper.assertTrue(HoverFlight.fits(helper.getLevel(), m.getBoundingBox().deflate(0.01)),
                    "the moth's box is in a block or water at " + now + " (" + m.about() + ")");
        }
    }

    /** Where its tongue's tip is now (its feet, its heading, Neon's feed_sip at its middle). */
    static Vec3 tongue(DeathsHeadHawkMothEntity m) {
        double s = m.getScale();
        Vec3 ahead = Vec3.directionFromRotation(0, m.getYRot());
        return m.position().add(ahead.scale(DeathsHeadHawkMothEntity.TONGUE_AHEAD * s)).add(0, DeathsHeadHawkMothEntity.TONGUE_UP * s, 0);
    }

    // --- in the world -------------------------------------------------------------------------------------------------

    /**
     * The spawning check list (CLAUDE.md): the night moths' own group (cap 4, friendly, spawned every tick, gone past 64)
     * with no other kind in it, every savanna listing the moth at weight 10 alone; the world's own checks pass it at night
     * 1 to 4 blocks over dry land (never on the ground, higher, or over water) and by day only beside tree bark 1 to 3 blocks
     * over the ground; spawned the world's way by day beside a trunk it clings to the bark, at night in the air it hovers.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void mothsSpawnByThemselvesAtNightInTheAirAndByDayOnBark(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 22.0);
        ServerLevel level = helper.getLevel();
        var group = SavannaMobCategories.nightMoth();
        var kind = SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get();
        helper.assertTrue(group.getMaxInstancesPerChunk() == 4 && group.getDespawnDistance() == 64 && group.isFriendly()
                && !group.isPersistent(), "the night moths' group should be cap 4, friendly, spawned every tick and gone past 64, is "
                + group.getName() + " cap " + group.getMaxInstancesPerChunk() + " gone past " + group.getDespawnDistance());
        helper.assertTrue(kind.getCategory() == group, "the moth is in group " + kind.getCategory().getName());
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        int[] savannas = {0};
        biomes.holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(group).unwrap();
            helper.assertTrue(list.stream().allMatch(d -> d.type == kind), b.key().location() + " spawns another kind in the night moths' group");
            if (b.is(BiomeTags.IS_SAVANNA)) {
                savannas[0]++;
                helper.assertTrue(list.stream().anyMatch(d -> d.type == kind && d.getWeight().asInt() == 10 && d.minCount == 1 && d.maxCount == 1),
                        b.key().location() + " does not list the moth at weight 10 alone");
            }
        });
        helper.assertTrue(savannas[0] > 0, "no savanna biome found");
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        for (int x = 12; x <= 14; x++) {
            for (int z = 12; z <= 14; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        trunk(helper, 4, 4, 5, false);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // at night: 1 to 4 over the grass, not on it or higher; never over the water
        for (int y = GROUND; y <= FEET + 6; y++) {
            boolean passes = RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(9, y, 9)));
            boolean want = y >= FEET + 1 && y <= FEET + 4;
            helper.assertTrue(passes == want, "at night at 9, " + y + ", 9 the world " + (passes ? "would" : "would not") + " spawn the moth");
            helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(13, y, 13))),
                    "at night the world would spawn the moth over water at 13, " + y + ", 13");
        }
        int night = 0, tried = 0;
        for (int x = 1; x <= 15; x++) {
            for (int z = 1; z <= 15; z++) {
                for (int y = GROUND; y <= FEET + 6; y++) {
                    tried++;
                    night += RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(x, y, z))) ? 1 : 0;
                }
            }
        }
        DeathsHeadHawkMothEntity flying = kind.spawn(level, helper.absolutePos(new BlockPos(9, FEET + 2, 9)), MobSpawnType.NATURAL);
        helper.assertTrue(flying != null && flying.phaseForTests() == Phase.HOLD, "spawned at night the world's way it should hover, is "
                + (flying == null ? "none" : flying.about()));
        flying.discard();
        // by day: beside the trunk 1 to 3 over the ground, nowhere else
        clock.skipTo(12.0);
        for (int y = GROUND; y <= FEET + 4; y++) {
            boolean passes = RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(5, y, 4)));
            boolean want = y >= FEET + 1 && y <= FEET + 3;
            helper.assertTrue(passes == want, "by day beside the trunk at 5, " + y + ", 4 the world " + (passes ? "would" : "would not") + " spawn the moth");
            helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(9, y, 9))),
                    "by day the world would spawn the moth in the open at 9, " + y + ", 9");
        }
        int day = 0;
        for (int x = 1; x <= 15; x++) {
            for (int z = 1; z <= 15; z++) {
                for (int y = GROUND; y <= FEET + 6; y++) {
                    day += RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(x, y, z))) ? 1 : 0;
                }
            }
        }
        SavannaMod.LOGGER.info("[moth spawns] of {} spots round a field with one trunk the world would spawn the moth at {} at night, {} by day",
                tried, night, day);
        DeathsHeadHawkMothEntity resting = kind.spawn(level, helper.absolutePos(new BlockPos(5, FEET + 1, 4)), MobSpawnType.NATURAL);
        helper.assertTrue(resting != null && resting.onFaceForTests(), "spawned by day beside the trunk it should cling to the bark, is "
                + (resting == null ? "none" : resting.about()));
        Vec3 at = resting.perchForTests();
        helper.assertTrue(Math.abs(at.x - (helper.absolutePos(new BlockPos(5, 0, 0)).getX() + DeathsHeadHawkMothEntity.CLING)) < 0.01,
                "it should cling just off the trunk's face: " + at);
        resting.setPersistenceRequired();
        DeathsHeadHawkMothEntity c = kind.create(level);
        helper.assertTrue(c.removeWhenFarAway(65 * 65) && !c.removeWhenFarAway(63 * 63), "a moth should be gone past 64 blocks and kept within");
        c.discard();
        resting.discard();
        helper.succeed();
    }

    // --- its day and its night ------------------------------------------------------------------------------------------

    /**
     * At noon a moth put down beside a dead trunk clings head up to its bark and keeps still; at 19:36 (past every moth's
     * dusk) it takes off within a few seconds and flies off (nothing in its box, no jumps, no sudden stops; a dead trunk
     * has no sap to keep it there).
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aMothRestsOnBarkByDayAndFliesAtDusk(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 12.0);
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        trunk(helper, 8, 8, 6, true);
        DeathsHeadHawkMothEntity m = moth(helper, 9.5, FEET + 1, 8.5);
        m.setFoodsOnlyForTests(true);
        Vec3[] last = new Vec3[2];
        int[] stage = {0};
        Vec3 sat = m.perchForTests();
        helper.assertTrue(m.onFaceForTests() && sat != null, "put down beside the trunk it should cling to its bark, is " + m.about());
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            if (stage[0] == 0) {
                helper.assertTrue(m.phaseForTests() == Phase.PERCHED && m.position().distanceTo(sat) < 1.0E-3,
                        "by day it should keep still on its bark, is " + m.about());
                if (helper.getTick() >= 100) {
                    stage[0] = 1;
                    clock.skipTo(19.6);
                }
            } else if (stage[0] == 1 && m.phaseForTests() == Phase.FLY) {
                stage[0] = 2;
                helper.assertTrue(helper.getTick() < 200, "it should be off within a few seconds of its dusk, took " + (helper.getTick() - 100));
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(stage[0] == 2 && m.position().distanceTo(sat) > 2.0,
                "it should fly off its bark at dusk: stage " + stage[0] + ", " + m.about()));
    }

    /**
     * At 20:00 a moth sips at an open river lily full of nectar: it hovers with its tongue's tip at a flower (within 0.12
     * blocks of one of the plant's flowers) for its sip, takes a sip of nectar there, and goes on to a second flower.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aMothSipsNectarAtAnOpenRiverLily(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        BlockPos root = helper.absolutePos(new BlockPos(8, FEET, 8));
        command(level, root, "antcolonies bush river_lily full 1 north");
        BlockState lily = level.getBlockState(root);
        helper.assertTrue(lily.getBlock() instanceof RiverLilyBlock && lily.getValue(RiverLilyBlock.NECTAR) == RiverLilyBlock.FULL,
                "a river lily full of nectar: " + lily);
        List<Vec3> flowers = ((GrownLilyBlock) lily.getBlock()).flowers(lily).stream().map(v -> Vec3.atLowerCornerOf(root).add(v)).toList();
        DeathsHeadHawkMothEntity m = moth(helper, 3.5, FEET + 2, 3.5);
        m.setFoodsOnlyForTests(true);
        m.setFeedsLeftForTests(5);
        Vec3[] last = new Vec3[2];
        double[] nearest = {99};
        int[] sipTicks = {0};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            if (m.doing() == DeathsHeadHawkMothEntity.SIP) {
                sipTicks[0]++;
                Vec3 tip = tongue(m);
                double d = flowers.stream().mapToDouble(f -> f.distanceTo(tip)).min().orElse(99);
                nearest[0] = Math.min(nearest[0], d);
            }
        });
        helper.succeedWhen(() -> {
            int nectar = level.getBlockState(root).getValue(RiverLilyBlock.NECTAR);
            helper.assertTrue(m.sipsForTests() >= 2 && nectar <= RiverLilyBlock.FULL - 2, "two sips taken: " + m.sipsForTests()
                    + ", nectar left " + nectar + " (" + m.about() + ")");
            helper.assertTrue(nearest[0] < 0.12, "its tongue's tip came only " + String.format("%.2f", nearest[0]) + " blocks from a flower");
            m.rescanForTests();
            m.scanForTests();
            SavannaMod.LOGGER.info("[moth] sipped {} times, its tongue's tip {} blocks from a flower, {} ticks with its tongue out; its look round {} ms",
                    m.sipsForTests(), String.format("%.3f", nearest[0]), sipTicks[0], String.format("%.2f", m.scanNanosForTests() / 1.0E6));
        });
    }

    /** At 21:00 a moth feeds at a raisin bush's ripe fruit (with its tongue at an outer berry) and leaves every berry on it. */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aMothFeedsAtRipeFruitWithoutTakingIt(GameTestHelper helper) {
        TestClock.still(helper, 21.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        BlockPos root = helper.absolutePos(new BlockPos(8, FEET, 8));
        command(level, root, "antcolonies bush raisin ripe 1 north");
        BlockState bush = level.getBlockState(root);
        helper.assertTrue(bush.getBlock() instanceof RaisinBushBlock && bush.getValue(RaisinBushBlock.STAGE).fruiting(), "a ripe raisin bush: " + bush);
        int bites = bush.getValue(RaisinBushBlock.BITES);
        DeathsHeadHawkMothEntity m = moth(helper, 2.5, FEET + 2, 8.5);
        m.setFoodsOnlyForTests(true);
        m.setFeedsLeftForTests(5);
        Vec3[] last = new Vec3[2];
        boolean[] atFruit = {false};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            atFruit[0] |= m.doing() == DeathsHeadHawkMothEntity.SIP && m.feedingForTests() == Kind.FRUIT;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(atFruit[0] && m.fruitFeedsForTests() >= 1, "it should feed at the fruit: " + m.about());
            helper.assertTrue(level.getBlockState(root).getValue(RaisinBushBlock.BITES) == bites, "the fruit should stay on the bush");
        });
    }

    /**
     * At 22:00 a moth between a dead trunk (near it) and a living acacia's trunk (farther) feeds at the living one's sap,
     * its tongue on the bark, never at the dead one; nothing else is near to feed at.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aMothSipsSapAtALivingAcaciaNeverADeadOne(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        SmallCreatureTests.field(helper, 0, 0, 20, 12);
        BlockPos dead = trunk(helper, 4, 6, 5, true);
        BlockPos living = trunk(helper, 16, 6, 5, false);
        helper.assertTrue(!AcaciaTrunkBlock.weepsSap(helper.getLevel().getBlockState(dead)) && AcaciaTrunkBlock.weepsSap(helper.getLevel().getBlockState(living)),
                "only the living trunk weeps sap");
        DeathsHeadHawkMothEntity m = moth(helper, 6.5, FEET + 2, 6.5);
        m.setFoodsOnlyForTests(true);
        m.setFeedsLeftForTests(5);
        Vec3[] last = new Vec3[2];
        double[] off = {99};
        net.minecraft.world.phys.AABB bark = new net.minecraft.world.phys.AABB(living).expandTowards(0, 1, 0);
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            if (m.doing() == DeathsHeadHawkMothEntity.SIP) {
                helper.assertTrue(m.feedingForTests() == Kind.SAP && m.getX() > living.getX() - 2, "it should feed only at the living trunk: " + m.about());
                Vec3 tip = tongue(m);
                double dx = Math.max(0, Math.max(bark.minX - tip.x, tip.x - bark.maxX));
                double dy = Math.max(0, Math.max(bark.minY - tip.y, tip.y - bark.maxY));
                double dz = Math.max(0, Math.max(bark.minZ - tip.z, tip.z - bark.maxZ));
                off[0] = Math.min(off[0], Math.sqrt(dx * dx + dy * dy + dz * dz));
                helper.assertFalse(bark.deflate(0.02).contains(tip), "its tongue went into the bark: " + tip);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(m.sapFeedsForTests() >= 1, "it should feed at the living trunk's sap: " + m.about());
            helper.assertTrue(off[0] < 0.08, "its tongue should touch the bark (not go into it): " + String.format("%.3f", off[0]) + " off its face");
        });
    }

    /**
     * At 21:00 a moth senses a glowstone 10 blocks off, flies to it and circles it (within 2.4 blocks of it, its loops never
     * in a block), then, its time round it up, rests on the ground or a wall within 2.5 blocks of it.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aMothCirclesALightThenRestsByIt(GameTestHelper helper) {
        TestClock.still(helper, 21.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 20, 20);
        BlockPos light = helper.absolutePos(new BlockPos(14, FEET + 1, 14));
        level.setBlock(light, Blocks.GLOWSTONE.defaultBlockState(), 3);
        DeathsHeadHawkMothEntity m = moth(helper, 4.5, FEET + 2, 4.5);
        m.setFeedsLeftForTests(5);
        Vec3 c = Vec3.atCenterOf(light);
        Vec3[] last = new Vec3[2];
        int[] circling = {0}, stage = {0};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            if (m.whyForTests() == DeathsHeadHawkMothEntity.Why.CIRCLE && m.phaseForTests() == Phase.FLY) {
                circling[0]++;
                double d = Math.sqrt(Math.pow(m.getX() - c.x, 2) + Math.pow(m.getZ() - c.z, 2));
                helper.assertTrue(d <= 2.4, "circling it went " + String.format("%.2f", d) + " blocks from the light");
                if (circling[0] == 300 && stage[0] == 0) {
                    stage[0] = 1;
                    m.endCircleSoonForTests();
                }
            }
        });
        helper.succeedWhen(() -> {
            Vec3 at = m.perchForTests();
            helper.assertTrue(stage[0] == 1 && m.lightsCircledForTests() == 1 && m.phaseForTests() == Phase.PERCHED && at != null
                    && at.distanceTo(c) <= 2.5, "it should circle the light, then rest within 2.5 blocks of it: circled " + circling[0]
                    + " ticks, " + m.about());
            SavannaMod.LOGGER.info("[moth] circled the light {} ticks, rests {} blocks from it", circling[0], String.format("%.2f", at.distanceTo(c)));
        });
    }

    /**
     * At noon a player comes within a block of a moth on bark: it throws its wings up, squeaks once (shivering its wings),
     * folds them and flies off to another trunk's bark 11 blocks away.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aMothWarnsAPlayerThenFliesOff(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        SmallCreatureTests.field(helper, 0, 0, 20, 12);
        BlockPos near = trunk(helper, 4, 6, 5, false);
        BlockPos far = trunk(helper, 15, 6, 5, false);
        DeathsHeadHawkMothEntity m = moth(helper, 5.5, FEET + 1, 6.5);
        helper.assertTrue(m.onFaceForTests(), "it should cling to the near trunk: " + m.about());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 by = m.position().add(0.6, 0, 0);
        player.moveTo(by.x, helper.absolutePos(new BlockPos(0, FEET, 0)).getY(), by.z, 90, 0);
        boolean[] seen = new boolean[4];
        Vec3[] last = new Vec3[2];
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            byte d = m.doing();
            seen[0] |= d == DeathsHeadHawkMothEntity.SQUEAK_IN;
            seen[1] |= d == DeathsHeadHawkMothEntity.SQUEAK && seen[0];
            seen[2] |= d == DeathsHeadHawkMothEntity.SQUEAK_OUT && seen[1];
            seen[3] |= m.phaseForTests() == Phase.FLY && seen[2];
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0] && seen[1] && seen[2] && seen[3] && m.squeaksForTests() == 1, "its warning, then off: in "
                    + seen[0] + ", squeak " + seen[1] + ", out " + seen[2] + ", flew " + seen[3] + ", squeaks " + m.squeaksForTests());
            Vec3 at = m.perchForTests();
            helper.assertTrue(m.onFaceForTests() && at != null && Math.abs(at.x - far.getX()) < 1.5, "it should cling to the far trunk now: " + m.about());
            player.discard();
        });
    }

    /**
     * At 21:00 a moth goes into a calm hanging comb with honey: it lands on the bees on its side, crawls in among them,
     * stays a minute still, drinks a little honey and flies off; the hive stays calm the whole time.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aMothRaidsAHangingCombAndTheBeesLetItBe(GameTestHelper helper) {
        TestClock.still(helper, 21.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        Hive h = HoneyBeeTests.hanging(helper, 8, 8, HiveStage.STAGE_6, 40);
        h.honey = 5.0;
        double before = h.honey;
        DeathsHeadHawkMothEntity m = moth(helper, 3.5, FEET + 3, 3.5);
        m.setRaidForTests(false);
        m.setFeedsLeftForTests(5);
        Vec3[] last = new Vec3[2];
        boolean[] crawled = {false}, among = {false};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            helper.assertTrue(HiveDefence.mood(level, h.pos) == null, "the hive should stay calm with the moth in it");
            crawled[0] |= m.doing() == DeathsHeadHawkMothEntity.WALK && m.raidHiveForTests() != null;
            if (m.phaseForTests() == Phase.HIVE) {
                among[0] = true;
                helper.assertTrue(m.position().distanceTo(Vec3.atBottomCenterOf(h.pos)) < 1.0, "among the comb's bees: " + m.position());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(crawled[0] && among[0] && m.raidsForTests() == 1 && m.isAlive() && m.phaseForTests() != Phase.HIVE,
                    "it should crawl in, stay among the bees and come away: crawled " + crawled[0] + ", among " + among[0] + ", " + m.about());
            helper.assertTrue(h.honey < before - 0.005, "it should drink some honey: " + before + " then " + h.honey);
        });
    }

    /**
     * At 21:00 a moth goes into a hollow in a trunk and the bees kill it inside (the test sets this raid's fate): it lands
     * on the front of the hole's sill, crawls up onto it and is gone inside (not drawn); then its body falls out of the
     * hole to the ground and lies there longer than any small creature's body.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aMothStungToDeathInAHollowFallsOutAndLies(GameTestHelper helper) {
        TestClock.still(helper, 21.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        BlockPos foot = helper.absolutePos(new BlockPos(8, FEET, 8));
        for (int y = 0; y < 6; y++) {
            level.setBlockAndUpdate(foot.above(y), Blocks.ACACIA_LOG.defaultBlockState());
        }
        BlockPos upper = foot.above(3);
        helper.assertTrue(HiveBlocks.ACACIA_CAVITY_HIVE.get().put(level, upper, HiveStage.STAGE_6, Direction.SOUTH, HiveWall.FULL, false) == null,
                "a hollow in the trunk");
        Hive h = HoneyBeeTests.feed(helper, upper, 40);
        h.honey = 5.0;
        DeathsHeadHawkMothEntity m = moth(helper, 8.5, FEET + 3, 13.5);
        m.setRaidForTests(true);
        m.setFeedsLeftForTests(5);
        Vec3[] last = new Vec3[2];
        boolean[] hidden = {false};
        int[] diedAt = {-1};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            hidden[0] |= m.phaseForTests() == Phase.HIDDEN && m.isInvisible();
            if (diedAt[0] < 0 && !m.isAlive()) {
                diedAt[0] = (int) helper.getTick();
                helper.assertTrue(!m.isInvisible(), "its body should be seen");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hidden[0] && m.stungForTests() && diedAt[0] >= 0, "it should go in and be stung to death: hidden " + hidden[0]
                    + ", " + m.about());
            helper.assertTrue(helper.getTick() > diedAt[0] + 300 && !m.isRemoved(), "its body should still lie there 15 s on");
            helper.assertTrue(m.getY() - foot.getY() < 0.05 && m.position().distanceTo(Vec3.atBottomCenterOf(foot)) < 2.0,
                    "its body should lie on the ground under the hollow: " + m.position());
        });
    }

    // --- its day roost in a tree hole (the tree holes' plan, step 5) ---------------------------------------------------------

    /**
     * At 5:00 a moth hovering near a trunk with an empty tree hole flies to the hole, not the bark: it lands on the lip
     * under the opening, walks over the sill and in, and rests on the chamber's back wall, drawn dimmer there. A player
     * standing on the ground below the hole (its eyes 1.7 blocks from the mouth) leaves it be.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aMothRoostsInAFreeTreeHoleAtDawn(GameTestHelper helper) {
        TestClock.still(helper, 5.0);
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        BlockPos upper = holeTree(helper, 8, 10, 7, 4);
        DeathsHeadHawkMothEntity m = moth(helper, 4.5, FEET + 2, 3.5);
        m.setHoleReachForTests(24);
        Vec3[] last = new Vec3[2];
        boolean[] walked = {false};
        int[] stage = {0}, since = {0};
        ServerPlayer[] player = {null};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            helper.assertFalse(m.onFaceForTests() && m.holeForTests() == null, "it should go to the hole, not the bark: " + m.about());
            walked[0] |= m.doing() == DeathsHeadHawkMothEntity.WALK && upper.equals(m.holeForTests());
            if (stage[0] == 0 && inThe(m, upper)) {
                stage[0] = 1;
                since[0] = (int) helper.getTick();
                player[0] = helper.makeMockServerPlayerInLevel();
                Vec3 mouth = mouth(upper);
                player[0].moveTo(mouth.x, helper.absolutePos(new BlockPos(0, FEET, 0)).getY(), mouth.z - 0.8, 180, 0);
            } else if (stage[0] == 1) {
                helper.assertTrue(inThe(m, upper) && m.squeaksForTests() == 0, "a player below the hole should leave it be: " + m.about());
                if (helper.getTick() - since[0] >= 60) {
                    stage[0] = 2;
                    player[0].discard();
                }
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(stage[0] == 2 && walked[0], "it should walk into the hole and rest there: walked "
                + walked[0] + ", stage " + stage[0] + ", " + m.about()));
    }

    /**
     * BUGS 639: a free tree hole about 70 blocks off across a woodland (a wall of crowns 9 blocks high from side to side
     * of the arena), the moth at dawn under a low crown of its own and the hole under its tree's crown: it comes out to
     * open sky, flies over the treetops, comes down in the open beside the hole's tree and in under the crown to the hole.
     * (Its low way and the route search found no way there: it stayed on bark near where it was.) Never inside a leaf.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aMothFliesOverTheTreetopsToAFarTreeHole(GameTestHelper helper) {
        TestClock.still(helper, 5.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 64, 64);
        BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int wallTop = FEET + 8;
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(16, FEET, 0), new BlockPos(46, wallTop, 64))) {
            level.setBlock(helper.absolutePos(q), leaf, 2);              // the woodland: crowns from side to side
        }
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(0, FEET + 6, 0), new BlockPos(10, FEET + 6, 10))) {
            level.setBlock(helper.absolutePos(q), leaf, 2);              // its own tree's low crown over it
        }
        BlockPos upper = holeTree(helper, 58, 56, 8, 4);
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(53, FEET + 8, 51), new BlockPos(63, FEET + 9, 61))) {
            level.setBlock(helper.absolutePos(q), leaf, 2);              // the hole tree's crown over the hole
        }
        DeathsHeadHawkMothEntity m = moth(helper, 4.5, FEET + 2, 4.5);
        m.setHoleReachForTests(128);                   // (its reach for a hole in the world)
        Vec3[] last = new Vec3[2];
        double[] highest = {0};
        int top = helper.absolutePos(new BlockPos(0, wallTop, 0)).getY();
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            helper.assertFalse(m.onFaceForTests() && m.holeForTests() == null, "it should go to the far hole, not bark: " + m.about());
            helper.assertFalse(level.getBlockState(BlockPos.containing(m.position().add(0, 0.1, 0))).getBlock() == Blocks.OAK_LEAVES,
                    "the moth flew into the leaves: " + m.about());
            highest[0] = Math.max(highest[0], m.getY());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(inThe(m, upper), "it should fly to the far hole and roost in it: " + m.about());
            helper.assertTrue(highest[0] > top + 1, "it should have gone over the treetops: highest " + String.format("%.1f", highest[0])
                    + ", the woodland's top " + (top + 1));
        });
    }

    /**
     * At 5:00 a moth with no hole or bark near flies in under a new acacia's crown (a layer of its canopy leaves 4 blocks
     * over the ground, white thorns hanging under its near edge) and hangs belly up from a leaf's underside, never over the
     * thorns, never under the low bush of the same leaves nearer it (1 block over the ground), and stays there; saved and
     * loaded, it hangs there still. (The acacias' leaves are no Minecraft leaves block: the heightmap with no leaves stops on
     * them, the look round's other way; oak leaves are read in {@link #aMothTakesTheNearerOfBarkAndLeaves}.)
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aMothHangsUnderACrownsLeavesByDay(GameTestHelper helper) {
        TestClock.still(helper, 5.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 24, 24);
        BlockState leaf = AcaciaBlocks.UMBRELLA_THORN.leaves().get().defaultBlockState();
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(12, FEET + 4, 12), new BlockPos(18, FEET + 4, 18))) {
            level.setBlock(helper.absolutePos(q), leaf, 2);              // the crown
        }
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(12, FEET + 3, 12), new BlockPos(18, FEET + 3, 12))) {
            level.setBlock(helper.absolutePos(q), AcaciaBlocks.HANGING_THORNS.get().defaultBlockState(), 2);
        }
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(3, FEET, 3), new BlockPos(4, FEET + 1, 4))) {
            level.setBlock(helper.absolutePos(q), leaf, 2);              // a low bush beside it
        }
        DeathsHeadHawkMothEntity m = moth(helper, 6.5, FEET + 2, 6.5);
        int crownY = helper.absolutePos(new BlockPos(0, FEET + 4, 0)).getY();
        Vec3[] last = new Vec3[2];
        int[] hung = {0};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            BlockPos under = m.underLeafForTests();
            helper.assertFalse(m.phaseForTests() == Phase.PERCHED && under == null && m.tickCount > 5,
                    "it should hang under the crown, not rest anywhere else: " + m.about());
            if (under != null) {
                helper.assertTrue(level.getBlockState(under.below()).isAir(), "it hangs over the thorns at " + under.toShortString());
                helper.assertTrue(under.getY() == crownY && Math.abs(m.getY() - (crownY - DeathsHeadHawkMothEntity.CLING)) < 1.0E-6,
                        "it should hang with its feet on the crown's underside, is at " + m.position() + " under " + under.toShortString());
                hung[0]++;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hung[0] >= 200, "it should hang under the crown and stay: " + hung[0] + " ticks, " + m.about());
            CompoundTag tag = new CompoundTag();
            m.saveWithoutId(tag);
            DeathsHeadHawkMothEntity n = SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get().create(level);
            n.load(tag);
            helper.assertTrue(m.underLeafForTests().equals(n.underLeafForTests()), "loaded, it should hang under the same leaf: "
                    + n.underLeafForTests());
            helper.assertTrue(m.canopyForTests() == 49, "its look round should find the crown's 49 leaves (not the bush's 4): "
                    + m.canopyForTests());
            SavannaMod.LOGGER.info("[moth] hangs under the leaf at {} ({} crown leaves seen)", m.underLeafForTests().toShortString(),
                    m.canopyForTests());
        });
    }

    /**
     * At noon a player comes within a block of a moth on a trunk's bark under its crown (no other tree near): it warns,
     * then flies up and hangs under the crown's leaves, 6 or more blocks from the player (the same trunk's bark is too near
     * the danger).
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aMothDisturbedOnBarkFliesUpUnderItsCrown(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 24, 24);
        BlockState leaf = AcaciaBlocks.UMBRELLA_THORN.leaves().get().defaultBlockState();
        trunk(helper, 12, 12, 5, false);
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(4, FEET + 5, 4), new BlockPos(20, FEET + 5, 20))) {
            level.setBlock(helper.absolutePos(q), leaf, 2);              // its crown (the acacia's own leaves)
        }
        DeathsHeadHawkMothEntity m = moth(helper, 13.5, FEET + 1, 12.5);
        helper.assertTrue(m.onFaceForTests() && m.underLeafForTests() == null, "it should start on the trunk's bark: " + m.about());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 by = m.position().add(0.6, 0, 0);
        player.moveTo(by.x, helper.absolutePos(new BlockPos(0, FEET, 0)).getY(), by.z, 90, 0);
        Vec3 from = player.position();
        Vec3[] last = new Vec3[2];
        helper.onEachTick(() -> keepsToTheAir(helper, m, last));
        helper.succeedWhen(() -> {
            helper.assertTrue(m.squeaksForTests() == 1 && m.underLeafForTests() != null && m.position().distanceTo(from) >= 6.0,
                    "disturbed, it should squeak and fly up under its crown, 6 or more from the player: " + m.about());
            player.discard();
        });
    }

    /**
     * At 5:00 each of two moths takes the nearer roost: one beside a bare trunk clings to its bark with a crown 13 blocks
     * off, one under a crown's edge hangs under its leaves with the trunk 13 blocks off.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aMothTakesTheNearerOfBarkAndLeaves(GameTestHelper helper) {
        TestClock.still(helper, 5.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 32, 16);
        BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        trunk(helper, 4, 8, 5, false);
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(20, FEET + 4, 4), new BlockPos(28, FEET + 4, 12))) {
            level.setBlock(helper.absolutePos(q), leaf, 2);
        }
        DeathsHeadHawkMothEntity atBark = moth(helper, 6.5, FEET + 2, 6.5), atCrown = moth(helper, 19.5, FEET + 2, 8.5);
        Vec3[] lastA = new Vec3[2], lastB = new Vec3[2];
        helper.onEachTick(() -> {
            keepsToTheAir(helper, atBark, lastA);
            keepsToTheAir(helper, atCrown, lastB);
        });
        helper.succeedWhen(() -> {
            Vec3 a = atBark.perchForTests();
            helper.assertTrue(atBark.onFaceForTests() && atBark.underLeafForTests() == null && a != null && a.distanceTo(
                    Vec3.atCenterOf(helper.absolutePos(new BlockPos(4, FEET + 1, 8)))) < 3, "the first should cling to the trunk's bark: "
                    + atBark.about());
            helper.assertTrue(atCrown.underLeafForTests() != null, "the second should hang under the crown: " + atCrown.about());
        });
    }

    /**
     * By day the world puts a moth beside a lone trunk's bark 8 blocks from a free tree hole: it is set in the hole at
     * once, on its roost. A second put down there finds the hole taken and clings to the bark.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aDayMothTheWorldPutsNearAFreeHoleIsSetInIt(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        BlockPos upper = holeTree(helper, 8, 10, 7, 4);
        trunk(helper, 3, 3, 4, false);
        DeathsHeadHawkMothEntity m = spawned(helper, 4, FEET + 1, 3);
        helper.assertTrue(inThe(m, upper), "put down by day near a free hole it should be in it: " + m.about());
        DeathsHeadHawkMothEntity n = spawned(helper, 4, FEET + 1, 3);
        helper.assertTrue(n.onFaceForTests() && n.holeForTests() == null && !n.inHoleForTests(),
                "the hole is taken: the second should cling to the bark, is " + n.about());
        m.discard();
        n.discard();
        helper.succeed();
    }

    /**
     * At 5:00 two moths by a trunk with one empty hole and another with bees in its hollow: one roosts in the hole, the
     * other on bark (no free hole left), and neither goes into the hollow.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void twoMothsNeverShareAHoleAndNeitherGoesIntoAHollow(GameTestHelper helper) {
        TestClock.still(helper, 5.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 20, 16);
        BlockPos upper = holeTree(helper, 6, 10, 7, 4);
        BlockPos hive = holeTree(helper, 14, 10, 7, 4);
        helper.assertTrue(HiveBlocks.ACACIA_CAVITY_HIVE.get().put(level, hive, HiveStage.STAGE_6, Direction.NORTH, HiveWall.FULL, false) == null,
                "bees in the second trunk's hollow");
        helper.assertTrue(TreeHoles.get(level).at(hive) == null, "a hollow with bees is off the holes' list");
        DeathsHeadHawkMothEntity a = moth(helper, 9.5, FEET + 2, 3.5), b = moth(helper, 11.5, FEET + 2, 3.5);
        for (DeathsHeadHawkMothEntity m : List.of(a, b)) {
            m.setHoleReachForTests(24);
        }
        net.minecraft.world.phys.AABB hollow = new net.minecraft.world.phys.AABB(hive.below()).expandTowards(0, 1, 0);
        helper.onEachTick(() -> {
            for (DeathsHeadHawkMothEntity m : List.of(a, b)) {
                helper.assertFalse(hollow.contains(m.position()), "a moth went into the bees' hollow: " + m.about());
            }
            helper.assertFalse(a.inHoleForTests() && b.inHoleForTests(), "two moths in one hole");
        });
        helper.succeedWhen(() -> {
            DeathsHeadHawkMothEntity in = inThe(a, upper) ? a : b, out = in == a ? b : a;
            helper.assertTrue(inThe(in, upper), "one should rest in the hole: " + a.about() + "; " + b.about());
            helper.assertTrue(out.onFaceForTests() && out.holeForTests() == null && !out.inHoleForTests(),
                    "the other should rest on bark: " + out.about());
        });
    }

    /**
     * At noon a moth rests in a hole 3 blocks up. A player in front on the ground (its eyes 1.6 blocks from the mouth)
     * leaves it be; up on a block, looking in (0.9 blocks), it throws its wings up and squeaks where it sits, walks out
     * over the sill and flies off.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aMothInAHoleSqueaksAtAPlayerLookingInAndLeaves(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        BlockPos upper = holeTree(helper, 8, 10, 7, 3);
        DeathsHeadHawkMothEntity m = spawned(helper, 6, FEET + 1, 8);
        m.setHoleReachForTests(24);
        helper.assertTrue(inThe(m, upper), "it should be in the hole: " + m.about());
        Vec3 mouth = mouth(upper);
        int ground = helper.absolutePos(new BlockPos(0, FEET, 0)).getY();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.moveTo(mouth.x, ground, mouth.z - 0.8, 180, 0);
        boolean[] seen = new boolean[4];
        int[] stage = {0};
        Vec3[] last = new Vec3[2];
        helper.onEachTick(() -> {
            byte d = m.doing();
            if (stage[0] == 0) {
                helper.assertTrue(m.squeaksForTests() == 0 && inThe(m, upper), "a player on the ground should leave it be: " + m.about());
                if (helper.getTick() >= 40) {
                    stage[0] = 1;
                    BlockPos under = BlockPos.containing(player.getX(), ground, player.getZ());
                    level.setBlock(under, Blocks.STONE.defaultBlockState(), 2);
                    player.moveTo(mouth.x, ground + 1, mouth.z - 0.8, 180, 0);
                }
                return;
            }
            seen[0] |= d == DeathsHeadHawkMothEntity.SQUEAK && m.inHoleForTests();
            seen[1] |= d == DeathsHeadHawkMothEntity.WALK && seen[0];
            seen[2] |= m.phaseForTests() == Phase.FLY && seen[1];
            if (seen[2]) {
                keepsToTheAir(helper, m, last);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0] && seen[1] && seen[2] && m.squeaksForTests() == 1, "its warning in the hole, out over the sill, off: squeak "
                    + seen[0] + ", walked " + seen[1] + ", flew " + seen[2] + ", squeaks " + m.squeaksForTests());
            helper.assertTrue(!m.inHoleForTests() && m.holeForTests() == null && m.position().distanceTo(mouth) > 3.0,
                    "it should be away from the hole: " + m.about());
            player.discard();
        });
    }

    /**
     * At noon two moths rest in holes; one hole is broken (to air), the other filled with trunk: each squeaks and flies
     * off at once, its box clear of the blocks (never stuck in the trunk), and neither is in a hole after.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aMothFliesOffWhenItsHoleIsBrokenOrFilled(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 24, 16);
        BlockPos broken = holeTree(helper, 5, 10, 7, 4), filled = holeTree(helper, 17, 10, 7, 4);
        DeathsHeadHawkMothEntity a = spawned(helper, 3, FEET + 1, 8), b = spawned(helper, 15, FEET + 1, 8);
        helper.assertTrue(inThe(a, broken) && inThe(b, filled), "both should be in their holes: " + a.about() + "; " + b.about());
        a.setHoleReachForTests(0);
        b.setHoleReachForTests(0);
        boolean[] flew = {false, false};
        helper.onEachTick(() -> {
            if (helper.getTick() == 20) {
                TreeHoles.goes(level, broken);
                BlockState trunk = AcaciaBlocks.UMBRELLA_THORN.trunk().get().defaultBlockState();
                level.setBlock(filled, trunk, 3);
                level.setBlock(filled.below(), trunk, 3);
                return;
            }
            if (helper.getTick() > 20) {
                DeathsHeadHawkMothEntity[] both = {a, b};
                for (int i = 0; i < 2; i++) {
                    DeathsHeadHawkMothEntity m = both[i];
                    helper.assertTrue(HoverFlight.fits(level, m.getBoundingBox().deflate(0.01)), "the moth is stuck in a block: " + m.about());
                    flew[i] |= m.phaseForTests() == Phase.FLY;
                }
            }
        });
        helper.succeedWhen(() -> {
            for (DeathsHeadHawkMothEntity m : List.of(a, b)) {
                helper.assertTrue(m.squeaksForTests() == 1 && !m.inHoleForTests() && m.holeForTests() == null, "it should squeak and leave: " + m.about());
            }
            helper.assertTrue(flew[0] && flew[1] && a.position().distanceTo(mouth(broken)) > 2.0 && b.position().distanceTo(mouth(filled)) > 2.0,
                    "both should fly off: " + a.about() + "; " + b.about());
        });
    }

    /** A moth saved in its hole is back on its roost when loaded; saved in one broken since, it is loaded outside it, clear of the trunk. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aMothSavedInAHoleIsBackInItWhenLoaded(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        BlockPos upper = holeTree(helper, 8, 10, 7, 4);
        DeathsHeadHawkMothEntity m = spawned(helper, 6, FEET + 1, 8);
        helper.assertTrue(inThe(m, upper), "it should be in the hole: " + m.about());
        CompoundTag tag = m.saveWithoutId(new CompoundTag());
        tag.remove("UUID");
        m.discard();
        DeathsHeadHawkMothEntity back = SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get().create(level);
        back.load(tag);
        back.setHoleReachForTests(0);
        level.addFreshEntity(back);
        DeathsHeadHawkMothEntity[] outside = {null};
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(inThe(back, upper), "loaded, it should be back in its hole: " + back.about());
            CompoundTag again = back.saveWithoutId(new CompoundTag());
            again.remove("UUID");
            back.discard();
            TreeHoles.goes(level, upper);
            DeathsHeadHawkMothEntity o = SavannaEntities.DEATHS_HEAD_HAWK_MOTH.get().create(level);
            o.load(again);
            o.setHoleReachForTests(0);
            level.addFreshEntity(o);
            outside[0] = o;
        });
        helper.runAfterDelay(10, () -> {
            DeathsHeadHawkMothEntity o = outside[0];
            helper.assertTrue(o != null && !o.inHoleForTests() && o.holeForTests() == null && o.getZ() < upper.getZ()
                    && HoverFlight.fits(level, o.getBoundingBox().deflate(0.01)), "its hole gone, it should be loaded outside it: "
                    + (o == null ? "none" : o.about()));
            o.discard();
            helper.succeed();
        });
    }

    /**
     * At 21:00 a moth raids a hollow in a trunk and lives: it lands on the lip under the hole, walks over the sill and in
     * through the mouth, is gone inside a minute, then walks back out onto the sill head first and flies off, the hive
     * calm the whole time; outside the hollow it keeps to the hole's mouth.
     */
    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void aMothRaidsAHollowInAndOutThroughItsHole(GameTestHelper helper) {
        TestClock.still(helper, 21.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        BlockPos foot = helper.absolutePos(new BlockPos(8, FEET, 8));
        for (int y = 0; y < 6; y++) {
            level.setBlockAndUpdate(foot.above(y), Blocks.ACACIA_LOG.defaultBlockState());
        }
        BlockPos upper = foot.above(3);
        helper.assertTrue(HiveBlocks.ACACIA_CAVITY_HIVE.get().put(level, upper, HiveStage.STAGE_6, Direction.SOUTH, HiveWall.FULL, false) == null,
                "a hollow in the trunk");
        Hive h = HoneyBeeTests.feed(helper, upper, 40);
        h.honey = 5.0;
        double before = h.honey;
        Vec3 mouth = new Vec3(upper.getX() + 0.5, upper.getY() + 0.0625, upper.getZ() + 1.0);
        DeathsHeadHawkMothEntity m = moth(helper, 8.5, FEET + 3, 13.5);
        m.setRaidForTests(false);
        m.setFeedsLeftForTests(5);
        Vec3[] last = new Vec3[2];
        boolean[] seen = new boolean[4];
        helper.onEachTick(() -> {
            keepsToTheAir(helper, m, last);
            helper.assertTrue(HiveDefence.mood(level, h.pos) == null, "the hive should stay calm with the moth in it");
            boolean raiding = m.raidHiveForTests() != null;
            seen[0] |= m.doing() == DeathsHeadHawkMothEntity.WALK && raiding && !seen[1];
            seen[1] |= m.phaseForTests() == Phase.HIDDEN && m.isInvisible();
            seen[2] |= m.doing() == DeathsHeadHawkMothEntity.WALK && seen[1] && !m.isInvisible();
            seen[3] |= m.phaseForTests() == Phase.FLY && seen[2];
            if (m.phaseForTests() == Phase.CRAWL) {
                helper.assertTrue(m.position().distanceTo(mouth) < 0.7, "on its way in or out it should keep to the hole's mouth: " + m.position());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0] && seen[1] && seen[2] && seen[3] && m.raidsForTests() == 1 && m.isAlive(),
                    "in over the sill, gone in, back out, off: in " + seen[0] + ", hidden " + seen[1] + ", out " + seen[2] + ", flew " + seen[3]
                            + ", " + m.about());
            helper.assertTrue(h.honey < before - 0.005, "it should drink some honey: " + before + " then " + h.honey);
        });
    }

    /**
     * Its look round in a woodland (eight trees with crowns, seven lilies, three bushes within its reach, a lily and a bush
     * of them under a crown's edge, BUGS 641) finds them all and costs little: measured and logged (the plan's balance
     * note), at most 15 ms (a loose bound: it is done once in 20 s).
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theMothsLookRoundFindsItsFoodsCheaply(GameTestHelper helper) {
        TestClock.still(helper, 21.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 24, 24);
        int[][] trees = {{3, 3}, {3, 12}, {3, 21}, {12, 3}, {12, 21}, {21, 3}, {21, 12}, {21, 21}};
        for (int[] t : trees) {
            trunk(helper, t[0], t[1], 6, false);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setBlock(helper.absolutePos(new BlockPos(t[0] + dx, FEET + 6, t[1] + dz)),
                            AcaciaBlocks.UMBRELLA_THORN.leaves().get().defaultBlockState(), 2);
                }
            }
        }
        int[][] lilies = {{8, 8}, {8, 16}, {16, 8}, {16, 16}, {10, 12}, {14, 12}, {5, 5}};   // the last under a crown's corner
        for (int[] l : lilies) {
            command(level, helper.absolutePos(new BlockPos(l[0], FEET, l[1])), "antcolonies bush river_lily full 1 north");
        }
        command(level, helper.absolutePos(new BlockPos(12, FEET, 6)), "antcolonies bush raisin ripe 1 north");
        command(level, helper.absolutePos(new BlockPos(12, FEET, 18)), "antcolonies bush raisin ripe 2 east");
        command(level, helper.absolutePos(new BlockPos(19, FEET, 12)), "antcolonies bush raisin ripe 1 north");   // under a crown
        helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(19, FEET, 12))).getBlock()
                instanceof com.antcolonies.savanna.block.bush.RaisinBushBlock
                && level.getBlockState(helper.absolutePos(new BlockPos(19, FEET + 6, 12))).is(net.minecraft.tags.BlockTags.LEAVES),
                "a raisin bush should stand under the crown");
        DeathsHeadHawkMothEntity m = moth(helper, 12.5, FEET + 2, 12.5);
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 5; i++) {
            m.rescanForTests();
            m.scanForTests();
            best = Math.min(best, m.scanNanosForTests());
        }
        int[] found = m.scanFoundForTests();
        helper.assertTrue(found[0] == lilies.length && found[1] == 3 && found[2] >= trees.length * 3,
                "it should find 7 lilies, 3 bushes and 3 bark blocks a trunk: " + found[0] + ", " + found[1] + ", " + found[2]);
        SavannaMod.LOGGER.info("[moth] its look round: {} lilies, {} bushes, {} bark blocks in {} ms (best of 5)", found[0], found[1], found[2],
                String.format("%.2f", best / 1.0E6));
        helper.assertTrue(best < 15_000_000L, "its look round took " + best / 1.0E6 + " ms");
        m.discard();
        helper.succeed();
    }
}
