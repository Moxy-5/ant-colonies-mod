package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ArmoredGroundCricketEntity;
import com.antcolonies.savanna.animal.KingBaboonSpiderEntity;
import com.antcolonies.savanna.animal.PicassoShieldBugEntity;
import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.savanna.animal.SpiderDen;
import com.antcolonies.savanna.block.burrow.SpiderBurrowRing;
import com.antcolonies.savanna.block.burrow.SpiderSilkBlock;
import com.antcolonies.savanna.registry.BurrowBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SpiderBurrowBlocks;

import com.antcolonies.animal.Sex;
import com.antcolonies.savanna.animal.BuffaloEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The king baboon spider's burrow (the hunt plan's part A1, {@code docs/plans/spider-hunt.md}): laid as its approved page,
 * lit as the page, walked round and never fallen into, ended when broken. Each test lays its own deep field
 * ({@link WarthogBurrowTests#deepField}: grass at relative y 7, the feet at 8) with sky access and a still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SpiderBurrowTests {
    static final int GRASS = WarthogBurrowTests.GRASS, FEET = WarthogBurrowTests.FEET;

    /**
     * A burrow laid with its chamber each of the four ways: the mouth in the grass layer, the shaft under it open the
     * chamber's way, the chamber's shadow air, the guard over the opening, and silk on all 8 blocks round the mouth with
     * its rim toward it (the grass tufts there gone, none left floating); a player (0.6 wide) stands on the ring, while
     * the opening, the shaft and the way into the chamber are clear for something the spider's body's size (0.3 wide);
     * the guard is a wall to route planning, and no monster can spawn on the mouth.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aSpiderBurrowIsLaidAsItsPage(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 30, 30, 6);
        WarthogBurrowTests.tufts(helper, 0, 0, 30, 30);
        ServerLevel level = helper.getLevel();
        Direction[] ways = {Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH};
        BlockPos[] feet = {new BlockPos(6, FEET, 6), new BlockPos(22, FEET, 6), new BlockPos(6, FEET, 22), new BlockPos(22, FEET, 22)};
        for (int k = 0; k < 4; k++) {
            Direction way = ways[k];
            SpiderBurrow.Site site = SpiderBurrow.Site.under(helper.absolutePos(feet[k]), way);
            String why = SpiderBurrow.unfit(level, site);
            helper.assertTrue(why == null, way + ": a burrow should fit in deep, level ground: " + why);
            SpiderBurrow.lay(level, site, Block.UPDATE_CLIENTS);
            helper.assertTrue(SpiderBurrow.whole(level, site), way + ": the burrow should stand whole");
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    BlockState silk = level.getBlockState(site.guardAt().offset(dx, 0, dz));
                    helper.assertTrue(silk.is(SpiderBurrowBlocks.SPIDER_SILK.get())
                            && silk.getValue(SpiderSilkBlock.FACING) == SpiderBurrowRing.silkFacing(dx, dz)
                            && silk.getValue(SpiderSilkBlock.CORNER) == (dx != 0 && dz != 0),
                            way + ": the silk at " + dx + " " + dz + " should face the mouth, " + silk);
                    helper.assertTrue(!level.getBlockState(site.guardAt().offset(dx, 1, dz)).is(Blocks.SHORT_GRASS),
                            way + ": a tuft left floating over the silk");
                }
            }
            double cx = site.mouth().getX() + 0.5, cz = site.mouth().getZ() + 0.5, top = site.mouth().getY() + 1.0;
            helper.assertTrue(!level.noBlockCollision(null, new AABB(cx - 0.3, top - 0.05, cz - 0.3, cx + 0.3, top - 0.01, cz + 0.3)),
                    way + ": a player should stand on the ring over the opening");
            double y = site.mouth().getY();
            helper.assertTrue(level.noBlockCollision(null, new AABB(cx - 0.15, y - 0.95, cz - 0.15, cx + 0.15, y + 0.98, cz + 0.15)),
                    way + ": the opening and the shaft should be clear down to the shaft's foot");
            double ex = cx + way.getStepX() * 0.9, ez = cz + way.getStepZ() * 0.9;
            helper.assertTrue(level.noBlockCollision(null, new AABB(Math.min(cx, ex) - 0.15, y - 0.95, Math.min(cz, ez) - 0.15,
                    Math.max(cx, ex) + 0.15, y - 0.7, Math.max(cz, ez) + 0.15)), way + ": the way from the shaft's foot into the chamber should be clear");
            double bx = cx - way.getStepX() * 0.45, bz = cz - way.getStepZ() * 0.45;
            helper.assertTrue(!level.noBlockCollision(null, new AABB(bx - 0.05, y - 0.9, bz - 0.05, bx + 0.05, y - 0.1, bz + 0.05)),
                    way + ": the shaft's far side should be earth");
            for (BlockPos g : new BlockPos[] {site.guardAt(), site.guardTop()}) {
                BlockState guard = level.getBlockState(g);
                helper.assertTrue(guard.getBlockPathType(level, g, null) == PathType.BLOCKED
                        && !guard.isPathfindable(PathComputationType.LAND), way + ": the guard should be a wall to route planning, two blocks tall");
            }
            helper.assertTrue(!SpawnPlacements.checkSpawnRules(EntityType.ZOMBIE, level, MobSpawnType.NATURAL, site.guardAt(), level.getRandom())
                    || !SpawnPlacements.isSpawnPositionOk(EntityType.ZOMBIE, level, site.guardAt()), way + ": a zombie should not spawn on the mouth");
        }
        helper.succeed();
    }

    /**
     * New land's spiders ({@code worldgen/SpiderBurrowFeature}, {@code docs/plans/spiders-in-the-world.md} step 2), laid in
     * six 16-block squares the way the world lays a site: on the three flat grass squares a whole burrow (mouth, shaft,
     * chamber, guard, all 8 silk threads round the mouth on flat ground) with one grown spider (0.75 or more of its size)
     * resting in its chamber, kept for good; none on a square stepped every other block (no flat ground for the ring), one
     * under water, or one of coarse dirt (the mouth is the grass layer's block). Then at 22:00 every laid spider comes up
     * and sits in its mouth. A square with every spot within a termite mound place's keep-off is let off (the test world's
     * own mounds).
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void newLandLaysASpiderInItsBurrow(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 59, 55, 6);
        WarthogBurrowTests.tufts(helper, 0, 0, 59, 55);
        int[][] corners = {{2, 2}, {22, 2}, {42, 2}, {2, 36}, {22, 36}, {42, 36}};
        // the stepped square: every other column a block higher
        for (int x = 2; x <= 17; x += 2) {
            for (int z = 36; z <= 51; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GRASS, z)), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
        // the drowned square and the coarse dirt one
        for (int x = 0; x <= 15; x++) {
            for (int z = 36; z <= 51; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(22 + x, FEET, z)), Blocks.WATER.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(42 + x, GRASS, z)), Blocks.COARSE_DIRT.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(42 + x, FEET, z)), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        java.util.List<KingBaboonSpiderEntity> laid = new java.util.ArrayList<>();
        for (int k = 0; k < corners.length; k++) {
            BlockPos corner = helper.absolutePos(new BlockPos(corners[k][0], GRASS, corners[k][1]));
            boolean allNearMounds = true;
            for (int x = 2; x <= 13 && allNearMounds; x++) {
                for (int z = 2; z <= 13 && allNearMounds; z++) {
                    allNearMounds = com.antcolonies.savanna.worldgen.WarthogFamilyFeature.nearMound(level, corner.getX() + x, corner.getZ() + z);
                }
            }
            KingBaboonSpiderEntity s = com.antcolonies.savanna.worldgen.SpiderBurrowFeature.lay(level, RandomSource.create(31 + k),
                    corner.getX(), corner.getZ());
            if (k >= 3) {
                helper.assertTrue(s == null, "square " + k + " (" + (k == 3 ? "stepped" : k == 4 ? "under water" : "coarse dirt")
                        + ") should hold no burrow, has one at " + (s == null ? null : s.blockPosition()));
                continue;
            }
            if (allNearMounds) {
                SavannaMod.LOGGER.info("[spider burrows] square {} let off: every spot lies within a mound place's keep-off", k);
                continue;
            }
            helper.assertTrue(s != null, "flat grass square " + k + " should hold a burrow and its spider");
            SpiderBurrow.Site site = s.den().site();
            helper.assertTrue(site != null && SpiderBurrow.whole(level, site), "square " + k + ": the spider's burrow should stand whole, " + s.about());
            BlockPos m = site.mouth();
            helper.assertTrue(m.getX() >= corner.getX() + 2 && m.getX() <= corner.getX() + 13 && m.getZ() >= corner.getZ() + 2
                    && m.getZ() <= corner.getZ() + 13 && m.getY() == corner.getY(), "square " + k + ": the mouth " + m + " should be in the grass inside its square");
            int silk = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    silk += level.getBlockState(site.guardAt().offset(dx, 0, dz)).getBlock() instanceof SpiderSilkBlock ? 1 : 0;
                }
            }
            helper.assertTrue(silk == 8, "square " + k + ": all 8 silk threads should lie round the mouth, " + silk);
            helper.assertTrue(!s.life().isYoung() && s.life().ownSize() >= 0.75F && s.den().inside() && s.den().clip() == SpiderDen.REST,
                    "square " + k + ": a grown spider should rest in the chamber, " + s.about());
            helper.assertFalse(s.removeWhenFarAway(500 * 500) || s.getType().getCategory() != net.minecraft.world.entity.MobCategory.MISC,
                    "square " + k + ": a burrow's spider should be kept for good and never counted by the spawner");
            laid.add(s);
        }
        helper.assertTrue(!laid.isEmpty(), "no flat square was laid (all three let off by mounds)");
        int[] tick = {0};
        java.util.Set<KingBaboonSpiderEntity> sat = new java.util.HashSet<>();
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == 20) {
                clock.skipTo(22.0);
            }
            for (KingBaboonSpiderEntity s : laid) {
                if (tick[0] > 20 && s.den().clip() == SpiderDen.SIT) {
                    sat.add(s);                          // (hungry, it may climb out to search soon after)
                }
            }
        });
        helper.succeedWhen(() -> {
            for (KingBaboonSpiderEntity s : laid) {
                helper.assertTrue(s.isAlive() && sat.contains(s), "at 22:00 every laid spider should come up and sit in its mouth, " + s.about());
            }
        });
    }

    /**
     * Lit as the page (the warthogs' shadow air's way, 3 levels a block): at noon full sky light over the mouth, 12 in
     * the mouth, 9 in the shaft's foot, 6 in the chamber.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aSpiderBurrowIsLitAsItsPage(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 12, 12, 6);
        ServerLevel level = helper.getLevel();
        SpiderBurrow.Site site = SpiderBurrow.Site.under(helper.absolutePos(new BlockPos(6, FEET, 6)), Direction.EAST);
        SpiderBurrow.lay(level, site, Block.UPDATE_CLIENTS);
        helper.runAfterDelay(60, () -> {
            int over = level.getBrightness(LightLayer.SKY, site.guardAt()), mouth = level.getBrightness(LightLayer.SKY, site.mouth()),
                    shaft = level.getBrightness(LightLayer.SKY, site.shaft()), room = level.getBrightness(LightLayer.SKY, site.room());
            SavannaMod.LOGGER.info("[spider burrow] sky light: over the mouth {}, mouth {}, shaft {}, chamber {}", over, mouth, shaft, room);
            helper.assertTrue(over == 15 && mouth == 12 && shaft == 9 && room == 6,
                    "the burrow should be lit 15, 12, 9, 6 as the page, was " + over + ", " + mouth + ", " + shaft + ", " + room);
            helper.succeed();
        });
    }

    /**
     * A cricket sent across the burrow, from 4 blocks one side of the mouth to 4 the other: its route goes round the mouth
     * (no step of it over the opening, nor onto the guard: one block tall, its route hopped onto it) and it gets there
     * without ever dropping into the hole.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aCricketWalksRoundASpiderBurrowAndNeverFallsIn(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 16, 16, 6);
        ServerLevel level = helper.getLevel();
        SpiderBurrow.Site site = SpiderBurrow.Site.under(helper.absolutePos(new BlockPos(8, FEET, 8)), Direction.SOUTH);
        SpiderBurrow.lay(level, site, Block.UPDATE_CLIENTS);
        ArmoredGroundCricketEntity c = SavannaEntities.ARMORED_GROUND_CRICKET.get().create(level);
        helper.assertTrue(c != null, "no cricket");
        var from = helper.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, FEET, 8.5));
        var to = helper.absoluteVec(new net.minecraft.world.phys.Vec3(12.5, FEET, 8.5));
        c.moveTo(from.x, from.y, from.z, 270.0F, 0.0F);
        c.led = true;
        level.addFreshEntity(c);
        double floor = from.y - 0.1;
        double[] lowest = {from.y};
        boolean[] sent = {false}, overHole = {false};
        helper.onEachTick(() -> {
            if (!sent[0] && helper.getTick() >= 5) {
                sent[0] = true;
                Path path = c.getNavigation().createPath(to.x, to.y, to.z, 0);
                helper.assertTrue(path != null, "no route for the cricket");
                StringBuilder nodes = new StringBuilder();
                for (int i = 0; i < path.getNodeCount(); i++) {
                    Node n = path.getNode(i);
                    nodes.append(' ').append(n.x - site.guardAt().getX()).append(',').append(n.y - site.guardAt().getY()).append(',')
                            .append(n.z - site.guardAt().getZ()).append(':').append(n.type);
                    if (n.x == site.guardAt().getX() && n.z == site.guardAt().getZ()) {
                        overHole[0] = true;
                    }
                }
                SavannaMod.LOGGER.info("[spider burrow] the cricket's route (from the guard):{}; the guard's own type {}", nodes,
                        net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getPathTypeStatic(c, site.guardAt()));
                c.getNavigation().moveTo(path, c.speedFor(c.pace("walk")));
            }
            lowest[0] = Math.min(lowest[0], c.getY());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!overHole[0], "the cricket's route went over the opening");
            helper.assertTrue(lowest[0] > floor, "the cricket dropped into the hole, to " + lowest[0]);
            helper.assertTrue(c.distanceToSqr(to) < 1.0, "the cricket is still on its way: " + c.position());
            SavannaMod.LOGGER.info("[spider burrow] the cricket crossed past the mouth, never lower than {} (feet {})", lowest[0], from.y);
        });
    }

    /**
     * The guard comes back if the air over the mouth is emptied; a broken mouth ends the burrow (the chamber's shadow air
     * plain air, the guard gone), and so does a broken shaft (its chamber plain air), the silk staying where it lies.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aBrokenMouthOrShaftEndsTheSpiderBurrow(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 12, 6);
        ServerLevel level = helper.getLevel();
        SpiderBurrow.Site a = SpiderBurrow.Site.under(helper.absolutePos(new BlockPos(5, FEET, 6)), Direction.EAST);
        SpiderBurrow.Site b = SpiderBurrow.Site.under(helper.absolutePos(new BlockPos(15, FEET, 6)), Direction.NORTH);
        SpiderBurrow.lay(level, a, Block.UPDATE_CLIENTS);
        SpiderBurrow.lay(level, b, Block.UPDATE_CLIENTS);
        level.setBlock(a.guardTop(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(a.guardTop()).is(SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get()), "the guard's top should come back");
        level.setBlock(a.guardAt(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(a.guardAt()).is(SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get()), "the guard should come back over the mouth");
        helper.assertTrue(SpiderBurrow.whole(level, a), "the burrow should stand whole again");
        level.destroyBlock(a.mouth(), false);
        helper.assertTrue(level.getBlockState(a.room()).isAir() && !level.getBlockState(a.room()).is(BurrowBlocks.BURROW_AIR.get()),
                "a broken mouth should turn the chamber to plain air, " + level.getBlockState(a.room()));
        helper.assertTrue(!level.getBlockState(a.guardAt()).is(SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get())
                && !level.getBlockState(a.guardTop()).is(SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get()), "a broken mouth should take its guard");
        helper.assertTrue(level.getBlockState(a.guardAt().east()).is(SpiderBurrowBlocks.SPIDER_SILK.get()), "the silk should stay");
        level.destroyBlock(b.shaft(), false);
        helper.assertTrue(!level.getBlockState(b.room()).is(BurrowBlocks.BURROW_AIR.get()), "a broken shaft should turn its chamber to plain air");
        helper.assertTrue(level.getBlockState(b.guardAt()).is(SpiderBurrowBlocks.SPIDER_BURROW_GUARD.get()), "the mouth over a broken shaft keeps its guard");
        helper.succeed();
    }

    // --- part A2: the spider's life in its burrow (2026-12-04) -----------------------------------------------------------

    /** A burrow in a deep field (grass tufts on it or not) with its chamber east, and a grown spider lying in the chamber. */
    static KingBaboonSpiderEntity spiderAtHome(GameTestHelper helper, SpiderBurrow.Site[] site, boolean tufts) {
        WarthogBurrowTests.deepField(helper, 0, 0, 30, 30, 6);
        if (tufts) {
            WarthogBurrowTests.tufts(helper, 3, 3, 27, 27);
        }
        site[0] = SpiderBurrow.Site.under(helper.absolutePos(new BlockPos(15, FEET, 15)), Direction.EAST);
        SpiderBurrow.lay(helper.getLevel(), site[0], Block.UPDATE_CLIENTS);
        return KingBaboonSpiderEntity.inBurrow(helper.getLevel(), site[0]);
    }

    /** Whether the spider's box's middle is in its burrow: the chamber, the shaft, the mouth or the opening over it. */
    static boolean boxInBurrow(KingBaboonSpiderEntity s, SpiderBurrow.Site site) {
        BlockPos at = BlockPos.containing(s.getBoundingBox().getCenter());
        return at.equals(site.room()) || at.equals(site.shaft()) || at.equals(site.mouth()) || at.equals(site.guardAt());
    }

    /**
     * By day the spider lies in its chamber; at 18:00 it climbs its shaft and sits in the mouth (its slim box at the rim,
     * over the hole), staying in as the clock stands before 19:00; at 5:30 it backs down into its chamber. All the way its
     * box rides inside the burrow and nothing moves it but its clips.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aSpiderComesUpAtDuskAndGoesDownAtDawn(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 17.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        int[] tick = {0}, satAt = {-1}, downAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            helper.assertTrue(den.inside(), "it should stay in its burrow all through, " + s.about());
            helper.assertTrue(boxInBurrow(s, site[0]), "its box should ride inside its burrow, " + s.about());
            if (tick[0] == 40) {
                helper.assertTrue(den.clip() == SpiderDen.REST && BlockPos.containing(s.getBoundingBox().getCenter()).equals(site[0].room()),
                        "by day it should lie in its chamber, " + s.about());
                helper.assertTrue(s.getBbWidth() < 0.5F, "in its burrow its box should be slim, " + s.getBbWidth());
                clock.skipTo(18.0);
            }
            if (satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
                double top = site[0].mouth().getY() + 1.0;
                var box = s.getBoundingBox();
                helper.assertTrue(box.minY < top && box.maxY > top, "sitting, its box should straddle the rim, " + box);
                var c = box.getCenter();
                double off = Math.hypot(c.x - site[0].mouth().getX() - 0.5, c.z - site[0].mouth().getZ() - 0.5);
                helper.assertTrue(off < 0.3, "sitting, it should be in the mouth, " + off + " off its middle");
            }
            if (satAt[0] > 0 && tick[0] == satAt[0] + 100) {
                helper.assertTrue(den.clip() == SpiderDen.SIT, "before 19:00 it should stay sitting, " + s.about());
                clock.skipTo(5.5);
            }
            if (satAt[0] > 0 && downAt[0] < 0 && tick[0] > satAt[0] + 100 && den.clip() == SpiderDen.REST) {
                downAt[0] = tick[0];
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(satAt[0] > 0, "it should come up to sit at 18:00, " + s.about());
            helper.assertTrue(downAt[0] > 0, "at 5:30 it should back down into its chamber, " + s.about());
            helper.assertTrue(BlockPos.containing(s.getBoundingBox().getCenter()).equals(site[0].room()), "and lie in its chamber, " + s.about());
            SavannaMod.LOGGER.info("[spider den] sat at tick {}, down again at {}", satAt[0], downAt[0]);
        });
    }

    /**
     * From 19:00, hungry, it climbs out over the rim onto the silk and searches the plant patches round its burrow (it is
     * seen more than 2 blocks from its mouth); its search over, it walks home, goes down head first, turns round in its
     * chamber and comes back up to sit, and stays sitting the rest of the night (one search a night). The clock then set back
     * to the same night's 19:00 (as {@code /time set} does), it is a new night to it and it climbs out again (R16-3).
     */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true)
    public static void aHungrySpiderSearchesAtNightAndComesHome(GameTestHelper helper) {
        TestClock.still(helper, 19.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, true);
        int[] tick = {0}, outAt = {-1}, downAt = {-1}, backAt = {-1}, againAt = {-1};
        double[] farthest = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            BlockPos mouth = site[0].mouth();
            if (outAt[0] < 0 && den.site() != null && !den.inside()) {
                outAt[0] = tick[0];
                helper.assertTrue(helper.getLevel().noCollision(s, s.getBoundingBox()), "out on the silk it should stand clear of the blocks, " + s.about());
                helper.assertTrue(Math.abs(s.getY() - (mouth.getY() + 1.0)) < 0.05, "out on the silk it should stand on the ground, " + s.about());
                helper.assertTrue(Math.abs(s.getBbWidth() - s.getType().getDimensions().width() * s.getScale()) < 0.01F,
                        "out, it has its own box again, " + s.getBbWidth() + " at size " + s.getScale());
            }
            if (outAt[0] > 0 && !den.inside()) {
                farthest[0] = Math.max(farthest[0], Math.hypot(s.getX() - mouth.getX() - 0.5, s.getZ() - mouth.getZ() - 0.5));
                if (tick[0] == outAt[0] + 400) {
                    den.searchFor(0);                  // its search over (3 game hours in play)
                }
            }
            if (outAt[0] > 0 && downAt[0] < 0 && den.clip() == SpiderDen.DOWN) {
                downAt[0] = tick[0];
            }
            if (downAt[0] > 0 && backAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                backAt[0] = tick[0];
            }
            if (backAt[0] > 0 && tick[0] > backAt[0] && tick[0] <= backAt[0] + 100) {
                helper.assertTrue(den.clip() == SpiderDen.SIT, "back up, it should sit the rest of the night, " + s.about());
            }
            if (backAt[0] > 0 && tick[0] == backAt[0] + 100) {
                TestClock.still(helper, 19.0);
            }
            if (backAt[0] > 0 && againAt[0] < 0 && tick[0] > backAt[0] + 100 && !den.inside()) {
                againAt[0] = tick[0];
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(outAt[0] > 0, "it should climb out at night, " + s.about());
            helper.assertTrue(farthest[0] > 2.0, "it should search away from its mouth, at most " + farthest[0]);
            helper.assertTrue(downAt[0] > 0, "its search over it should go down head first, " + s.about());
            helper.assertTrue(backAt[0] > 0 && tick[0] > backAt[0] + 100, "and come back up to sit, " + s.about());
            helper.assertTrue(againAt[0] > 0, "the clock set back, it should climb out again, " + s.about());
            SavannaMod.LOGGER.info("[spider den] out at tick {} (as far as {} blocks), down at {}, sitting again at {}", outAt[0],
                    String.format("%.1f", farthest[0]), downAt[0], backAt[0]);
        });
    }

    /**
     * R16-2: something put over the hole for a while never costs the spider its burrow. By day a carpet lies over it for
     * three seconds of the day's end: at 18:00 the spider waits in its chamber till it is taken away, then comes up to sit.
     * Then its mouth is dug away: the burrow is lost, and the spider stands on the ground beside the hole, not shut in, its
     * home no longer over the hole (review R20-20).
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aCarpetOverTheHoleNeverCostsTheSpiderItsBurrow(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 17.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        ServerLevel level = helper.getLevel();
        int[] tick = {0}, satAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            if (tick[0] == 10) {
                level.setBlock(site[0].guardAt(), Blocks.WHITE_CARPET.defaultBlockState(), Block.UPDATE_ALL);
            } else if (tick[0] == 40) {
                clock.skipTo(18.0);
            } else if (tick[0] == 100) {
                helper.assertTrue(den.clip() == SpiderDen.REST, "its hole covered, it should wait in its chamber, " + s.about());
                level.setBlock(site[0].guardAt(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            if (satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
                clock.skipTo(5.5);
            }
            if (satAt[0] > 0 && den.clip() == SpiderDen.REST) {
                level.setBlock(site[0].mouth(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(satAt[0] > 0, "the carpet gone, it should come up to sit, " + s.about());
            helper.assertTrue(s.den().site() == null, "its mouth dug away, its burrow is lost, " + s.about());
            helper.assertTrue(s.onGround() && s.getY() >= site[0].guardAt().getY() - 0.05 && level.noCollision(s, s.getBoundingBox()),
                    "and it should stand on the ground outside, " + s.about());
            BlockPos home = s.home();
            helper.assertTrue(home != null && (home.getX() != site[0].mouth().getX() || home.getZ() != site[0].mouth().getZ()),
                    "its home should be beside the hole, not over it: " + home);
        });
    }

    /**
     * A spider saved (its chunk unloaded) halfway up its shaft comes back where it was: on the same clip, as far into it,
     * its box where it was; and it climbs on to sit.
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void aSpiderSavedInItsShaftComesBackWhereItWas(GameTestHelper helper) {
        TestClock.still(helper, 18.0);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        ServerLevel level = helper.getLevel();
        KingBaboonSpiderEntity[] read = {null};
        helper.onEachTick(() -> {
            if (read[0] == null && s.den().clip() == SpiderDen.UP && s.den().ticksNow() > 130) {
                double into = s.den().ticksNow();
                var box = s.getBoundingBox().getCenter();
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                s.save(tag);
                s.discard();
                read[0] = (KingBaboonSpiderEntity) EntityType.create(tag, level).orElseThrow();
                level.addFreshEntity(read[0]);
                SpiderDen den = read[0].den();
                helper.assertTrue(den.clip() == SpiderDen.UP && Math.abs(den.ticksNow() - into) < 1.01,
                        "read back it should be as far up its shaft, " + den.ticksNow() + " against " + into);
                helper.assertTrue(read[0].getBoundingBox().getCenter().distanceTo(box) < 0.05, "and where it was, "
                        + read[0].getBoundingBox().getCenter() + " against " + box);
                helper.assertTrue(read[0].getBbWidth() < 0.5F, "with its slim box, " + read[0].getBbWidth());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(read[0] != null, "it should be saved halfway up, " + s.about());
            helper.assertTrue(read[0].den().clip() == SpiderDen.SIT, "and climb on to sit, " + read[0].about());
        });
    }

    // --- the clips plan's step 5: in the mouth (2026-12-05) --------------------------------------------------------------

    /** The hole's middle of {@link #spiderAtHome}'s burrow (relative to the arena; the burrow faces west, its left south). */
    static final double MX = 15.5, MZ = 15.5;

    /** Minecraft's yaw from the hole's middle to this thing. */
    static float yawTo(SpiderDen den, Entity e) {
        Vec3 a = den.anchor();
        return (float) (Mth.atan2(-(e.getX() - a.x), e.getZ() - a.z) * Mth.RAD_TO_DEG);
    }

    /** Whether it faces this thing from its mouth, within this many degrees. */
    static boolean faces(SpiderDen den, Entity e, float within) {
        return Math.abs(Mth.wrapDegrees(den.worldYaw() - yawTo(den, e))) <= within;
    }

    /** A survival player standing at x, z (relative), on the ground (a test player never moves or falls by itself). */
    static ServerPlayer player(GameTestHelper helper, double x, double z) {
        ServerPlayer p = MatabeleDefenceTests.survivalPlayer(helper);
        stand(helper, p, x, z);
        return p;
    }

    static void stand(GameTestHelper helper, ServerPlayer p, double x, double z) {
        Vec3 at = helper.absoluteVec(new Vec3(x, FEET, z));
        p.moveTo(at.x, at.y, at.z, p.getYRot(), 0.0F);
        p.setDeltaMovement(Vec3.ZERO);
        p.setOnGround(true);
    }

    /** Takes a test player out of the world (a player left behind changes later tests). */
    static void gone(GameTestHelper helper, ServerPlayer p) {
        if (p != null && !p.isRemoved()) {
            helper.getLevel().getServer().getPlayerList().remove(p);
        }
    }

    /**
     * A sitting spider (18:30, before it goes out) feels an insect only on the move: a cricket standing 2 blocks to its
     * side is left alone; walking past, the spider twists round to it 30 degrees at a time and taps the silk toward it
     * ({@code mouth_feel}), facing it. Every sit at every heading keeps its box in the mouth, its body's middle on its
     * heading's side of the hole (the clips' frame put the right way round in the world: its left the burrow's left).
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aSittingSpiderTurnsAndTapsTowardAnInsectOnTheMove(GameTestHelper helper) {
        TestClock.still(helper, 18.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        ArmoredGroundCricketEntity c = SmallCreatureTests.creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 13.5, FEET, 17.5);
        c.led = true;                                    // (it stands still till sent)
        int[] tick = {0}, satAt = {-1}, twists = {0}, feltAt = {-1};
        double[] worstSide = {0.0};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            helper.assertTrue(den.inside() && boxInBurrow(s, site[0]), "it should stay in its burrow, " + s.about());
            if (satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
            }
            if (den.clip() == SpiderDen.SIT && den.ticksNow() > 2) {
                Vec3 a = den.anchor(), m = s.getBoundingBox().getCenter();
                double ox = m.x - a.x, oz = m.z - a.z, off = Math.hypot(ox, oz);
                helper.assertTrue(off < 0.3, "sitting, it should be in the mouth, " + off + " off its middle, " + s.about());
                float yaw = den.worldYaw();
                double fx = -Mth.sin(yaw * Mth.DEG_TO_RAD), fz = Mth.cos(yaw * Mth.DEG_TO_RAD);
                if (off > 0.05) {
                    worstSide[0] = Math.max(worstSide[0], Math.abs(ox * fz - oz * fx) / off);
                    helper.assertTrue((ox * fx + oz * fz) / off > 0.9, "sitting, its body's middle should lie on its heading's side of the hole, "
                            + String.format("%.2f %.2f", ox, oz) + " off, facing " + yaw + ", " + s.about());
                }
                helper.assertTrue(Math.abs(Mth.wrapDegrees(s.getYRot() - yaw)) < 0.5F, "its box should turn with its sit, " + s.getYRot() + " against " + yaw);
            }
            if (satAt[0] > 0 && tick[0] < satAt[0] + 100) {
                helper.assertTrue(den.clip() == SpiderDen.SIT, "a still insect should not be felt, " + s.about());
            }
            if (satAt[0] > 0 && tick[0] == satAt[0] + 100) {
                Vec3 to = helper.absoluteVec(new Vec3(17.5, FEET, 17.5));
                c.getNavigation().moveTo(to.x, to.y, to.z, c.speedFor(c.pace("walk")));
            }
            if (den.clip() == SpiderDen.TWIST && den.ticksNow() == 0.0) {
                twists[0]++;                             // (each twist passes its tick 0 once)
            }
            if (feltAt[0] < 0 && den.clip() == SpiderDen.FEEL) {
                feltAt[0] = tick[0];
                helper.assertTrue(faces(den, c, 45.0F), "it should tap toward the cricket, facing " + den.worldYaw() + ", the cricket at "
                        + yawTo(den, c) + ", " + s.about());
                helper.assertTrue(Math.abs(den.heading()) >= 29.0F, "it should have twisted round to it first, " + s.about());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(satAt[0] > 0, "it should come up to sit, " + s.about());
            helper.assertTrue(feltAt[0] > 0 && tick[0] > feltAt[0] + 20, "it should tap toward the walking cricket, " + s.about() + "; " + c.about());
            helper.assertTrue(twists[0] >= 1, "it should twist round to it, " + twists[0]);
            SavannaMod.LOGGER.info("[spider mouth] sat at tick {}, the cricket sent at {}, {} twists, tapped toward it at {} (its heading {}); its sits' bodies at most {} off their heading's line",
                    satAt[0], satAt[0] + 100, twists[0], feltAt[0], Math.round(s.den().heading()), String.format("%.2f", worstSide[0]));
        });
    }

    /**
     * A survival player stepping within 3 blocks of a sitting spider, to its side: it pops up into its display on the rim
     * from a quarter ({@code mouth_pop}), then turns in it 30 degrees at a time till it faces them; their foot on the silk
     * and it strikes from the display ({@code mouth_threat_lunge}): hurt and poisoned. Gone, it sinks back into its sit.
     */
    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true)
    public static void aPlayerAtTheMouthGetsTheDisplayAndTheStrike(GameTestHelper helper) {
        TestClock.still(helper, 18.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        ServerPlayer[] p = {null};
        int[] tick = {0}, satAt = {-1}, popAt = {-1}, facedAt = {-1}, lungeAt = {-1}, goneAt = {-1}, sankAt = {-1}, backAt = {-1};
        float[] health = {0.0F};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            helper.assertTrue(den.inside(), "it should stay in its burrow, " + s.about());
            if (satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
            }
            if (satAt[0] > 0 && tick[0] == satAt[0] + 20) {
                p[0] = player(helper, MX, MZ + 2.5);    // 2.5 blocks to its left
                health[0] = p[0].getHealth();
            }
            if (p[0] == null) {
                return;
            }
            if (popAt[0] < 0 && den.clip() == SpiderDen.POP) {
                popAt[0] = tick[0];
                float h = den.heading();
                helper.assertTrue(Math.abs(Mth.wrapDegrees(h - Math.round(h / 90.0F) * 90.0F)) < 1.0F, "it should pop up from a quarter, " + h);
            }
            if (popAt[0] > 0 && facedAt[0] < 0 && den.clip() == SpiderDen.HOLD && faces(den, p[0], 15.0F)) {
                facedAt[0] = tick[0];
                stand(helper, p[0], MX, MZ + 1.0);       // a foot on its silk
            }
            if (facedAt[0] > 0 && lungeAt[0] < 0 && den.clip() == SpiderDen.THREAT_LUNGE) {
                lungeAt[0] = tick[0];
            }
            if (lungeAt[0] > 0 && goneAt[0] < 0 && tick[0] >= lungeAt[0] + 20) {
                helper.assertTrue(p[0].getHealth() < health[0], "the strike should hurt the player, " + p[0].getHealth());
                helper.assertTrue(p[0].hasEffect(MobEffects.POISON), "and poison them");
                goneAt[0] = tick[0];
                gone(helper, p[0]);
            }
            if (goneAt[0] > 0 && sankAt[0] < 0 && den.clip() == SpiderDen.SINK) {
                sankAt[0] = tick[0];
            }
            if (sankAt[0] > 0 && backAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                backAt[0] = tick[0];
            }
        });
        helper.runAtTickTime(990, () -> gone(helper, p[0]));
        helper.succeedWhen(() -> {
            helper.assertTrue(popAt[0] > 0, "it should pop up into its display, " + s.about());
            helper.assertTrue(facedAt[0] > 0, "it should turn in its display to face the player, " + s.about());
            helper.assertTrue(lungeAt[0] > 0, "it should strike at a foot on its silk from its display, " + s.about());
            helper.assertTrue(goneAt[0] > 0, "waiting for the strike to land");
            helper.assertTrue(backAt[0] > 0, "the player gone, it should sink back into its sit, " + s.about());
            SavannaMod.LOGGER.info("[spider mouth] the player came at {}, popped at {}, facing them at {}, struck at {}, gone at {}, sank at {}, sitting at {}",
                    satAt[0] + 20, popAt[0], facedAt[0], lungeAt[0], goneAt[0], sankAt[0], backAt[0]);
        });
    }

    /**
     * Something no threat stepping on the silk (a chicken) is struck from the sit ({@code mouth_lunge}) and hurt; a
     * player crouching 2 blocks off (too far to set it off) who hits the silk gets a strike at the tap too, at the air.
     */
    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true)
    public static void aFootOnTheSilkOrATapOnItGetsTheLunge(GameTestHelper helper) {
        TestClock.still(helper, 18.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        Chicken[] chicken = {null};
        ServerPlayer[] p = {null};
        int[] tick = {0}, satAt = {-1}, firstAt = {-1}, againAt = {-1}, tapAt = {-1}, secondAt = {-1};
        byte[] last = {SpiderDen.REST};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            if (satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
            }
            if (satAt[0] > 0 && tick[0] == satAt[0] + 20) {
                chicken[0] = EntityType.CHICKEN.create(helper.getLevel());
                Vec3 at = helper.absoluteVec(new Vec3(MX - 1.0, FEET, MZ));
                chicken[0].moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
                chicken[0].setNoAi(true);
                chicken[0].setOnGround(true);
                helper.getLevel().addFreshEntity(chicken[0]);
            }
            if (chicken[0] != null) {
                helper.assertTrue(den.clip() != SpiderDen.POP, "a chicken is no threat to it, " + s.about());
            }
            boolean lunge = den.clip() == SpiderDen.LUNGE && last[0] != SpiderDen.LUNGE;
            last[0] = den.clip();
            if (lunge && firstAt[0] < 0) {
                firstAt[0] = tick[0];
            }
            if (firstAt[0] > 0 && againAt[0] < 0 && tick[0] >= firstAt[0] + 20) {
                helper.assertTrue(chicken[0].getHealth() < chicken[0].getMaxHealth(), "the strike should hurt the chicken, " + chicken[0].getHealth());
                chicken[0].discard();
                againAt[0] = tick[0];
            }
            if (againAt[0] > 0 && tapAt[0] < 0 && tick[0] >= againAt[0] + 40 && den.clip() == SpiderDen.SIT) {
                p[0] = player(helper, MX - 2.0, MZ);
                p[0].setShiftKeyDown(true);
                p[0].setPose(Pose.CROUCHING);
                BlockPos silk = site[0].guardAt().west();
                helper.getLevel().getBlockState(silk).attack(helper.getLevel(), silk, p[0]);
                tapAt[0] = tick[0];
            }
            if (tapAt[0] > 0 && lunge && secondAt[0] < 0) {
                secondAt[0] = tick[0];
                helper.assertTrue(den.clip() == SpiderDen.LUNGE, "a crouching player 2 blocks off should not set its display off, " + s.about());
            }
            if (secondAt[0] > 0 && tick[0] == secondAt[0] + 20) {
                helper.assertTrue(p[0].getHealth() == p[0].getMaxHealth(), "the strike at a tap 2 blocks off should miss, " + p[0].getHealth());
                gone(helper, p[0]);
            }
        });
        helper.runAtTickTime(990, () -> gone(helper, p[0]));
        helper.succeedWhen(() -> {
            helper.assertTrue(firstAt[0] > 0, "it should strike at the chicken on its silk, " + s.about());
            helper.assertTrue(secondAt[0] > 0 && secondAt[0] - tapAt[0] < 20, "it should strike at a tap on its silk, " + s.about());
            helper.assertTrue(tick[0] > secondAt[0] + 20, "waiting for its strike to end");
        });
    }

    /**
     * Badly hurt in the mouth (by nothing it can reach), it dives a block down rear first ({@code mouth_bolt}) and hides;
     * a player 4 blocks off keeps it down; 30 s after the last of them it comes slowly back up ({@code mouth_peek}) to sit.
     */
    @GameTest(template = "arena", timeoutTicks = 1900, skyAccess = true)
    public static void aBadlyHurtSpiderDivesAndPeeksOutWhenAllIsQuiet(GameTestHelper helper) {
        TestClock.still(helper, 18.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        ServerPlayer[] p = {null};
        int[] tick = {0}, satAt = {-1}, boltAt = {-1}, leftAt = {-1}, peekAt = {-1}, backAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            helper.assertTrue(den.inside() && boxInBurrow(s, site[0]), "it should stay in its burrow, " + s.about());
            if (satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
            }
            if (satAt[0] > 0 && tick[0] == satAt[0] + 20) {
                s.setHealth(s.getMaxHealth() * 0.4F);
                s.hurt(s.damageSources().generic(), 0.5F);
            }
            if (satAt[0] > 0 && boltAt[0] < 0 && den.clip() == SpiderDen.BOLT) {
                boltAt[0] = tick[0];
            }
            if (boltAt[0] > 0 && tick[0] == boltAt[0] + 30) {
                helper.assertTrue(s.getBoundingBox().getCenter().y < den.anchor().y, "hiding, it should be down below the ground, " + s.about());
                p[0] = player(helper, MX - 4.0, MZ);
            }
            if (p[0] != null && leftAt[0] < 0) {
                helper.assertTrue(den.clip() == SpiderDen.BOLT, "a player near should keep it hiding, " + s.about());
                if (tick[0] >= boltAt[0] + 230) {
                    gone(helper, p[0]);
                    leftAt[0] = tick[0];
                }
            }
            if (leftAt[0] > 0 && peekAt[0] < 0 && den.clip() == SpiderDen.PEEK) {
                peekAt[0] = tick[0];
            }
            if (peekAt[0] > 0 && backAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                backAt[0] = tick[0];
            }
        });
        helper.runAtTickTime(1890, () -> gone(helper, p[0]));
        helper.succeedWhen(() -> {
            helper.assertTrue(boltAt[0] > 0, "badly hurt it should dive, " + s.about());
            helper.assertTrue(peekAt[0] > 0, "it should peek back up once all is quiet, " + s.about());
            helper.assertTrue(peekAt[0] - leftAt[0] >= 590, "only 30 s after the player left, " + (peekAt[0] - leftAt[0]));
            helper.assertTrue(backAt[0] > 0, "and sit again, " + s.about());
            SavannaMod.LOGGER.info("[spider mouth] hurt at {}, dived at {}, the player left at {}, peeked at {}, sitting at {}",
                    satAt[0] + 20, boltAt[0], leftAt[0], peekAt[0], backAt[0]);
        });
    }

    /** A buffalo bull standing beside the burrow sends a sitting spider down its hole (no display: the ground shakes), and keeps it there. */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aBuffaloBesideTheBurrowSendsTheSpiderDown(GameTestHelper helper) {
        TestClock.still(helper, 18.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        BuffaloEntity[] b = {null};
        int[] tick = {0}, satAt = {-1}, boltAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            if (satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
            }
            if (satAt[0] > 0 && tick[0] == satAt[0] + 20) {
                b[0] = helper.spawn(SavannaEntities.BUFFALO.get(), new Vec3(MX - 1.6, FEET, MZ));
                b[0].life().setUp(false, Sex.MALE, RandomSource.create(7L));
                b[0].life().apply();
                b[0].setNoAi(true);
            }
            if (b[0] != null) {
                helper.assertTrue(den.clip() != SpiderDen.POP && den.clip() != SpiderDen.HOLD, "at a buffalo it should dive, not display, " + s.about());
            }
            if (b[0] != null && boltAt[0] < 0 && den.clip() == SpiderDen.BOLT) {
                boltAt[0] = tick[0];
            }
            if (boltAt[0] > 0) {
                helper.assertTrue(den.clip() == SpiderDen.BOLT, "the buffalo there, it should stay down, " + s.about());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(boltAt[0] > 0 && boltAt[0] - satAt[0] - 20 <= 10, "it should dive at once, " + s.about());
            helper.assertTrue(tick[0] > boltAt[0] + 700, "and stay down while the buffalo stands there, " + s.about());
        });
    }

    /**
     * By day, a player standing at the mouth for 2 s wakes the spider: it comes up its shaft at twice its pace, pops up
     * at them and, they staying in its reach, strikes; gone, it sinks back and backs down to its chamber again.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aSpiderWokenByDayComesUpFastToDefendItsBurrow(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        ServerPlayer[] p = {null};
        int[] tick = {0}, upAt = {-1}, satAt = {-1}, popAt = {-1}, lungeAt = {-1}, goneAt = {-1}, downAt = {-1}, restAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            if (tick[0] < 40) {
                helper.assertTrue(den.clip() == SpiderDen.REST, "by day it should lie in its chamber, " + s.about());
            }
            if (tick[0] == 40) {
                p[0] = player(helper, MX - 0.4, MZ);    // standing over its mouth (not on the silk)
            }
            if (upAt[0] < 0 && den.clip() == SpiderDen.UP) {
                upAt[0] = tick[0];
                helper.assertTrue(den.rate() == 2.0F, "woken, it should come up at twice its pace, " + den.rate());
            }
            if (upAt[0] > 0 && satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
            }
            if (popAt[0] < 0 && den.clip() == SpiderDen.POP) {
                popAt[0] = tick[0];
            }
            if (popAt[0] > 0 && lungeAt[0] < 0 && den.clip() == SpiderDen.THREAT_LUNGE) {
                lungeAt[0] = tick[0];
            }
            if (lungeAt[0] > 0 && goneAt[0] < 0 && tick[0] >= lungeAt[0] + 20) {
                helper.assertTrue(p[0].getHealth() < p[0].getMaxHealth(), "the strike should hurt the player, " + p[0].getHealth());
                goneAt[0] = tick[0];
                gone(helper, p[0]);
            }
            if (goneAt[0] > 0 && downAt[0] < 0 && den.clip() == SpiderDen.BACK_DOWN) {
                downAt[0] = tick[0];
            }
            if (downAt[0] > 0 && restAt[0] < 0 && den.clip() == SpiderDen.REST) {
                restAt[0] = tick[0];
            }
        });
        helper.runAtTickTime(1190, () -> gone(helper, p[0]));
        helper.succeedWhen(() -> {
            helper.assertTrue(upAt[0] > 0 && upAt[0] - 40 <= SpiderDen.WAKE_AFTER + SpiderDen.DAY_WATCH + 1,
                    "it should be woken by one standing at its mouth 2 s, " + s.about());
            int half = s.clips().ticks("shaft_up") / 2;
            helper.assertTrue(satAt[0] > 0 && satAt[0] - upAt[0] <= half + 10, "up its shaft at twice its pace, "
                    + (satAt[0] - upAt[0]) + " ticks against its " + half);
            helper.assertTrue(popAt[0] > 0 && lungeAt[0] > 0, "it should pop up at the player and strike them, " + s.about());
            helper.assertTrue(restAt[0] > 0, "the player gone, by day it should go back down to its chamber, " + s.about());
            SavannaMod.LOGGER.info("[spider mouth] woken at {}, up its shaft in {} ticks, popped at {}, struck at {}, back down at {}, resting at {}",
                    upAt[0], satAt[0] - upAt[0], popAt[0], lungeAt[0], downAt[0], restAt[0]);
        });
    }

    // --- prey at its mouth (2026-12-05, the user's pick: strike and drag down) ---------------------------------------------

    /** A cricket for the mouth tests, standing still where it is put (no mind of its own: the test moves it, or not). */
    static ArmoredGroundCricketEntity stillCricket(GameTestHelper helper, double x, double z) {
        ArmoredGroundCricketEntity c = SmallCreatureTests.creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), x, FEET, z);
        c.setNoAi(true);
        return c;
    }

    /**
     * A sitting spider (18:30, fed or not) strikes a cricket standing still on its silk beside the mouth, within its fangs'
     * reach: it twists round to face it, lunges ({@code mouth_lunge}), and at the strike the cricket is dead in its jaws;
     * back in the sit it twists to the burrow's way and drags it down rear first ({@code shaft_back_down}), eats it in its
     * chamber lying as it rests (out of sight), the cricket gone after {@link KingBaboonSpiderEntity#EAT_TICKS}, and comes
     * up again, pushing its bolus out first. All the way its box stays in its burrow.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aSittingSpiderStrikesPreyAtItsMouthAndDragsItDown(GameTestHelper helper) {
        TestClock.still(helper, 18.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        ArmoredGroundCricketEntity[] c = {null};
        int[] tick = {0}, satAt = {-1}, lungeAt = {-1}, heldAt = {-1}, downAt = {-1}, eatAt = {-1}, eatenAt = {-1}, upAgainAt = {-1};
        byte[] last = {SpiderDen.REST};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            helper.assertTrue(den.inside() && boxInBurrow(s, site[0]), "it should stay in its burrow, " + s.about());
            boolean entered = den.clip() != last[0];
            last[0] = den.clip();
            if (satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
            }
            if (satAt[0] > 0 && tick[0] == satAt[0] + 20) {
                c[0] = stillCricket(helper, MX, MZ - 0.6);     // on the silk beside the mouth, a quarter round from its way
            }
            if (c[0] == null) {
                return;
            }
            if (lungeAt[0] < 0 && den.clip() == SpiderDen.LUNGE) {
                lungeAt[0] = tick[0];
                helper.assertTrue(faces(den, c[0], 20.0F), "it should strike facing the cricket, facing " + den.worldYaw()
                        + ", the cricket at " + yawTo(den, c[0]) + ", " + s.about());
            }
            if (lungeAt[0] > 0 && heldAt[0] < 0 && s.carrying()) {
                heldAt[0] = tick[0];
                helper.assertTrue(!c[0].isAlive() && c[0].held() && s.carried() == c[0], "the cricket should be dead in its jaws, " + c[0].about());
                helper.assertTrue(den.clip() == SpiderDen.LUNGE && heldAt[0] - lungeAt[0] <= 12, "seized at the strike, "
                        + (heldAt[0] - lungeAt[0]) + " ticks into its lunge, " + s.about());
            }
            if (heldAt[0] > 0 && downAt[0] < 0 && den.clip() == SpiderDen.BACK_DOWN) {
                downAt[0] = tick[0];
                helper.assertTrue(s.carrying(), "it should drag the cricket down with it, " + s.about());
                helper.assertTrue(Math.abs(den.heading()) < 1.0F, "down only the burrow's way, its heading " + den.heading());
            }
            if (downAt[0] > 0 && eatAt[0] < 0 && den.clip() == SpiderDen.EAT) {
                eatAt[0] = tick[0];
                helper.assertTrue("chamber_rest".equals(den.clipName()), "dragged down rear first, it should eat lying as it rests, " + s.about());
            }
            if (eatAt[0] > 0 && eatenAt[0] < 0 && c[0].isRemoved()) {
                eatenAt[0] = tick[0];
                helper.assertTrue(!s.carrying() && den.bolus() > 0.0F, "eaten, it should hold its bolus, " + s.about());
            }
            if (eatenAt[0] > 0 && upAgainAt[0] < 0 && entered && den.clip() == SpiderDen.SIT) {
                upAgainAt[0] = tick[0];
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(lungeAt[0] > 0 && lungeAt[0] - satAt[0] - 20 <= 60, "it should strike at the cricket by its mouth, " + s.about());
            helper.assertTrue(heldAt[0] > 0, "and seize it, " + s.about() + "; " + c[0].about());
            helper.assertTrue(downAt[0] > 0 && eatAt[0] > 0, "and drag it down to its chamber to eat, " + s.about());
            helper.assertTrue(eatenAt[0] > 0 && eatenAt[0] - eatAt[0] >= KingBaboonSpiderEntity.EAT_TICKS - 1, "eaten after its meal's time, " + s.about());
            helper.assertTrue(upAgainAt[0] > 0, "then up to sit again, " + s.about());
            SavannaMod.LOGGER.info("[spider mouth] sat at {}, the cricket put at {}, struck at {}, seized at {}, down at {}, eating at {}, eaten at {}, sitting again at {}",
                    satAt[0], satAt[0] + 20, lungeAt[0], heldAt[0], downAt[0], eatAt[0], eatenAt[0], upAgainAt[0]);
        });
    }

    /**
     * By day a cricket walking across the silk wakes the spider at once (its footsteps through the threads): a real cricket
     * with its own mind, put 3 blocks west of the hole at noon, walks to the only grass tuft near, 3 blocks east, its way
     * over the silk by the hole. The spider comes up its shaft at twice its pace to sit in the mouth; the cricket then taken
     * away (what a real cricket does next varies: struck by the mouth, or fidgeting in its tuft; the night test has the
     * catch), it sits its 30 s watch out with nothing stirring and goes back down to its chamber.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void anInsectWalkingOnTheSilkWakesTheSpiderByDay(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(18, FEET, 15)), Blocks.SHORT_GRASS.defaultBlockState(), 2);
        ArmoredGroundCricketEntity[] c = {null};
        int[] tick = {0}, nearAt = {-1}, upAt = {-1}, satAt = {-1}, seizedAt = {-1}, restAt = {-1};
        double[] closest = {99.0};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            if (tick[0] < 40) {
                helper.assertTrue(den.clip() == SpiderDen.REST, "by day it should lie in its chamber, " + s.about());
            }
            if (tick[0] == 40) {
                c[0] = SmallCreatureTests.creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), MX - 3.0, FEET, MZ);
                c[0].led = true;                         // held its first ticks: it must stand on the ground before it looks for its cover
            }                                            // (on its first tick it found no route and stayed put for good: a bug of its own)
            if (tick[0] == 46) {
                c[0].led = false;
            }
            if (c[0] == null) {
                return;
            }
            Vec3 hole = den.anchor();
            double d = Math.hypot(c[0].getX() - hole.x, c[0].getZ() - hole.z);
            closest[0] = Math.min(closest[0], d);
            if (nearAt[0] < 0 && d <= SpiderDen.WAKE_REACH && c[0].walking()) {
                nearAt[0] = tick[0];
            }
            if (upAt[0] < 0 && den.clip() == SpiderDen.UP) {
                upAt[0] = tick[0];
                helper.assertTrue(den.rate() == SpiderDen.WAKE_RATE, "woken, it should come up at twice its pace, " + den.rate());
            }
            if (upAt[0] > 0 && satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
                if (!c[0].held()) {
                    c[0].discard();                      // gone on: what the cricket does next is its own (struck by the mouth, or
                }                                        // fidgeting in its tuft); the night test has the catch
            }
            if (seizedAt[0] < 0 && s.carrying()) {
                seizedAt[0] = tick[0];
            }
            if (satAt[0] > 0 && restAt[0] < 0 && den.clip() == SpiderDen.REST) {
                restAt[0] = tick[0];
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(c[0] != null && nearAt[0] > 0, "the cricket should walk over the silk by the hole, closest " + closest[0]
                    + ", " + (c[0] == null ? "not put yet" : c[0].about()));
            helper.assertTrue(upAt[0] > 0 && upAt[0] - nearAt[0] <= SpiderDen.DAY_WATCH + 1,
                    "its footsteps should wake the spider at once, on the silk at " + nearAt[0] + ", " + s.about());
            helper.assertTrue(satAt[0] > 0, "up, it should sit in its mouth, " + s.about());
            helper.assertTrue(seizedAt[0] > 0 || restAt[0] > 0, "then, nothing stirring, it should go back down to its chamber, " + s.about());
            helper.assertTrue(seizedAt[0] > 0 || restAt[0] - satAt[0] >= SpiderDen.QUIET_FOR - 2 * SpiderDen.DAY_WATCH,
                    "only once nothing has stirred for 30 s, back down " + (restAt[0] - satAt[0]) + " ticks after sitting");
            SavannaMod.LOGGER.info("[spider mouth] by day: the cricket on the silk at {} (closest {}), woken at {}, sitting at {}, seized at {}, back resting at {}",
                    nearAt[0], String.format("%.2f", closest[0]), upAt[0], satAt[0], seizedAt[0], restAt[0]);
        });
    }

    /**
     * A shield bug standing by the mouth is struck as any prey; its stink: the spider lets go at once, the bug alive and
     * running, nothing in its jaws, and it strikes at no shield bug the rest of the night (the bug put back by the mouth).
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true)
    public static void aShieldBugStruckAtTheMouthIsLetGoAndLeftAlone(GameTestHelper helper) {
        TestClock.still(helper, 18.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, false);
        PicassoShieldBugEntity[] b = {null};
        int[] tick = {0}, satAt = {-1}, lungeAt = {-1}, backAt = {-1}, lunges = {0};
        byte[] last = {SpiderDen.REST};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            boolean lunge = den.clip() == SpiderDen.LUNGE && last[0] != SpiderDen.LUNGE;
            last[0] = den.clip();
            if (satAt[0] < 0 && den.clip() == SpiderDen.SIT) {
                satAt[0] = tick[0];
            }
            if (satAt[0] > 0 && tick[0] == satAt[0] + 20) {
                b[0] = SmallCreatureTests.creature(helper, SavannaEntities.PICASSO_SHIELD_BUG.get(), MX - 0.6, FEET, MZ);
                b[0].setNoAi(true);
            }
            if (lunge) {
                lunges[0]++;
                if (lungeAt[0] < 0) {
                    lungeAt[0] = tick[0];
                }
            }
            if (lungeAt[0] > 0 && backAt[0] < 0 && tick[0] == lungeAt[0] + 30) {
                helper.assertTrue(b[0].isAlive() && !b[0].held() && !s.carrying(), "the stinking bug should be let go, " + b[0].about());
                helper.assertTrue(b[0].fleeing(), "and run, " + b[0].about());
                Vec3 at = helper.absoluteVec(new Vec3(MX - 0.6, FEET, MZ));
                b[0].setPos(at.x, at.y, at.z);             // put back by the mouth
                backAt[0] = tick[0];
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(lungeAt[0] > 0, "it should strike at the shield bug by its mouth, " + s.about());
            helper.assertTrue(backAt[0] > 0 && tick[0] > backAt[0] + 200, "waiting with the bug put back, " + s.about());
            helper.assertTrue(lunges[0] == 1, "it should strike at no shield bug again tonight, " + lunges[0] + " strikes");
        });
    }
}
