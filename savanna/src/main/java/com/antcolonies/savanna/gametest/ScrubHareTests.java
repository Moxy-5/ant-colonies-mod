package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ScrubHareEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaMobCategories;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The scrub hare (2026-11-28, {@code docs/plans/scrub-hare-game.md}): spawning by itself (the spawning check list, with the
 * world's own checks), lying up by day in cover and sitting tight till the last moment, sitting up to watch and bolting
 * out in the open at night (its run's pace measured), foraging at night (its hop's pace measured), and bolting when hit.
 * Each test lays its own flat grass field (stone at relative y 0, grass at y 1; a hare stands at y 2), with sky access,
 * and keeps its own still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class ScrubHareTests {
    /** The ground's top block (relative y), and where a hare's feet stand. */
    static final int GROUND = 1, FEET = 2;

    /** A flat field from x0, z0 to x1, z1 (relative): stone under grass, open air over it. */
    private static void field(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        ServerLevel level = helper.getLevel();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
    }

    /** A tuft of tall grass standing at x, z (relative), on the field. */
    private static void tallGrass(GameTestHelper helper, int x, int z) {
        ServerLevel level = helper.getLevel();
        level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)),
                Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), 2);
        level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 1, z)),
                Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2);
    }

    /** A grown hare standing at x, z (relative), as the world spawns one (its own goals on). */
    private static ScrubHareEntity hare(GameTestHelper helper, int x, int z) {
        ServerLevel level = helper.getLevel();
        ScrubHareEntity h = SavannaEntities.SCRUB_HARE.get().create(level);
        BlockPos at = helper.absolutePos(new BlockPos(x, FEET, z));
        h.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 90.0F, 0.0F);
        h.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.SPAWN_EGG, null);
        h.life().setUp(false, level.getRandom());
        h.life().apply();
        h.setPersistenceRequired();                         // (a stand-in player another test left in the world must not despawn it)
        level.addFreshEntity(h);
        return h;
    }

    /** A test player standing at x, z (relative), not crouching or sprinting (the game's test player plays in creative). */
    private static ServerPlayer walker(GameTestHelper helper, double x, double z) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, FEET, 0));
        p.moveTo(at.getX() + x, at.getY(), at.getZ() + z, 0.0F, 0.0F);
        return p;
    }

    /** Takes a test player out of the world (a player left behind changes later tests' spawning). */
    private static void gone(GameTestHelper helper, ServerPlayer p) {
        helper.getLevel().getServer().getPlayerList().remove(p);
    }

    private static double flat(ScrubHareEntity h, ServerPlayer p) {
        return Math.hypot(h.getX() - p.getX(), h.getZ() - p.getZ());
    }

    /**
     * The spawning check list (CLAUDE.md): the hare has its own group (cap 8, no other kind in its spawn lists), is in every
     * savanna biome's list alone in its groups of one; the world's own checks pass it on grass, coarse dirt and a grass
     * tuft open to the sky at the ground's top only, never in or over water, on mud or stone, or under a roof. The share of
     * a column's heights it passes at is logged (the spawner draws one height per try).
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void scrubHaresSpawnByThemselvesOnOpenGrass(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var type = SavannaEntities.SCRUB_HARE.get();
        // 1. its group and its spawn lists
        helper.assertTrue(type.getCategory() == SavannaMobCategories.scrubHare() && type.getCategory().getMaxInstancesPerChunk() == 8,
                "the hare is in group " + type.getCategory().getName() + " (cap " + type.getCategory().getMaxInstancesPerChunk() + "), not its own of 8");
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        int[] savannas = {0};
        biomes.holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(SavannaMobCategories.scrubHare()).unwrap();
            helper.assertTrue(list.stream().allMatch(d -> d.type == type), b.key().location() + " spawns another kind in the hares' group");
            if (b.is(BiomeTags.IS_SAVANNA)) {
                savannas[0]++;
                helper.assertTrue(list.stream().anyMatch(d -> d.type == type && d.minCount == 1 && d.maxCount == 1),
                        b.key().location() + " has no scrub hares (alone) in its spawn list");
            }
        });
        helper.assertTrue(savannas[0] > 0, "no savanna biome found");
        // 2. a field of grounds: grass, coarse dirt, a tuft, water, mud, stone, a roofed spot
        field(helper, 0, 0, 20, 20);
        level.setBlock(helper.absolutePos(new BlockPos(8, GROUND, 12)), Blocks.COARSE_DIRT.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(6, FEET, 12)), Blocks.SHORT_GRASS.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(12, GROUND, 4)), Blocks.WATER.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(14, GROUND, 4)), Blocks.MUD.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(16, GROUND, 4)), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(4, FEET + 3, 16)), Blocks.STONE.defaultBlockState(), 2);
        int[][] yes = {{4, 4}, {8, 12}, {6, 12}};
        int[][] no = {{12, 4}, {14, 4}, {16, 4}, {4, 16}};
        for (int[] c : yes) {
            for (int y = GROUND - 1; y <= FEET + 3; y++) {
                boolean passes = RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(c[0], y, c[1])));
                helper.assertTrue(passes == (y == FEET), "at " + c[0] + ", " + y + ", " + c[1] + " the world " + (passes ? "would" : "would not")
                        + " spawn a hare (" + level.getBlockState(helper.absolutePos(new BlockPos(c[0], GROUND, c[1]))) + " under it)");
            }
        }
        for (int[] c : no) {
            for (int y = GROUND - 1; y <= FEET + 2; y++) {
                helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(c[0], y, c[1]))),
                        "the world would spawn a hare at " + c[0] + ", " + y + ", " + c[1] + " over "
                                + level.getBlockState(helper.absolutePos(new BlockPos(c[0], GROUND, c[1]))));
            }
        }
        int spots = 0, tried = 0;
        for (int x = 0; x <= 20; x++) {
            for (int z = 0; z <= 20; z++) {
                for (int y = GROUND - 1; y <= FEET + 3; y++) {
                    tried++;
                    if (RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(x, y, z)))) {
                        spots++;
                    }
                }
            }
        }
        SavannaMod.LOGGER.info("[hare spawns] the world would spawn a hare at {} of {} spots over the field (one height in {} of a column's), weight 10, alone in its group",
                spots, tried, FEET + 4 - GROUND + 1);
        // 3. the world's own spawn gives it a home where it came
        ScrubHareEntity h = type.create(level);
        BlockPos at = helper.absolutePos(new BlockPos(4, FEET, 4));
        h.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        h.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.NATURAL, null);
        helper.assertTrue(at.equals(h.homeForTests()), "a spawned hare's home is " + h.homeForTests() + ", not where it came " + at);
        helper.assertTrue(h.removeWhenFarAway(130 * 130) && !h.removeWhenFarAway(90 * 90), "a hare is not kept near a player and removed far off");
        h.discard();
        helper.succeed();
    }

    /**
     * Lying up by day (10:00): it goes to the nearest tall cover (a tuft of tall grass 6 blocks off) and lies there; a
     * player walking up presses it flat between 10 and 4 blocks off, and it sits tight till about 3, then bursts out and
     * runs, at least 12 blocks off within 5 s.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aHareLiesUpInCoverByDayAndBoltsOnlyAtTheLastMoment(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 64, 64);
        tallGrass(helper, 30, 32);
        ScrubHareEntity h = hare(helper, 24, 32);
        BlockPos form = helper.absolutePos(new BlockPos(30, FEET, 32));
        ServerPlayer[] p = {null};
        double[] flatAt = {-1}, boltAt = {-1};
        int[] lyingFrom = {-1}, boltTick = {-1};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (lyingFrom[0] < 0 && h.doing() == ScrubHareEntity.REST) {
                lyingFrom[0] = (int) t;
                helper.assertTrue(form.equals(h.formForTests()) && Math.hypot(h.getX() - form.getX() - 0.5, h.getZ() - form.getZ() - 0.5) < 0.3,
                        "the hare lies up at " + h.blockPosition() + ", not in the tall grass at " + form + ": " + h.about());
            }
            if (lyingFrom[0] >= 0 && p[0] == null && t == lyingFrom[0] + 40) {
                p[0] = walker(helper, 30.5 + 14.0, 32.5);    // 14 blocks off, walking up at 2 blocks a second
            }
            if (p[0] != null && boltAt[0] < 0) {
                p[0].moveTo(p[0].getX() - 0.1, p[0].getY(), p[0].getZ(), 90.0F, 0.0F);
                double d = flat(h, p[0]);
                if (flatAt[0] < 0 && h.doing() == ScrubHareEntity.FLAT) {
                    flatAt[0] = d;
                }
                if (h.bolting()) {
                    boltAt[0] = d;
                    boltTick[0] = (int) t;
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(lyingFrom[0] >= 0, "the hare never lay up: " + h.about());
            helper.assertTrue(boltAt[0] >= 0, "the hare never bolted: " + h.about());
            helper.assertTrue(flatAt[0] <= 10.3 && flatAt[0] > 4.0, "it pressed flat " + flatAt[0] + " blocks off, not 4 to 10");
            helper.assertTrue(boltAt[0] <= 3.3 && boltAt[0] >= 2.0, "it burst out " + boltAt[0] + " blocks off, not at about 3");
            helper.assertTrue(helper.getTick() <= boltTick[0] + 100, "the hare ran too slowly: " + flat(h, p[0]) + " blocks off after 5 s");
            helper.assertTrue(flat(h, p[0]) >= 12.0, "the hare is only " + flat(h, p[0]) + " blocks off");
            SavannaMod.LOGGER.info("[hare] lying up: flat at {} blocks, out at {}, {} blocks off {} ticks later", flatAt[0], boltAt[0],
                    flat(h, p[0]), helper.getTick() - boltTick[0]);
            gone(helper, p[0]);
        });
    }

    /**
     * Out at night (22:00): a player walking up is watched first (it sits up, not moving, by 12 blocks) and run from at
     * about 6; its run is between 5.5 and 8 blocks a second at its fastest (a sprinting player runs 5.6), and it stops
     * 18 or more blocks off, sitting up to look back.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aHareOutAtNightWatchesThenBoltsFasterThanAPlayerRuns(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        field(helper, 0, 0, 64, 64);
        ScrubHareEntity h = hare(helper, 40, 32);
        ServerPlayer[] p = {null};
        double[] waryAt = {-1}, boltAt = {-1}, fastest = {0};
        boolean[] stillWatching = {true};
        int[] boltTick = {-1}, stopTick = {-1}, waryTick = {-1};
        java.util.ArrayDeque<double[]> trail = new java.util.ArrayDeque<>();
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 40) {
                p[0] = walker(helper, 40.5 + 18.0, 32.5);
            }
            if (p[0] == null) {
                return;
            }
            double d = flat(h, p[0]);
            if (boltAt[0] < 0) {
                p[0].moveTo(p[0].getX() - 0.1, p[0].getY(), p[0].getZ(), 90.0F, 0.0F);
                if (waryAt[0] < 0 && h.waryForTests() == p[0]) {
                    waryAt[0] = d;
                    waryTick[0] = (int) t;
                }
                // (its goals take up to a few ticks to answer, and its gait is drawn 3 ticks past its last move)
                if (waryTick[0] >= 0 && t > waryTick[0] + 6 && (h.doing() != ScrubHareEntity.CALM || h.walking())) {
                    stillWatching[0] = false;
                }
                if (h.bolting()) {
                    boltAt[0] = d;
                    boltTick[0] = (int) t;
                }
                return;
            }
            trail.addLast(new double[] {h.getX(), h.getZ()});
            if (trail.size() > 11) {
                trail.removeFirst();
                double[] a = trail.peekFirst(), b = trail.peekLast();
                fastest[0] = Math.max(fastest[0], Math.hypot(b[0] - a[0], b[1] - a[1]) * 2.0);   // blocks a second over 10 ticks
            }
            if (stopTick[0] < 0 && !h.bolting() && t > boltTick[0] + 10) {
                stopTick[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(stopTick[0] >= 0 && helper.getTick() >= stopTick[0] + 20, "the hare has not stopped running yet: " + h.about());
            helper.assertTrue(waryAt[0] >= 0 && waryAt[0] <= 12.3 && waryAt[0] > 6.5, "it noticed the player " + waryAt[0] + " blocks off, not 6.5 to 12");
            helper.assertTrue(stillWatching[0], "it did not sit up still to watch before it ran");
            helper.assertTrue(boltAt[0] <= 6.3 && boltAt[0] >= 4.5, "it ran when the player was " + boltAt[0] + " blocks off, not about 6");
            helper.assertTrue(fastest[0] >= 5.5 && fastest[0] <= 8.0, "its run peaked at " + fastest[0] + " blocks a second, not 5.5 to 8");
            helper.assertTrue(flat(h, p[0]) >= 18.0, "it stopped only " + flat(h, p[0]) + " blocks off the player");
            helper.assertTrue(h.doing() == ScrubHareEntity.CALM && !h.walking(), "after the run it is not sitting up to look back: " + h.about());
            SavannaMod.LOGGER.info("[hare] at night: watched at {}, ran at {}, fastest {} b/s, stopped {} blocks off after {} ticks",
                    waryAt[0], boltAt[0], fastest[0], flat(h, p[0]), stopTick[0] - boltTick[0]);
            gone(helper, p[0]);
        });
    }

    /**
     * Foraging at night (22:00), three hares with nothing about for a minute and a half: each grazes, and between grazes
     * they hop on at about 1.6 blocks a second (1 to 2.4 at their fastest over a second), never running, and keep within
     * their home range.
     */
    @GameTest(template = "arena", timeoutTicks = 1900, skyAccess = true)
    public static void haresGrazeAndHopAboutAtNight(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        field(helper, 0, 0, 64, 64);
        ScrubHareEntity[] hares = {hare(helper, 16, 32), hare(helper, 32, 32), hare(helper, 48, 32)};
        boolean[] grazed = new boolean[3];
        double[] fastest = new double[3];
        double[] farthest = new double[3];
        double[][] start = new double[3][];
        @SuppressWarnings("unchecked")
        java.util.ArrayDeque<double[]>[] trails = new java.util.ArrayDeque[3];
        for (int i = 0; i < 3; i++) {
            trails[i] = new java.util.ArrayDeque<>();
            start[i] = new double[] {hares[i].getX(), hares[i].getZ()};
        }
        helper.onEachTick(() -> {
            for (int i = 0; i < 3; i++) {
                ScrubHareEntity h = hares[i];
                grazed[i] |= h.doing() == ScrubHareEntity.GRAZE;
                farthest[i] = Math.max(farthest[i], Math.hypot(h.getX() - start[i][0], h.getZ() - start[i][1]));
                trails[i].addLast(new double[] {h.getX(), h.getZ()});
                if (trails[i].size() > 21) {
                    trails[i].removeFirst();
                    double[] a = trails[i].peekFirst(), b = trails[i].peekLast();
                    fastest[i] = Math.max(fastest[i], Math.hypot(b[0] - a[0], b[1] - a[1]));   // blocks a second, over 20 ticks
                }
            }
        });
        helper.runAtTickTime(1800, () -> {
            int hopped = 0;
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(grazed[i], "hare " + i + " never grazed: " + hares[i].about());
                helper.assertTrue(fastest[i] <= 2.4, "hare " + i + " moved at " + fastest[i] + " blocks a second with nothing about");
                helper.assertTrue(farthest[i] <= 34.0, "hare " + i + " wandered " + farthest[i] + " blocks from where it started");
                if (fastest[i] >= 1.0) {
                    hopped++;
                }
            }
            helper.assertTrue(hopped >= 2, "only " + hopped + " of 3 hares hopped on at a forager's pace (fastest "
                    + java.util.Arrays.toString(fastest) + ")");
            SavannaMod.LOGGER.info("[hare] foraging: fastest {} b/s, farthest {} blocks", java.util.Arrays.toString(fastest),
                    java.util.Arrays.toString(farthest));
            helper.succeed();
        });
    }

    /** Hit while lying up in its form, a hare bolts at once and is 8 or more blocks off within 3 s. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aHareHitInItsFormBolts(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 64, 64);
        tallGrass(helper, 32, 32);
        ScrubHareEntity h = hare(helper, 32, 32);
        double[] from = {0, 0};
        int[] hitAt = {-1};
        helper.onEachTick(() -> {
            if (hitAt[0] < 0 && h.doing() == ScrubHareEntity.REST && h.doingForTests() > 40) {
                hitAt[0] = (int) helper.getTick();
                from[0] = h.getX();
                from[1] = h.getZ();
                h.hurt(helper.getLevel().damageSources().generic(), 1.0F);
                helper.assertTrue(h.bolting(), "a hare hit in its form did not bolt: " + h.about());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hitAt[0] >= 0, "the hare never lay up: " + h.about());
            helper.assertTrue(helper.getTick() <= hitAt[0] + 60, "the hare is not off quickly: " + h.about());
            helper.assertTrue(Math.hypot(h.getX() - from[0], h.getZ() - from[1]) >= 8.0, "the hare is only "
                    + Math.hypot(h.getX() - from[0], h.getZ() - from[1]) + " blocks from its form");
        });
    }
}
