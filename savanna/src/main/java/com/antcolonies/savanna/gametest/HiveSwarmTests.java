package com.antcolonies.savanna.gametest;

import java.util.List;

import com.antcolonies.colony.LandReady;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.BeeSwarm;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBees;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveDefence;
import com.antcolonies.savanna.bee.HiveHarvest;
import com.antcolonies.savanna.bee.HiveHomes;
import com.antcolonies.savanna.bee.HiveLife;
import com.antcolonies.savanna.bee.HiveSwarming;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.antcolonies.savanna.registry.HiveBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.TreeHoles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Swarming and leaving (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 6; {@link HiveSwarming},
 * {@link BeeSwarm}, {@link HiveHomes}): a full, fed hive raises queen cups ({@code stage_7}) and swarms, the hive left
 * thinner with its comb; a swarm clusters on a limb (Neon's bivouac: its page, gentle) and flies on to its new home; an
 * empty old comb is taken over; the home finder takes a limb in a crown, not bare wood or one near a hive; a hive leaves
 * whole when starving, by a fire at any hour, and robbed too often; a swarm in the air unloaded settles by the sums.
 * The tree holes' step 4: a swarm moves into an empty tree hole (both halves the young hollow, off the holes' list); an old
 * comb beats a hole beats a limb.
 * Every swarm's spots are the test's own (given, or a swarm is stopped before it flies), so no test reaches another's.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class HiveSwarmTests {
    private static final int FLOOR = 1, WOODLAND = 52;

    /** A mature comb under a log at (x, 8, z), crowded, its store full, fed, settled long ago. */
    private static Hive full(GameTestHelper helper, int x, int z) {
        Hive h = HoneyBeeTests.hanging(helper, x, z, HiveStage.STAGE_6, WOODLAND);
        h.bees = 12000;
        h.honey = 15;
        h.settledAt = h.time - 30 * 24000L;
        return h;
    }

    /** A log at (x, 8, z) with leaves over it: a free limb in a crown, the comb's spot at (x, 7, z). */
    private static BlockPos limb(GameTestHelper helper, int x, int z, boolean leaves) {
        helper.setBlock(new BlockPos(x, 8, z), Blocks.ACACIA_LOG);
        if (leaves) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    helper.setBlock(new BlockPos(x + dx, 10, z + dz), Blocks.ACACIA_LEAVES.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
                }
            }
        }
        return helper.absolutePos(new BlockPos(x, 7, z));
    }

    private static ServerPlayer playerAt(GameTestHelper helper, int x, int z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos at = helper.absolutePos(new BlockPos(x, FLOOR + 1, z));
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        return player;
    }

    private static List<BeeSwarm> swarms(GameTestHelper helper, BlockPos from) {
        AABB all = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(160);
        return helper.getLevel().getEntities(SavannaEntities.BEE_SWARM.get(), all, s -> !s.isRemoved() && s.from().equals(from));
    }

    private static HiveStage stage(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof HiveBlock h ? h.stage(s) : null;
    }

    private static HiveWall wall(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getValue(HiveBlock.WALL);
    }

    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aFullFedHiveRaisesQueenCupsThenSwarms(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Hive h = full(helper, 20, 20);
        playerAt(helper, 30, 20);
        h.time -= 2000;               // (the test's clock stands still: two hours for it to live, its cups started)
        BeeSwarm[] seen = {null};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(stage(level, h.pos) == HiveStage.STAGE_7 && stage(level, h.pos.below()) == HiveStage.STAGE_7,
                        "a full, fed, mature hive in the rains raises queen cups (stage 7): " + level.getBlockState(h.pos) + ", " + HiveLife.doing(h)))
                .thenExecute(() -> h.cupsSince -= (long) (HiveLife.CUPS_DAYS * 24000))   // two days on
                .thenWaitUntil(() -> {
                    List<BeeSwarm> out = swarms(helper, h.pos);
                    helper.assertTrue(!out.isEmpty(), "the cups ready, it swarms (a player near, 10:00)");
                    seen[0] = out.get(0);
                })
                .thenExecute(() -> {
                    helper.assertTrue(HiveBook.get(level).at(h.pos) == h, "the hive stays");
                    helper.assertTrue(Math.abs(h.bees - 12000 * (1 - HiveLife.SWARM_SHARE)) < 50, "45 in 100 of its bees stay: " + h.bees);
                    helper.assertTrue(Math.abs(seen[0].colony() - 12000 * HiveLife.SWARM_SHARE) < 50, "55 in 100 fly: " + seen[0]);
                    helper.assertTrue(Math.abs(h.honey - 10) < 0.1 && Math.abs(seen[0].honey() - 5) < 0.1, "a third of the honey goes: " + h.honey);
                    helper.assertTrue(stage(level, h.pos) == HiveStage.STAGE_6 && wall(level, h.pos) == HiveWall.THINNED
                            && wall(level, h.pos.below()) == HiveWall.THINNED, "its cups gone, its wall thinned, its comb kept: " + level.getBlockState(h.pos));
                    helper.assertTrue(h.swarms == 1 && h.cupsSince == Long.MIN_VALUE, "a new queen, no cups");
                    helper.assertTrue(seen[0].state() == BeeSwarm.POUR, "pouring off the comb: " + seen[0]);
                    seen[0].discard();            // (it would fly to a home outside the test)
                })
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void aSwarmClustersOnALimbThenFliesToItsHome(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Hive h = full(helper, 12, 12);
        BlockPos cluster = limb(helper, 20, 12, false);
        BlockPos home = limb(helper, 48, 40, true);
        ServerPlayer player = playerAt(helper, 30, 25);
        HiveSwarming.go(level, h, HiveSwarming.Why.SWARM, true, cluster, home);
        BeeSwarm first = swarms(helper, h.pos).get(0);
        int[] mostSwarmers = {0};
        helper.onEachTick(() -> {
            for (BeeSwarm s : swarms(helper, h.pos)) {
                mostSwarmers[0] = Math.max(mostSwarmers[0], s.swarmers().size());
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(first.isRemoved() && HiveBook.get(level).at(cluster) != null,
                        "the swarm clusters on the limb: " + first))
                .thenExecute(() -> {
                    Hive c = HiveBook.get(level).at(cluster);
                    helper.assertTrue(c.bivouac && c.comb == 0 && stage(level, cluster) == HiveStage.STAGE_0 && wall(level, cluster) == HiveWall.FULL,
                            "Neon's bivouac, its bees all landed: " + level.getBlockState(cluster));
                    helper.assertTrue(Math.abs(c.bees - 6600) < 50, "with the swarm's bees: " + c.bees);
                    helper.assertTrue(mostSwarmers[0] == BeeSwarm.SWARMERS, "real bees flew in the cloud: " + mostSwarmers[0]);
                    long now = com.antcolonies.colony.Colony.dayTimeAt(level, cluster);
                    helper.assertTrue(c.leaveAt > now + 6000 && c.leaveAt < now + 48000, "it leaves the next morning: in "
                            + (c.leaveAt - now) / 1000.0 + " hours");
                    HiveDefence.provoke(level, cluster, player, false);
                    helper.assertTrue(HiveDefence.swarmOf(level, cluster) == null, "a cluster is gentle");
                    helper.assertTrue(HiveBees.outOf(level, cluster).stream().allMatch(b -> b.role() == com.antcolonies.savanna.animal.HoneyBeeEntity.Role.GUARD),
                            "a cluster sends no foragers");
                    HiveSwarming.go(level, c, HiveSwarming.Why.CLUSTER, true, null, home);   // its morning
                    helper.assertTrue(level.getBlockState(cluster).isAir() && HiveBook.get(level).at(cluster) == null, "the cluster pours off whole");
                })
                .thenWaitUntil(() -> {
                    Hive n = HiveBook.get(level).at(home);
                    helper.assertTrue(n != null && !n.landing && swarms(helper, cluster).isEmpty(), "it flies to its home and lands");
                })
                .thenExecute(() -> {
                    Hive n = HiveBook.get(level).at(home);
                    helper.assertTrue(!n.bivouac && n.comb == 0 && stage(level, home) == HiveStage.STAGE_0 && wall(level, home) == HiveWall.FULL,
                            "a new hive at its home: " + level.getBlockState(home));
                    helper.assertTrue(Math.abs(n.bees - 6600) < 50, "the swarm's bees: " + n.bees);
                    helper.assertTrue(h.bees < 6000 && stage(level, h.pos) == HiveStage.STAGE_6, "the old hive left smaller: " + h.bees);
                })
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aSwarmTakesOverAnEmptyOldComb(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Hive h = full(helper, 12, 12);
        BlockPos old = limb(helper, 50, 50, false);
        String why = HiveBlocks.HANGING_HIVE.get().put(level, old, HiveStage.ABANDONED, Direction.SOUTH, HiveWall.FULL, false);
        helper.assertTrue(why == null && HiveBook.get(level).emptyHomes().contains(old), "an old comb left empty is a home on the book's list");
        helper.assertTrue(HiveHomes.home(level, h.pos, 30, 60, 30, level.getRandom()).equals(old), "the home finder picks the old comb first");
        HiveSwarming.go(level, h, HiveSwarming.Why.SWARM, false, null, old);          // unseen: by the sums at once
        Hive n = HiveBook.get(level).at(old);
        helper.assertTrue(n != null && n.comb == HiveLife.MATURE && stage(level, old) == HiveStage.STAGE_6 && stage(level, old.below()) == HiveStage.STAGE_6,
                "the swarm took the old comb over, its comb kept: " + level.getBlockState(old));
        helper.assertTrue(!HiveBook.get(level).emptyHomes().contains(old), "no longer empty");
        helper.assertTrue(swarms(helper, h.pos).isEmpty(), "unseen, no swarm flew");
        helper.succeed();
    }

    // ---------------------------------------------------------------- tree holes (the tree holes' plan, step 4)

    /**
     * An empty tree hole, facing north, in a trunk pillar of {@code trunk} with its foot at (x, z) of the arena: its upper
     * block. (The hole tests' hive stands in the arena's middle and searches 12 to 22 blocks out, spaced 10 from living
     * hives: a neighbouring arena's holes, combs and hives, 38 and more from the middle, are never in reach.)
     */
    private static BlockPos hole(GameTestHelper helper, int x, int z, BlockState trunk) {
        BlockPos upper = TreeHoleTests.upperIn(TreeHoleTests.pillar(helper, x, z, trunk));
        TreeHoles.put(helper.getLevel(), upper, Direction.NORTH);
        TreeHoleTests.assertHole(helper, upper, Direction.NORTH);
        return upper;
    }

    private static final int NEAR = 12, FAR = 22, SPACED = 10;

    /** Both halves of a young hollow ({@code stage_1}, closed, facing north) of {@code block} at {@code upper}, off the holes' list. */
    private static void assertYoungHollow(GameTestHelper helper, BlockPos upper, Block block, HiveWall wall) {
        ServerLevel level = helper.getLevel();
        BlockState up = level.getBlockState(upper), down = level.getBlockState(upper.below());
        helper.assertTrue(up.is(block) && down.is(block) && HiveBlock.upper(up) && !HiveBlock.upper(down),
                "the hole is not both halves of the hollow: " + up + " over " + down);
        for (BlockState half : new BlockState[] {up, down}) {
            helper.assertTrue(((HiveBlock) block).stage(half) == HiveStage.STAGE_1 && half.getValue(HiveBlock.FACING) == Direction.NORTH
                    && !half.getValue(CavityHiveBlock.OPENED) && half.getValue(HiveBlock.WALL) == wall,
                    "not a young closed hollow facing out with its wall " + wall + ": " + half);
        }
        helper.assertTrue(TreeHoles.get(level).at(upper) == null && !HiveHomes.emptyHole(level, upper), "the hole is still on the holes' list with bees in it");
    }

    /**
     * A swarm seen by a player flies to an empty tree hole (the scouts' pick, there being no old comb) and moves in: it
     * comes down at the hole's mouth on the bark, and both of the hole's blocks become the young hollow (an acacia's in an
     * acacia), off the holes' list, its page with the swarm's bees.
     */
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void aSwarmMovesIntoAnEmptyTreeHole(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Hive h = full(helper, 32, 32);
        BlockPos hole = hole(helper, 32, 50, AcaciaBlocks.UMBRELLA_THORN.trunk().get().defaultBlockState());   // 17 across
        playerAt(helper, 44, 44);
        helper.assertTrue(HiveHomes.cluster(level, h.pos, level.getRandom()) == null, "a cluster spot near the hive: the swarm would hang a day first");
        helper.assertTrue(hole.equals(HiveHomes.home(level, h.pos, NEAR, FAR, SPACED, level.getRandom())), "the home finder does not take the empty hole");
        Vec3 mouth = HiveSwarming.landingPoint(level, hole);
        helper.assertTrue(mouth.distanceTo(new Vec3(hole.getX() + 0.5, hole.getY(), hole.getZ())) < 0.5,
                "the swarm comes down away from the hole's mouth on the bark's north face: " + mouth);
        HiveSwarming.go(level, h, HiveSwarming.Why.SWARM, true, null, hole);
        List<BeeSwarm> flying = swarms(helper, h.pos);
        helper.assertTrue(flying.size() == 1 && hole.equals(flying.get(0).home()), "no swarm flying to the hole: " + flying);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    Hive n = HiveBook.get(level).at(hole);
                    helper.assertTrue(n != null && !n.landing && swarms(helper, h.pos).isEmpty(), "it flies to the hole and moves in");
                })
                .thenExecute(() -> {
                    assertYoungHollow(helper, hole, HiveBlocks.ACACIA_CAVITY_HIVE.get(), HiveWall.FULL);
                    Hive n = HiveBook.get(level).at(hole);
                    helper.assertTrue(n.comb == 0 && !n.bivouac && Math.abs(n.bees - 6600) < 50, "a new hive with the swarm's bees and no comb yet: comb "
                            + n.comb + ", " + n.bees + " bees");
                })
                .thenSucceed();
    }

    /**
     * Where a swarm goes, in order: an empty old comb first (though a hole is nearer), then an empty tree hole (though a
     * limb in a crown is free), then a limb. Unseen it moves in by the sums at once: a baobab's hole becomes a baobab's
     * hollow, both halves, off the holes' list.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void anOldCombBeatsATreeHoleBeatsALimb(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Hive h = full(helper, 32, 32);
        BlockPos old = limb(helper, 52, 32, false);                                                       // 20 across
        helper.assertTrue(HiveBlocks.HANGING_HIVE.get().put(level, old, HiveStage.ABANDONED, Direction.SOUTH, HiveWall.FULL, false) == null, "no old comb");
        BlockPos hole = hole(helper, 32, 50, TreeBlocks.BAOBAB.log().get().defaultBlockState());          // 17
        BlockPos crown = limb(helper, 14, 40, true);                                                      // 19.7
        helper.assertTrue(HiveHomes.freeLimb(level, crown), "the crown's limb is not free");
        helper.assertTrue(old.equals(HiveHomes.home(level, h.pos, NEAR, FAR, SPACED, level.getRandom())), "an empty old comb first");
        HiveBlock.take(level, old);
        helper.assertTrue(hole.equals(HiveHomes.home(level, h.pos, NEAR, FAR, SPACED, level.getRandom())), "then the empty tree hole, before a limb");
        HiveSwarming.go(level, h, HiveSwarming.Why.SWARM, false, null, hole);          // unseen: by the sums at once
        assertYoungHollow(helper, hole, HiveBlocks.BAOBAB_CAVITY_HIVE.get(), HiveWall.FULL);
        Hive n = HiveBook.get(level).at(hole);
        helper.assertTrue(n != null && n.comb == 0 && Math.abs(n.bees - 6600) < 50 && !n.landing, "the swarm's new hive in the hole: "
                + (n == null ? "no page" : n.bees + " bees"));
        helper.assertTrue(swarms(helper, h.pos).isEmpty(), "unseen, no swarm flew");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void theHomeFinderTakesALimbInACrownAwayFromHives(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos crown = limb(helper, 40, 40, true), bare = limb(helper, 40, 20, false);
        helper.assertTrue(HiveHomes.freeLimb(level, crown), "a log with leaves over it is a free limb");
        helper.assertTrue(!HiveHomes.freeLimb(level, bare), "bare wood is not (no crown)");
        BlockPos low = limb(helper, 20, 40, true);
        helper.setBlock(new BlockPos(20, 5, 40), Blocks.STONE);
        helper.assertTrue(!HiveHomes.freeLimb(level, low), "not with a block under it (3 of air needed)");
        BlockPos onLeaves = helper.absolutePos(new BlockPos(41, 9, 40));
        helper.assertTrue(!HiveHomes.freeLimb(level, onLeaves), "never under leaves");
        // an old comb in reach but within the spacing of a living hive is no home
        BlockPos old = limb(helper, 10, 10, false);
        HiveBlocks.HANGING_HIVE.get().put(level, old, HiveStage.ABANDONED, Direction.SOUTH, HiveWall.FULL, false);
        HoneyBeeTests.hanging(helper, 14, 10, HiveStage.STAGE_3, 12);
        BlockPos from = helper.absolutePos(new BlockPos(60, 7, 60));
        helper.assertTrue(!old.equals(HiveHomes.home(level, from, 20, 90, 20, level.getRandom())), "not near a living hive");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aStarvingHiveLeavesWhole(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Hive h = HoneyBeeTests.hanging(helper, 20, 20, HiveStage.STAGE_6, 0);
        h.honey = 0.5;
        h.settledAt = h.time - 10 * 24000L;
        playerAt(helper, 30, 20);
        BlockPos at = h.pos;
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(!swarms(helper, at).isEmpty(), "short of flowers, its store gone: it leaves"))
                .thenExecute(() -> {
                    BeeSwarm s = swarms(helper, at).get(0);
                    helper.assertTrue(HiveBook.get(level).at(at) == null && stage(level, at) == HiveStage.ABANDONED
                            && stage(level, at.below()) == HiveStage.ABANDONED, "every bee gone, the comb left empty: " + level.getBlockState(at));
                    helper.assertTrue(s.allSlots() && s.colony() > 10000, "the whole colony in the swarm: " + s);
                    helper.assertTrue(HiveBook.get(level).emptyHomes().contains(at), "an old home for a later swarm");
                    s.discard();
                })
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void aFireDrivesAHiveOutAtAnyHour(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        ServerLevel level = helper.getLevel();
        // the hive at the east edge of its chunk, the fire 3 blocks on in the next chunk (stage 7)
        int x = 5;
        while ((helper.absolutePos(new BlockPos(x, 0, 0)).getX() & 15) != 15) {
            x++;
        }
        Hive h = full(helper, x, 20);
        playerAt(helper, x + 10, 20);
        BlockPos at = h.pos;
        BlockPos fire = new BlockPos(x + 3, FLOOR + 1, 20), fireAt = helper.absolutePos(fire);
        helper.setBlock(fire.below(), Blocks.NETHERRACK);
        helper.setBlock(fire, Blocks.FIRE);
        // first the fire's chunk not made yet: the hive's own chunk is, but its turn waits for the land round it (its
        // fire check read a chunk still being made and froze the server 1.6 s on stage 7's flight run)
        LandReady.pretendNotReadyForTests(fireAt, 0, true);
        helper.startSequence()
                .thenIdle(100)
                .thenExecute(() -> {
                    boolean waited = swarms(helper, at).isEmpty() && HiveBook.get(level).at(at) == h;
                    LandReady.pretendNotReadyForTests(fireAt, 0, false);
                    helper.assertTrue(waited, "the land round it not all made: the hive waits for its turn");
                })
                .thenWaitUntil(() -> helper.assertTrue(!swarms(helper, at).isEmpty(), "a fire 3 blocks off: out at once, at night too"))
                .thenExecute(() -> {
                    helper.assertTrue(HiveBook.get(level).at(at) == null && stage(level, at) == HiveStage.ABANDONED, "its comb left empty");
                    swarms(helper, at).forEach(Entity::discard);
                    helper.setBlock(fire, Blocks.AIR);
                })
                .thenSucceed();
    }

    /** The log over a comb chopped by a player: the hive is angry at them, and its colony flies off whole, its wax left (review R20-18). */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aCombWhoseLogIsChoppedSendsItsColonyOff(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        BlockPos at = full(helper, 20, 20).pos;
        playerAt(helper, 24, 20).gameMode.destroyBlock(at.above());
        helper.assertTrue(level.getBlockState(at).isAir() && level.getBlockState(at.below()).isAir() && HiveBook.get(level).at(at) == null,
                "the comb still hangs with no log: " + level.getBlockState(at));
        var angry = HiveDefence.swarmOf(level, at);
        List<BeeSwarm> off = swarms(helper, at);
        int wax = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(at).inflate(3),
                e -> e.getItem().is(net.minecraft.world.item.Items.HONEYCOMB)).stream().mapToInt(e -> e.getItem().getCount()).sum();
        if (angry != null) {
            angry.discard();
        }
        off.forEach(Entity::discard);                 // (it would fly to a home outside the test)
        helper.assertTrue(angry != null, "the hive did not mind its log being chopped");
        helper.assertTrue(off.size() == 1 && off.get(0).colony() > 11000, "its colony did not fly off whole: " + off);
        helper.assertTrue(wax == 6, "its comb left " + wax + " honeycomb, not 6");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void robbedTooOftenAHiveLeaves(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Hive h = HoneyBeeTests.hanging(helper, 20, 20, HiveStage.STAGE_6, WOODLAND);
        h.honey = 15;
        playerAt(helper, 30, 20);
        BlockPos at = h.pos;
        for (int i = 0; i < 5; i++) {
            HiveHarvest.take(level, at, HiveHarvest.Take.COMB, null);
        }
        helper.assertTrue(h.cuts == 5 && h.robbed >= 4.99, "five cuts counted: " + h.robbed);
        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> helper.assertTrue(HiveBook.get(level).at(at) == h && swarms(helper, at).isEmpty(), "five cuts at once: it stays"))
                .thenExecute(() -> {
                    HiveHarvest.take(level, at, HiveHarvest.Take.COMB, null);
                    HiveHarvest.take(level, at, HiveHarvest.Take.COMB, null);
                })
                .thenWaitUntil(() -> helper.assertTrue(!swarms(helper, at).isEmpty(), "two more (six within the day): it leaves"))
                .thenExecute(() -> {
                    helper.assertTrue(stage(level, at) == HiveStage.ABANDONED, "its comb left empty");
                    swarms(helper, at).forEach(Entity::discard);
                })
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aSwarmInTheAirAsTheWorldClosesSettlesByTheSums(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Hive h = full(helper, 12, 12);
        BlockPos home = limb(helper, 50, 50, true);
        playerAt(helper, 30, 30);
        HiveSwarming.go(level, h, HiveSwarming.Why.SWARM, true, null, home);
        BeeSwarm s = swarms(helper, h.pos).get(0);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(s.state() == BeeSwarm.MILL || s.state() == BeeSwarm.FLY, "in the air: " + s))
                .thenExecute(() -> s.settleNow(level))
                .thenExecute(() -> {
                    Hive n = HiveBook.get(level).at(home);
                    helper.assertTrue(n != null && stage(level, home) == HiveStage.STAGE_0 && Math.abs(n.bees - 6600) < 50,
                            "settled at its home by the sums: " + level.getBlockState(home) + ", " + (n == null ? "no page" : n.bees));
                })
                .thenSucceed();
    }
}
