package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.HoverFlight;
import com.antcolonies.savanna.animal.HoneyBeeEntity;
import com.antcolonies.savanna.bee.FlowerSurvey;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBees;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.registry.HiveBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The real honey bees a hive sends out (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 3; {@link HiveBees},
 * {@link HoneyBeeEntity}): out by day near a player, guards first; home at dusk; at most 10 near a player; a forager to a
 * flower and home with its pollen, dancing when its hive's flowers are rich; a hollow's guards on its hole's sill; a water
 * carrier at the bank in the hot hours; a mature hive's drones high over it in the afternoon; a hive taken away takes its
 * bees. Each hive's flowers are its test's own (a look of 12 blocks; no look of its own due).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class HoneyBeeTests {
    private static final int FLOOR = 1;

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                helper.setBlock(new BlockPos(x, FLOOR, z), Blocks.GRASS_BLOCK);
            }
        }
    }

    /** Poppies in a patch on the floor (x0..x1, z0..z1). */
    private static void poppies(GameTestHelper helper, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, FLOOR + 1, z)), Blocks.POPPY.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * A hanging comb under a new log at (x, 8, z), its flowers those within 12 blocks (its test's own) and {@code points}
     * flower points (rich or not), no look of its own due.
     */
    static Hive hanging(GameTestHelper helper, int x, int z, HiveStage stage, int points) {
        ServerLevel level = helper.getLevel();
        BlockPos log = helper.absolutePos(new BlockPos(x, 8, z));
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        String why = HiveBlocks.HANGING_HIVE.get().put(level, log.below(), stage, Direction.NORTH, HiveWall.FULL, false);
        helper.assertTrue(why == null, "a comb under a log: " + why);
        return fed(helper, log.below(), points);
    }

    /** A hive's flowers looked at again (12 blocks round it), with {@code points} flower points. */
    static Hive feed(GameTestHelper helper, BlockPos upper, int points) {
        return fed(helper, upper, points);
    }

    private static Hive fed(GameTestHelper helper, BlockPos upper, int points) {
        Hive h = HiveBook.get(helper.getLevel()).at(upper);
        helper.assertTrue(h != null, "a hive put down has no page in the hive book");
        FlowerSurvey.Look look = FlowerSurvey.all(helper.getLevel(), upper, 12);
        h.spots.clear();
        h.spots.addAll(look.spots());
        h.water = look.water();
        h.flowers = points;
        h.lookedDay = Long.MAX_VALUE;
        return h;
    }

    private static ServerPlayer playerAt(GameTestHelper helper, int x, int z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos at = helper.absolutePos(new BlockPos(x, FLOOR + 1, z));
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        return player;
    }

    private static List<HoneyBeeEntity> out(GameTestHelper helper, Hive h) {
        return HiveBees.outOf(helper.getLevel(), h.pos);
    }

    private static String list(List<HoneyBeeEntity> bees) {
        List<String> s = new ArrayList<>();
        for (HoneyBeeEntity b : bees) {
            s.add(b.toString());
        }
        return s.toString();
    }

    /**
     * Every tick, every bee of the hive: never a jump (from tick to tick it moves at most its cruising speed, takeoff,
     * landing, sitting down and getting up included; the film's pictures alone could not tell a jump from the camera
     * losing its bee) and in the air never in a solid block, water or leaves (its hive's own blocks and plants let it
     * by; where it sits is the wall's slots, filmed).
     */
    private static void watchMoves(GameTestHelper helper, Hive h) {
        java.util.Map<Integer, Vec3> last = new java.util.HashMap<>();
        helper.onEachTick(() -> {
            for (HoneyBeeEntity bee : out(helper, h)) {
                Vec3 was = last.put(bee.getId(), bee.position());
                if (was != null) {
                    double moved = was.distanceTo(bee.position());
                    helper.assertTrue(moved <= HoverFlight.BEE.cruise() + 0.01, "a bee jumped " + String.format("%.2f", moved)
                            + " blocks in a tick, doing " + bee.doing() + ": " + bee);
                }
                helper.assertTrue(!bee.inAir() || HoverFlight.fits(helper.getLevel(), bee.getBoundingBox().deflate(0.01)),
                        "a bee flying through a block, doing " + bee.doing() + ": " + bee);
            }
        });
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aHiveSendsItsBeesOutByDayNearAPlayerAndTakesThemInAtDusk(GameTestHelper helper) {
        floor(helper);
        TestClock clock = TestClock.still(helper, 9.0);
        poppies(helper, 2, 9, 9, 10);
        Hive h = hanging(helper, 5, 3, HiveStage.STAGE_3, 12);
        playerAt(helper, 5, 1);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(out(helper, h).size() >= HiveBees.quota(h.comb),
                        "a stage 3 hive near a player by day should have " + HiveBees.quota(h.comb) + " out: " + list(out(helper, h))))
                .thenExecute(() -> {
                    List<HoneyBeeEntity> bees = out(helper, h);
                    long guards = bees.stream().filter(b -> b.role() == HoneyBeeEntity.Role.GUARD).count();
                    helper.assertTrue(bees.size() == HiveBees.quota(h.comb) && guards == 2,
                            "6 out, 2 of them guards: " + list(bees));
                    helper.assertTrue(bees.stream().allMatch(b -> h.pos.equals(b.hive())), "each bee is its hive's");
                    clock.skipTo(19.0);
                })
                .thenWaitUntil(() -> helper.assertTrue(out(helper, h).isEmpty(), "at dusk its bees go in: " + list(out(helper, h))))
                .thenExecuteAfter(60, () -> helper.assertTrue(out(helper, h).isEmpty(), "none come out at night"))
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true, batch = "bee_cap")
    public static void atMostTenBeesAreOutOfTheHivesNearAPlayer(GameTestHelper helper) {
        floor(helper);
        TestClock.still(helper, 9.0);
        poppies(helper, 2, 9, 10, 10);
        Hive a = hanging(helper, 2, 4, HiveStage.STAGE_6, 52), b = hanging(helper, 5, 4, HiveStage.STAGE_6, 52),
                c = hanging(helper, 8, 4, HiveStage.STAGE_6, 52);
        playerAt(helper, 2, 1);
        int[] most = {0, 0};
        helper.onEachTick(() -> {
            int nearest = out(helper, a).stream().filter(x -> !x.goingIn()).toList().size();
            int all = nearest + out(helper, b).stream().filter(x -> !x.goingIn()).toList().size()
                    + out(helper, c).stream().filter(x -> !x.goingIn()).toList().size();
            most[0] = Math.max(most[0], all);
            most[1] = Math.max(most[1], nearest);
            helper.assertTrue(all <= HiveBees.CAP, "more than 10 out near a player: " + all);
        });
        // (a forager goes in and the next comes out a second later: the counts are their most, not at one moment)
        helper.runAtTickTime(700, () -> {
            helper.assertTrue(most[0] == HiveBees.CAP, "the cap was never filled: at most " + most[0]);
            helper.assertTrue(most[1] == HiveBees.quota(6), "the nearest hive first: its full 8, at most " + most[1]);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aForagerFliesToAFlowerAndComesHomeWithPollenToDance(GameTestHelper helper) {
        floor(helper);
        TestClock.still(helper, 9.0);
        poppies(helper, 7, 9, 8, 10);
        Hive h = hanging(helper, 3, 3, HiveStage.STAGE_3, HoneyBeeEntity.RICH + 10);
        playerAt(helper, 1, 1);
        boolean[] seen = new boolean[3];
        watchMoves(helper, h);
        helper.onEachTick(() -> {
            for (HoneyBeeEntity bee : out(helper, h)) {
                if (bee.atFlower()) {
                    seen[0] = true;
                    helper.assertTrue(bee.getY() > helper.absolutePos(new BlockPos(0, FLOOR + 1, 0)).getY()
                            && bee.getY() < helper.absolutePos(new BlockPos(0, FLOOR + 2, 0)).getY(), "it sits on a poppy: " + bee.position());
                }
                if (bee.atHive() && bee.pollen()) {
                    seen[1] = true;
                }
                if (bee.doing() == HoneyBeeEntity.DANCE) {
                    seen[2] = true;
                }
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(seen[0] && seen[1] && seen[2],
                "seen at a flower " + seen[0] + ", home with pollen " + seen[1] + ", dancing " + seen[2] + ": " + list(out(helper, h))));
    }

    /**
     * A comb in a leafy crown: leaves over it and hanging down round it on three sides to the ground, its flowers behind
     * the leaves to the north. A forager finds its way out of the open side and round (its flight's search over the air
     * cells), lands on a poppy, and never flies through a leaf.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aForagerFindsItsWayOutOfALeafyCrownToItsFlowers(GameTestHelper helper) {
        floor(helper);
        TestClock.still(helper, 9.0);
        poppies(helper, 3, 7, 0, 0);
        BlockState leaf = Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int x = 1; x <= 9; x++) {
            for (int z = 1; z <= 9; z++) {
                helper.setBlock(new BlockPos(x, 9, z), leaf);              // the crown's top
            }
        }
        for (int y = FLOOR + 1; y <= 8; y++) {
            for (int i = 2; i <= 8; i++) {
                helper.setBlock(new BlockPos(i, y, 2), leaf);              // its north skirt, between the comb and the poppies
                helper.setBlock(new BlockPos(2, y, i), leaf);              // and west
                helper.setBlock(new BlockPos(8, y, i), leaf);              // and east; open to the south
            }
        }
        Hive h = hanging(helper, 5, 5, HiveStage.STAGE_3, 12);
        playerAt(helper, 5, 11);
        watchMoves(helper, h);
        helper.succeedWhen(() -> helper.assertTrue(out(helper, h).stream().anyMatch(HoneyBeeEntity::atFlower),
                "a forager on a poppy behind the leaves: " + list(out(helper, h))));
    }

    /**
     * A closed hollow's 2 guards stand on its hole's sill (the tree holes' plan, step 3; the user: "make sure the bees guard
     * the open hole"), each on one of the sill's places as the wall draws them; the hive taken away takes its bees.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aHollowsGuardsStandOnItsHolesSillAndItsBeesGoWithIt(GameTestHelper helper) {
        floor(helper);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(6, FLOOR + 1, 6));
        for (int y = 0; y < 6; y++) {
            level.setBlockAndUpdate(foot.above(y), Blocks.ACACIA_LOG.defaultBlockState());
        }
        BlockPos upper = foot.above(3);
        helper.assertTrue(HiveBlocks.ACACIA_CAVITY_HIVE.get().put(level, upper, HiveStage.STAGE_3, Direction.NORTH, HiveWall.FULL, false) == null,
                "a hollow in the trunk");
        Hive h = fed(helper, upper, 0);       // no flowers: only its guards come out
        playerAt(helper, 6, 1);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(out(helper, h).size() == 2, "a hollow's 2 guards: " + list(out(helper, h))))
                .thenExecuteAfter(200, () -> {
                    net.minecraft.world.level.block.state.BlockState s = level.getBlockState(upper);
                    float[][] sill = com.antcolonies.savanna.bee.HiveSlots.hole("stage_3", "sill");
                    helper.assertTrue(sill.length == 2, "the young hollow's hole has 2 places on its sill: " + sill.length);
                    for (HoneyBeeEntity bee : out(helper, h)) {
                        double near = Double.MAX_VALUE;
                        for (float[] slot : sill) {
                            near = Math.min(near, bee.position().distanceTo(com.antcolonies.savanna.bee.HiveSlots.spot(upper, slot,
                                    com.antcolonies.savanna.block.hive.HiveModels.quarterTurns(s), 0).at()));
                        }
                        helper.assertTrue(bee.role() == HoneyBeeEntity.Role.GUARD && bee.atHive() && near < 0.15,
                                "a guard standing on the hole's sill, " + String.format("%.2f", near) + " from its place: " + bee + " " + bee.position());
                    }
                    level.destroyBlock(upper, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(out(helper, h).isEmpty(), "a hive taken away takes its bees: " + list(out(helper, h))))
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aWaterCarrierDrinksAtTheBankInTheHotHours(GameTestHelper helper) {
        floor(helper);
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        BlockPos water = helper.absolutePos(new BlockPos(8, FLOOR, 8));
        level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        Hive h = hanging(helper, 3, 3, HiveStage.STAGE_3, 0);
        helper.assertTrue(water.equals(h.water), "its look found the water: " + h.water);
        playerAt(helper, 1, 1);
        helper.succeedWhen(() -> helper.assertTrue(out(helper, h).stream().anyMatch(b -> b.role() == HoneyBeeEntity.Role.WATER && b.atWater()),
                "a water carrier drinking at the bank: " + list(out(helper, h))));
    }

    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aMatureHivesDronesFlyHighOverItInTheAfternoon(GameTestHelper helper) {
        floor(helper);
        TestClock.still(helper, 15.0);
        Hive h = hanging(helper, 5, 5, HiveStage.STAGE_6, 0);
        playerAt(helper, 5, 1);
        helper.succeedWhen(() -> helper.assertTrue(out(helper, h).stream().anyMatch(b -> b.role() == HoneyBeeEntity.Role.DRONE
                && b.drone() && b.getY() > h.pos.getY() + 6), "a drone 6 blocks over its hive: " + list(out(helper, h))));
    }

    /**
     * What the bees cost the server: three mature hives near a player (the cap's 10 bees out, foragers flying to 36
     * poppies), each bee's own tick timed (NeoForge's tick events round it) and the hives' sending, over 1,000 ticks after
     * 300 to fill. Logged; it fails only past 2 ms a tick in all.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "bee_cost")
    public static void whatTheBeesCost(GameTestHelper helper) {
        floor(helper);
        TestClock.still(helper, 9.0);
        for (int x = 1; x < 12; x += 2) {
            for (int z = 7; z < 12; z += 2) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, FLOOR + 1, z)), Blocks.POPPY.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        Hive a = hanging(helper, 2, 3, HiveStage.STAGE_6, 52), b = hanging(helper, 6, 3, HiveStage.STAGE_6, 52),
                c = hanging(helper, 10, 3, HiveStage.STAGE_6, 52);
        playerAt(helper, 6, 1);
        long[] began = {0L}, spent = {0L};
        boolean[] on = {false};
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Pre> pre = e -> {
            if (on[0] && e.getEntity() instanceof HoneyBeeEntity) {
                began[0] = System.nanoTime();
            }
        };
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Post> post = e -> {
            if (began[0] != 0L && e.getEntity() instanceof HoneyBeeEntity) {
                spent[0] += System.nanoTime() - began[0];
                began[0] = 0L;
            }
        };
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Pre.class, pre);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Post.class, post);
        int[] tick = {0}, bees = {0};
        final int fill = 300, measure = 1000;
        helper.onEachTick(() -> {
            int t = ++tick[0];
            if (t == fill) {
                on[0] = true;
                HiveBees.spent();
            }
            if (on[0]) {
                bees[0] += out(helper, a).size() + out(helper, b).size() + out(helper, c).size();
            }
            if (t == fill + measure) {
                on[0] = false;
                bus.unregister(pre);
                bus.unregister(post);
                double ms = spent[0] / 1.0e6 / measure, sending = HiveBees.spent() / 1.0e6 / measure, out = bees[0] / (double) measure;
                SavannaMod.LOGGER.info("[bee cost] {} bees out on average cost {} ms a tick ({} each); the hives' sending {} ms a tick",
                        String.format("%.1f", out), String.format("%.4f", ms), String.format("%.4f", ms / Math.max(1, out)),
                        String.format("%.4f", sending));
                helper.assertTrue(ms + sending < 2.0, "the bees cost " + String.format("%.3f", ms + sending) + " ms a tick");
                helper.succeed();
            }
        });
    }
}
