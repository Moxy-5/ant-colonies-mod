package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.MartialEagleEntity;
import com.antcolonies.savanna.block.AcaciaHangingBlock;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.EagleNestBlock;
import com.antcolonies.savanna.block.FallenBranchBlock;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.GroundSticks;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.acacia.AcaciaPlacer;
import com.antcolonies.savanna.worldgen.EagleNests;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Neon's new acacias in the tree book (the acacias remake, steps 5 and 6, docs/plans/acacia-remake.md): planted as
 * the test command plants them, they grow a day at a time as today's trees do, their limb blocks holding their shape's
 * cubes; an eagle finds a perch on them and nests in their fork, its bowl kept clear as the tree grows on; they die
 * (their leaves dry and drop the day they die, the bare snag, the boughs breaking off one by one and lying as fallen
 * branches, the fall drawn in sight with their stubs, the log laid where it fell).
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

    /**
     * A grown umbrella thorn of the new acacias killed (the testing command's kill, as old age kills it) goes through
     * its dead stages as the tree book brings it up to date, out of sight (a test has no player): half through its death
     * day some leaves have dried brown, some are still green and some have dropped, the wood untouched; by the day's end
     * every leaf, wisp, thorn and pod is gone; the next day it is the page's snag, block for block and cube for cube;
     * while it sheds its limb blocks only go, never come back, ending as the shed shape's, and the broken boughs lie on
     * the ground as fallen branches; after its storm wait it lies: the page's stump, log and stubs laid on the land, no
     * limb block of it left, the stubs it broke lying as fallen branches, and its record stays while the log lies there.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aNewAcaciaDiesWithersShedsAndLies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        String kind = "umbrella_thorn_v2";
        long seed = AcaciaPlacer.gameSeed(TreePlacer.kind(kind), 'A', 1);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree(kind, foot, seed, 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 1.0, "the grown tree was not placed: " + t.placedAge);
        TreePlacer.Placed living = TreePlacer.placed(kind, seed, 1.0, TreeStage.LIVING);
        int woodBefore = woodIn(level, t, living);
        helper.assertTrue(forest.killNow(level, t) && t.dead(), "the new acacia was not killed");
        long died = t.died;

        // the death day, half through: some leaves dry, some green, some gone; the wood as it was
        forest.update(level, t, died, died + 0.45);
        int[] half = leavesIn(level, t, living);
        helper.assertTrue(half[0] > 0 && half[1] > 0 && half[2] > 0, "half through its death day (step " + t.step + "): "
                + half[0] + " green, " + half[1] + " dry, " + half[2] + " dropped leaves (all three wanted)");
        helper.assertTrue(woodIn(level, t, living) == woodBefore, "its wood changed as its leaves withered");
        // the day's end: no leaf or hanging left
        forest.update(level, t, died, died + 0.95);
        int[] end = leavesIn(level, t, living);
        helper.assertTrue(end[0] + end[1] == 0 && end[3] == 0, "at its death day's end " + end[0] + " green and " + end[1] + " dry leaves, "
                + end[3] + " hanging left");

        // the snag
        forest.update(level, t, died + 2, died + 2.0);
        helper.assertTrue(t.placedStage == TreeStage.SNAG, "two days dead it is not a snag: " + t.placedStage.id);
        TreePlacer.Placed snag = TreePlacer.placed(kind, seed, t.placedAge, TreeStage.SNAG);
        List<String> wrong = differences(level, t, TreeStage.SNAG, snag);
        helper.assertTrue(wrong.isEmpty(), "the snag is not the page's: " + String.join("; ", wrong));

        // shedding, step by step
        var treeKind = TreePlacer.kind(kind);
        double shedFrom = TreeLife.stageFrom(treeKind, seed, TreeStage.SHED), fallFrom = TreeLife.stageFrom(treeKind, seed, TreeStage.FALLEN);
        int limbs = limbsIn(level, t, snag), branchesBefore = branchesAround(level, foot);
        for (int k = 0; k <= TreeLife.STEPS; k++) {
            double time = died + shedFrom + (fallFrom - shedFrom) * TreeLife.slowPart(TreeStage.SHED) * k / TreeLife.STEPS + 0.01;
            forest.update(level, t, (long) Math.floor(time), time);
            int now = limbsIn(level, t, snag);
            helper.assertTrue(now <= limbs, "shed step " + t.step + ": its limb blocks went from " + limbs + " to " + now + " (they only go)");
            limbs = now;
        }
        TreePlacer.Placed shed = TreePlacer.placed(kind, seed, t.placedAge, TreeStage.SHED);
        helper.assertTrue(t.placedStage == TreeStage.SHED && t.placedStep == TreeLife.fullStep(TreeStage.SHED), "not fully shed: "
                + t.placedStage.id + " step " + t.placedStep);
        wrong = differences(level, t, TreeStage.SHED, shed);
        helper.assertTrue(wrong.isEmpty(), "the shed snag is not the page's: " + String.join("; ", wrong));
        int branches = branchesAround(level, foot) - branchesBefore;
        helper.assertTrue(branches >= 2, "its broken boughs left " + branches + " fallen branch blocks on the ground");

        // it lies, after its storm wait
        double lies = died + fallFrom + TreeLife.RAIN_WAIT + 0.5;
        forest.update(level, t, (long) Math.floor(lies), lies);
        helper.assertTrue(t.placedStage == TreeStage.FALLEN, "it does not lie: " + t.placedStage.id);
        TreePlacer.Placed lying = TreePlacer.rest(TreePlacer.placed(kind, seed, t.placedAge, TreeStage.FALLEN), foot, TreePlacer.ground(level, foot));
        int logMissing = 0;
        for (int i = 0; i < lying.size(); i++) {
            BlockState there = level.getBlockState(foot.offset(lying.xs()[i], lying.ys()[i], lying.zs()[i]));
            logMissing += there.equals(lying.states()[i]) ? 0 : 1;
        }
        helper.assertTrue(logMissing == 0, logMissing + " of the " + lying.size() + " blocks of its stump and log are not there");
        int limbBlocks = countAround(level, foot, 30, b -> b.getBlock() instanceof AcaciaLimbBlock);
        helper.assertTrue(limbBlocks == 0, limbBlocks + " limb blocks of it left after it fell");
        int stubBranches = branchesAround(level, foot) - branchesBefore - branches;
        helper.assertTrue(stubBranches > 0, "the stubs it broke as it fell left no fallen branches (" + stubBranches + ")");
        forest.lookForLogNow(level, t);
        helper.assertTrue(forest.at(foot) == t, "the record of its log was ended while the log lies there");
        SavannaMod.LOGGER.info("[trees] a new acacia died: {} wood cubes, {} fallen branch blocks from its boughs and {} from its stubs, its log {} blocks",
                woodBefore, branches, stubBranches, lying.size());
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * A grown camel thorn of the new acacias felled in sight (the testing command's fell, as a storm brings a dead one
     * down): it is put into its shed shape and creaks, then its standing wood is drawn swinging over by displays, its
     * stubs among them as small boxes (each box of a limb block's cubes a display of its bark's trunk block, scaled), and
     * it lands: the displays gone, the log lying, no limb block of it left, the stubs it broke lying as fallen branches.
     */
    @GameTest(template = "arena", timeoutTicks = 300)
    public static void aNewAcaciaFallsInSight(GameTestHelper helper) {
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
        helper.assertTrue(forest.fellNow(level, t), "the new acacia would not fall");
        helper.assertTrue(!forest.fellNow(level, t), "a falling tree was made to fall again");
        int branchesShed = branchesAround(level, foot); // its boughs, off as it was put into its shed shape
        helper.runAfterDelay(TreeFall.CREAK + 10, () -> {
            helper.assertTrue(forest.falling(t), "the tree is not falling");
            List<Display.BlockDisplay> drawn = level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(foot).inflate(40),
                    d -> d.getTags().contains(TreeFall.TAG));
            int boxes = 0;
            for (Display.BlockDisplay d : drawn) {
                var scale = d.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getCompound("transformation")
                        .getList("scale", net.minecraft.nbt.Tag.TAG_FLOAT);
                boolean small = false;
                for (int k = 0; k < scale.size(); k++) {
                    small |= scale.getFloat(k) < 0.99F;
                }
                boxes += small ? 1 : 0;
            }
            helper.assertTrue(drawn.size() > 50, "only " + drawn.size() + " displays draw the falling tree");
            helper.assertTrue(boxes > 20, "only " + boxes + " of its " + drawn.size() + " displays are its stubs' boxes");
            helper.assertTrue(drawn.size() <= 2500, drawn.size() + " displays draw one tree");
            SavannaMod.LOGGER.info("[trees] a new acacia falling: {} displays, {} of them its stubs' boxes", drawn.size(), boxes);
        });
        helper.runAfterDelay(TreeFall.CREAK + TreeFall.DROP + 10, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN && !t.toppling, "it did not land: " + t.placedStage.id);
            int drawn = level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(foot).inflate(40),
                    d -> d.getTags().contains(TreeFall.TAG)).size();
            helper.assertTrue(drawn == 0, drawn + " displays left after the crash");
            int limbBlocks = countAround(level, foot, 30, b -> b.getBlock() instanceof AcaciaLimbBlock);
            helper.assertTrue(limbBlocks == 0, limbBlocks + " limb blocks of it left after it fell");
            int log = countAround(level, foot, 30, b -> b.getBlock() instanceof AcaciaTrunkBlock);
            helper.assertTrue(log > 30, "its fallen log is only " + log + " blocks");
            int stubBranches = branchesAround(level, foot) - branchesShed;
            helper.assertTrue(stubBranches > 0, "the stubs it broke in the crash left no fallen branches (" + stubBranches + ")");
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /** Where the world differs from a tree's shape in this stage (above the ground; the arena's ceiling aside): up to 3 told. */
    private static List<String> differences(ServerLevel level, Forest.Tree t, TreeStage stage, TreePlacer.Placed shape) {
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
                wrong = there + " where its " + stage.id + " has " + shape.states()[i];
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

    /** The leaves at a living shape's leaf cells now: green, dry, dropped; and the hanging blocks still there. */
    private static int[] leavesIn(ServerLevel level, Forest.Tree t, TreePlacer.Placed living) {
        int[] n = new int[4];
        for (int i = 0; i < living.size(); i++) {
            BlockState was = living.states()[i];
            BlockState there = level.getBlockState(t.foot.offset(living.xs()[i], living.ys()[i], living.zs()[i]));
            if (was.getBlock() instanceof AcaciaHangingBlock) {
                n[3] += there.is(was.getBlock()) ? 1 : 0;
                continue;
            }
            boolean leaf = was.getBlock() instanceof AcaciaLeavesBlock
                    || was.getBlock() instanceof AcaciaLimbBlock && was.getValue(AcaciaLimbBlock.LEAF) != AcaciaLimbBlock.Leaf.NONE;
            if (!leaf) {
                continue;
            }
            boolean dry = false, here = false;
            if (there.getBlock() instanceof AcaciaLeavesBlock) {
                here = true;
                dry = there.getValue(AcaciaLeavesBlock.TONE) == AcaciaLeavesBlock.Tone.DRY;
            } else if (there.getBlock() instanceof AcaciaLimbBlock) {
                AcaciaLimbBlock.Leaf l = there.getValue(AcaciaLimbBlock.LEAF);
                here = l != AcaciaLimbBlock.Leaf.NONE;
                dry = l == AcaciaLimbBlock.Leaf.DRY || l == AcaciaLimbBlock.Leaf.DRY_RIM;
            }
            n[!here ? 2 : dry ? 1 : 0]++;
        }
        return n;
    }

    /** The wood of a shape still there, in quarter cubes: a trunk block's 64, a limb block's own. */
    private static int woodIn(ServerLevel level, Forest.Tree t, TreePlacer.Placed shape) {
        int n = 0;
        for (int i = 0; i < shape.size(); i++) {
            BlockPos pos = t.foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]);
            BlockState there = level.getBlockState(pos);
            if (there.getBlock() instanceof AcaciaTrunkBlock) {
                n += 64;
            } else if (there.getBlock() instanceof AcaciaLimbBlock && level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be) {
                n += be.cubes().count();
            }
        }
        return n;
    }

    /** The limb blocks at a shape's cells now. */
    private static int limbsIn(ServerLevel level, Forest.Tree t, TreePlacer.Placed shape) {
        int n = 0;
        for (int i = 0; i < shape.size(); i++) {
            n += level.getBlockState(t.foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i])).getBlock() instanceof AcaciaLimbBlock ? 1 : 0;
        }
        return n;
    }

    /** Fallen branch blocks on the arena's ground round a foot. */
    private static int branchesAround(ServerLevel level, BlockPos foot) {
        return countAround(level, foot, 30, b -> b.getBlock() instanceof FallenBranchBlock);
    }

    /** Blocks of a kind within {@code reach} across of a foot, from 3 under it to 30 over it. */
    private static int countAround(ServerLevel level, BlockPos foot, int reach, Predicate<BlockState> what) {
        int n = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                for (int y = -3; y <= 30; y++) {
                    if (what.test(level.getBlockState(p.setWithOffset(foot, x, y, z)))) {
                        n++;
                    }
                }
            }
        }
        return n;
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
