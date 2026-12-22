package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ArmoredGroundCricketEntity;
import com.antcolonies.savanna.animal.KingBaboonSpiderEntity;
import com.antcolonies.savanna.animal.PicassoShieldBugEntity;
import com.antcolonies.savanna.animal.PreyInsect;
import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.animal.SunBeetleEntity;
import com.antcolonies.savanna.block.bush.BushHides;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.registry.RaisinBushBlocks;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The King Baboon spider and the three prey insects (2026-12-03, {@code docs/plans/tarantula-and-prey-game.md}, step 1):
 * each walks at its clips' own paces, goes up and down a block on Neon's step moves, and answers what comes near as its
 * kind does (the spider rears, rasps and bites; the cricket hunkers and nips when touched; the shield bug flattens with a
 * stink and runs when kept near; the sun beetle flies to a flower and lands there, and flies off from a player). Each test
 * lays its own flat grass field (stone at relative y 0, grass at y 1; they stand at y 2), with sky access, and keeps its
 * own still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SmallCreatureTests {
    /** The ground's top block (relative y), and where their feet stand. */
    static final int GROUND = 1, FEET = 2;

    /** A flat field from x0, z0 to x1, z1 (relative): stone under grass, open air over it. */
    static void field(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        ServerLevel level = helper.getLevel();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
    }

    /** A grown one of this kind, a female of its usual size 1, standing at x, z (relative) facing along x (its goals on). */
    static <T extends SmallCreature> T creature(GameTestHelper helper, EntityType<T> type, double x, double y, double z) {
        ServerLevel level = helper.getLevel();
        T c = type.create(level);
        BlockPos at = helper.absolutePos(BlockPos.containing(x, y, z));
        Vec3 abs = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(x, y, z);
        c.moveTo(abs.x, abs.y, abs.z, -90.0F, 0.0F);
        c.yBodyRot = -90.0F;
        c.yHeadRot = -90.0F;
        c.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.SPAWN_EGG, null);
        c.life().setUp(false, Sex.FEMALE, level.getRandom());
        c.life().setOwnSize(1.0F);
        c.life().apply();
        c.setHome(at);
        c.setPersistenceRequired();
        level.addFreshEntity(c);
        return c;
    }

    /** A test player in survival (the game's own plays in creative) standing at x, z (relative), not crouching. */
    static ServerPlayer player(GameTestHelper helper, double x, double z) {
        ServerPlayer p = MatabeleDefenceTests.survivalPlayer(helper);
        place(helper, p, x, z);
        return p;
    }

    private static void place(GameTestHelper helper, ServerPlayer p, double x, double z) {
        BlockPos o = helper.absolutePos(new BlockPos(0, FEET, 0));
        p.moveTo(o.getX() + x, o.getY(), o.getZ() + z, 90.0F, 0.0F);
    }

    /** Takes a test player out of the world (a player left behind changes later tests). */
    static void gone(GameTestHelper helper, ServerPlayer p) {
        helper.getLevel().getServer().getPlayerList().remove(p);
    }

    static Vec3 rel(GameTestHelper helper, Vec3 at) {
        return at.subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
    }

    // --- in the world (docs/plans/spiders-in-the-world.md, step 1) ------------------------------------------------------

    /**
     * The spawning check list (CLAUDE.md): the four insects share their own group (cap 40, friendly, spawned every tick,
     * gone past 64 blocks) with no other kind in its spawn lists, and every savanna biome lists all four (crickets 50 in
     * ones to threes, shield bugs 30 in twos to fours, sun beetles 20 in ones and twos, locusts 25 in twos to fours from
     * 2026-12-08); the world's own checks pass each
     * inside a plant it hides in (short grass, a fern, a dead bush, a dry tuft, a flower, tall grass's lower half), at the
     * plant's height only, never on bare grass, in a berry bush or over water. The share of a column's heights each passes
     * at is logged (the spawner draws one height per try). One is gone past 64 blocks and kept within, and kept while
     * named or led.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void savannaInsectsSpawnByThemselvesInTheGrass(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var group = SavannaMobCategories.savannaInsect();
        List<EntityType<? extends PreyInsect>> kinds = List.of(SavannaEntities.ARMORED_GROUND_CRICKET.get(),
                SavannaEntities.PICASSO_SHIELD_BUG.get(), SavannaEntities.SUN_BEETLE.get(), SavannaEntities.SAVANNA_LOCUST.get());
        int[][] listed = {{50, 1, 3}, {30, 2, 4}, {20, 1, 2}, {25, 2, 4}};   // weight, fewest, most (the locust 2026-12-08)
        // 1. their group and its spawn lists
        helper.assertTrue(group.getMaxInstancesPerChunk() == 40 && group.getDespawnDistance() == 64 && group.isFriendly()
                && !group.isPersistent(), "the insects' group should be cap 40, friendly, spawned every tick and gone past 64, is "
                + group.getName() + " cap " + group.getMaxInstancesPerChunk() + " gone past " + group.getDespawnDistance());
        for (var k : kinds) {
            helper.assertTrue(k.getCategory() == group, k.toShortString() + " is in group " + k.getCategory().getName() + ", not the insects'");
        }
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        int[] savannas = {0};
        biomes.holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(group).unwrap();
            helper.assertTrue(list.stream().allMatch(d -> kinds.contains(d.type)), b.key().location() + " spawns another kind in the insects' group");
            if (b.is(BiomeTags.IS_SAVANNA)) {
                savannas[0]++;
                for (int i = 0; i < kinds.size(); i++) {
                    var kind = kinds.get(i);
                    int[] want = listed[i];
                    helper.assertTrue(list.stream().anyMatch(d -> d.type == kind && d.getWeight().asInt() == want[0]
                            && d.minCount == want[1] && d.maxCount == want[2]),
                            b.key().location() + " does not list " + kind.toShortString() + " at weight " + want[0] + " in " + want[1] + " to " + want[2]);
                }
            }
        });
        helper.assertTrue(savannas[0] > 0, "no savanna biome found");
        // 2. a field of grounds: plants they hide in, and bare grass, a berry bush, a tuft over water
        field(helper, 0, 0, 20, 20);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        java.util.function.BiConsumer<int[], net.minecraft.world.level.block.state.BlockState> put =
                (c, state) -> level.setBlock(helper.absolutePos(new BlockPos(c[0], FEET, c[1])), state, 2);
        int[][] yes = {{4, 4}, {6, 4}, {8, 4}, {10, 4}, {12, 4}, {14, 4}};
        put.accept(yes[0], Blocks.SHORT_GRASS.defaultBlockState());
        put.accept(yes[1], Blocks.FERN.defaultBlockState());
        put.accept(yes[2], Blocks.DEAD_BUSH.defaultBlockState());
        put.accept(yes[3], SavannaBlocks.DRY_GRASS.get().defaultBlockState());
        put.accept(yes[4], Blocks.POPPY.defaultBlockState());
        put.accept(yes[5], Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
        level.setBlock(helper.absolutePos(new BlockPos(14, FEET + 1, 4)),
                Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2);
        int[][] no = {{4, 10}, {6, 10}, {8, 10}};
        put.accept(no[1], Blocks.SWEET_BERRY_BUSH.defaultBlockState());
        level.setBlock(helper.absolutePos(new BlockPos(8, GROUND, 10)), Blocks.WATER.defaultBlockState(), 2);
        put.accept(no[2], Blocks.SHORT_GRASS.defaultBlockState());
        for (var kind : kinds) {
            for (int[] c : yes) {
                for (int y = GROUND - 1; y <= FEET + 3; y++) {
                    boolean passes = RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(c[0], y, c[1])));
                    helper.assertTrue(passes == (y == FEET), "at " + c[0] + ", " + y + ", " + c[1] + " the world " + (passes ? "would" : "would not")
                            + " spawn " + kind.toShortString() + " (" + level.getBlockState(helper.absolutePos(new BlockPos(c[0], FEET, c[1]))) + ")");
                }
            }
            for (int[] c : no) {
                for (int y = GROUND - 1; y <= FEET + 2; y++) {
                    helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, kind, helper.absolutePos(p.set(c[0], y, c[1]))),
                            "the world would spawn " + kind.toShortString() + " at " + c[0] + ", " + y + ", " + c[1] + " in "
                                    + level.getBlockState(helper.absolutePos(new BlockPos(c[0], FEET, c[1]))) + " over "
                                    + level.getBlockState(helper.absolutePos(new BlockPos(c[0], GROUND, c[1]))));
                }
            }
        }
        // (the share of the field's draws each passes at: a field of short grass, as most of a savanna is)
        for (int x = 0; x <= 20; x++) {
            for (int z = 12; z <= 20; z++) {
                put.accept(new int[] {x, z}, Blocks.SHORT_GRASS.defaultBlockState());
            }
        }
        for (int i = 0; i < kinds.size(); i++) {
            int spots = 0, tried = 0;
            for (int x = 0; x <= 20; x++) {
                for (int z = 12; z <= 20; z++) {
                    for (int y = GROUND - 1; y <= FEET + 3; y++) {
                        tried++;
                        spots += RiverLifeTests.worldWouldSpawn(level, kinds.get(i), helper.absolutePos(p.set(x, y, z))) ? 1 : 0;
                    }
                }
            }
            SavannaMod.LOGGER.info("[insect spawns] the world would spawn {} at {} of {} spots over a grass field (one height in {} of a column's), weight {} in {} to {}",
                    kinds.get(i).toShortString(), spots, tried, FEET + 3 - GROUND + 2, listed[i][0], listed[i][1], listed[i][2]);
        }
        // 3. kept near a player, gone far off; kept while named or led
        PreyInsect c = kinds.get(0).create(level);
        helper.assertTrue(c.removeWhenFarAway(65 * 65) && !c.removeWhenFarAway(63 * 63), "an insect should be gone past 64 blocks and kept within");
        c.led = true;
        helper.assertFalse(c.removeWhenFarAway(100 * 100), "a led insect (a test's, the film camera's) should be kept");
        c.led = false;
        c.setCustomName(net.minecraft.network.chat.Component.literal("Hopper"));
        helper.assertFalse(c.removeWhenFarAway(100 * 100), "a named insect should be kept");
        c.discard();
        helper.succeed();
    }

    /**
     * What a full group of insects costs the server (run only when named: {@code ANTCOLONIES_TESTS==stressFortyInsects}):
     * 40 on a 40-block field of grass, as the group's cap puts round a player (20 crickets, 12 shield bugs, 8 sun beetles),
     * each one's own tick timed (NeoForge's tick events round it: its mind, legs, body and the life kit's tick), 600 ticks
     * at 22:00 (the crickets out grazing, the others still in cover) and 600 at 12:00 (the shield bugs and beetles out,
     * the crickets hiding), after 100 ticks each to settle. Logged; it fails only past 5 ms a tick in all (a tenth of a
     * tick: something gravely wrong). The field is far denser than the world's (one insect to 40 square blocks, the world's
     * about one to 300), so it is the dear end.
     */
    @GameTest(template = "arena", timeoutTicks = 1700, skyAccess = true)
    public static void stressFortyInsects(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock clock = TestClock.still(helper, 22.0);
        field(helper, 0, 0, 39, 39);
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(40L);
        for (int x = 0; x <= 39; x++) {
            for (int z = 0; z <= 39; z++) {
                int roll = random.nextInt(20);
                var plant = roll == 0 ? Blocks.POPPY.defaultBlockState() : roll == 1 ? Blocks.FERN.defaultBlockState()
                        : roll < 4 ? Blocks.AIR.defaultBlockState() : Blocks.SHORT_GRASS.defaultBlockState();
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), plant, 2);
            }
        }
        java.util.Set<net.minecraft.world.entity.Entity> ours = new java.util.HashSet<>();
        int[] counts = {16, 10, 6, 8};                                  // (the locust's 8 from 2026-12-08)
        List<EntityType<? extends PreyInsect>> kinds = List.of(SavannaEntities.ARMORED_GROUND_CRICKET.get(),
                SavannaEntities.PICASSO_SHIELD_BUG.get(), SavannaEntities.SUN_BEETLE.get(), SavannaEntities.SAVANNA_LOCUST.get());
        for (int k = 0; k < kinds.size(); k++) {
            for (int i = 0; i < counts[k]; i++) {
                ours.add(creature(helper, kinds.get(k), 2.5 + random.nextInt(35), FEET, 2.5 + random.nextInt(35)));
            }
        }
        long[] began = {0L}, spent = {0L, 0L};
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Pre> pre = e -> {
            if (ours.contains(e.getEntity())) {
                began[0] = System.nanoTime();
            }
        };
        int[] phase = {-1};
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Post> post = e -> {
            if (began[0] != 0L && ours.contains(e.getEntity())) {
                if (phase[0] >= 0) {
                    spent[phase[0]] += System.nanoTime() - began[0];
                }
                began[0] = 0L;
            }
        };
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Pre.class, pre);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Post.class, post);
        int[] tick = {0};
        final int settle = 100, measure = 600;
        helper.onEachTick(() -> {
            tick[0]++;
            int t = tick[0];
            phase[0] = t > settle && t <= settle + measure ? 0 : t > 2 * settle + measure && t <= 2 * (settle + measure) ? 1 : -1;
            if (t == settle + measure) {
                clock.skipTo(12.0);
            }
            if (t == 2 * (settle + measure) + 1) {
                bus.unregister(pre);
                bus.unregister(post);
                long alive = ours.stream().filter(net.minecraft.world.entity.Entity::isAlive).count();
                double night = spent[0] / 1.0e6 / measure, day = spent[1] / 1.0e6 / measure;
                SavannaMod.LOGGER.info("[insect cost] 40 insects ({} alive at the end) cost {} ms a tick at 22:00 and {} ms a tick at 12:00 ({} and {} ms each)",
                        alive, String.format("%.3f", night), String.format("%.3f", day), String.format("%.4f", night / 40.0), String.format("%.4f", day / 40.0));
                helper.assertTrue(night < 5.0 && day < 5.0, "40 insects should cost well under 5 ms a tick, cost " + night + " at night and " + day + " by day");
                ours.forEach(net.minecraft.world.entity.Entity::discard);
                helper.succeed();
            }
        });
    }

    // --- paces --------------------------------------------------------------------------------------------------------

    /**
     * All four, led along a lane each at their walk and at their fast walk: each keeps its clip's own pace (its body
     * plan's speed at its drawn scale) within a fifth, timed over 4 blocks once on its way.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void smallCreaturesWalkAtTheirClipsPaces(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 20, 26);
        List<EntityType<? extends SmallCreature>> kinds = List.of(SavannaEntities.KING_BABOON_SPIDER.get(),
                SavannaEntities.ARMORED_GROUND_CRICKET.get(), SavannaEntities.PICASSO_SHIELD_BUG.get(), SavannaEntities.SUN_BEETLE.get());
        String[] gaits = {"walk", "walk_fast"};
        List<SmallCreature> all = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<double[]> times = new ArrayList<>();   // {pace, tick at x 4, tick at x 8}
        int lane = 0;
        for (EntityType<? extends SmallCreature> kind : kinds) {
            for (String gait : gaits) {
                double z = 1.5 + lane * 3;
                SmallCreature c = creature(helper, kind, 2.5, FEET, z);
                c.led = true;
                all.add(c);
                names.add(c.model() + " " + gait);
                times.add(new double[] {c.pace(gait), -1, -1});
                lane++;
            }
        }
        helper.onEachTick(() -> {
            for (int i = 0; i < all.size(); i++) {
                SmallCreature c = all.get(i);
                double[] t = times.get(i);
                if (c.getNavigation().isDone() && t[2] < 0) {
                    BlockPos to = helper.absolutePos(BlockPos.containing(16.5, FEET, 1.5 + i * 3));
                    c.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, c.speedFor(t[0]));
                }
                double x = rel(helper, c.position()).x;
                if (t[1] < 0 && x >= 6.0) {
                    t[1] = helper.getTick();
                }
                if (t[2] < 0 && x >= 10.0) {
                    t[2] = helper.getTick();
                }
            }
        });
        helper.succeedWhen(() -> {
            StringBuilder log = new StringBuilder();
            for (int i = 0; i < all.size(); i++) {
                double[] t = times.get(i);
                helper.assertTrue(t[2] >= 0, names.get(i) + " has not walked 8 blocks yet: " + all.get(i).about());
                double bps = 4.0 / ((t[2] - t[1]) / 20.0);
                helper.assertTrue(bps >= t[0] * 0.8 && bps <= t[0] * 1.2,
                        names.get(i) + " walked " + String.format("%.3f", bps) + " blocks a second, not its clip's " + String.format("%.3f", t[0]));
                log.append(String.format("%s %.3f (clip %.3f); ", names.get(i), bps, t[0]));
            }
            SavannaMod.LOGGER.info("[small creatures] paces: {}", log);
        });
    }

    // --- turning as they walk (BUGS 566) -------------------------------------------------------------------------------

    /**
     * All six (the locust and the rhinoceros beetle from 2026-12-08), led at their walk to a place behind them round the end of a wall: each turns at most its walking turn a
     * tick ({@link SmallCreature#walkTurn}: its feet slide about half a model px) on its way, sets off turning as it walks
     * and gets round both corners, and gets there (never circling a point). Shown to fail on the old turn (Minecraft's
     * move control, 30 degrees a tick). (Given 3,200 ticks from 2026-12-08: the locust walks 0.08 blocks a second, about
     * 2,500 ticks round the wall.)
     */
    @GameTest(template = "arena", timeoutTicks = 3200, skyAccess = true)
    public static void smallCreaturesTurnGentlyAsTheyWalk(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 20, 38);
        List<EntityType<? extends SmallCreature>> kinds = List.of(SavannaEntities.KING_BABOON_SPIDER.get(),
                SavannaEntities.ARMORED_GROUND_CRICKET.get(), SavannaEntities.PICASSO_SHIELD_BUG.get(), SavannaEntities.SUN_BEETLE.get(),
                SavannaEntities.SAVANNA_LOCUST.get(), SavannaEntities.RHINOCEROS_BEETLE.get());
        List<SmallCreature> all = new ArrayList<>();
        List<BlockPos> goals = new ArrayList<>();
        double[] most = new double[kinds.size()], allowed = new double[kinds.size()];
        float[] last = new float[kinds.size()];
        boolean[] there = new boolean[kinds.size()];
        for (int i = 0; i < kinds.size(); i++) {
            int z0 = 2 + i * 6;
            for (int z = z0 - 1; z <= z0 + 2; z++) {
                for (int y = FEET; y <= FEET + 1; y++) {
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(9, y, z)), Blocks.STONE.defaultBlockState(), 2);
                }
            }
            SmallCreature c = creature(helper, kinds.get(i), 12.5, FEET, z0 + 0.5);
            c.led = true;
            all.add(c);
            goals.add(helper.absolutePos(new BlockPos(5, FEET, z0)));
            last[i] = c.getYRot();
            double walk = c.pace("walk");
            allowed[i] = c.walkTurn(walk / 20.0) + 0.01;
        }
        helper.onEachTick(() -> {
            for (int i = 0; i < all.size(); i++) {
                SmallCreature c = all.get(i);
                BlockPos g = goals.get(i);
                double left = Math.hypot(g.getX() + 0.5 - c.getX(), g.getZ() + 0.5 - c.getZ());
                if (left < 0.9) {
                    there[i] = true;
                }
                if (helper.getTick() == 5) {
                    com.antcolonies.animal.GoExactly.to(c, g.getX() + 0.5, g.getY(), g.getZ() + 0.5, c.speedFor(c.pace("walk")));
                }
                float yaw = c.getYRot();
                if (helper.getTick() > 6 && !there[i] && left > 1.5) {
                    most[i] = Math.max(most[i], Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw - last[i])));
                }
                last[i] = yaw;
            }
        });
        helper.succeedWhen(() -> {
            StringBuilder log = new StringBuilder();
            for (int i = 0; i < all.size(); i++) {
                SmallCreature c = all.get(i);
                helper.assertTrue(there[i], "the " + c.model() + " has not got round the wall yet: " + c.about());
                helper.assertTrue(most[i] <= allowed[i], "the " + c.model() + " turned " + String.format("%.1f", most[i])
                        + " degrees in a tick on its way, more than its walking turn " + String.format("%.2f", allowed[i]));
                log.append(String.format("%s at most %.2f a tick (allowed %.2f); ", c.model(), most[i], allowed[i]));
            }
            SavannaMod.LOGGER.info("[small creatures] walking turns: {}", log);
        });
    }

    // --- up and down a block ------------------------------------------------------------------------------------------

    /** One of them at its fast walk up a one-block step and back down on a short lane, on its moves, never cut. */
    private static void stepsUpAndDown(GameTestHelper helper, EntityType<? extends SmallCreature> type) {
        TestClock.still(helper, 10.0);
        StepScene.lane(helper, 0, 0);
        SmallCreature c = creature(helper, type, StepScene.STEP_X - 6.0, StepScene.LOW_FEET, StepScene.MIDDLE);
        c.led = true;
        // (the lane sends it with Minecraft's own route, which ends a block short of its goal: sent a block past the line)
        StepScene.upAndDown(helper, c, c.rider(), c.speedFor(c.pace("walk_fast")), true, "the " + c.model(),
                StepScene.STEP_X + 5.0, StepScene.STEP_X - 7.0);
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aKingBaboonSpiderGoesUpAndDownABlockOnItsMoves(GameTestHelper helper) {
        stepsUpAndDown(helper, SavannaEntities.KING_BABOON_SPIDER.get());
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void anArmoredGroundCricketGoesUpAndDownABlockOnItsMoves(GameTestHelper helper) {
        stepsUpAndDown(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get());
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aPicassoShieldBugGoesUpAndDownABlockOnItsMoves(GameTestHelper helper) {
        stepsUpAndDown(helper, SavannaEntities.PICASSO_SHIELD_BUG.get());
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aSunBeetleGoesUpAndDownABlockOnItsMoves(GameTestHelper helper) {
        stepsUpAndDown(helper, SavannaEntities.SUN_BEETLE.get());
    }

    // --- the spider ---------------------------------------------------------------------------------------------------

    /**
     * A survival player stepping within 3 blocks makes the spider rear up ({@code threat_in}, then {@code threat_hold})
     * facing them; staying within its fangs' reach a second, they are bitten (hurt and poisoned); gone, it folds its
     * fangs away ({@code threat_out}) and is calm again.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void theSpiderRearsAtAPlayerAndBitesOneWhoStays(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 20, 20);
        KingBaboonSpiderEntity s = creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 10.5, FEET, 10.5);
        ServerPlayer[] p = {null};
        int[] rearedAt = {-1}, heldAt = {-1}, bitAt = {-1}, goneAt = {-1}, outAt = {-1}, calmAt = {-1};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 20) {
                p[0] = player(helper, 13.0, 10.5);         // 2.5 blocks off
            }
            if (p[0] == null) {
                return;
            }
            byte d = s.doing();
            if (rearedAt[0] < 0 && d == KingBaboonSpiderEntity.THREAT_IN) {
                rearedAt[0] = (int) t;
            }
            if (heldAt[0] < 0 && d == KingBaboonSpiderEntity.THREAT_HOLD) {
                heldAt[0] = (int) t;
                place(helper, p[0], 11.4, 10.5);           // into its fangs' reach
            }
            if (bitAt[0] < 0 && d == KingBaboonSpiderEntity.THREAT_BITE) {
                bitAt[0] = (int) t;
            }
            if (bitAt[0] >= 0 && goneAt[0] < 0 && t >= bitAt[0] + 30) {
                goneAt[0] = (int) t;
                gone(helper, p[0]);
            }
            if (goneAt[0] >= 0 && outAt[0] < 0 && d == KingBaboonSpiderEntity.THREAT_OUT) {
                outAt[0] = (int) t;
            }
            if (outAt[0] >= 0 && calmAt[0] < 0 && !s.displaying()) {
                calmAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(rearedAt[0] >= 0 && rearedAt[0] <= 60, "the spider did not rear at the player within 2 s: " + s.about());
            helper.assertTrue(heldAt[0] >= 0, "the spider never held its display: " + s.about());
            helper.assertTrue(bitAt[0] >= 0 && bitAt[0] - heldAt[0] <= 40, "the spider did not bite the player in its reach: " + s.about());
            helper.assertTrue(goneAt[0] >= 0, "waiting for the bite to land");
            helper.assertTrue(p[0].getHealth() < p[0].getMaxHealth(), "the bite did not hurt the player");
            helper.assertTrue(p[0].hasEffect(MobEffects.POISON) || p[0].getHealth() <= p[0].getMaxHealth() - 2.0F,
                    "the bite did not poison the player");
            helper.assertTrue(outAt[0] >= 0 && calmAt[0] >= 0 && calmAt[0] - goneAt[0] <= 80,
                    "the spider did not fold its fangs away and calm down after the player left: " + s.about());
            SavannaMod.LOGGER.info("[spider] reared after {} ticks, bit {} ticks after holding, calm {} ticks after the player left",
                    rearedAt[0] - 20, bitAt[0] - heldAt[0], calmAt[0] - goneAt[0]);
        });
    }

    // --- the cricket --------------------------------------------------------------------------------------------------

    /**
     * Out at night (22:00), a cricket hunkers ({@code threat_hunker}) at a survival player within 2 blocks, facing them;
     * touched, it nips them (half a heart) and scuttles 3 or more blocks off.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void theCricketHunkersThenNipsAndRunsWhenTouched(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        field(helper, 0, 0, 24, 24);
        ArmoredGroundCricketEntity c = creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 12.5, FEET, 12.5);
        ServerPlayer[] p = {null};
        int[] hunkerAt = {-1}, touchAt = {-1}, fledAt = {-1};
        Vec3[] from = {null};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 20) {
                Vec3 r = rel(helper, c.position());
                p[0] = player(helper, r.x + 1.7, r.z);     // 1.7 blocks off
            }
            if (p[0] == null) {
                return;
            }
            if (hunkerAt[0] < 0 && c.doing() == ArmoredGroundCricketEntity.HUNKER) {
                hunkerAt[0] = (int) t;
            }
            if (hunkerAt[0] >= 0 && touchAt[0] < 0 && t >= hunkerAt[0] + 20) {
                touchAt[0] = (int) t;
                from[0] = c.position();
                Vec3 r = rel(helper, c.position());
                place(helper, p[0], r.x + 0.8, r.z);       // touching it
            }
            if (touchAt[0] >= 0 && fledAt[0] < 0 && c.fleeing()) {
                fledAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hunkerAt[0] >= 0 && hunkerAt[0] <= 60, "the cricket did not hunker within 2 s: " + c.about());
            helper.assertTrue(fledAt[0] >= 0 && fledAt[0] - touchAt[0] <= 20, "the touched cricket did not run: " + c.about());
            helper.assertTrue(p[0].getHealth() < p[0].getMaxHealth(), "the cricket did not nip the player who touched it");
            double off = Math.hypot(c.getX() - from[0].x, c.getZ() - from[0].z);
            helper.assertTrue(off >= 3.0, "the cricket is only " + off + " blocks from where it was touched");
            SavannaMod.LOGGER.info("[cricket] hunkered after {} ticks, ran {} ticks after the touch, {} blocks off", hunkerAt[0] - 20,
                    fledAt[0] - touchAt[0], off);
            gone(helper, p[0]);
        });
    }

    /**
     * BUGS 590: a cricket put down at noon (out of its hours, 17:00 to 7:00) 5 blocks from the only short-grass tuft walks
     * into the tuft, its day cover. On its first tick it is not yet on the ground and no route can be planned; it once took
     * that for "no way to its cover" and stood in the open for good.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aCricketPutDownAtNoonWalksIntoItsCover(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        cricketWalksToTheTuft(helper, c -> c.doing() == SmallCreature.CALM, "into its cover");
    }

    /**
     * BUGS 590: a cricket put down at night (in its hours) 5 blocks from the only short-grass tuft walks to it and grazes
     * there. Its first try at a route, before it was on the ground, once gave the tuft up as "no way there" for good.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aCricketPutDownAtNightWalksToTheGrass(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        cricketWalksToTheTuft(helper, c -> c.doing() == ArmoredGroundCricketEntity.GRAZE, "grazing at the tuft");
    }

    /**
     * Crickets climb up into bushes by day, two to a bush at most (2026-12-09, the user: "I actually want the crickets to
     * crawl up into the bush so there fully covered and with a maximum of 2 crickets"). At noon five crickets are put down
     * between a grown woodland bush and a grown raisin bush 8 blocks apart, a tuft of short grass among them: two climb
     * into each bush (whose blocks are walls to every other animal's routes), each to a roost of its own up in its leaves,
     * and the fifth, both bushes full, sits in the tuft. Then the clock goes to 17:30, their hours: each in a bush climbs
     * down, and all stand on the ground.
     */
    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true)
    public static void cricketsClimbIntoBushesByDayTwoToABush(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 12.0);
        field(helper, 0, 0, 24, 24);
        ServerLevel level = helper.getLevel();
        BlockPos woodland = helper.absolutePos(new BlockPos(8, FEET, 12)), raisin = helper.absolutePos(new BlockPos(16, FEET, 12));
        GrownLilyBlock grown = WoodlandPlantBlocks.of(WoodlandPlant.WOODLAND_BUSH).grown().get();
        grown.plant(level, woodland, WoodlandPlantTests.at(WoodlandPlant.WOODLAND_BUSH, 0, Direction.NORTH, "leafy"), 3);
        RaisinBushBlock.plant(level, raisin, RaisinBushBlocks.RAISIN_BUSH.get().defaultBlockState());
        BlockPos tuft = helper.absolutePos(new BlockPos(12, FEET, 11));
        level.setBlock(tuft, Blocks.SHORT_GRASS.defaultBlockState(), 2);
        double[][] at = {{11.5, 9.5}, {13.5, 9.5}, {11.5, 14.5}, {13.5, 14.5}, {12.5, 12.5}};
        List<ArmoredGroundCricketEntity> crickets = new ArrayList<>();
        for (double[] xz : at) {
            crickets.add(creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), xz[0], FEET, xz[1]));
        }
        BlockPos[] bushes = {woodland, raisin};
        boolean[] roosted = {false};
        helper.succeedWhen(() -> {
            StringBuilder all = new StringBuilder();
            for (ArmoredGroundCricketEntity c : crickets) {
                BlockPos rel = helper.relativePos(c.blockPosition());
                all.append(String.format(" [%.2f %.2f %.2f rel %s in %s %s]", c.getX(), c.getY(), c.getZ(), rel.toShortString(),
                        c.hideBushForTests() == null ? "-" : helper.relativePos(c.hideBushForTests()).toShortString(), c.about()));
            }
            if (!roosted[0]) {
                boolean[][] sat = new boolean[2][BushHides.PLACES];
                int inTuft = 0;
                for (ArmoredGroundCricketEntity c : crickets) {
                    helper.assertTrue(c.doing() == SmallCreature.CALM, "a cricket is not resting: " + c.about());
                    Vec3 r = c.roostedForTests();
                    boolean placed = false;
                    for (int b = 0; b < 2 && !placed && r != null; b++) {
                        List<List<Vec3>> climbs = BushHides.climbs(bushes[b], level.getBlockState(bushes[b]));
                        helper.assertTrue(climbs.size() == BushHides.PLACES, "a bush has " + climbs.size() + " roosts, not 2");
                        for (int i = 0; i < climbs.size() && !placed; i++) {
                            Vec3 v = climbs.get(i).getLast();
                            if (r.distanceTo(v) < 0.01 && c.position().distanceTo(v) < 0.01) {
                                helper.assertTrue(!sat[b][i], "two crickets at one roost in a bush: " + c.about());
                                helper.assertTrue(v.y > bushes[b].getY() + 5.0 / 16.0, "a roost only " + (v.y - bushes[b].getY()) + " up");
                                sat[b][i] = placed = true;
                            }
                        }
                    }
                    if (!placed) {
                        helper.assertTrue(c.blockPosition().equals(tuft) && !c.inBush(),
                                "a cricket is neither up in a bush nor in the grass:" + all);
                        inTuft++;
                    }
                }
                helper.assertTrue(inTuft == 1, inTuft + " crickets in the grass, not 1:" + all);
                SavannaMod.LOGGER.info("[cricket] four climbed into the two bushes, two each, and one sat in the grass after {} ticks",
                        helper.getTick());
                roosted[0] = true;
                clock.skipTo(17.5);
                helper.fail("now to come down");     // (asked again next tick)
            }
            for (ArmoredGroundCricketEntity c : crickets) {
                helper.assertTrue(!c.inBush() && c.onGround() && Math.abs(c.getY() - helper.absolutePos(new BlockPos(0, FEET, 0)).getY()) < 0.05,
                        "a cricket is not down on the ground:" + all);
            }
            SavannaMod.LOGGER.info("[cricket] all down again at 17:30 after {} ticks", helper.getTick());
        });
    }

    /** The two scenes above: a cricket 5 blocks from the only tuft, its goals on from its first tick, there and doing so. */
    private static void cricketWalksToTheTuft(GameTestHelper helper, java.util.function.Predicate<ArmoredGroundCricketEntity> doing,
            String what) {
        field(helper, 0, 0, 20, 20);
        BlockPos tuft = helper.absolutePos(new BlockPos(15, FEET, 10));
        helper.getLevel().setBlock(tuft, Blocks.SHORT_GRASS.defaultBlockState(), 2);
        ArmoredGroundCricketEntity c = creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 10.5, FEET, 10.5);
        helper.succeedWhen(() -> {
            double off = Math.hypot(c.getX() - tuft.getX() - 0.5, c.getZ() - tuft.getZ() - 0.5);
            helper.assertTrue(c.blockPosition().equals(tuft) && off < 0.3 && doing.test(c),
                    "the cricket is not " + what + " (" + String.format("%.2f", off) + " from its middle): " + c.about());
            SavannaMod.LOGGER.info("[cricket] put down 5 blocks off, {} after {} ticks", what, helper.getTick());
        });
    }

    /**
     * The insects' creeping rule (the hunt plan's part A): out at night (22:00), a cricket feeding on its grass does not
     * notice a spider creeping up at 0.12 blocks a second to 1.2 blocks off (inside its 2-block reach) and holding still
     * there 2 s; once the spider walks off at 0.31 blocks a second it hunkers within a second. The spider is moved a
     * set step a tick (its own mind off), so its speed is exact.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aCreepingSpiderIsNotNoticedButAWalkingOneIs(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        field(helper, 0, 0, 24, 24);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.setBlock(new BlockPos(12 + dx, FEET, 12 + dz), Blocks.SHORT_GRASS.defaultBlockState());
            }
        }
        ArmoredGroundCricketEntity c = creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 12.5, FEET, 12.5);
        KingBaboonSpiderEntity s = creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 12.5 - 2.4, FEET, 12.5);
        s.led = true;
        final double creep = 0.12 / 20.0, walk = 0.31 / 20.0;
        int[] phase = {0}, heldFrom = {-1}, walkFrom = {-1}, hunkerAt = {-1}, noticedInCreep = {-1};
        double[] closest = {99.0};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            double d = Math.hypot(s.getX() - c.getX(), s.getZ() - c.getZ());
            boolean hunkered = c.doing() == ArmoredGroundCricketEntity.HUNKER || c.dangerForTests() == s;
            if (phase[0] <= 1 && hunkered && noticedInCreep[0] < 0) {
                noticedInCreep[0] = (int) t;
            }
            if (t < 20) {
                return;
            }
            // the spider always faces the cricket; it creeps in, holds, then walks off the way it came
            float yaw = (float) (Mth.atan2(c.getZ() - s.getZ(), c.getX() - s.getX()) * Mth.RAD_TO_DEG) - 90.0F;
            s.setYRot(yaw);
            s.yBodyRot = yaw;
            s.yHeadRot = yaw;
            double ux = (c.getX() - s.getX()) / Math.max(1e-6, d), uz = (c.getZ() - s.getZ()) / Math.max(1e-6, d);
            if (phase[0] == 0) {
                double step = Math.min(creep, d - 1.2);
                s.setPos(s.getX() + ux * step, s.getY(), s.getZ() + uz * step);
                closest[0] = Math.min(closest[0], d);
                if (d - 1.2 <= 1e-4) {
                    phase[0] = 1;
                    heldFrom[0] = (int) t;
                }
            } else if (phase[0] == 1) {
                if (t >= heldFrom[0] + 40) {
                    phase[0] = 2;
                    walkFrom[0] = (int) t;
                }
            } else {
                s.setPos(s.getX() - ux * walk, s.getY(), s.getZ() - uz * walk);
                if (hunkerAt[0] < 0 && hunkered) {
                    hunkerAt[0] = (int) t;
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(phase[0] == 2 && walkFrom[0] >= 0, "the spider has not crept in and held yet: " + s.about());
            helper.assertTrue(closest[0] <= 1.21, "the spider got only " + closest[0] + " blocks from the cricket");
            helper.assertTrue(noticedInCreep[0] < 0, "the cricket noticed the creeping spider at tick " + noticedInCreep[0] + ": "
                    + c.about());
            helper.assertTrue(hunkerAt[0] >= 0 && hunkerAt[0] - walkFrom[0] <= 20,
                    "the cricket did not notice the spider walking off within a second: " + c.about());
            SavannaMod.LOGGER.info("[creep] the spider crept to {} blocks unnoticed, held 2 s; walking off it was noticed after {} ticks",
                    String.format("%.2f", closest[0]), hunkerAt[0] - walkFrom[0]);
        });
    }

    // --- the shield bug -----------------------------------------------------------------------------------------------

    /**
     * Out by day (10:00), a shield bug flattens its dome ({@code stink_hunker}) at a player within 1.5 blocks; kept near,
     * it scuttles off within 6 s, out of the player's reach (past 2.25 blocks, where its watch lets a danger go).
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void theShieldBugFlattensThenRunsWhenKeptNear(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 24, 24);
        PicassoShieldBugEntity b = creature(helper, SavannaEntities.PICASSO_SHIELD_BUG.get(), 12.5, FEET, 12.5);
        ServerPlayer[] p = {null};
        int[] hunkerAt = {-1}, fledAt = {-1};
        Vec3[] from = {null};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 20) {
                from[0] = b.position();
                Vec3 r = rel(helper, b.position());
                p[0] = player(helper, r.x + 1.3, r.z);     // 1.3 blocks off, out of its touch
            }
            if (p[0] == null) {
                return;
            }
            if (hunkerAt[0] < 0 && b.doing() == PicassoShieldBugEntity.HUNKER) {
                hunkerAt[0] = (int) t;
            }
            if (fledAt[0] < 0 && b.fleeing()) {
                fledAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hunkerAt[0] >= 0 && hunkerAt[0] <= 60, "the shield bug did not flatten within 2 s: " + b.about());
            helper.assertTrue(fledAt[0] >= 0 && fledAt[0] - hunkerAt[0] <= 120, "the shield bug kept near did not run: " + b.about());
            double off = Math.hypot(b.getX() - from[0].x, b.getZ() - from[0].z), fromPlayer = b.distanceTo(p[0]);
            helper.assertTrue(fromPlayer > 1.5 * 1.5, "the shield bug ran only to " + fromPlayer + " blocks from the player (its watch holds a danger to 2.25)");
            SavannaMod.LOGGER.info("[shield bug] flattened after {} ticks, ran after {} more, {} blocks off, {} from the player", hunkerAt[0] - 20,
                    fledAt[0] - hunkerAt[0], off, fromPlayer);
            gone(helper, p[0]);
        });
    }

    // --- the sun beetle -----------------------------------------------------------------------------------------------

    /**
     * Out by day (10:00), a sun beetle 10 blocks from the only flower takes off ({@code buzz_takeoff}), flies there
     * ({@code buzz_fly}, up over a block wall on the way), lands ({@code buzz_land}) on the flower and nibbles it; its box
     * is never in a block.
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void theSunBeetleFliesToAFlowerAndLandsOnIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 24, 24);
        BlockPos flower = helper.absolutePos(new BlockPos(16, FEET, 12));
        level.setBlock(flower, Blocks.DANDELION.defaultBlockState(), 2);
        for (int z = 10; z <= 14; z++) {
            level.setBlock(helper.absolutePos(new BlockPos(11, FEET, z)), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(helper.absolutePos(new BlockPos(11, FEET + 1, z)), Blocks.STONE.defaultBlockState(), 2);
        }
        SunBeetleEntity b = creature(helper, SavannaEntities.SUN_BEETLE.get(), 6.5, FEET, 12.5);
        boolean[] tookOff = {false}, flew = {false}, landed = {false};
        double[] highest = {0};
        helper.onEachTick(() -> {
            helper.assertTrue(level.noCollision(b, b.getBoundingBox().deflate(0.01)), "the beetle is inside a block at " + rel(helper, b.position()));
            byte d = b.doing();
            tookOff[0] |= d == SunBeetleEntity.TAKEOFF;
            flew[0] |= d == SunBeetleEntity.FLY;
            landed[0] |= d == SunBeetleEntity.LAND;
            highest[0] = Math.max(highest[0], rel(helper, b.position()).y - FEET);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tookOff[0] && flew[0] && landed[0], "the beetle did not take off, fly and land: " + b.about());
            helper.assertTrue(highest[0] >= 2.0, "the beetle flew only " + highest[0] + " blocks up (a wall 2 high on its way)");
            double off = Math.hypot(b.getX() - flower.getX() - 0.5, b.getZ() - flower.getZ() - 0.5);
            helper.assertTrue(b.doing() == SunBeetleEntity.NIBBLE && off < 0.35 && b.onGround(),
                    "the beetle is not nibbling at the flower (" + String.format("%.2f", off) + " off): " + b.about());
            SavannaMod.LOGGER.info("[sun beetle] flew {} blocks up, nibbling at the flower after {} ticks", highest[0], helper.getTick());
        });
    }

    /**
     * A player coming within 2.5 blocks of a sun beetle nibbling at a flower by day: it flies off, lands 6 or more blocks
     * away, and does not fly straight back to that flower.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void theSunBeetleFliesOffFromAPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 32, 32);
        level.setBlock(helper.absolutePos(new BlockPos(16, FEET, 16)), Blocks.POPPY.defaultBlockState(), 2);
        SunBeetleEntity b = creature(helper, SavannaEntities.SUN_BEETLE.get(), 16.5, FEET, 16.5);
        ServerPlayer[] p = {null};
        Vec3[] from = {null};
        boolean[] flew = {false};
        int[] downAt = {-1};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            helper.assertTrue(level.noCollision(b, b.getBoundingBox().deflate(0.01)), "the beetle is inside a block at " + rel(helper, b.position()));
            if (t == 20) {
                from[0] = b.position();
                Vec3 r = rel(helper, b.position());
                p[0] = player(helper, r.x + 2.0, r.z);
            }
            flew[0] |= b.doing() == SunBeetleEntity.FLY;
            if (flew[0] && downAt[0] < 0 && b.doing() == SunBeetleEntity.LAND) {
                downAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(flew[0] && downAt[0] >= 0, "the beetle did not fly off and land: " + b.about());
            double off = Math.hypot(b.getX() - from[0].x, b.getZ() - from[0].z);
            helper.assertTrue(off >= 6.0, "the beetle landed only " + off + " blocks from where it was");
            helper.assertTrue(b.leftForTests(BlockPos.containing(from[0])), "the beetle did not give up the flower it was scared off");
            SavannaMod.LOGGER.info("[sun beetle] flew off {} blocks, down {} ticks after the player came", off, downAt[0] - 20);
            gone(helper, p[0]);
        });
    }
}
