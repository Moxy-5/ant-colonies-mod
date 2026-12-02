package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.MartialEagleEntity;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.EagleNestBlock;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.GroundSticks;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.acacia.AcaciaPlacer;
import com.antcolonies.savanna.worldgen.EagleNests;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Neon's new acacias growing in the tree book (the acacias remake, step 5, docs/plans/acacia-remake.md): planted as
 * the test command plants them, they grow a day at a time as today's trees do, their limb blocks holding their shape's
 * cubes; they do not die yet (step 6); an eagle finds a perch on them and nests in their fork, its bowl kept clear as
 * the tree grows on.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class NewAcaciaTests {
    private static final int MIDDLE = 32;

    /** Open grassland over the whole 65-block arena: grass on 2 blocks of dirt. */
    private static void grassland(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 65; x++) {
            for (int z = 0; z < 65; z++) {
                BlockPos top = helper.absolutePos(new BlockPos(x, SURFACE - 1, z));
                level.setBlock(top.below(2), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(top.below(), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(top, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
    }

    /**
     * Where the world differs from a tree's shape at its placed age (above the ground): a block not the shape's, or a
     * limb block whose cubes are not the shape's (the arena's ceiling aside). Up to 3 told.
     */
    private static List<String> differences(ServerLevel level, Forest.Tree t) {
        TreePlacer.Placed shape = TreePlacer.placed(t.kind, t.seed, t.placedAge, TreeStage.LIVING);
        List<String> out = new ArrayList<>();
        int n = 0;
        for (int i = 0; i < shape.size(); i++) {
            if (shape.ys()[i] < 0) {
                continue;
            }
            BlockPos pos = t.foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]);
            BlockState there = level.getBlockState(pos);
            if (there.is(Blocks.BARRIER)) {
                continue;
            }
            String wrong = null;
            if (!there.equals(shape.states()[i])) {
                wrong = there + " where its shape has " + shape.states()[i];
            } else if (shape.cubesAt(i) != null && !(level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be
                    && be.cubes().equals(shape.cubesAt(i)))) {
                wrong = "a limb block with other cubes";
            }
            if (wrong != null && n++ < 3) {
                out.add(wrong + " at " + shape.xs()[i] + ", " + shape.ys()[i] + ", " + shape.zs()[i]);
            }
        }
        if (n > 3) {
            out.add("and " + (n - 3) + " more");
        }
        return out;
    }

    /** A seed of this new acacia kind that lives these days from this age (as {@code TreeGrowthTests.seedFor}). */
    private static long livingSeed(double age, long base, int days) {
        return TreeGrowthTests.seedFor(age, base, days, false);
    }

    /**
     * An umbrella thorn of the new acacias planted as a seedling in the tree book grows a day at a time for 40 days, to
     * grown: each day its shape in the world is its age's, block for block and cube for cube (so, its shapes losing no
     * wood day to day, AcaciaGrowthTest, neither does the world). It does not die (its death
     * is step 6): the test command's kill and fell leave it standing. It drops sticks as today's acacias do. Also times
     * a day's step.
     */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void aNewAcaciaGrowsFromASeedlingADayAtATime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        int days = 40;
        String kind = "umbrella_thorn_v2";
        long seed = livingSeed(0, base, days);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree(kind, foot, seed, 0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 0, "the seedling was not placed: " + t.placedAge);
        helper.assertTrue(level.getBlockState(foot).is(TreePlacer.placed(kind, seed, 0, TreeStage.LIVING).states()[0].getBlock()),
                "no seedling block at its foot: " + level.getBlockState(foot));
        double age = 0;
        long worst = 0, worstShape = 0;
        int limbBlocks = 0, worstDay = 0;
        for (int d = 1; d <= days; d++) {
            // the day's shape worked out first (in the game the book works shapes out off the game's thread), then the day
            long start = System.nanoTime();
            TreePlacer.placed(kind, seed, TreeLife.shapeAge(TreeLife.grow(t.age, TreeLife.speed(seed))), TreeStage.LIVING);
            worstShape = Math.max(worstShape, System.nanoTime() - start);
            start = System.nanoTime();
            forest.update(level, t, base + d);
            if (System.nanoTime() - start > worst) {
                worst = System.nanoTime() - start;
                worstDay = d;
            }
            helper.assertTrue(forest.at(foot) == t, "the new acacia died on day " + d + " (its seed should live)");
            helper.assertTrue(t.age > age || t.age >= 1.25, "day " + d + ": it did not grow");
            helper.assertTrue(t.placedAge == TreeLife.shapeAge(t.age), "day " + d + ": its shape in the world is behind: " + t.placedAge);
            age = t.age;
            List<String> wrong = differences(level, t);
            helper.assertTrue(wrong.isEmpty(), "day " + d + " (age " + t.placedAge + "): the world is not its shape: " + String.join("; ", wrong));
        }
        helper.assertTrue(t.age >= 0.95, "40 days did not grow it near grown: " + t.age);
        TreePlacer.Placed grown = TreePlacer.placed(kind, seed, t.placedAge, TreeStage.LIVING);
        for (int i = 0; i < grown.size(); i++) {
            limbBlocks += grown.cubesAt(i) != null ? 1 : 0;
        }
        helper.assertTrue(limbBlocks > 100, "a near-grown new acacia with only " + limbBlocks + " limb blocks");
        // Its death waits for the remake's step 6.
        helper.assertTrue(!forest.killNow(level, t) && t.living(), "a new acacia was killed (its death is step 6)");
        helper.assertTrue(!forest.fellNow(level, t) && t.living(), "a new acacia was felled (its fall is step 6)");
        helper.assertTrue(GroundSticks.drops(kind), "a new acacia drops no sticks");
        SavannaMod.LOGGER.info("[trees] a new acacia's day: worst {} ms (day {}), its shape worked out in {} ms at worst; near grown at day {}: {} blocks,"
                + " {} limb blocks ({})", String.format("%.2f", worst / 1e6), worstDay, String.format("%.2f", worstShape / 1e6), days, grown.size(),
                limbBlocks, AcaciaPlacer.count(grown));
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * A grown camel thorn of the new acacias in the tree book: an eagle finds its perch on the tree's top (a limb end or
     * its leaves; standing on the limb's own cubes, not the air beside them) and its nest goes in the fork where the
     * finder puts it, with a way in from the world as the eagle reads it; the nest's bowl has none of the tree's leaves,
     * and as the tree grows on the bowl stays clear and the nest stays.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void anEagleNestsAndPerchesInANewAcacia(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        String kind = "camel_thorn_v2";
        long seed = AcaciaPlacer.gameSeed(TreePlacer.kind(kind), 'B', 2);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree(kind, foot, seed, 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 1.0, "the grown tree was not placed: " + t.placedAge);
        TreePlacer.Placed shape = TreePlacer.placed(kind, seed, 1.0, TreeStage.LIVING);

        // its perch
        BlockPos perch = MartialEagleEntity.findPerchForTests(level, foot, 24);
        helper.assertTrue(perch != null, "an eagle finds no perch on a grown new acacia");
        BlockState on = level.getBlockState(perch);
        helper.assertTrue(on.getBlock() instanceof AcaciaLimbBlock || on.getBlock() instanceof AcaciaLeavesBlock,
                "the perch is not the tree's: " + on + " at " + perch);
        helper.assertTrue(MartialEagleEntity.perchStandsForTests(level, perch), "the perch at " + perch + " does not stand");
        Vec3 spot = MartialEagleEntity.perchSpotForTests(level, perch);
        boolean onIt = false;
        for (AABB box : on.getCollisionShape(level, perch).toAabbs()) {
            AABB b = box.move(perch);
            onIt |= spot.x >= b.minX && spot.x <= b.maxX && spot.z >= b.minZ && spot.z <= b.maxZ && Math.abs(spot.y - b.maxY) < 1e-6;
        }
        helper.assertTrue(onIt, "the eagle stands beside its perch's wood: " + spot + " on " + on);

        // its nest
        BlockPos nest = EagleNests.putEmpty(level, shape, foot, EagleNestBlock.LINED);
        helper.assertTrue(nest != null, "the finder puts no nest in a grown new camel thorn");
        helper.assertTrue(MartialEagleEntity.wayInForTests(level, nest), "the nest at " + nest + " has no way in, as the eagle reads the world");
        int leaves = bowlLeaves(level, nest);
        helper.assertTrue(leaves == 0, leaves + " leaves left in the new nest's bowl");
        // grown on (1.0 to 1.01 takes a few days): the bowl stays clear, the nest stays
        for (int d = 1; d <= 8; d++) {
            forest.update(level, t, base + d);
        }
        helper.assertTrue(t.placedAge > 1.0, "the grown tree did not grow on: " + t.placedAge);
        helper.assertTrue(level.getBlockState(nest).getBlock() instanceof EagleNestBlock, "the nest went as the tree grew");
        leaves = bowlLeaves(level, nest);
        helper.assertTrue(leaves == 0, leaves + " leaves grew into the nest's bowl");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /** The tree's leaves in a nest's bowl (the 3 x 3 cells round it, its row and the two over it). */
    private static int bowlLeaves(ServerLevel level, BlockPos nest) {
        int n = 0;
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockState s = level.getBlockState(nest.offset(dx, dy, dz));
                    if (s.getBlock() instanceof AcaciaLeavesBlock) {
                        n++;
                    }
                }
            }
        }
        return n;
    }
}
