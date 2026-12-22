package com.antcolonies.savanna.gametest;

import java.util.List;
import java.util.Map;

import com.antcolonies.animal.Sex;
import com.antcolonies.block.DeepSoil;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.WarthogBurrow;
import com.antcolonies.savanna.animal.WarthogDen;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.antcolonies.savanna.block.burrow.BurrowAirBlock;
import com.antcolonies.savanna.block.burrow.SpoilBlock;
import com.antcolonies.savanna.block.burrow.TurfLipBlock;
import com.antcolonies.savanna.registry.BurrowBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The warthog burrow (step 2, {@code docs/plans/warthog-game.md}), part A: the burrow itself. Each test lays its own deep
 * field (stone at relative y 0 and 1, dirt to y 6, grass at y 7; the feet at y 8) with sky access and a still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class WarthogBurrowTests {
    /** The grass's relative y, and the feet's over it. */
    static final int GRASS = 7, FEET = 8;

    /** A deep field from x0, z0 to x1, z1 (relative): stone under {@code soil} blocks of dirt under the grass. */
    static void deepField(GameTestHelper helper, int x0, int z0, int x1, int z1, int soil) {
        ServerLevel level = helper.getLevel();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = 0; y < GRASS; y++) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)),
                            y >= GRASS - soil ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
                }
                level.setBlock(helper.absolutePos(new BlockPos(x, GRASS, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = FEET; y < 16; y++) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    /** Short grass on every cell from x0, z0 to x1, z1 (relative). */
    static void tufts(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.SHORT_GRASS.defaultBlockState(), 2);
            }
        }
    }

    /**
     * A burrow dug whole on deep ground, facing each of the four ways: every trench cell and piece its dug block (the
     * half ramps rising to the grass end, the turf lip facing the trench, shadow air in the tunnel and chamber with its
     * trims along the solid sides, the trodden floors), the bank's dug earth at the preview's heights and no more (58
     * layers a side, nothing behind the mouth), no grass tuft left on the way in, the trench or the bank; the line in
     * clear for a body a block tall from the top to the chamber, and each sleeping place clear; the shadow air no place
     * for a monster to spawn and a wall to other animals' route planning.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aWarthogBurrowIsDugWholeAsThePreview(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        deepField(helper, 0, 0, 64, 64, 6);
        tufts(helper, 0, 0, 64, 64);
        ServerLevel level = helper.getLevel();
        Direction[] ways = {Direction.SOUTH, Direction.EAST, Direction.NORTH, Direction.WEST};
        BlockPos[] tops = {new BlockPos(14, FEET, 4), new BlockPos(4, FEET, 42), new BlockPos(48, FEET, 60), new BlockPos(60, FEET, 24)};
        int sea = Integer.MIN_VALUE / 2;          // the arena lies under the test world's sea
        helper.assertTrue(WarthogBurrow.PER_SIDE == 58, "the bank should hold 58 layers a side, " + WarthogBurrow.PER_SIDE);
        helper.assertTrue(WarthogBurrow.CAPS.values().stream().mapToInt(Integer::intValue).sum() == 116, "the bank should hold all the earth");
        for (int k = 0; k < 4; k++) {
            WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(tops[k]), ways[k]);
            String why = WarthogBurrow.unfit(level, site, sea);
            helper.assertTrue(why == null, ways[k] + ": the burrow should fit on deep, level ground: " + why);
            WarthogBurrow.digWhole(level, site);
            helper.assertTrue(WarthogBurrow.whole(level, site), ways[k] + ": the burrow should stand whole");
            BlockState ramp = level.getBlockState(site.at(0, -1, 0));
            helper.assertTrue(ramp.is(BurrowBlocks.TRODDEN_RAMP.get())
                    && ramp.getValue(com.antcolonies.savanna.block.burrow.TroddenRampBlock.FACING) == ways[k].getOpposite(),
                    ways[k] + ": the trench's first ramp should rise to the grass end, " + ramp);
            BlockState lip = level.getBlockState(site.at(0, -1, 5));
            helper.assertTrue(lip.is(BurrowBlocks.TURF_LIP.get()) && lip.getValue(TurfLipBlock.FACING) == ways[k].getOpposite(),
                    ways[k] + ": the turf lip should face the trench, " + lip);
            helper.assertTrue(level.getBlockState(site.at(0, -3, 4)).is(BurrowBlocks.TRODDEN_EARTH.get())
                    && level.getBlockState(site.at(1, WarthogBurrow.CHAMBER_FLOOR_Y, 10)).is(BurrowBlocks.TRODDEN_EARTH.get()),
                    ways[k] + ": the level floors should be trodden earth");
            BlockState mid = level.getBlockState(site.at(0, -2, 7));
            helper.assertTrue(mid.getBlock() instanceof BurrowAirBlock && mid.getValue(BurrowAirBlock.TRIMS.get(ways[k].getCounterClockWise().getOpposite()))
                    && !mid.getValue(BurrowAirBlock.TRIMS.get(ways[k])), ways[k] + ": the tunnel's shadow air should be trimmed along its solid sides only, " + mid);
            int layers = 0;
            for (Map.Entry<Long, Integer> cap : WarthogBurrow.CAPS.entrySet()) {
                int x = (int) (cap.getKey() >> 32), z = (int) (long) cap.getKey();
                int at = WarthogBurrow.bankAt(level, site, x, z);
                helper.assertTrue(at == cap.getValue(), ways[k] + ": the bank at " + x + " " + z + " should hold " + cap.getValue() + " layers, " + at);
                layers += at;
            }
            helper.assertTrue(layers == 116, ways[k] + ": the bank should hold 116 layers, " + layers);
            for (int z = 6; z <= 12; z++) {
                helper.assertTrue(SpoilBlock.layersAt(level.getBlockState(site.at(0, 0, z))) == 0, ways[k] + ": no dug earth behind the mouth");
            }
            for (int z = -3; z <= 4; z++) {
                for (int y = 0; y >= -2; y--) {
                    helper.assertTrue(!level.getBlockState(site.at(0, y, z)).is(Blocks.SHORT_GRASS), ways[k] + ": a tuft left in the trench or on the way in");
                }
            }
            // the line in: a slice of a body a block tall and 0.6 wide, standing on each step of the floor all the way to the chamber
            for (double z = -1.0 + 0.01; z <= 11.5; z += 0.125) {     // one slice a ramp step (an eighth of a block)
                double floor = WarthogBurrow.floor(0.5, z);
                Vec3 a = site.point(0.2, floor + 0.02, z), b = site.point(0.8, floor + 1.02, z + 0.1);
                AABB body = new AABB(a, b);
                helper.assertTrue(level.noBlockCollision(null, body), ways[k] + ": the line in is blocked at " + z + " (floor " + floor + ")");
            }
            for (WarthogBurrow.Bed bed : beds()) {
                Vec3 at = site.point(bed.x(), -4.0 + 0.02, bed.z());
                helper.assertTrue(level.noBlockCollision(null, new AABB(at.x - 0.25, at.y, at.z - 0.25, at.x + 0.25, at.y + 0.9, at.z + 0.25)),
                        ways[k] + ": a sleeping place is blocked at " + bed);
            }
            BlockPos inside = site.at(1, -4, 10);
            helper.assertTrue(!NaturalSpawner.isValidEmptySpawnBlock(level, inside, level.getBlockState(inside), level.getFluidState(inside), EntityType.ZOMBIE),
                    ways[k] + ": a zombie should not spawn in the shadow air");
            BlockState air = level.getBlockState(inside);
            helper.assertTrue(air.getBlockPathType(level, inside, null) == PathType.BLOCKED
                    && !air.isPathfindable(net.minecraft.world.level.pathfinder.PathComputationType.LAND),
                    ways[k] + ": the shadow air should be a wall to route planning");
        }
        helper.succeed();
    }

    private static List<WarthogBurrow.Bed> beds() {
        List<WarthogBurrow.Bed> out = new java.util.ArrayList<>(WarthogBurrow.PIGLET_BEDS);
        out.add(WarthogBurrow.SOW_BED);
        return out;
    }

    /**
     * Where a burrow does not fit: rock-hard ground is fine (the burrow is lined with soil where it meets stone, and no
     * stone touches it), but a cave under the tunnel, gravel over its roof, a step in the trench's ground or the
     * floodplain's lowest ground each stop it.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aWarthogBurrowNeedsFirmLevelGround(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        deepField(helper, 0, 0, 64, 64, 2);                // only 2 blocks of dirt: the chamber is in stone
        ServerLevel level = helper.getLevel();
        int sea = Integer.MIN_VALUE / 2;          // the arena lies under the test world's sea
        WarthogBurrow.Site rock = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(6, FEET, 4)), Direction.SOUTH);
        helper.assertTrue(WarthogBurrow.unfit(level, rock, sea) == null, "a burrow should fit over stone (lined): " + WarthogBurrow.unfit(level, rock, sea));
        WarthogBurrow.digWhole(level, rock);
        for (BlockPos cell : WarthogBurrow.cells(rock)) {
            for (Direction d : Direction.values()) {
                helper.assertTrue(!level.getBlockState(cell.relative(d)).is(BlockTags.BASE_STONE_OVERWORLD),
                        "stone touches the burrow at " + cell.relative(d));
            }
        }
        helper.assertTrue(level.getBlockState(rock.at(1, -5, 10)).is(BurrowBlocks.TRODDEN_EARTH.get())
                && level.getBlockState(rock.at(3, -4, 10)).is(DeepSoil.BLOCK.get()), "the chamber should be lined with soil where it meets stone");

        WarthogBurrow.Site cave = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 4)), Direction.SOUTH);
        level.setBlock(cave.at(0, -5, 7), Blocks.AIR.defaultBlockState(), 2);
        helper.assertTrue(WarthogBurrow.unfit(level, cave, sea) != null, "a cave under the tunnel should stop a burrow");

        WarthogBurrow.Site gravel = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(34, FEET, 4)), Direction.SOUTH);
        level.setBlock(gravel.at(1, -2, 10), Blocks.GRAVEL.defaultBlockState(), 2);
        helper.assertTrue(WarthogBurrow.unfit(level, gravel, sea) != null, "gravel over the chamber should stop a burrow");

        WarthogBurrow.Site step = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(48, FEET, 4)), Direction.SOUTH);
        level.setBlock(step.at(0, 0, 2), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        helper.assertTrue(WarthogBurrow.unfit(level, step, sea) != null, "a step in the trench's ground should stop a burrow");

        WarthogBurrow.Site low = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(6, FEET, 30)), Direction.SOUTH);
        helper.assertTrue(WarthogBurrow.unfit(level, low, low.origin().getY() - 1) != null, "the floodplain's lowest ground should stop a burrow");
        helper.succeed();
    }

    /**
     * New land's warthogs with their burrow (part A): on deep, level grass a site digs its burrow whole and lays the family
     * round its top: every one's burrow the dug one, its home the burrow's top, the sow (or boar) within 4 blocks of it.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void newLandDigsTheFamilysBurrow(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        deepField(helper, 0, 0, 64, 64, 6);
        ServerLevel level = helper.getLevel();
        int dug = 0;
        int[][] squares = {{4, 4}, {44, 44}};
        for (int k = 0; k < squares.length; k++) {
            BlockPos corner = helper.absolutePos(new BlockPos(squares[k][0], GRASS, squares[k][1]));
            int laid = com.antcolonies.savanna.worldgen.WarthogFamilyFeature.lay(level, RandomSource.create(5 + k), corner.getX(), corner.getZ(),
                    Integer.MIN_VALUE / 2);
            List<WarthogEntity> here = level.getEntitiesOfClass(WarthogEntity.class, new AABB(corner).inflate(20, 6, 20));
            helper.assertTrue(laid > 0 && here.size() == laid, "square " + k + ": " + laid + " laid, " + here.size() + " found");
            WarthogBurrow.Site site = here.get(0).burrow();
            if (site == null) {
                // the burrow keeps 16 blocks from the seed's mound places, which lie at absolute spots: an arena may meet one
                boolean byMound = false;
                for (int x = -24; x <= 40 && !byMound; x += 4) {
                    for (int z = -24; z <= 40 && !byMound; z += 4) {
                        byMound = com.antcolonies.savanna.worldgen.WarthogFamilyFeature.nearMound(level, corner.getX() + x, corner.getZ() + z);
                    }
                }
                helper.assertTrue(byMound, "square " + k + ": the family should have a burrow (no mound place near)");
                SavannaMod.LOGGER.info("[warthog burrow] square {} lies by a mound place: no burrow, as it should", k);
                continue;
            }
            helper.assertTrue(WarthogBurrow.whole(level, site), "square " + k + ": the family's burrow should be whole");
            for (WarthogEntity w : here) {
                helper.assertTrue(site.equals(w.burrow()) && site.top().equals(w.home()), "square " + k + ": every home should be the burrow's top");
            }
            WarthogEntity head = here.stream().filter(WarthogEntity::grownUp).findFirst().orElseThrow();
            double d = Math.sqrt(head.blockPosition().distSqr(site.top()));
            helper.assertTrue(d <= 4.5, "square " + k + ": the grown one should stand by the top, " + d);
            dug++;
        }
        SavannaMod.LOGGER.info("[warthog burrow] new land dug {} burrows", dug);
        helper.succeed();
    }

    /**
     * The dug earth (part A): it loses a layer at a time back into the ground, the last one leaving the grass (sometimes a
     * tuft), and the grass under a full block of it lives on (it never shades it dead); the settling chance gives about a
     * layer every 11 days.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void dugEarthSettlesBackIntoTheGround(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        deepField(helper, 0, 0, 8, 8, 6);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(4, FEET, 4));
        SpoilBlock spoil = BurrowBlocks.SPOIL.get();
        level.setBlock(at, spoil.layers(8), 3);
        RandomSource random = RandomSource.create(3);
        BlockPos grass = at.below();
        for (int i = 0; i < 200; i++) {
            level.getBlockState(grass).randomTick(level, grass, random);
        }
        helper.assertTrue(level.getBlockState(grass).is(Blocks.GRASS_BLOCK), "the grass under the dug earth should live, " + level.getBlockState(grass));
        for (int n = 7; n >= 1; n--) {
            SpoilBlock.settle(level, at, level.getBlockState(at), random);
            helper.assertTrue(SpoilBlock.layersAt(level.getBlockState(at)) == n, "the dug earth should lose one layer at a time");
        }
        SpoilBlock.settle(level, at, level.getBlockState(at), random);
        BlockState left = level.getBlockState(at);
        helper.assertTrue(left.isAir() || left == com.antcolonies.savanna.block.DryGrassBlock.lush(), "the last layer should leave the grass, " + left);
        double days = SpoilBlock.SETTLE_ONE_IN * (4096.0 / 3.0) / 24000.0;
        helper.assertTrue(days > 9 && days < 13, "a layer about every 11 days, " + days);
        helper.succeed();
    }

    // --- part B: in and out -------------------------------------------------------------------------------------------

    /** A burrow dug facing south with its top at relative (20, FEET, 7) on a deep field, and a sow with this many piglets near it. */
    static List<WarthogEntity> familyAtBurrow(GameTestHelper helper, WarthogBurrow.Site site, int piglets) {
        WarthogBurrow.digWhole(helper.getLevel(), site);
        BlockPos top = helper.relativePos(site.top());
        List<WarthogEntity> all = new java.util.ArrayList<>();
        all.add(WarthogTests.warthog(helper, 15, 3, Sex.FEMALE, false, top));
        for (int i = 0; i < piglets; i++) {
            all.add(WarthogTests.warthog(helper, 13 + i, 1 + (i % 2) * 2, i % 2 == 0 ? Sex.MALE : Sex.FEMALE, true, top));
        }
        int feet = helper.absolutePos(new BlockPos(0, FEET, 0)).getY();
        for (WarthogEntity w : all) {
            w.moveTo(w.getX(), feet, w.getZ());          // (the plain warthog tests' ground is lower)
            w.setBurrow(site);
        }
        return all;
    }

    /** Where a warthog is in its burrow's frame (x, z). */
    static double[] inFrame(WarthogBurrow.Site site, WarthogEntity w) {
        Direction side = site.facing().getCounterClockWise();
        double dx = w.getX() - (site.origin().getX() + 0.5), dz = w.getZ() - (site.origin().getZ() + 0.5);
        return new double[] {dx * side.getStepX() + dz * side.getStepZ() + 0.5, dx * site.facing().getStepX() + dz * site.facing().getStepZ() + 0.5};
    }

    /**
     * Part B: at dusk the family goes in, the piglets first and the sow last, backing in (she starts her line after
     * every piglet has started its own, and goes down facing out); each lies at its own place in the chamber with a slim
     * box, none pushed off it; from 7:00 the sow comes out first (head out of the dark), the piglets after her one by one,
     * and on the grass each has its own box again.
     */
    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true)
    public static void theFamilyGoesInAtDuskAndOutAt7(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 18.0);
        deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 8)), Direction.SOUTH);
        List<WarthogEntity> family = familyAtBurrow(helper, site, 3);
        WarthogEntity sow = family.get(0);
        Map<WarthogEntity, Integer> wentIn = new java.util.HashMap<>(), cameOut = new java.util.HashMap<>();
        double[] backedWidth = {0};
        float[] backedYaw = {Float.NaN};
        int[] tick = {0}, inAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            for (WarthogEntity w : family) {
                if (w.den() != WarthogDen.OUT && inAt[0] < 0) {
                    wentIn.putIfAbsent(w, tick[0]);
                }
                if (inAt[0] >= 0 && w.den() == WarthogDen.OUT) {
                    cameOut.putIfAbsent(w, tick[0]);
                }
            }
            if (sow.den() == WarthogDen.BACKING) {
                backedWidth[0] = Math.max(backedWidth[0], sow.getBbWidth());
                backedYaw[0] = sow.getYRot();
            }
            if (inAt[0] < 0 && family.stream().allMatch(w -> w.den() == WarthogDen.INSIDE && w.doing() == WarthogEntity.REST)) {
                inAt[0] = tick[0];
                for (WarthogEntity w : family) {
                    double[] f = inFrame(site, w);
                    WarthogBurrow.Bed bed = w == sow ? WarthogBurrow.SOW_BED : null;
                    helper.assertTrue(w.getBbWidth() < 1.0F, "inside, its box should be slim, " + w.getBbWidth());
                    helper.assertTrue(f[0] >= 0 && f[0] <= 3 && f[1] >= 9 && f[1] <= 12, "each should lie in the chamber, " + f[0] + " " + f[1]);
                    if (bed != null) {
                        helper.assertTrue(Math.hypot(f[0] - bed.x(), f[1] - bed.z()) < 0.2, "the sow should lie in the doorway, " + f[0] + " " + f[1]);
                    }
                }
                for (WarthogEntity p : family.subList(1, family.size())) {
                    helper.assertTrue(wentIn.get(p) < wentIn.get(sow), "every piglet should go in before the sow");
                }
                helper.assertTrue(backedWidth[0] > 0 && backedWidth[0] < 1.0F, "she should back in with a slim box, " + backedWidth[0]);
                float out = site.yaw(180.0F);
                helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(backedYaw[0] - out)) < 5.0F, "she should back in facing out, " + backedYaw[0]);
                SavannaMod.LOGGER.info("[warthog den] all in at tick {}: piglets in at {}, the sow at {}", tick[0],
                        family.subList(1, family.size()).stream().map(wentIn::get).toList(), wentIn.get(sow));
                clock.skipTo(7.0);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(inAt[0] >= 0, "not all in yet: " + family.stream().map(w -> w.den() + " " + w.about()).toList());
            for (WarthogEntity w : family) {
                helper.assertTrue(cameOut.containsKey(w), "not all out yet: " + family.stream().map(o -> o.den() + " " + o.about()).toList());
            }
            for (WarthogEntity p : family.subList(1, family.size())) {
                helper.assertTrue(cameOut.get(p) > cameOut.get(sow), "the sow should come out before her piglets");
            }
            for (WarthogEntity w : family) {
                double[] f = inFrame(site, w);
                helper.assertTrue(f[1] < 0.0, "each should end out on the grass, " + f[1]);
                helper.assertTrue(helper.getLevel().noCollision(w, w.getBoundingBox()), "each should stand clear of the blocks");
            }
            helper.assertTrue(sow.getBbWidth() > 1.0F, "out on the grass she has her own box again, " + sow.getBbWidth());
        });
    }

    /**
     * Part B: a warthog saved (its chunk unloaded) halfway down its line is set at its place in the chamber when it is
     * read back, lying; one whose burrow is gone meanwhile is set out at the top.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aWarthogSavedMidLineWakesInItsPlace(GameTestHelper helper) {
        TestClock.still(helper, 18.0);
        deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 8)), Direction.SOUTH);
        WarthogEntity sow = familyAtBurrow(helper, site, 0).get(0);
        ServerLevel level = helper.getLevel();
        WarthogEntity[] read = {null};
        helper.onEachTick(() -> {
            if (read[0] == null && sow.den() == WarthogDen.BACKING && inFrame(site, sow)[1] > 3.0) {
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                sow.save(tag);
                sow.discard();
                read[0] = (WarthogEntity) EntityType.create(tag, level).orElseThrow();
                level.addFreshEntity(read[0]);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(read[0] != null, "she should be saved on her way in, " + sow.den() + " " + sow.about());
            WarthogEntity w = read[0];
            double[] f = inFrame(site, w);
            helper.assertTrue(w.den() == WarthogDen.INSIDE && Math.hypot(f[0] - WarthogBurrow.SOW_BED.x(), f[1] - WarthogBurrow.SOW_BED.z()) < 0.2,
                    "read back, she should be in her place, " + w.den() + " at " + f[0] + " " + f[1]);
            helper.assertTrue(w.doing() == WarthogEntity.REST, "and lying, " + w.about());
        });
    }

    // --- part C: the flight and the night -----------------------------------------------------------------------------

    /** A test player at a frame point of this burrow (its feet on the floor there), in survival or creative. */
    @SuppressWarnings("removal")
    static net.minecraft.server.level.ServerPlayer playerAt(GameTestHelper helper, WarthogBurrow.Site site, double fx, double fz, boolean survival) {
        net.minecraft.server.level.ServerPlayer p = helper.makeMockServerPlayerInLevel();
        p.setGameMode(survival ? net.minecraft.world.level.GameType.SURVIVAL : net.minecraft.world.level.GameType.CREATIVE);
        put(site, p, fx, fz);
        return p;
    }

    static void put(WarthogBurrow.Site site, net.minecraft.world.entity.Entity p, double fx, double fz) {
        Vec3 at = site.point(fx, WarthogBurrow.floor(fx, fz), fz);
        p.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
    }

    /**
     * Part C, the flight: a family by its burrow frightened at midday runs for it; the piglets dive in before the sow,
     * who reverses in and stands in the doorway facing out; they stay in while the danger is near the top, and once it
     * has gone, 30 s on, she looks out and leads them out, the piglets after her.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aFrightenedFamilyRunsIntoItsBurrowAndWaits(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 8)), Direction.SOUTH);
        List<WarthogEntity> family = familyAtBurrow(helper, site, 2);
        WarthogEntity sow = family.get(0);
        net.minecraft.server.level.ServerPlayer[] p = {playerAt(helper, site, -9.5, -3.5, false)};
        sow.flee(p[0], null);
        Map<WarthogEntity, Integer> wentIn = new java.util.HashMap<>();
        int[] tick = {0}, inAt = {-1}, goneAt = {-1}, outAt = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            for (WarthogEntity w : family) {
                if (w.den() != WarthogDen.OUT && inAt[0] < 0) {
                    wentIn.putIfAbsent(w, tick[0]);
                }
            }
            if (inAt[0] < 0 && family.stream().allMatch(w -> w.den() == WarthogDen.INSIDE)) {
                inAt[0] = tick[0];
                for (WarthogEntity pig : family.subList(1, family.size())) {
                    helper.assertTrue(wentIn.get(pig) < wentIn.get(sow), "the piglets should dive in before the sow");
                }
                double[] f = inFrame(site, sow);
                helper.assertTrue(Math.hypot(f[0] - WarthogBurrow.SOW_BED.x(), f[1] - WarthogBurrow.SOW_BED.z()) < 0.2
                        && Math.abs(net.minecraft.util.Mth.wrapDegrees(sow.getYRot() - site.yaw(180.0F))) < 5.0F,
                        "she should stand in the doorway facing out, " + f[0] + " " + f[1] + " " + sow.getYRot());
                helper.assertTrue(sow.doing() != WarthogEntity.REST, "hiding, she stands");
            }
            if (inAt[0] >= 0 && goneAt[0] < 0 && tick[0] - inAt[0] >= 200) {
                helper.assertTrue(sow.den() == WarthogDen.INSIDE, "she should wait while the danger is by the top");
                helper.getLevel().getServer().getPlayerList().remove(p[0]);
                goneAt[0] = tick[0];
            }
            if (goneAt[0] >= 0 && outAt[0] < 0 && family.stream().allMatch(w -> w.den() == WarthogDen.OUT)) {
                outAt[0] = tick[0];
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(inAt[0] >= 0, "not all in: " + family.stream().map(w -> w.den() + " " + w.about()).toList());
            helper.assertTrue(outAt[0] >= 0, "not all out again: " + family.stream().map(w -> w.den() + " " + w.about()).toList());
            helper.assertTrue(outAt[0] - goneAt[0] >= 600, "they should wait 30 s clear first, " + (outAt[0] - goneAt[0]));
            SavannaMod.LOGGER.info("[warthog den] the flight: all in at tick {}, out {} ticks after the danger went", inAt[0], outAt[0] - goneAt[0]);
        });
    }

    /**
     * Review R20-11: one piglet struck in its bed at night: the whole family wakes and runs out by the tunnel, none of them
     * through the earth.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aFamilyStruckInItsBurrowRunsOut(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 8)), Direction.SOUTH);
        List<WarthogEntity> family = familyAtBurrow(helper, site, 2);
        for (WarthogEntity w : family) {
            w.denForTests().settle(w, site);
        }
        java.util.Set<WarthogEntity> out = new java.util.HashSet<>();
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(family.stream().allMatch(w -> w.den() == WarthogDen.INSIDE), "they should lie inside first");
            WarthogEntity struck = family.get(1);
            struck.hurt(struck.damageSources().generic(), 1.0F);
        });
        helper.onEachTick(() -> {
            for (WarthogEntity w : family) {
                if (w.den() == WarthogDen.OUT) {
                    out.add(w);
                } else if (inFrame(site, w)[1] > 5.5) {
                    helper.assertTrue(w.getY() < site.origin().getY() - 1.5, "one goes through the earth, " + w.about());
                }
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(helper.getTick() > 40 && out.size() == family.size(),
                "all should be out: " + family.stream().map(w -> w.den() + " " + w.about()).toList()));
    }

    /** Review R20-14: a piglet killed at one blow sends its mother running, as a blow it lives through does. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aPigletKilledAtOneBlowAlarmsItsMother(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 8)), Direction.SOUTH);
        List<WarthogEntity> family = familyAtBurrow(helper, site, 1);
        helper.runAtTickTime(30, () -> {
            WarthogEntity sow = family.get(0), piglet = family.get(1);
            helper.assertFalse(sow.fleeing(), "she should be calm first, " + sow.about());
            piglet.hurt(piglet.damageSources().generic(), 100.0F);
            helper.assertFalse(piglet.isAlive(), "the blow should kill it");
            helper.assertTrue(sow.fleeing(), "she should run, " + sow.about());
            helper.succeed();
        });
    }

    /**
     * Review R14-6: a warthog's burrow is never read while its land is not loaded (the server would wait for the disk): the
     * lip over the mouth broken, it takes the burrow to be whole till the land is loaded, then sees it is not and is out.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aBurrowInUnloadedLandIsNotLookedAt(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 8)), Direction.SOUTH);
        WarthogEntity sow = familyAtBurrow(helper, site, 0).get(0);
        sow.denForTests().settle(sow, site);
        helper.runAtTickTime(10, () -> {
            helper.getLevel().setBlock(site.at(0, -1, 5), Blocks.AIR.defaultBlockState(), 2);
            sow.tickCount += 20;                             // (it looks once a second)
            com.antcolonies.colony.LandReady.pretendNotReadyForTests(site.origin(), 2, true);
            try {
                sow.tick();
            } finally {
                com.antcolonies.colony.LandReady.pretendNotReadyForTests(site.origin(), 2, false);
            }
            helper.assertTrue(sow.den() == WarthogDen.INSIDE, "it looked at a burrow in unloaded land");
            sow.tickCount += 20;
            sow.tick();
            helper.assertTrue(sow.den() == WarthogDen.OUT, "its burrow broken and loaded, it should be out, " + sow.den());
            helper.succeed();
        });
    }

    /**
     * Review R14-3: piglets left without their mother, frightened, dive into their burrow and stay in while the danger is by
     * the top and for 30 s after (they came straight back out to it); at dusk they go in by themselves and lie down.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void orphansHideAndSleepInTheirBurrow(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 8.0);
        deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 8)), Direction.SOUTH);
        List<WarthogEntity> family = familyAtBurrow(helper, site, 2);
        family.get(0).discard();
        List<WarthogEntity> orphans = family.subList(1, 3);
        net.minecraft.server.level.ServerPlayer p = playerAt(helper, site, -9.5, -3.5, false);
        orphans.get(0).flee(p, null);
        int[] inAt = {-1}, goneAt = {-1}, outAt = {-1};
        helper.onEachTick(() -> {
            int t = (int) helper.getTick();
            if (inAt[0] < 0 && orphans.stream().allMatch(w -> w.den() == WarthogDen.INSIDE)) {
                inAt[0] = t;
            }
            if (inAt[0] >= 0 && t < inAt[0] + 700) {
                for (WarthogEntity w : orphans) {
                    helper.assertTrue(w.den() == WarthogDen.INSIDE, "an orphan came out " + (t - inAt[0]) + " ticks after hiding, " + w.about());
                }
            }
            if (inAt[0] >= 0 && goneAt[0] < 0 && t >= inAt[0] + 200) {
                goneAt[0] = t;
                helper.getLevel().getServer().getPlayerList().remove(p);
            }
            if (goneAt[0] >= 0 && outAt[0] < 0 && orphans.stream().allMatch(w -> w.den() == WarthogDen.OUT)) {
                outAt[0] = t;
                clock.skipTo(18.0);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(outAt[0] >= 0, "not hidden and out again yet, in at " + inAt[0] + ": " + orphans.stream().map(w -> w.den() + " " + w.about()).toList());
            for (WarthogEntity w : orphans) {
                helper.assertTrue(w.den() == WarthogDen.INSIDE && w.doing() == WarthogEntity.REST, "an orphan is not asleep below, " + w.den() + " " + w.about());
            }
        });
    }

    /**
     * Review R14-4: a sow walled in within sight of her burrow does not run at the wall for good after a fright (she stops
     * within half a minute), and at night she lies down where she is; her litter due, it is born there.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aWalledInSowGivesUpHerWayHome(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 8.0);
        deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(28, FEET, 8)), Direction.SOUTH);
        WarthogEntity sow = familyAtBurrow(helper, site, 0).get(0);
        sow.moveTo(helper.absoluteVec(new Vec3(8.5, FEET, 8.5)));
        for (int x = 5; x <= 11; x++) {
            for (int z = 5; z <= 11; z++) {
                if (x == 5 || x == 11 || z == 5 || z == 11) {
                    for (int y = FEET; y <= FEET + 2; y++) {
                        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.COBBLESTONE.defaultBlockState(), 2);
                    }
                }
            }
        }
        helper.runAtTickTime(20, () -> sow.flee(null, sow.position().add(-2.0, 0.0, 0.0)));
        helper.runAtTickTime(25, () -> helper.assertTrue(sow.fleeing(), "she should be running, " + sow.about()));
        helper.runAtTickTime(620, () -> {
            helper.assertFalse(sow.fleeing(), "she still runs at the wall, " + sow.about());
            sow.setCarrying(0);
            clock.skipTo(20.0);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 620 && sow.doing() == WarthogEntity.REST, "she should lie down for the night, " + sow.about());
            helper.assertTrue(sow.carryingLeft() < 0, "her litter should be born where she lies, " + sow.carryingLeft());
        });
    }

    /**
     * Part C, the night: a creative player by the mouth is ignored; a survival one standing within 8 brings the sow up to
     * the mouth to snort and watch; stepping into the trench by the hole brings her charge and tusk hook; once it has
     * gone she backs down to her place and lies down again.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void atNightTheSowWatchesTheMouthAndCharges(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 8)), Direction.SOUTH);
        List<WarthogEntity> family = familyAtBurrow(helper, site, 1);
        WarthogEntity sow = family.get(0);
        for (WarthogEntity w : family) {
            w.denForTests().settle(w, site);
        }
        net.minecraft.server.level.ServerPlayer[] p = {playerAt(helper, site, -2.5, -1.0, false)};
        int[] tick = {0}, phase = {0}, at = {0};
        float[] health = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            switch (phase[0]) {
                case 0 -> {                                  // creative: ignored
                    if (tick[0] >= 100) {
                        helper.assertTrue(sow.den() == WarthogDen.INSIDE, "a creative player should be ignored, " + sow.den());
                        helper.getLevel().getServer().getPlayerList().remove(p[0]);
                        p[0] = MatabeleDefenceTests.survivalPlayer(helper);
                        put(site, p[0], -2.5, -1.0);
                        phase[0] = 1;
                        at[0] = tick[0];
                    }
                }
                case 1 -> {                                  // survival on the grass: up to the mouth
                    if (inFrame(site, sow)[1] < 6.3 && sow.den() == WarthogDen.GOING) {
                        phase[0] = 2;
                        at[0] = tick[0];
                    }
                }
                case 2 -> {                                  // into the trench by the hole
                    if (tick[0] - at[0] == 40) {
                        health[0] = p[0].getHealth();
                        put(site, p[0], 0.5, 3.0);
                    }
                    if (tick[0] - at[0] > 40 && p[0].getHealth() < health[0]) {
                        phase[0] = 3;
                        at[0] = tick[0];
                        helper.getLevel().getServer().getPlayerList().remove(p[0]);
                    }
                }
                default -> {
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(phase[0] == 3, "phase " + phase[0] + ": " + sow.den() + " at " + inFrame(site, sow)[1] + ", " + sow.about());
            helper.assertTrue(sow.den() == WarthogDen.INSIDE && sow.doing() == WarthogEntity.REST, "she should lie in her place again, " + sow.about());
            double[] f = inFrame(site, sow);
            helper.assertTrue(Math.hypot(f[0] - WarthogBurrow.SOW_BED.x(), f[1] - WarthogBurrow.SOW_BED.z()) < 0.2, "in the doorway, " + f[1]);
        });
    }
}
