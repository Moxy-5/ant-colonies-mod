package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.AngryBeeSwarm;
import com.antcolonies.savanna.animal.HoneyBeeEntity;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBees;
import com.antcolonies.savanna.bee.HiveDefence;
import com.antcolonies.savanna.bee.HiveSlots;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The hive defends (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 4; {@link HiveDefence},
 * {@link AngryBeeSwarm}, {@code BeeDefender}): a hit erupts it (its wall thinned, its swarm out, its stingers); a player
 * too near is warned and, staying, erupts it; walking off calms it; a creative player is stung but never hurt; a
 * spectator never angers it; an arrow and a blast anger it; the chase ends past 50 blocks and over water, and the wall
 * fills again at home, touchy; stings come at the rhythm and each stinger dies; the cap of 10 with stingers first; a
 * broken hive's swarm chases, then is gone. The hives here are mature combs (120 bees fly), hung at (5, 7, 6).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class HiveDefenceTests {
    private static final int FLOOR = 1;

    private static void floor(GameTestHelper helper, int size) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                helper.setBlock(new BlockPos(x, FLOOR, z), Blocks.GRASS_BLOCK);
            }
        }
    }

    /** A mature comb under a log at (x, 8, z): its upper block at (x, 7, z), its lower at (x, 6, z). */
    private static Hive mature(GameTestHelper helper, int x, int z) {
        return HoneyBeeTests.hanging(helper, x, z, HiveStage.STAGE_6, 12);
    }

    /** Poppies in a patch on the floor (x0..x1, z0..z1): flowers for the calm hives' foragers. */
    private static void poppies(GameTestHelper helper, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, FLOOR + 1, z)), Blocks.POPPY.defaultBlockState(),
                        net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * A still mob as a target (the films' kind): no mind, kept where it is put; at least 3 blocks in from the arena's
     * edge (its stingers circle 0.9 to 1.5 round its head, and the test's barrier wall at the edge would stop them).
     */
    private static Mob still(GameTestHelper helper, EntityType<? extends Mob> type, int x, int z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new BlockPos(x, FLOOR + 1, z));
        mob.setPersistenceRequired();
        return mob;
    }

    /** A mock player (Minecraft's own counts as creative): near enough for its hives' bees to come out, never too near. */
    private static ServerPlayer playerAt(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos at = helper.absolutePos(BlockPos.ZERO);
        player.moveTo(at.getX() + x, at.getY() + y, at.getZ() + z, 0, 0);
        return player;
    }

    private static HiveWall wall(GameTestHelper helper, Hive h) {
        return helper.getLevel().getBlockState(h.pos).getValue(HiveBlock.WALL);
    }

    private static List<HoneyBeeEntity> defenders(GameTestHelper helper, Hive h) {
        List<HoneyBeeEntity> out = new ArrayList<>();
        for (HoneyBeeEntity b : HiveBees.outOf(helper.getLevel(), h.pos)) {
            if (b.role() == HoneyBeeEntity.Role.DEFENDER) {
                out.add(b);
            }
        }
        return out;
    }

    private static int launchers(GameTestHelper helper, Hive h) {
        BlockState s = helper.getLevel().getBlockState(h.pos);
        return HiveSlots.launchers((HiveBlock) s.getBlock(), s).length;
    }

    private static void teleport(GameTestHelper helper, Mob mob, int x, int z) {
        BlockPos at = helper.absolutePos(new BlockPos(x, FLOOR + 1, z));
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
    }

    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aHitErupts(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = mature(helper, 5, 6);
        Mob pig = still(helper, EntityType.PIG, 5, 3);
        playerAt(helper, 9.5, FLOOR + 1, 1.5);
        int bees = launchers(helper, h);
        HiveDefence.provoke(level, h.pos, pig, false);
        AngryBeeSwarm swarm = HiveDefence.swarmOf(level, h.pos);
        helper.assertTrue(swarm != null && HiveDefence.mood(level, h.pos) == HiveDefence.Mood.ANGRY, "a hit erupts the hive at once");
        helper.assertTrue(swarm.state() == AngryBeeSwarm.POUR && swarm.bees() == bees && bees > 100,
                "a mature comb's launch bees (119 of its 229) pour off it: " + swarm + " of " + bees);
        helper.assertTrue(wall(helper, h) == HiveWall.THINNED
                && level.getBlockState(h.pos.below()).getValue(HiveBlock.WALL) == HiveWall.THINNED, "its wall thins in both blocks");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(swarm.state() == AngryBeeSwarm.CHASE, "it pours, then chases: " + swarm))
                .thenWaitUntil(() -> helper.assertTrue(defenders(helper, h).size() == HiveBees.DEFENDERS,
                        "4 stingers come out of the swarm: " + defenders(helper, h)))
                .thenExecute(() -> helper.assertTrue(swarm.bees() <= bees - HiveBees.DEFENDERS,
                        "each stinger is a bee fewer in the cloud: " + swarm))
                .thenExecuteAfter(90, () -> helper.assertTrue(wall(helper, h) == HiveWall.THINNED,
                        "the hive book (every 2 s) leaves its wall thinned while its swarm is out"))
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aPlayerTooNearIsWarnedAndStayingEruptsItCreativeUnhurt(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = mature(helper, 5, 6);
        // a ledge beside the comb, the player on it 1.7 blocks from the comb's middle: within 3, not within 1.5
        helper.setBlock(new BlockPos(5, 5, 4), Blocks.STONE);
        ServerPlayer player = playerAt(helper, 5.5, 6, 4.5);
        float health = player.getHealth();
        long[] warnedAt = {-1}, eruptedAt = {-1};
        helper.onEachTick(() -> {
            HiveDefence.Mood m = HiveDefence.mood(level, h.pos);
            if (m == HiveDefence.Mood.WARNING && warnedAt[0] < 0) {
                warnedAt[0] = level.getGameTime();
            }
            if (m == HiveDefence.Mood.ANGRY && eruptedAt[0] < 0) {
                eruptedAt[0] = level.getGameTime();
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(warnedAt[0] >= 0, "a player within 3 blocks is warned"))
                .thenExecute(() -> {
                    AngryBeeSwarm swarm = HiveDefence.swarmOf(level, h.pos);
                    helper.assertTrue(swarm != null && swarm.state() == AngryBeeSwarm.WARN && swarm.bees() == AngryBeeSwarm.WARN_BEES,
                            "the warning: 20 guards: " + swarm);
                    helper.assertTrue(wall(helper, h) == HiveWall.FULL, "the wall stays full in the warning");
                })
                .thenWaitUntil(() -> helper.assertTrue(eruptedAt[0] >= 0, "staying, it erupts"))
                .thenExecute(() -> {
                    long waited = eruptedAt[0] - warnedAt[0];
                    helper.assertTrue(waited >= HiveDefence.WARN_TICKS - 10 && waited <= HiveDefence.WARN_TICKS + 10,
                            "it erupts at the warning's end (5 s), after " + waited + " ticks");
                    AngryBeeSwarm swarm = HiveDefence.swarmOf(level, h.pos);
                    helper.assertTrue(swarm != null && swarm.warned() == AngryBeeSwarm.WARN_BEES && swarm.erupted(),
                            "the warning's guards go on into the eruption: " + swarm);
                })
                .thenWaitUntil(() -> {
                    AngryBeeSwarm swarm = HiveDefence.swarmOf(level, h.pos);
                    helper.assertTrue(swarm != null && swarm.stings() >= 2, "it stings the player: " + swarm);
                })
                .thenExecute(() -> helper.assertTrue(player.getHealth() == health && !player.hasEffect(net.minecraft.world.effect.MobEffects.POISON),
                        "a creative player is stung but never hurt: " + player.getHealth()))
                .thenSucceed();
    }

    /**
     * A closed hollow is a tree hole with its combs inside (the tree holes' plan, step 3): its alarm is felt from the
     * middle of its hole's opening on the bark, so a player on a ledge 2 blocks in front of the hole is warned, and its
     * angry swarm pours out of the hole over the bees round it (as many as its colony inside launches).
     */
    /** The log over a warning hive chopped: its hive is gone, and its guards go too instead of following for good. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void theGuardsGoWhenTheirHiveIsGoneMidWarning(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = mature(helper, 5, 6);
        helper.setBlock(new BlockPos(5, 5, 4), Blocks.STONE);
        playerAt(helper, 5.5, 6, 4.5);
        AngryBeeSwarm[] guards = {null};
        helper.startSequence()
                .thenWaitUntil(() -> {
                    guards[0] = HiveDefence.swarmOf(level, h.pos);
                    helper.assertTrue(guards[0] != null && guards[0].state() == AngryBeeSwarm.WARN, "a player within 3 blocks is warned");
                })
                .thenExecute(() -> {
                    h.bees = 0;      // (or it flies off to a home outside the test)
                    level.setBlockAndUpdate(h.pos.above(), Blocks.AIR.defaultBlockState());
                })
                .thenWaitUntil(() -> helper.assertTrue(guards[0].isRemoved(), "the guards are still out: " + guards[0]))
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void aClosedHollowsAlarmIsFeltFromItsHolesMouth(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(6, FLOOR + 1, 7));
        for (int y = 0; y < 6; y++) {
            level.setBlockAndUpdate(foot.above(y), Blocks.ACACIA_LOG.defaultBlockState());
        }
        BlockPos upper = foot.above(3);
        helper.assertTrue(com.antcolonies.savanna.registry.HiveBlocks.ACACIA_CAVITY_HIVE.get().put(level, upper, HiveStage.STAGE_6,
                net.minecraft.core.Direction.NORTH, HiveWall.FULL, false) == null, "a hollow in the trunk");
        Hive h = HoneyBeeTests.feed(helper, upper, 0);
        Vec3 middle = HiveDefence.middle(level, upper);
        helper.assertTrue(Math.abs(middle.x - (upper.getX() + 0.5)) < 1.0E-3 && Math.abs(middle.z - upper.getZ()) < 1.0E-3
                && Math.abs(middle.y - (upper.getY() + 1 / 16.0)) < 1.0E-3,
                "felt from the hole's mouth (on the bark facing north, a pixel over the upper block's floor): " + middle + ", the hollow at " + upper);
        int stage6 = HiveSlots.launched(HiveSlots.cavity("stage_6", true).length);
        helper.assertTrue(launchers(helper, h) == stage6, "its swarm is as many as its combs inside launch: " + launchers(helper, h) + " of " + stage6);
        helper.setBlock(new BlockPos(6, FLOOR + 3, 4), Blocks.STONE);       // a ledge 2 blocks in front of the hole
        playerAt(helper, 6.5, FLOOR + 4, 4.5);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(HiveDefence.mood(level, upper) == HiveDefence.Mood.WARNING,
                        "a player 2.2 blocks from the hole's mouth is warned: " + HiveDefence.mood(level, upper)))
                .thenExecute(() -> {
                    AngryBeeSwarm swarm = HiveDefence.swarmOf(level, upper);
                    helper.assertTrue(swarm != null && swarm.state() == AngryBeeSwarm.WARN && swarm.bees() == AngryBeeSwarm.WARN_BEES,
                            "the warning: 20 guards off the hole: " + swarm);
                })
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void walkingOffInTheWarningCalmsIt(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = mature(helper, 5, 6);
        helper.setBlock(new BlockPos(5, 5, 4), Blocks.STONE);
        ServerPlayer player = playerAt(helper, 5.5, 6, 4.5);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(HiveDefence.mood(level, h.pos) == HiveDefence.Mood.WARNING, "warned"))
                .thenExecuteAfter(20, () -> {
                    BlockPos away = helper.absolutePos(new BlockPos(5, FLOOR + 1, 14));
                    player.moveTo(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
                })
                .thenWaitUntil(() -> helper.assertTrue(HiveDefence.swarmOf(level, h.pos) == null && HiveDefence.mood(level, h.pos) == null,
                        "walked off, its guards go back in and it calms: " + HiveDefence.mood(level, h.pos)))
                .thenExecute(() -> helper.assertTrue(wall(helper, h) == HiveWall.FULL, "its wall never thinned"))
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aSpectatorNeverAngersIt(GameTestHelper helper) {
        floor(helper, 12);
        ServerLevel level = helper.getLevel();
        Hive h = mature(helper, 5, 6);
        Player spectator = helper.makeMockPlayer(GameType.SPECTATOR);
        HiveDefence.provoke(level, h.pos, spectator, false);
        helper.assertTrue(HiveDefence.mood(level, h.pos) == null && HiveDefence.swarmOf(level, h.pos) == null,
                "a spectator (the film's camera) never angers a hive");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void anArrowAndABlastAngerIt(GameTestHelper helper) {
        floor(helper, 16);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive shot = mature(helper, 4, 6), blasted = mature(helper, 12, 6);
        ServerPlayer player = playerAt(helper, 8.5, FLOOR + 1, 1.5);
        // an arrow of the player's at the first comb
        Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), null);
        Vec3 from = Vec3.atCenterOf(shot.pos).add(0, 0, -4);
        arrow.moveTo(from.x, from.y, from.z);
        arrow.shoot(0, 0, 1, 1.5F, 0.0F);
        level.addFreshEntity(arrow);
        // a blast 4 blocks from the second (no block broken)
        Vec3 blast = Vec3.atCenterOf(blasted.pos).add(0, -4, 0);
        level.explode(null, blast.x, blast.y, blast.z, 1.0F, Level.ExplosionInteraction.NONE);
        helper.assertTrue(HiveDefence.mood(level, blasted.pos) == HiveDefence.Mood.ANGRY, "a blast within 6 blocks erupts it");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(HiveDefence.mood(level, shot.pos) == HiveDefence.Mood.ANGRY,
                        "an arrow into the comb erupts it"))
                .thenExecute(() -> {
                    helper.assertTrue(HiveDefence.swarmOf(level, shot.pos).targetId() == player.getId(), "at the archer");
                    helper.assertTrue(HiveDefence.swarmOf(level, blasted.pos).targetId() == player.getId(), "at the player nearest the blast");
                })
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void theChaseEndsPast50BlocksAndTheWallFillsAtHomeTouchy(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = mature(helper, 5, 6);
        Mob pig = still(helper, EntityType.PIG, 5, 3);
        playerAt(helper, 9.5, FLOOR + 1, 1.5);
        HiveDefence.provoke(level, h.pos, pig, false);
        AngryBeeSwarm swarm = HiveDefence.swarmOf(level, h.pos);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(swarm.state() == AngryBeeSwarm.CHASE, "chasing: " + swarm))
                .thenExecute(() -> teleport(helper, pig, 60, 60))               // 77 blocks off
                .thenWaitUntil(() -> helper.assertTrue(swarm.state() >= AngryBeeSwarm.HOME, "past 50 blocks it goes home: " + swarm))
                .thenWaitUntil(() -> helper.assertTrue(swarm.isRemoved() && HiveDefence.mood(level, h.pos) == HiveDefence.Mood.TOUCHY,
                        "its bees back on the comb, the hive touchy: " + swarm + " " + HiveDefence.mood(level, h.pos)))
                .thenExecute(() -> {
                    helper.assertTrue(wall(helper, h) == HiveWall.FULL, "its wall full again");
                    helper.assertTrue(defenders(helper, h).isEmpty(), "its stingers gone with the chase: " + defenders(helper, h));
                    // touchy: a player too near now erupts it with no warning
                    helper.setBlock(new BlockPos(5, 5, 4), Blocks.STONE);
                    playerAt(helper, 5.5, 6, 4.5);
                })
                .thenWaitUntil(() -> helper.assertTrue(HiveDefence.mood(level, h.pos) == HiveDefence.Mood.ANGRY,
                        "touchy, it erupts at once: " + HiveDefence.mood(level, h.pos)))
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void itWaitsOverTheWaterForADiverThenGoesHome(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = mature(helper, 5, 6);
        // a pool two deep with walls round it
        for (int x = 8; x <= 10; x++) {
            for (int z = 0; z <= 2; z++) {
                for (int y = FLOOR + 1; y <= FLOOR + 2; y++) {
                    helper.setBlock(new BlockPos(x, y, z), x == 9 && z == 1 ? Blocks.WATER : Blocks.STONE);
                }
            }
        }
        helper.setBlock(new BlockPos(9, FLOOR, 1), Blocks.STONE);
        Mob pig = still(helper, EntityType.PIG, 5, 3);
        playerAt(helper, 2.5, FLOOR + 1, 1.5);
        HiveDefence.provoke(level, h.pos, pig, false);
        AngryBeeSwarm swarm = HiveDefence.swarmOf(level, h.pos);
        long[] waited = {-1};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(swarm.state() == AngryBeeSwarm.CHASE, "chasing: " + swarm))
                .thenExecute(() -> {
                    BlockPos in = helper.absolutePos(new BlockPos(9, FLOOR + 1, 1));
                    pig.moveTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5);
                })
                .thenWaitUntil(() -> helper.assertTrue(swarm.state() == AngryBeeSwarm.WAIT, "its target under water, it waits: " + swarm))
                .thenExecute(() -> waited[0] = level.getGameTime())
                .thenWaitUntil(() -> helper.assertTrue(swarm.state() >= AngryBeeSwarm.HOME, "then home: " + swarm))
                .thenExecute(() -> {
                    long w = level.getGameTime() - waited[0];
                    helper.assertTrue(w >= AngryBeeSwarm.WAIT_TICKS - 5, "it waited " + w + " ticks (5 s)");
                })
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void stingsComeAtTheRhythmAndEachStingerDies(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = mature(helper, 5, 6);
        Mob villager = still(helper, EntityType.VILLAGER, 5, 3);
        float health = villager.getHealth();
        playerAt(helper, 9.5, FLOOR + 1, 1.5);
        HiveDefence.provoke(level, h.pos, villager, false);
        AngryBeeSwarm swarm = HiveDefence.swarmOf(level, h.pos);
        List<Long> stingTimes = new ArrayList<>();
        Map<Integer, HoneyBeeEntity> seen = new HashMap<>();
        Set<Integer> dead = new HashSet<>();
        int[] last = {0};
        helper.onEachTick(() -> {
            if (swarm.isRemoved()) {
                return;
            }
            for (HoneyBeeEntity b : defenders(helper, h)) {
                seen.put(b.getId(), b);
            }
            for (HoneyBeeEntity b : seen.values()) {
                if (!b.isAlive() || b.isRemoved()) {
                    dead.add(b.getId());
                }
            }
            if (swarm.stings() > last[0]) {
                last[0] = swarm.stings();
                stingTimes.add(level.getGameTime());
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(stingTimes.size() >= 4, "4 stings: " + stingTimes + " " + swarm))
                .thenExecuteAfter(30, () -> {
                    // handed out every 2.5 s, one on its way at a time; each stinger's flight to its spot (15 to 30 ticks)
                    // moves its hit: never two close together, about one every 2.5 s
                    for (int i = 1; i < stingTimes.size(); i++) {
                        long gap = stingTimes.get(i) - stingTimes.get(i - 1);
                        helper.assertTrue(gap >= 30, "never two stings close together at a still target: " + stingTimes);
                    }
                    double mean = (stingTimes.get(stingTimes.size() - 1) - stingTimes.get(0)) / (double) (stingTimes.size() - 1);
                    helper.assertTrue(mean >= 45 && mean <= 90, "about one sting every 2.5 s: " + stingTimes);
                    helper.assertTrue(villager.getHealth() < health - 3, "a still target is hurt: " + villager.getHealth());
                    helper.assertTrue(dead.size() >= stingTimes.size(), "each stinger dies: " + dead.size() + " dead for "
                            + stingTimes.size() + " stings");
                    helper.assertTrue(defenders(helper, h).size() <= HiveBees.DEFENDERS, "never more than 4 stingers");
                })
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true, batch = "bee_cap_angry")
    public static void theCapOfTenNearAPlayerWithStingersFirst(GameTestHelper helper) {
        floor(helper, 16);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive angry = mature(helper, 4, 6), calm = mature(helper, 12, 6);
        poppies(helper, 1, 14, 11, 14);
        HoneyBeeTests.feed(helper, angry.pos, 12);
        HoneyBeeTests.feed(helper, calm.pos, 12);
        Mob pig = still(helper, EntityType.PIG, 4, 3);
        playerAt(helper, 10.5, FLOOR + 1, 1.5);         // the calm hive the nearer: it gets its 8 first
        helper.onEachTick(() -> {
            int out = HiveBees.outOf(level, angry.pos).size() + HiveBees.outOf(level, calm.pos).size();
            helper.assertTrue(out <= HiveBees.CAP, "at most 10 bees out near the player: " + out);
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(HiveBees.outOf(level, calm.pos).size() >= 6, "the calm hive's bees out first"))
                .thenExecute(() -> HiveDefence.provoke(level, angry.pos, pig, false))
                .thenWaitUntil(() -> helper.assertTrue(defenders(helper, angry).size() == HiveBees.DEFENDERS,
                        "the angry hive gets its 4 stingers, the calm hive's bees called home for them: "
                                + defenders(helper, angry) + " and " + HiveBees.outOf(level, calm.pos).size() + " calm"))
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aBrokenHivesSwarmChasesThenIsGone(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = mature(helper, 5, 6);
        Mob pig = still(helper, EntityType.PIG, 5, 3);
        playerAt(helper, 9.5, FLOOR + 1, 1.5);
        HiveDefence.provoke(level, h.pos, pig, false);
        AngryBeeSwarm swarm = HiveDefence.swarmOf(level, h.pos);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(swarm.state() == AngryBeeSwarm.CHASE, "chasing: " + swarm))
                .thenExecute(() -> HiveBlock.take(level, h.pos))
                .thenExecuteAfter(40, () -> helper.assertTrue(swarm.state() == AngryBeeSwarm.CHASE,
                        "its hive broken, it still chases: " + swarm))
                .thenExecute(() -> teleport(helper, pig, 60, 60))
                .thenWaitUntil(() -> helper.assertTrue(swarm.isRemoved(), "the chase over, a swarm with no hive rises and is gone: " + swarm))
                .thenWaitUntil(() -> helper.assertTrue(defenders(helper, h).isEmpty(), "its stingers too"))
                .thenWaitUntil(() -> helper.assertTrue(HiveDefence.mood(level, h.pos) == null, "nothing angry left"))
                .thenSucceed();
    }

    /**
     * What an angry hive costs the server a tick (the plan's part G): a mature hive's swarm chasing a still villager (never
     * hurt, so the chase goes on), its 4 stingers coming and going, beside four calm mature hives near the same player.
     * Written to the log as {@code [bee cost] angry}.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "bee_cost_angry")
    public static void whatAnAngryHiveCosts(GameTestHelper helper) {
        floor(helper, 16);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive angry = mature(helper, 4, 6);
        Hive[] calm = {mature(helper, 8, 6), mature(helper, 12, 6), mature(helper, 8, 12), mature(helper, 12, 12)};
        Mob villager = still(helper, EntityType.VILLAGER, 4, 3);
        villager.setInvulnerable(true);
        playerAt(helper, 8.5, FLOOR + 1, 1.5);
        long[] began = {0L}, spent = {0L};
        boolean[] on = {false};
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Pre> pre = e -> {
            if (on[0] && (e.getEntity() instanceof HoneyBeeEntity || e.getEntity() instanceof AngryBeeSwarm)) {
                began[0] = System.nanoTime();
            }
        };
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Post> post = e -> {
            if (began[0] != 0L && (e.getEntity() instanceof HoneyBeeEntity || e.getEntity() instanceof AngryBeeSwarm)) {
                spent[0] += System.nanoTime() - began[0];
                began[0] = 0L;
            }
        };
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Pre.class, pre);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Post.class, post);
        HiveDefence.provoke(level, angry.pos, villager, false);
        AngryBeeSwarm swarm = HiveDefence.swarmOf(level, angry.pos);
        int[] tick = {0}, bees = {0};
        final int fill = 100, measure = 1000;
        helper.onEachTick(() -> {
            int t = ++tick[0];
            if (t == fill) {
                on[0] = true;
                HiveBees.spent();
            }
            if (on[0]) {
                bees[0] += HiveBees.outOf(level, angry.pos).size();
                for (Hive h : calm) {
                    bees[0] += HiveBees.outOf(level, h.pos).size();
                }
            }
            if (t == fill + measure) {
                on[0] = false;
                bus.unregister(pre);
                bus.unregister(post);
                double ms = spent[0] / 1.0e6 / measure, sending = HiveBees.spent() / 1.0e6 / measure, out = bees[0] / (double) measure;
                SavannaMod.LOGGER.info("[bee cost] angry: a swarm of {} ({} stings) and {} real bees out on average cost {} ms a tick;"
                        + " the hives' sending {} ms a tick", swarm.bees(), swarm.stings(), String.format("%.1f", out),
                        String.format("%.4f", ms), String.format("%.4f", sending));
                helper.assertTrue(!swarm.isRemoved() && swarm.state() == AngryBeeSwarm.CHASE, "still chasing: " + swarm);
                helper.assertTrue(ms + sending < 2.0, "an angry hive costs " + String.format("%.3f", ms + sending) + " ms a tick");
                helper.succeed();
            }
        });
    }
}
