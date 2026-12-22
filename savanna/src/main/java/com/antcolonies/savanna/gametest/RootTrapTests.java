package com.antcolonies.savanna.gametest;

import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.BuffaloEntity;
import com.antcolonies.savanna.animal.HippoEntity;
import com.antcolonies.savanna.animal.LionEntity;
import com.antcolonies.savanna.animal.MonitorEntity;
import com.antcolonies.savanna.animal.OtterEntity;
import com.antcolonies.savanna.animal.ScrubHareEntity;
import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.antcolonies.savanna.block.FigRootBlock;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.TreeBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The root-step trap (BUGS 567, found 2026-12-04 from the player report of a rock python pinned at a sycamore fig's foot):
 * Minecraft's ground route finder reads a square's floor only from the block under it, so a low root step lying on top of
 * a full block counts as a one-block climb when it is 1.3 blocks (a fig's low step, 5 px). In the report's place 89 of the
 * fig's 126 root steps were such a climb from some side. Every land animal is sent across one scene: a band of dirt
 * blocks two deep and five wide (a tree foot's size), each topped by a fig's low root step, across its way, with open
 * ground round both ends. It must get to the far side (over or round) and never stand pressed against the band.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class RootTrapTests {
    /** The ground's top block (relative y), and where feet stand on it. */
    static final int GROUND = 1, FEET = 2;
    /** The band: dirt at feet height from x {@link #BAND_X} two deep, z from {@link #BAND_Z0} to {@link #BAND_Z1}, root steps on it. */
    static final int BAND_X = 18, BAND_DEEP = 2, BAND_Z0 = 18, BAND_Z1 = 22;
    /**
     * Where each animal starts and is sent to (relative; 7 blocks apart, the way round the band's end under 10: a route
     * is never longer than the animal's follow range, the cricket's and the shield bug's 12).
     */
    static final double START_X = 15.5, GOAL_X = 22.5, MIDDLE_Z = 20.5;
    /** It has got by once it stands past the band this near the goal (blocks: a wide body's route ends at its box's corner). */
    static final double THERE = 2.5;
    /** The fig's low root step's height (blocks). */
    static final double ROOT = 5.0 / 16.0;
    /**
     * Pressed against the band without getting on (under 0.02 blocks a tick: sliding along it is not pressing) this long in
     * a row, it counts as pinned (ticks); a pass may press at most {@link #BRUSH} in a row.
     */
    static final int PINNED = 100, BRUSH = 40;

    /** Lays a flat grass field and the band of root-topped dirt across it. */
    static void scene(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 40; x++) {
            for (int z = 6; z <= 34; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
        for (int x = BAND_X; x < BAND_X + BAND_DEEP; x++) {
            for (int z = BAND_Z0; z <= BAND_Z1; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 1, z)),
                        TreeBlocks.FIG_ROOT.get().defaultBlockState().setValue(FigRootBlock.LOW, true), 2);
            }
        }
    }

    /**
     * Sends it from the start to the goal at {@code pace} (its route's speed setting) and measures: whether a route asked
     * for the band's top, whether it stood on it or went round its end, and how long it pressed against it. Fails at once
     * when it is pinned ({@link #PINNED} ticks pressed in a row); passes once it stands past the band by the goal having
     * pressed no more than {@link #BRUSH} ticks in a row.
     */
    static void across(GameTestHelper helper, PathfinderMob mob, double pace, String who) {
        ServerLevel level = helper.getLevel();
        Vec3 origin = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO));
        int topY = helper.absolutePos(new BlockPos(0, FEET + 1, 0)).getY();
        double feetY = origin.y + FEET;
        AABB band = new AABB(origin.x + BAND_X, feetY, origin.z + BAND_Z0, origin.x + BAND_X + BAND_DEEP, feetY + 1.0 + ROOT,
                origin.z + BAND_Z1 + 1);
        Vec3 goal = origin.add(GOAL_X, FEET, MIDDLE_Z);
        boolean[] routedOver = {false}, wentOver = {false}, wentRound = {false};
        int[] press = {0}, longest = {0}, pressed = {0}, sends = {0};
        double[] highest = {feetY};
        Vec3[] last = {mob.position()};
        long[] reached = {-1};
        String[] pinned = {null};
        helper.onEachTick(() -> {
            if (reached[0] >= 0 || pinned[0] != null) {
                return;
            }
            Vec3 rel = mob.position().subtract(origin);
            boolean overBand = rel.x > BAND_X - 0.5 && rel.x < BAND_X + BAND_DEEP + 0.5;
            if (overBand && rel.z > BAND_Z0 - 0.5 && rel.z < BAND_Z1 + 1.5) {
                highest[0] = Math.max(highest[0], mob.getY());
            }
            wentOver[0] |= mob.onGround() && mob.getY() > feetY + 1.0 + ROOT - 0.05 && band.inflate(0.3, 0.0, 0.3).contains(mob.position().add(0, 0.01, 0));
            wentRound[0] |= overBand && (rel.z < BAND_Z0 || rel.z > BAND_Z1 + 1);
            Path path = mob.getNavigation().getPath();
            if (path != null) {
                for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
                    Node n = path.getNode(i);
                    routedOver[0] |= n.y == topY;
                }
            }
            double moved = mob.position().subtract(last[0]).horizontalDistance();
            last[0] = mob.position();
            boolean against = mob.horizontalCollision && moved < 0.02 && mob.getY() < feetY + 1.0 && mob.getBoundingBox().inflate(0.2).intersects(band);
            press[0] = against ? press[0] + 1 : 0;
            pressed[0] += against ? 1 : 0;
            longest[0] = Math.max(longest[0], press[0]);
            if (rel.x > BAND_X + BAND_DEEP + 0.5 && mob.position().subtract(goal).horizontalDistance() < THERE && mob.onGround()
                    && Math.abs(mob.getY() - feetY) < 0.1) {
                reached[0] = helper.getTick();
                mob.getNavigation().stop();
                return;
            }
            if (press[0] >= PINNED) {
                pinned[0] = String.format("%s is pinned against the root step at %.2f %.2f %.2f, pressed %d ticks in a row; %s", who,
                        rel.x, rel.y, rel.z, press[0], measures(routedOver[0], wentOver[0], wentRound[0], longest[0], pressed[0], sends[0], highest[0] - feetY));
                SavannaMod.LOGGER.info("[roottrap] {}", pinned[0]);
                return;
            }
            if (mob.getNavigation().isDone()) {
                sends[0]++;
                mob.getNavigation().moveTo(goal.x, goal.y, goal.z, pace);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(pinned[0] == null, String.valueOf(pinned[0]));
            Vec3 rel = mob.position().subtract(origin);
            String m = measures(routedOver[0], wentOver[0], wentRound[0], longest[0], pressed[0], sends[0], highest[0] - feetY);
            helper.assertTrue(reached[0] >= 0, String.format("%s has not got to the far side yet: at %.2f %.2f %.2f; %s", who, rel.x, rel.y, rel.z, m));
            helper.assertTrue(longest[0] <= BRUSH, who + " pressed against the root step " + longest[0] + " ticks in a row before getting by; " + m);
            SavannaMod.LOGGER.info("[roottrap] {} got by in {} ticks; {}", who, reached[0], m);
        });
    }

    private static String measures(boolean routedOver, boolean wentOver, boolean wentRound, int longest, int pressed, int sends, double highest) {
        return String.format("routed over the band %s, stood on it %s, went round %s, pressed %d in a row (%d in all), routes %d, highest %.2f over the ground",
                routedOver, wentOver, wentRound, longest, pressed, sends, highest);
    }

    /** One of this kind at the start, grown at its kind's usual size, facing the band. */
    private static <T extends PathfinderMob> T animal(GameTestHelper helper, EntityType<T> type, Sex sex) {
        T mob = helper.spawn(type, new Vec3(START_X, FEET, MIDDLE_Z));
        if (mob instanceof HasLife life) {
            life.life().setUp(false, sex, RandomSource.create(42L));
            life.life().setOwnSize(1.0F);
            life.life().apply();
        }
        mob.setHealth(mob.getMaxHealth());
        mob.setYRot(-90.0F);
        mob.yBodyRot = -90.0F;
        mob.yHeadRot = -90.0F;
        return mob;
    }

    /** The speed setting that moves an animal this many blocks a second on level land (the otter's {@code speedFor}). */
    private static double setting(PathfinderMob mob, double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0 * 0.454) / mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    private static void start(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        scene(helper);
    }

    private static BlockPos startBlock(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.containing(START_X, FEET, MIDDLE_Z));
    }

    // --- the big cats and the buffalo (Minecraft's move control with a held turn, a step of 1, their block moves) --------

    private static void lion(GameTestHelper helper, EntityType<LionEntity> type, Sex sex, String who) {
        start(helper);
        LionEntity l = animal(helper, type, sex);
        l.setDen(startBlock(helper), -90.0F, null, 0);
        l.led = true;
        across(helper, l, LionEntity.WALK, who);
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aLionGetsByARootStepOnABlock(GameTestHelper helper) {
        lion(helper, SavannaEntities.LION.get(), Sex.MALE, "the lion");
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aLionessGetsByARootStepOnABlock(GameTestHelper helper) {
        lion(helper, SavannaEntities.LIONESS.get(), Sex.FEMALE, "the lioness");
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aLionCubGetsByARootStepOnABlock(GameTestHelper helper) {
        lion(helper, SavannaEntities.LION_CUB.get(), Sex.MALE, "the cub");
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aBuffaloGetsByARootStepOnABlock(GameTestHelper helper) {
        start(helper);
        BuffaloEntity b = animal(helper, SavannaEntities.BUFFALO.get(), Sex.FEMALE);
        b.setHome(startBlock(helper), 5);
        b.led = true;
        across(helper, b, BuffaloEntity.TRAVEL, "the buffalo");
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aWarthogGetsByARootStepOnABlock(GameTestHelper helper) {
        start(helper);
        WarthogEntity w = animal(helper, SavannaEntities.WARTHOG.get(), Sex.FEMALE);
        w.setHome(startBlock(helper));
        w.led = true;
        across(helper, w, setting(w, 1.8), "the warthog");
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aScrubHareGetsByARootStepOnABlock(GameTestHelper helper) {
        start(helper);
        ScrubHareEntity h = animal(helper, SavannaEntities.SCRUB_HARE.get(), Sex.FEMALE);
        h.led = true;
        across(helper, h, setting(h, 1.6), "the scrub hare");
    }

    /**
     * Not required until BUGS 572 is fixed: with the trap gone its route goes round the band's end, and its body (1.9
     * wide in Minecraft's two-block route squares, 0.05 to spare a side) catches on the corner there and stalls, as at the
     * corner of any plain wall (measured 2026-12-04: pinned at the same spot round a two-high dirt wall).
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true, required = false)
    public static void aHippoGetsByARootStepOnABlock(GameTestHelper helper) {
        start(helper);
        HippoEntity h = animal(helper, SavannaEntities.HIPPO.get(), Sex.FEMALE);
        h.led = true;
        across(helper, h, 0.8, "the hippo");
    }

    // --- the river's land walkers (Minecraft's amphibious route finder; smooth swimming legs that never jump) ----------------

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aMonitorGetsByARootStepOnABlock(GameTestHelper helper) {
        start(helper);
        MonitorEntity m = animal(helper, SavannaEntities.MONITOR.get(), Sex.MALE);
        m.calmForTests();
        m.goalSelector.removeAllGoals(g -> true);
        across(helper, m, 1.0, "the monitor");
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aCrocodileGetsByARootStepOnABlock(GameTestHelper helper) {
        start(helper);
        PathfinderMob c = animal(helper, SavannaEntities.CROCODILE.get(), Sex.FEMALE);
        c.goalSelector.removeAllGoals(g -> true);
        across(helper, c, 1.0, "the crocodile");
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void anOtterGetsByARootStepOnABlock(GameTestHelper helper) {
        start(helper);
        OtterEntity o = animal(helper, SavannaEntities.OTTER.get(), Sex.FEMALE);
        o.goalSelector.removeAllGoals(g -> true);
        across(helper, o, OtterEntity.STROLL, "the otter");
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aBullfrogGetsByARootStepOnABlock(GameTestHelper helper) {
        start(helper);
        PathfinderMob f = animal(helper, SavannaEntities.BULLFROG.get(), Sex.MALE);
        f.goalSelector.removeAllGoals(g -> true);
        across(helper, f, 1.0, "the bullfrog");
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aCrabGetsByARootStepOnABlock(GameTestHelper helper) {
        start(helper);
        PathfinderMob c = animal(helper, SavannaEntities.CRAB.get(), Sex.MALE);
        c.goalSelector.removeAllGoals(g -> true);
        across(helper, c, 0.8, "the crab");
    }

    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void aSnailGetsByARootStepOnABlock(GameTestHelper helper) {
        start(helper);
        PathfinderMob s = animal(helper, SavannaEntities.SNAIL.get(), Sex.NONE);
        s.goalSelector.removeAllGoals(g -> true);
        across(helper, s, 3.0, "the snail");          // (sent at three times its crawl, so it gets there in time: the climb is the same)
    }

    // --- the spider and the three prey insects (a held turn, a step of 1) -------------------------------------------------------

    private static void creature(GameTestHelper helper, EntityType<? extends SmallCreature> type) {
        start(helper);
        SmallCreature c = SmallCreatureTests.creature(helper, type, START_X, FEET, MIDDLE_Z);
        c.led = true;
        across(helper, c, c.speedFor(c.pace("walk_fast")), "the " + c.model());
    }

    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void aKingBaboonSpiderGetsByARootStepOnABlock(GameTestHelper helper) {
        creature(helper, SavannaEntities.KING_BABOON_SPIDER.get());
    }

    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void anArmoredGroundCricketGetsByARootStepOnABlock(GameTestHelper helper) {
        creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get());
    }

    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void aPicassoShieldBugGetsByARootStepOnABlock(GameTestHelper helper) {
        creature(helper, SavannaEntities.PICASSO_SHIELD_BUG.get());
    }

    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void aSunBeetleGetsByARootStepOnABlock(GameTestHelper helper) {
        creature(helper, SavannaEntities.SUN_BEETLE.get());
    }

    private RootTrapTests() {
    }
}
