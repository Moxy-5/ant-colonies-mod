package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.DragonflyEntity;
import com.antcolonies.savanna.animal.DragonflyEntity.Phase;
import com.antcolonies.savanna.animal.DragonflyEntity.Why;
import com.antcolonies.savanna.animal.FlyCloudEntity;
import com.antcolonies.savanna.animal.HoverFlight;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaMobCategories;
import com.antcolonies.savanna.worldgen.RiverBankFeature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The dragonfly (2026-12-09, {@code docs/plans/prey-batch-2-game.md} step 3): its own spawn group by still water; by day it
 * flies beats over its water and perches on plants by it, its tail to the sun at midday; at night it roosts still; it
 * darts from a player; two males at one pond settle in a chase, the one chased off to other water; a female with ripe eggs
 * dips her tail into the water; a hungry one takes a fly from a cloud. Each test lays its own field
 * ({@link SmallCreatureTests#field}: stone at relative y 0, grass at y 1) with ponds of still water one block deep at y 1
 * (their surface at 1 and 8 ninths) and plants on the banks, with sky access, and keeps its own clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DragonflyTests {
    static final int GROUND = 1, FEET = 2;

    /** Still water one block deep over the field, from x0, z0 to x1, z1 (relative). */
    static void pond(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.WATER.defaultBlockState(), 2);
            }
        }
    }

    /** Plants on the banks round a pond (two blocks wide): short grass, a tall grass now and then, a poppy. */
    static void banks(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        ServerLevel level = helper.getLevel();
        for (int x = x0 - 2; x <= x1 + 2; x++) {
            for (int z = z0 - 2; z <= z1 + 2; z++) {
                if (x >= x0 && x <= x1 && z >= z0 && z <= z1) {
                    continue;
                }
                int roll = Math.floorMod(x * 7 + z * 13, 9);
                BlockPos p = helper.absolutePos(new BlockPos(x, FEET, z));
                if (roll == 0) {
                    level.setBlock(p, Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), 2);
                    level.setBlock(p.above(), Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2);
                } else if (roll == 1) {
                    level.setBlock(p, Blocks.POPPY.defaultBlockState(), 2);
                } else if (roll < 6) {
                    level.setBlock(p, Blocks.SHORT_GRASS.defaultBlockState(), 2);
                }
            }
        }
    }

    /** A grown one of this sex and own size put down at x, y, z (relative; on the ground it perches there, in the air it hovers). */
    static DragonflyEntity dragonfly(GameTestHelper helper, double x, double y, double z, Sex sex, float size) {
        ServerLevel level = helper.getLevel();
        DragonflyEntity d = SavannaEntities.DRAGONFLY.get().create(level);
        Vec3 abs = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(x, y, z);
        d.moveTo(abs.x, abs.y, abs.z, -90.0F, 0.0F);
        d.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(abs)), MobSpawnType.SPAWN_EGG, null);
        d.life().setUp(false, sex, level.getRandom());
        d.life().setOwnSize(size);
        d.life().apply();
        d.setHungryForTests(false);
        d.setPersistenceRequired();
        level.addFreshEntity(d);
        return d;
    }

    /**
     * The dragonflies the world's own way puts down at a spot (relative): the one spawned, then its mate when it came as a
     * couple (the dragonflies new to the world since, so never one of another test's); empty when none was made.
     */
    static List<DragonflyEntity> spawnNaturally(GameTestHelper helper, BlockPos at) {
        ServerLevel level = helper.getLevel();
        Set<UUID> before = new HashSet<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof DragonflyEntity) {
                before.add(e.getUUID());
            }
        }
        List<DragonflyEntity> made = new ArrayList<>();
        DragonflyEntity d = SavannaEntities.DRAGONFLY.get().spawn(level, helper.absolutePos(at), MobSpawnType.NATURAL);
        if (d == null) {
            return made;
        }
        made.add(d);
        for (Entity e : level.getAllEntities()) {
            if (e instanceof DragonflyEntity o && o != d && !before.contains(o.getUUID())) {
                made.add(o);
            }
        }
        return made;
    }

    /** The water's surface (absolute y) of a test's ponds. */
    static double surface(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(0, GROUND, 0)).getY() + DragonflyEntity.SURFACE;
    }

    /**
     * The checks every flying test keeps each tick: nothing solid or wet in its box (but a dip), no jump past its dart, no
     * sudden stop (its speed never drops by more than 0.2 blocks a tick: a dart that ended at once stopped dead from 0.43,
     * its film, 2026-12-09). {@code last} holds its last place and its last tick's move.
     */
    static void keepsToTheAir(GameTestHelper helper, DragonflyEntity d, Vec3[] last) {
        if (!d.isAlive()) {
            return;
        }
        Vec3 now = d.position();
        if (last[0] != null) {
            double moved = now.distanceTo(last[0]);
            helper.assertTrue(moved <= DragonflyEntity.DART_SPEED + 0.02, "the dragonfly jumped " + String.format("%.2f", moved)
                    + " blocks in a tick (" + d.about() + ")");
            if (last[1] != null) {
                helper.assertTrue(last[1].x - moved <= 0.2, "the dragonfly stopped short: " + String.format("%.2f", last[1].x)
                        + " blocks a tick, then " + String.format("%.2f", moved) + " (" + d.about() + ")");
            }
            last[1] = new Vec3(moved, 0, 0);
        }
        last[0] = now;
        if (d.phaseForTests() != Phase.DIP) {
            helper.assertTrue(HoverFlight.fits(helper.getLevel(), d.getBoundingBox().deflate(0.01)),
                    "the dragonfly's box is in a block or the water at " + now + " (" + d.about() + ")");
        }
    }

    // --- in the world -------------------------------------------------------------------------------------------------

    /**
     * The spawning check list (CLAUDE.md): the dragonflies' own group (a solo hunter met now and then, the user 2026-12-09:
     * cap 1, friendly, tried every 20 seconds, gone past 64 like the insects) with no other kind in it, one at a spot,
     * every savanna water biome listing it at weight 10 one at a time; the
     * world's own checks pass it in a pond's water and the free block over it, and on the bank within 2 blocks of the
     * water, never 5 blocks from water, in the ground or up in the air; spawned the world's way it is set down on a perch
     * by the water. The share of a column's heights it passes at round a pond is logged.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void dragonfliesSpawnByThemselvesByStillWater(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var group = SavannaMobCategories.dragonfly();
        var kind = SavannaEntities.DRAGONFLY.get();
        helper.assertTrue(group.getMaxInstancesPerChunk() == 1 && group.getDespawnDistance() == 64 && group.isFriendly()
                && group.isPersistent(), "the dragonflies' group should be cap 1, friendly, tried every 20 seconds and gone past 64, is "
                + group.getName() + " cap " + group.getMaxInstancesPerChunk() + " gone past " + group.getDespawnDistance()
                + (group.isPersistent() ? "" : ", tried every tick"));
        DragonflyEntity one = kind.create(level);
        helper.assertTrue(one.getMaxSpawnClusterSize() == 1, "the spawner should put dragonflies down one at a spot, puts up to "
                + one.getMaxSpawnClusterSize());
        one.discard();
        helper.assertTrue(kind.getCategory() == group, "the dragonfly is in group " + kind.getCategory().getName());
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        int[] waters = {0};
        biomes.holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(group).unwrap();
            helper.assertTrue(list.stream().allMatch(d -> d.type == kind), b.key().location() + " spawns another kind in the dragonflies' group");
            if (b.is(RiverBankFeature.WATERS)) {
                waters[0]++;
                helper.assertTrue(list.stream().anyMatch(d -> d.type == kind && d.getWeight().asInt() == 10 && d.minCount == 1 && d.maxCount == 1),
                        b.key().location() + " does not list the dragonfly at weight 10 one at a time");
            }
        });
        helper.assertTrue(waters[0] > 0, "no savanna water biome found");
        SmallCreatureTests.field(helper, 0, 0, 20, 20);
        pond(helper, 8, 8, 12, 12);
        banks(helper, 8, 8, 12, 12);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // in the pond (its water and the free block over it), on the bank 1 and 2 blocks off the water
        int[][] water = {{10, 10}, {8, 12}};
        for (int[] c : water) {
            for (int y = GROUND - 1; y <= FEET + 3; y++) {
                boolean passes = RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(c[0], y, c[1])));
                helper.assertTrue(passes == (y == GROUND || y == FEET), "in the pond at " + c[0] + ", " + y + ", " + c[1] + " the world "
                        + (passes ? "would" : "would not") + " spawn the dragonfly");
            }
        }
        int[][] bank = {{7, 10}, {10, 6}};
        for (int[] c : bank) {
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, helper.absolutePos(p.set(c[0], 0, c[1])).getX(),
                    helper.absolutePos(p.set(c[0], 0, c[1])).getZ()) - helper.absolutePos(BlockPos.ZERO).getY();
            for (int y = GROUND - 1; y <= FEET + 3; y++) {
                boolean passes = RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(c[0], y, c[1])));
                helper.assertTrue(passes == (y == top), "on the bank at " + c[0] + ", " + y + ", " + c[1] + " the world "
                        + (passes ? "would" : "would not") + " spawn the dragonfly (the column's top at " + top + ")");
            }
        }
        int[][] no = {{3, 10}, {10, 3}, {17, 17}};       // 5 blocks and more from the water
        for (int[] c : no) {
            for (int y = GROUND - 1; y <= FEET + 3; y++) {
                helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(c[0], y, c[1]))),
                        "the world would spawn the dragonfly at " + c[0] + ", " + y + ", " + c[1] + ", away from water");
            }
        }
        int spots = 0, tried = 0;
        for (int x = 4; x <= 16; x++) {
            for (int z = 4; z <= 16; z++) {
                for (int y = GROUND - 1; y <= FEET + 3; y++) {
                    tried++;
                    spots += RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(x, y, z))) ? 1 : 0;
                }
            }
        }
        SavannaMod.LOGGER.info("[dragonfly spawns] the world would spawn the dragonfly at {} of {} spots round a 5 by 5 pond (one height in {} of a column's)",
                spots, tried, FEET + 3 - GROUND + 2);
        List<DragonflyEntity> made = spawnNaturally(helper, new BlockPos(10, FEET, 10));
        helper.assertTrue(!made.isEmpty(), "the world's way made no dragonfly");
        DragonflyEntity d = made.get(0);
        made.forEach(DragonflyEntity::setPersistenceRequired);
        Vec3 perch = d.perchForTests();
        helper.assertTrue(d.phaseForTests() == Phase.PERCHED && perch != null, "spawned the world's way it should sit on a perch, is " + d.about());
        BlockPos h = d.home();
        helper.assertTrue(level.getFluidState(h).isSource() && Math.abs(h.getX() + 0.5 - perch.x) + Math.abs(h.getZ() + 0.5 - perch.z) <= 2 * DragonflyEntity.STRETCH,
                "its home should be the pond's water and its perch in its stretch: home " + h + ", perch " + perch);
        DragonflyEntity c = kind.create(level);
        helper.assertTrue(c.removeWhenFarAway(65 * 65) && !c.removeWhenFarAway(63 * 63), "a dragonfly should be gone past 64 blocks and kept within");
        c.discard();
        made.forEach(DragonflyEntity::discard);
        helper.succeed();
    }

    /**
     * One in two the world spawns comes as a couple (the user, 2026-12-09): a male and a female, both grown, on one
     * stretch of water (the same home), each set down on its own perch by the water. 60 spawns at a pond: the couples
     * between 18 and 42 (a fair coin lands outside that about once in 500 runs); never more than two at once.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void halfTheDragonfliesSpawnAsACouple(GameTestHelper helper) {
        SmallCreatureTests.field(helper, 0, 0, 20, 20);
        pond(helper, 8, 8, 12, 12);
        banks(helper, 8, 8, 12, 12);
        int couples = 0, spawns = 60;
        for (int i = 0; i < spawns; i++) {
            List<DragonflyEntity> made = spawnNaturally(helper, new BlockPos(10, FEET, 10));
            try {
                helper.assertTrue(made.size() == 1 || made.size() == 2, "the world's way made " + made.size() + " dragonflies at once");
                if (made.size() == 2) {
                    couples++;
                    DragonflyEntity a = made.get(0), b = made.get(1);
                    helper.assertTrue(a.male() != b.male(), "a couple should be a male and a female: " + a.about() + " / " + b.about());
                    helper.assertTrue(!a.isBaby() && !b.isBaby() && b.getHealth() == b.getMaxHealth(), "a couple should be grown and well: " + b.about());
                    helper.assertTrue(a.home().equals(b.home()), "a couple should share one stretch of water: homes " + a.home() + " and " + b.home());
                    Vec3 pa = a.perchForTests(), pb = b.perchForTests();
                    helper.assertTrue(a.phaseForTests() == Phase.PERCHED && b.phaseForTests() == Phase.PERCHED && pa != null && pb != null
                            && pa.distanceTo(pb) >= 0.8, "a couple should each sit on its own perch: " + a.about() + " / " + b.about());
                }
            } finally {
                made.forEach(DragonflyEntity::discard);
            }
        }
        SavannaMod.LOGGER.info("[dragonfly couples] {} of {} spawns came as a couple", couples, spawns);
        helper.assertTrue(couples >= 18 && couples <= 42, "about half the spawns should come as a couple, " + couples + " of " + spawns + " did");
        helper.succeed();
    }

    // --- its day ------------------------------------------------------------------------------------------------------

    /**
     * At 10:00 a male put down over a 9 by 9 pond perches on a plant or the bank by it, then flies beats over the water
     * (gliding, hovering at each end 0.7 to 1.5 blocks over the surface), never more than its stretch from home, never
     * with a block or the water in its box, never faster than its dart; then perches again.
     */
    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void dragonflyFliesBeatsOverItsWaterAndPerchesByIt(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 24, 24);
        pond(helper, 8, 8, 16, 16);
        banks(helper, 8, 8, 16, 16);
        DragonflyEntity d = dragonfly(helper, 12.5, FEET + 1.5, 12.5, Sex.MALE, 1.0F);
        double surface = surface(helper);
        Vec3[] last = new Vec3[2];
        int[] glide = {0}, perches = {0}, holdsOverWater = {0};
        boolean[] flown = {false};
        Phase[] was = {d.phaseForTests()};
        double[] lowHigh = {99, -99}, farthest = {0};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, d, last);
            Phase ph = d.phaseForTests();
            BlockPos h = d.home();
            farthest[0] = Math.max(farthest[0], Math.sqrt(Math.pow(d.getX() - h.getX() - 0.5, 2) + Math.pow(d.getZ() - h.getZ() - 0.5, 2)));
            helper.assertTrue(farthest[0] <= DragonflyEntity.STRETCH + 3, "it went " + String.format("%.1f", farthest[0]) + " blocks from home");
            if (ph == Phase.FLY && d.whyForTests() == Why.BEAT && d.doing() == DragonflyEntity.GLIDE) {
                glide[0]++;
                flown[0] = true;
            }
            if (ph == Phase.HOLD && was[0] == Phase.FLY && d.whyForTests() == Why.BEAT
                    && level.getFluidState(BlockPos.containing(d.getX(), surface - 0.5, d.getZ())).isSource()) {
                double over = d.getY() - surface;
                lowHigh[0] = Math.min(lowHigh[0], over);
                lowHigh[1] = Math.max(lowHigh[1], over);
                holdsOverWater[0]++;
            }
            if (ph == Phase.PERCHED && was[0] != Phase.PERCHED) {
                perches[0]++;
                Vec3 at = d.perchForTests();
                BlockPos in = BlockPos.containing(at.x, at.y - 0.01, at.z);
                var s = level.getBlockState(in);
                boolean plant = s.getCollisionShape(level, in).isEmpty() && !s.isAir();
                boolean ground = s.isFaceSturdy(level, in, net.minecraft.core.Direction.UP) && Math.abs(at.y - Math.round(at.y)) < 1.0E-3;
                helper.assertTrue(plant || ground, "it perched on " + s + " at " + at);
            }
            was[0] = ph;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(flown[0] && glide[0] >= 30 && holdsOverWater[0] >= 3 && perches[0] >= 2 && d.phaseForTests() == Phase.PERCHED,
                    "beats " + glide[0] + " ticks gliding, " + holdsOverWater[0] + " hovering over water, " + perches[0] + " perches; now " + d.about());
            helper.assertTrue(lowHigh[0] >= 0.65 && lowHigh[1] <= 1.55, "its beats' ends were " + String.format("%.2f to %.2f", lowHigh[0], lowHigh[1])
                    + " blocks over the water");
            SavannaMod.LOGGER.info("[dragonfly] {} ticks gliding beats, hovering {} to {} over the water, {} perches, at most {} blocks from home",
                    glide[0], String.format("%.2f", lowHigh[0]), String.format("%.2f", lowHigh[1]), perches[0], String.format("%.1f", farthest[0]));
        });
    }

    /** At 12:00 a perched one points its tail at the sun (in, then held); at 9:30 it lowers it. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void dragonflyPointsItsTailAtTheSunAtMidday(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 12.0);
        SmallCreatureTests.field(helper, 0, 0, 12, 12);
        pond(helper, 6, 4, 10, 8);
        DragonflyEntity d = dragonfly(helper, 4.5, FEET, 6.5, Sex.FEMALE, 1.0F);
        int[] stage = {0};
        helper.onEachTick(() -> {
            byte doing = d.doing();
            if (stage[0] == 0 && doing == DragonflyEntity.OBELISK_IN) {
                stage[0] = 1;
            } else if (stage[0] == 1 && doing == DragonflyEntity.OBELISK) {
                stage[0] = 2;
                clock.skipTo(9.5);
            } else if (stage[0] == 2 && doing == DragonflyEntity.OBELISK_OUT) {
                stage[0] = 3;
            }
            helper.assertTrue(d.phaseForTests() == Phase.PERCHED, "it should stay on its perch, is " + d.about());
        });
        helper.succeedWhen(() -> helper.assertTrue(stage[0] == 3, "its tail to the sun reached stage " + stage[0] + " of 3 (" + d.about() + ")"));
    }

    /** At 19:00 one in the air over its pond flies to a perch, lands, and keeps still there. */
    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true)
    public static void dragonflyRoostsStillAtNight(GameTestHelper helper) {
        TestClock.still(helper, 19.0);
        SmallCreatureTests.field(helper, 0, 0, 20, 20);
        pond(helper, 6, 6, 14, 14);
        banks(helper, 6, 6, 14, 14);
        DragonflyEntity d = dragonfly(helper, 10.5, FEET + 1.5, 10.5, Sex.MALE, 1.0F);
        Vec3[] last = new Vec3[2], sat = {null};
        int[] still = {0};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, d, last);
            if (d.phaseForTests() == Phase.PERCHED) {
                if (sat[0] != null && d.position().distanceTo(sat[0]) > 1.0E-4) {
                    helper.fail("it moved on its perch at night: " + d.about());
                }
                sat[0] = d.position();
                still[0]++;
            } else {
                helper.assertTrue(sat[0] == null, "it left its perch at night: " + d.about());
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(still[0] >= 400, "perched still " + still[0] + " ticks of 400 (" + d.about() + ")"));
    }

    /** At 10:00 a player comes within 2 blocks of a perched one: it takes off and darts away, at least 5.5 blocks off. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void dragonflyDartsFromAPlayer(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        SmallCreatureTests.field(helper, 0, 0, 24, 24);
        pond(helper, 10, 4, 20, 20);
        DragonflyEntity d = dragonfly(helper, 8.5, FEET, 12.5, Sex.MALE, 1.0F);
        ServerPlayer player = SmallCreatureTests.player(helper, 6.5, 12.5);
        Vec3[] last = new Vec3[2];
        boolean[] darted = {false};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, d, last);
            if (d.doing() == DragonflyEntity.DART && d.whyForTests() == Why.AWAY) {
                darted[0] = true;
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(darted[0] && d.distanceTo(player) >= 5.5,
                "it should dart off from the player: darted " + darted[0] + ", " + String.format("%.1f", d.distanceTo(player)) + " blocks off (" + d.about() + ")"));
    }

    /**
     * Two males put down at one end of a pond 2 blocks apart, the bigger holds it: he darts at the smaller, who is sent
     * off to the other pond 14 blocks on and makes his home there; they settle in a chase or two, their homes over 10
     * blocks apart.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void malesSeeRivalsOffTheirWater(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        SmallCreatureTests.field(helper, 0, 0, 39, 20);
        pond(helper, 4, 6, 12, 14);
        pond(helper, 26, 6, 34, 14);
        banks(helper, 4, 6, 12, 14);
        banks(helper, 26, 6, 34, 14);
        DragonflyEntity big = dragonfly(helper, 7.5, FEET + 1.3, 10.5, Sex.MALE, 1.06F);
        DragonflyEntity small = dragonfly(helper, 9.5, FEET + 1.3, 10.5, Sex.MALE, 0.94F);
        Vec3[] lastBig = new Vec3[2], lastSmall = new Vec3[2];
        helper.onEachTick(() -> {
            keepsToTheAir(helper, big, lastBig);
            keepsToTheAir(helper, small, lastSmall);
        });
        helper.runAtTickTime(1100, () -> {
            double apart = Math.sqrt(big.home().distSqr(small.home()));
            int chases = big.chasesForTests() + small.chasesForTests();
            SavannaMod.LOGGER.info("[dragonfly] the bigger male chased {} times, the smaller {}; the smaller was sent off {} times; homes {} blocks apart",
                    big.chasesForTests(), small.chasesForTests(), small.sentOffForTests(), String.format("%.1f", apart));
            helper.assertTrue(big.chasesForTests() >= 1 && small.sentOffForTests() >= 1, "the bigger should chase the smaller off: "
                    + big.about() + " / " + small.about());
            helper.assertTrue(apart > 10 && chases <= 4, "they should settle apart in a chase or two: homes " + String.format("%.1f", apart)
                    + " apart after " + chases + " chases");
            helper.succeed();
        });
    }

    /**
     * At 10:00 a female with ripe eggs (3 flies) put down over her pond flies down to the water and dips her tail at 5
     * spots, her feet at the water's surface and open water 0.44 blocks round her each time (her film, 2026-12-09: dipping
     * at the edge put her wing tips into the bank), then goes back up, her eggs laid.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void femaleDipsHerTailIntoTheWaterToLay(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        SmallCreatureTests.field(helper, 0, 0, 20, 20);
        pond(helper, 4, 4, 16, 16);
        DragonflyEntity d = dragonfly(helper, 10.5, FEET + 1.5, 10.5, Sex.FEMALE, 1.0F);
        d.setFliesForTests(3);
        double surface = surface(helper);
        Vec3[] last = new Vec3[2];
        int[] dipping = {0};
        boolean[] up = {false};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, d, last);
            if (d.doing() == DragonflyEntity.TAIL_DIP) {
                dipping[0]++;
                helper.assertTrue(Math.abs(d.getY() - surface) < 0.03, "dipping, her feet should be at the surface " + String.format("%.3f", surface)
                        + ", are at " + String.format("%.3f", d.getY()));
                for (int i = -1; i < 8; i++) {           // open water all round her (her wings and legs over no bank)
                    double a = i * Math.PI / 4, r = i < 0 ? 0.0 : 0.44;
                    BlockPos under = BlockPos.containing(d.getX() + Math.cos(a) * r, surface - 0.5, d.getZ() + Math.sin(a) * r);
                    helper.assertTrue(level.getFluidState(under).isSource() && level.getBlockState(under.above()).isAir(),
                            "she dipped with the bank under her wings or legs at " + d.position() + " (" + under + ")");
                }
            }
            if (d.dipsForTests() == 1 && d.getY() > surface + 0.5) {
                up[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(up[0] && d.fliesForTests() == 0 && dipping[0] >= 2 * 30,
                    "she should lay and go up: dipped " + dipping[0] + " ticks, laid " + d.dipsForTests() + ", flies " + d.fliesForTests() + " (" + d.about() + ")");
            SavannaMod.LOGGER.info("[dragonfly] she dipped her tail {} ticks and went up", dipping[0]);
        });
    }

    /** At 10:00 a hungry one over its pond darts into a fly cloud 6 blocks off and takes a fly from it. */
    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void hungryDragonflyTakesAFlyFromACloud(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        SmallCreatureTests.field(helper, 0, 0, 20, 20);
        pond(helper, 4, 4, 16, 16);
        DragonflyEntity d = dragonfly(helper, 7.5, FEET + 1.2, 10.5, Sex.MALE, 1.0F);
        d.setHungryForTests(true);
        Vec3 at = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(13.5, FEET + 1.6, 10.5);
        FlyCloudEntity cloud = RiverLifeTests.cloudAt(helper, at);
        Vec3[] last = new Vec3[2];
        boolean[] darted = {false};
        helper.onEachTick(() -> {
            keepsToTheAir(helper, d, last);
            if (d.doing() == DragonflyEntity.DART && d.whyForTests() == Why.HAWK) {
                darted[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(darted[0] && cloud.flies() == 3 && !d.hungry(), "it should dart in and take one of the cloud's 4 flies: darted "
                    + darted[0] + ", the cloud has " + cloud.flies() + " (" + d.about() + ")");
            cloud.discard();
        });
    }
}
