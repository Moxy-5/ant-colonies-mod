package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ArmoredGroundCricketEntity;
import com.antcolonies.savanna.animal.KingBaboonSpiderEntity;
import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.savanna.animal.SpiderDen;
import com.antcolonies.savanna.block.burrow.SpiderBurrowRing;
import com.antcolonies.savanna.block.burrow.SpiderSilkBlock;
import com.antcolonies.savanna.registry.BurrowBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SpiderBurrowBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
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
     * chamber and comes back up to sit, and stays sitting the rest of the night (one search a night).
     */
    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true)
    public static void aHungrySpiderSearchesAtNightAndComesHome(GameTestHelper helper) {
        TestClock.still(helper, 19.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity s = spiderAtHome(helper, site, true);
        int[] tick = {0}, outAt = {-1}, downAt = {-1}, backAt = {-1};
        double[] farthest = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            SpiderDen den = s.den();
            BlockPos mouth = site[0].mouth();
            if (outAt[0] < 0 && den.site() != null && !den.inside()) {
                outAt[0] = tick[0];
                helper.assertTrue(helper.getLevel().noCollision(s, s.getBoundingBox()), "out on the silk it should stand clear of the blocks, " + s.about());
                helper.assertTrue(Math.abs(s.getY() - (mouth.getY() + 1.0)) < 0.05, "out on the silk it should stand on the ground, " + s.about());
                helper.assertTrue(s.getBbWidth() > 0.5F, "out, it has its own box again, " + s.getBbWidth());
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
            if (backAt[0] > 0 && tick[0] > backAt[0]) {
                helper.assertTrue(den.clip() == SpiderDen.SIT, "back up, it should sit the rest of the night, " + s.about());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(outAt[0] > 0, "it should climb out at night, " + s.about());
            helper.assertTrue(farthest[0] > 2.0, "it should search away from its mouth, at most " + farthest[0]);
            helper.assertTrue(downAt[0] > 0, "its search over it should go down head first, " + s.about());
            helper.assertTrue(backAt[0] > 0 && tick[0] > backAt[0] + 100, "and come back up to sit, " + s.about());
            SavannaMod.LOGGER.info("[spider den] out at tick {} (as far as {} blocks), down at {}, sitting again at {}", outAt[0],
                    String.format("%.1f", farthest[0]), downAt[0], backAt[0]);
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
}
