package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.HashSet;
import java.util.Set;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.GrownLimbBlock;
import com.antcolonies.savanna.registry.ShepherdBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.shepherd.ShepherdPlacer;
import com.antcolonies.savanna.tree.shepherd.ShepherdShape;
import com.antcolonies.savanna.worldgen.GiantTreePiece;
import com.antcolonies.savanna.worldgen.GiantTreePiece;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The shepherd's tree of the gold grass plains in the tree book ({@code docs/plans/dry-savanna.md}, "The shepherd's
 * tree"): it grows up from its seedling, stands green for good, gives shade an animal can stand in, loses a bough with
 * the leaves on it, and cut through it falls and lies. Where new land puts it: {@link SavannaWorldTests}.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class ShepherdTreeTests {
    private static final int MIDDLE = 32;

    private static Forest.Tree stand(GameTestHelper helper, ShepherdShape.Form form, long dice) {
        return stand(helper, form, false, dice);
    }

    /** A shepherd's tree of a form, green or dead, in the middle of the arena, put as the command puts it. */
    private static Forest.Tree stand(GameTestHelper helper, ShepherdShape.Form form, boolean dead, long dice) {
        NewAcaciaTests.grassland(helper);
        Forest.shapesAtOnce = true;
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        for (BlockPos p : around(foot)) { // (the arena's ceiling, lower than the tree)
            if (level.getBlockState(p).is(Blocks.BARRIER)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        RandomSource random = RandomSource.create(dice);
        GiantTreeStructure.Pick pick;
        do {
            pick = GiantTreeStructure.pick("shepherd", random);
        } while (ShepherdShape.form(pick.seed()) != form || ShepherdShape.dead(pick.seed()) != dead);
        GiantTreePiece.put(level, pick, foot);
        Forest.Tree t = Forest.get(level).at(foot);
        helper.assertTrue(t != null && t.living() != dead && t.dead() == dead && t.stays() && t.placedAge >= 0, "the shepherd's tree is not in the tree book as it stands");
        return t;
    }

    /** All the blocks a tree can reach over the arena's ground, standing or lying. */
    static Iterable<BlockPos> around(BlockPos foot) {
        return BlockPos.betweenClosed(foot.offset(-18, 0, -18), foot.offset(18, 16, 18));
    }

    /** Blocks of a shape missing from the world, or with other cubes than the shape's (those of {@code except} aside). */
    static int wrong(ServerLevel level, TreePlacer.Placed shape, BlockPos foot, Set<BlockPos> except) {
        int wrong = 0;
        for (int i = 0; i < shape.size(); i++) {
            BlockPos pos = foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]);
            if (except.contains(pos)) {
                continue;
            }
            long want = shape.cubesAt(i) == null ? 0 : shape.cubesAt(i).all(), there = level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be ? be.cubes().all() : 0;
            if (level.getBlockState(pos) != shape.states()[i] || there != want) {
                wrong++;
                SavannaMod.LOGGER.info("[trees] not as the shape: {} from the foot is {} with cubes {}, should be {} with {}", pos.subtract(foot).toShortString(),
                        level.getBlockState(pos), Long.toHexString(there), shape.states()[i], Long.toHexString(want));
            }
        }
        return wrong;
    }

    /**
     * Whether a felled tree lies as its log's shape but for the wood chopped off it ({@code gone}: about so many cubes, review
     * R18-7): no cube of its own where the shape has none, and hardly more missing than that. Null: it does.
     */
    static @org.jetbrains.annotations.Nullable String liesWithout(ServerLevel level, TreePlacer.Placed log, BlockPos foot, int gone) {
        int all = 0, missing = 0, more = 0;
        for (int i = 0; i < log.size(); i++) {
            if (log.cubesAt(i) != null) {
                long want = log.cubesAt(i).all(), there = level.getBlockEntity(foot.offset(log.xs()[i], log.ys()[i], log.zs()[i])) instanceof AcaciaLimbBlockEntity be ? be.cubes().all() : 0;
                all += Long.bitCount(want);
                missing += Long.bitCount(want & ~there);
                more += Long.bitCount(there & ~want);
            }
        }
        return more == 0 && missing > 0 && missing <= gone * 1.5 + 8 ? null : missing + " of its log's " + all + " cubes missing, " + gone + " chopped off it, " + more + " where it has none";
    }

    /** The cubes of a shape in some places. */
    static int cubesIn(TreePlacer.Placed shape, BlockPos foot, Set<BlockPos> places) {
        int n = 0;
        for (int i = 0; i < shape.size(); i++) {
            n += shape.cubesAt(i) != null && places.contains(foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i])) ? shape.cubesAt(i).count() : 0;
        }
        return n;
    }

    /** Blocks of the tree's wood and leaves in the arena. */
    private static int count(ServerLevel level, BlockPos foot, boolean leaves) {
        int n = 0;
        for (BlockPos p : around(foot)) {
            BlockState s = level.getBlockState(p);
            n += leaves ? s.getBlock() instanceof AcaciaLeavesBlock ? 1 : 0 : s.getBlock() instanceof GrownLimbBlock ? 1 : 0;
        }
        return n;
    }

    /** Quarter cubes of the tree's wood in the arena. */
    static int cubes(ServerLevel level, BlockPos foot) {
        int n = 0;
        for (BlockPos p : around(foot)) {
            n += level.getBlockEntity(p) instanceof AcaciaLimbBlockEntity be ? be.cubes().count() : 0;
        }
        return n;
    }

    static void breakAt(ServerLevel level, Forest forest, BlockPos pos) {
        level.destroyBlock(pos, false);
        forest.brokenAt(pos);
    }

    /**
     * Every form, green and dead: every block and cube where its shape says; 2,000 days later the same, its seed's shape.
     * No termite food (nothing says the termites eat it). A green one's leaves count as leaves and its wood as a tree's, so
     * animals find their shade under it: ground a player can stand on with a block to spare over the head, under its crown.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aShepherdsTreeStaysGreenForGoodAndGivesShade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        for (int look = 0; look < 2 * ShepherdShape.Form.values().length; look++) {
            ShepherdShape.Form form = ShepherdShape.Form.values()[look / 2];
            boolean dead = look % 2 == 1;
            Forest.Tree t = stand(helper, form, dead, 5);
            TreePlacer.Placed shape = ShepherdPlacer.placed(t.seed, 1, TreeStage.LIVING);
            int wrong = wrong(level, shape, t.foot, Set.of());
            helper.assertTrue(wrong == 0, wrong + " of the " + form + " tree's " + shape.size() + " blocks are not as its shape");
            long today = Forest.today(level);
            for (int days : new int[] {1, 60, 2000}) {
                forest.update(level, t, today + days, today + days + 0.5);
            }
            helper.assertTrue(forest.at(t.foot) == t && t.dead() == dead && !t.fell && !forest.killNow(level, t) && wrong(level, shape, t.foot, Set.of()) == 0, "2,000 days changed the " + form + " tree");
            int shaded = 0;
            for (BlockPos p : BlockPos.betweenClosed(t.foot.offset(-9, 0, -9), t.foot.offset(9, 0, 9))) {
                shaded += level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) > t.foot.getY() + 3
                        && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                        && level.getBlockState(p.above(2)).getCollisionShape(level, p.above(2)).isEmpty() ? 1 : 0;
            }
            SavannaMod.LOGGER.info("[trees] a shepherd's tree ({}{}): {} blocks, {} columns of shade to stand in", form, dead ? ", dead" : "", shape.size(), shaded);
            helper.assertTrue(dead || shaded >= 35, "only " + shaded + " columns of shade under the " + form + " tree");
            for (BlockPos p : around(t.foot)) {
                if (level.getBlockState(p).getBlock() instanceof GrownLimbBlock || level.getBlockState(p).getBlock() instanceof AcaciaLeavesBlock) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            forest.forgetInside(helper.getBounds());
        }
        var eaten = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "termite_wood"));
        helper.assertTrue(!ShepherdBlocks.LIMB.get().defaultBlockState().is(eaten) && !ShepherdBlocks.DEAD_WOOD.get().defaultBlockState().is(eaten), "the shepherd's tree is termite wood");
        helper.succeed();
    }

    /**
     * At its foot the turf is worn to a small ring of bare earth, no tuft on it; under its crown about a third of the
     * plains' grass grows, outside it all of it. Its wood gives logs, a dead one's dead wood.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aShepherdsTreeWearsTheGroundUnderItBare(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        for (boolean dead : new boolean[] {true, false}) {
            Forest.Tree t = stand(helper, ShepherdShape.Form.FORK, dead, 7);
            BlockPos trunk = t.foot.above();
            var dropped = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(trunk), level, trunk, level.getBlockEntity(trunk));
            helper.assertTrue(dropped.size() == 1 && dropped.get(0).is((dead ? ShepherdBlocks.DEAD_WOOD : ShepherdBlocks.LOG).get().asItem()), "the trunk gives " + dropped);
            if (dead) {
                for (BlockPos p : around(t.foot)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
                forest.forgetInside(helper.getBounds());
            }
        }
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        ShepherdPlacer.ring(level, foot, new net.minecraft.world.level.levelgen.structure.BoundingBox(foot).inflatedBy(8), 2);
        var dry = com.antcolonies.savanna.worldgen.Drylands.Corners.all(1);
        for (int cx = foot.getX() - 8 >> 4; cx <= foot.getX() + 8 >> 4; cx++) {
            for (int cz = foot.getZ() - 8 >> 4; cz <= foot.getZ() + 8 >> 4; cz++) {
                com.antcolonies.savanna.worldgen.GrassFieldsFeature.lay(level, cx << 4, cz << 4, 20261214, dry, com.antcolonies.savanna.worldgen.Drylands.Corners.all(0), true);
            }
        }
        int bare = 0;
        int[] planned = new int[2], grown = new int[2]; // outside its crown, under it
        for (BlockPos p : BlockPos.betweenClosed(foot.offset(-8, -1, -8), foot.offset(8, -1, 8))) {
            boolean tuft = level.getBlockState(p.above()).getBlock() instanceof com.antcolonies.savanna.block.DryGrassBlock
                    || level.getBlockState(p.above()).getBlock() instanceof com.antcolonies.savanna.block.TallDryGrassBlock;
            if (level.getBlockState(p).is(com.antcolonies.savanna.registry.GroundBlocks.OCHRE_EARTH.get())) {
                bare++;
                helper.assertTrue(!tuft && p.distManhattan(foot.below()) <= 4, "grass on the worn ring, or the ring too wide: " + p.subtract(foot).toShortString());
                continue;
            }
            if (level.getBlockState(p.above()).getBlock() instanceof GrownLimbBlock) {
                continue;
            }
            int under = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) > foot.getY() + 3 ? 1 : 0;
            planned[under] += com.antcolonies.savanna.worldgen.GrassFields.plant(20261214, p.getX(), p.getZ(), 1) == com.antcolonies.savanna.worldgen.GrassFields.Plant.NONE ? 0 : 1;
            grown[under] += tuft ? 1 : 0;
        }
        SavannaMod.LOGGER.info("[trees] a shepherd's tree's ground: {} bare, grass outside its crown {} of {}, under it {} of {}", bare, grown[0], planned[0], grown[1], planned[1]);
        helper.assertTrue(bare >= 9 && bare <= 25, "the worn ring is " + bare + " blocks");
        helper.assertTrue(grown[0] == planned[0] && grown[1] <= Math.max(3, planned[1] * 0.65), "grass outside its crown " + grown[0] + " of " + planned[0] + ", under it " + grown[1] + " of " + planned[1]);
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * A bough cut off comes down with its leaves, the rest standing on with its own; the trunk cut through, the tree
     * creaks, is drawn swinging over green, and lies bare beside its stump as its shape says. In the end the log
     * weathers away, and its record with it.
     */
    @GameTest(template = "arena", timeoutTicks = 600)
    public static void aShepherdsTreeCutThroughFallsAndABoughComesDownAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest.Tree t = stand(helper, ShepherdShape.Form.FORK, 5); // (a wide one)
        BlockPos foot = t.foot;
        // (its trunk is a wall to an animal's route: they walked into it and pushed, review R18-4)
        var type = net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getPathTypeStatic(helper.spawn(net.minecraft.world.entity.EntityType.COW, 2, SURFACE, 2), foot);
        helper.assertTrue(type == net.minecraft.world.level.pathfinder.PathType.BLOCKED, "an animal's route reads the trunk as " + type);
        Forest forest = Forest.get(level);
        TreePlacer.Placed standing = ShepherdPlacer.placed(t.seed, 1, TreeStage.LIVING);
        int wood = count(level, foot, false), leaves = count(level, foot, true);
        // one of its boughs, cut off whole: every limb block 2 blocks out on the side with the most wood past that
        Set<BlockPos> cut = new HashSet<>();
        int most = 0;
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            Set<BlockPos> across = new HashSet<>();
            int past = 0;
            for (int i = 0; i < standing.size(); i++) {
                int out = standing.xs()[i] * side.getStepX() + standing.zs()[i] * side.getStepZ();
                if (standing.cubesAt(i) != null && out == 2) {
                    across.add(foot(t, standing, i));
                }
                past += standing.cubesAt(i) != null && out > 2 ? 1 : 0;
            }
            if (past > most) {
                most = past;
                cut.clear();
                cut.addAll(across);
            }
        }
        helper.assertTrue(!cut.isEmpty(), "no bough reaches over 2 blocks out on any side");
        cut.forEach(pos -> breakAt(level, forest, pos));
        int[] left = new int[3];
        int hung = most;
        helper.runAfterDelay(120, () -> {
            left[0] = count(level, foot, false);
            left[1] = count(level, foot, true);
            SavannaMod.LOGGER.info("[trees] a shepherd's tree, a side cut off: wood {} to {}, leaves {} to {}", wood, left[0], leaves, left[1]);
            helper.assertTrue(forest.at(foot) == t && !t.fell && t.living(), "a bough cut off felled the whole tree");
            helper.assertTrue(left[0] <= wood - cut.size() - hung && left[0] > wood / 4, left[0] + " of " + wood + " wood blocks stand after a side was cut off");
            helper.assertTrue(left[1] < leaves && left[1] > leaves / 8, left[1] + " of " + leaves + " leaves hang after a side was cut off");
            for (int i = 0; i < standing.size(); i++) {
                if (standing.ys()[i] == 1) { // the trunk, waist high
                    BlockPos pos = foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
                    cut.add(pos);
                    breakAt(level, forest, pos);
                }
            }
            left[2] = cubes(level, foot);
        });
        int[] drawn = new int[2]; // (the most displays drawn at once: when it falls depends on how busy the server is, BUGS 661)
        helper.onEachTick(() -> {
            if (helper.getTick() % 5 == 0 && forest.falling(t)) {
                var now = level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(foot).inflate(30), d -> d.getTags().contains(TreeFall.TAG));
                drawn[0] = Math.max(drawn[0], now.size());
                drawn[1] = Math.max(drawn[1], (int) now.stream().filter(d -> d.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getCompound("block_state").getString("Name").equals("antcolonies:shepherds_tree_leaves")).count());
            }
        });
        helper.runAfterDelay(120 + 120 + TreeFall.CREAK + TreeFall.DROP + 40, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "it did not land: " + t.placedStage.id);
            SavannaMod.LOGGER.info("[trees] a shepherd's tree falling: {} displays, {} of them leaves", drawn[0], drawn[1]);
            helper.assertTrue(drawn[0] > 20 && drawn[0] <= 2500 && drawn[1] > 20, drawn[0] + " displays draw its fall, " + drawn[1] + " of them leaves");
            TreePlacer.Placed log = TreePlacer.rest(ShepherdPlacer.placed(t.seed, 1, TreeStage.FALLEN), foot, TreePlacer.ground(level, foot));
            int there = count(level, foot, false), green = count(level, foot, true), lie = cubes(level, foot);
            helper.assertTrue(there > 10 && there < log.size(), "it lies as " + there + " blocks of wood, the whole tree's log " + log.size());
            // the side cut off before it fell is not on its log (review R18-7: it was, so its wood came twice)
            helper.assertTrue(lie <= left[2] && lie > left[2] / 3, "its log is " + lie + " cubes of wood, " + left[2] + " stood as it fell");
            helper.assertTrue(green == 0, green + " leaves hang in the air over the log");
            forest.lookForLogNow(level, t);
            helper.assertTrue(forest.at(foot) == t, "the book forgot a log that lies there");
            t.died -= 400; // (over a year later, a column a call)
            for (int i = 0; i < 600 && forest.at(foot) == t; i++) {
                forest.crumble(level, t);
            }
            int rotten = count(level, foot, false);
            helper.assertTrue(forest.at(foot) == null && rotten == 0, "the old log did not weather away: " + rotten + " blocks of wood left");
            helper.succeed();
        });
    }

    /**
     * As after a restart, its shape not worked out yet when it is cut: the look waits for the shape and the tree falls. It
     * was broken to pieces where it stood, and at dawn its log lay there as well (review R18-2). Its own batch: the
     * other tests want every shape at once.
     */
    @GameTest(template = "arena", timeoutTicks = 800, batch = "shepherd_shape_not_ready")
    public static void aShepherdsTreeCutBeforeItsShapeIsReadyFallsWhole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest.Tree t = stand(helper, ShepherdShape.Form.FORK, 5);
        Forest forest = Forest.get(level);
        TreePlacer.Placed standing = ShepherdPlacer.placed(t.seed, 1, TreeStage.LIVING);
        Forest.shapesAtOnce = false;
        TreePlacer.forgetShapes();
        for (int i = 0; i < standing.size(); i++) {
            if (standing.ys()[i] == 1) {
                breakAt(level, forest, foot(t, standing, i));
            }
        }
        int[] items = {0};
        helper.onEachTick(() -> items[0] = Math.max(items[0], forest.falling(t) || t.fell ? 0
                : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(t.foot).inflate(20)).size()));
        helper.succeedWhen(() -> {
            helper.assertTrue(items[0] == 0, "it broke to pieces where it stood: " + items[0] + " items");
            helper.assertTrue(t.placedStage == TreeStage.FALLEN && !forest.falling(t), "it has not fallen yet: " + t.placedStage.id);
            Forest.shapesAtOnce = true;
        });
    }

    /** A grass fire at its trunk that would kill an acacia blackens the bark and browns the leaves over it; the tree lives on, and the leaf greens again. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aFireScorchesAShepherdsTreeAndDoesNotKillIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest.Tree t = stand(helper, ShepherdShape.Form.FORK, 12);
        Forest forest = Forest.get(level);
        long dice = 12;
        while (!com.antcolonies.savanna.tree.TreeLife.fireKills(t.seed, Forest.today(level), t.age, false)) {
            for (BlockPos p : around(t.foot)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
            forest.forgetInside(helper.getBounds());
            t = stand(helper, ShepherdShape.Form.FORK, ++dice);
        }
        TreePlacer.Placed shape = ShepherdPlacer.placed(t.seed, 1, TreeStage.LIVING);
        BlockPos lowest = null;
        for (int i = 0; i < shape.size(); i++) {
            if (shape.states()[i].getBlock() instanceof AcaciaLeavesBlock && (lowest == null || foot(t, shape, i).getY() < lowest.getY())) {
                lowest = foot(t, shape, i);
            }
        }
        BlockPos leaf = lowest;
        level.setBlock(leaf.below(2), Blocks.STONE.defaultBlockState(), 3); // (a fire in thin air goes out at once)
        level.setBlock(leaf.below(), Blocks.FIRE.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(leaf).getValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED), "the fire did not brown the leaf over it: " + level.getBlockState(leaf));
        level.setBlock(leaf.below(), Blocks.AIR.defaultBlockState(), 3);
        BlockPos bark = null;
        for (int i = 0; i < shape.size() && bark == null; i++) {
            BlockPos at = foot(t, shape, i);
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                if (bark == null && shape.ys()[i] == 0 && level.getBlockState(at.relative(d)).isAir()) {
                    level.setBlock(at.relative(d), Blocks.FIRE.defaultBlockState(), 3);
                    bark = at;
                }
            }
        }
        helper.assertTrue(bark != null && TreePlacer.isCharred(level.getBlockState(bark)), "the fire at its foot left no scar: " + bark);
        helper.assertTrue(t.living() && forest.at(t.foot) == t, "a fire killed the shepherd's tree");
        for (int i = 0; i < 4000 && level.getBlockState(leaf).getValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED); i++) {
            level.getBlockState(leaf).randomTick(level, leaf, level.getRandom());
        }
        helper.assertTrue(!level.getBlockState(leaf).getValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED), "the scorched leaf did not green again");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /** One growing up, at this age, in the middle of the arena. */
    private static Forest.Tree little(GameTestHelper helper, long seed, double age) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        Forest.shapesAtOnce = true;
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        for (BlockPos p : around(foot)) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
        Forest forest = Forest.get(level);
        forest.forgetInside(helper.getBounds());
        Forest.Tree t = forest.add(new Forest.Tree(ShepherdPlacer.KIND, foot, seed, age, TreeStage.LIVING, -1, Forest.today(level)));
        forest.update(level, t, Forest.today(level));
        helper.assertTrue(wrong(level, ShepherdPlacer.placed(seed, age, TreeStage.LIVING), foot, Set.of()) == 0, "a shepherd's tree of age " + age + " does not stand as its shape");
        return t;
    }

    /** The first number whose shepherd's tree can grow up and, from this age on, lives these days. */
    private static long lives(double age, long today, int days) {
        for (long seed = 1; ; seed++) {
            double a = age;
            boolean lives = ShepherdShape.growing(seed) == seed;
            for (int d = 1; d <= days && lives && a < TreeLife.YOUNG_END; d++) {
                double next = TreeLife.grow(a, TreeLife.speed(seed));
                lives = TreeLife.dice(seed, today + d).nextDouble() >= TreeLife.deathChance(a, next);
                a = next;
            }
            if (lives) {
                return seed;
            }
        }
    }

    /**
     * A planted seedling is in the tree book, one that will grow into a green fork or a wind-swept tree; bone meal brings it
     * on as any tree's. One that lives grows a step a day: at every age its shape, block for block and cube for cube, never
     * any termite food dropped, and once past its young look nothing kills it; about a month old it is grown, and stays so.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aShepherdsTreeGrowsUpFromItsSeedling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        BlockState seedling = ShepherdBlocks.SEEDLING.get().defaultBlockState();
        for (BlockPos p : around(foot)) { // (the arena's ceiling)
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
        level.setBlock(foot.below(), com.antcolonies.savanna.registry.GroundBlocks.STRAW_TURF.get().defaultBlockState(), 3);
        helper.assertTrue(seedling.canSurvive(level, foot), "a seedling cannot be planted on the plains' turf");
        level.setBlock(foot, seedling, 3);
        seedling.getBlock().setPlacedBy(level, foot, seedling, null, new net.minecraft.world.item.ItemStack(ShepherdBlocks.SEEDLING.get()));
        Forest.Tree planted = forest.at(foot);
        helper.assertTrue(planted != null && planted.kind.equals(ShepherdPlacer.KIND) && planted.living() && !planted.stays(), "the planted seedling is not in the tree book");
        helper.assertTrue(!ShepherdShape.dead(planted.seed) && ShepherdShape.form(planted.seed) != ShepherdShape.Form.ANCIENT, "it would grow into a dead tree or an old giant");
        int meals = 0;
        for (BlockPos on = foot; meals < 100 && forest.boneMeal(level, on); meals++) {
            helper.assertTrue(wrong(level, ShepherdPlacer.placed(planted.seed, TreeLife.shapeAge(planted.age), TreeStage.LIVING), foot, Set.of()) == 0, "not as its shape after " + meals + " bone meals");
        }
        helper.assertTrue(meals > 8 && planted.age == TreeLife.YOUNG_END, meals + " bone meals brought it to " + planted.age);

        long today = Forest.today(level), seed = lives(0, today, 60);
        Forest.Tree t = little(helper, seed, 0);
        double worst = 0;
        int days = 0;
        StringBuilder ages = new StringBuilder();
        while (t.age < 1 && days < 60) {
            double was = t.age;
            days++;
            long start = System.nanoTime();
            forest.update(level, t, today + days);
            worst = Math.max(worst, (System.nanoTime() - start) / 1e6);
            helper.assertTrue(forest.at(foot) == t && t.living() && t.age > was, "on day " + days + " it stopped growing or died: " + t.age);
            TreePlacer.Placed shape = ShepherdPlacer.placed(seed, TreeLife.shapeAge(t.age), TreeStage.LIVING);
            int wood = 0, leaves = 0;
            for (int i = 0; i < shape.size(); i++) {
                wood += shape.cubesAt(i) != null ? 1 : 0;
                leaves += shape.states()[i].getBlock() instanceof AcaciaLeavesBlock ? 1 : 0;
            }
            helper.assertTrue(wrong(level, shape, foot, Set.of()) == 0 && count(level, foot, false) == wood && count(level, foot, true) == leaves,
                    "day " + days + ": not as its shape, " + count(level, foot, false) + " of " + wood + " wood, " + count(level, foot, true) + " of " + leaves + " leaves");
            ages.append(days % 5 == 0 ? String.format(" day %d %.2f (%d blocks)", days, t.age, shape.size()) : "");
        }
        SavannaMod.LOGGER.info("[trees] a shepherd's tree grown up in {} days:{}; its slowest day {} ms", days, ages, String.format("%.2f", worst));
        helper.assertTrue(t.age >= 1 && days >= 20 && days <= 45 && t.stays(), "after " + days + " days it is " + t.age + " old");
        for (BlockPos p : around(foot)) {
            helper.assertTrue(!(level.getBlockState(p).getBlock() instanceof com.antcolonies.savanna.block.FallenBranchBlock), "it dropped termite food at " + p.subtract(foot).toShortString());
        }
        for (int later : new int[] {1, 500}) {
            forest.update(level, t, today + days + later);
        }
        helper.assertTrue(t.placedAge == 1 && wrong(level, ShepherdPlacer.placed(seed, 1, TreeStage.LIVING), foot, Set.of()) == 0, "grown, it did not stay its grown self: " + t.placedAge);
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * Cut through or pulled up, a little one is gone, nothing of it left hanging, its wood fallen as what it gives; a fire
     * at a young tree kills it, its own bleached branch left lying and no termite food; one past its young look comes
     * through the fire, and cut through it falls and lies as its age's shape.
     */
    @GameTest(template = "arena", timeoutTicks = 600)
    public static void aLittleShepherdsTreeCutOrBurnedLeavesNothingHanging(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        long seed = lives(0, Forest.today(level), 60);
        Forest.Tree up = little(helper, seed, 0);
        BlockPos foot = up.foot;
        breakAt(level, forest, foot);
        forest.update(level, up, Forest.today(level));
        helper.assertTrue(forest.at(foot) == null, "a seedling pulled up is still in the book");

        Forest.Tree burnt = little(helper, seed, 0.3);
        forest.inFire(level, java.util.List.of(foot.above()));
        helper.assertTrue(forest.at(foot) == null && count(level, foot, false) + count(level, foot, true) == 0 && !burnt.stays(), "a fire at a young tree left it standing");
        helper.assertTrue(level.getBlockState(foot).is(ShepherdBlocks.FALLEN_BRANCH.get()), "it left no branch of its own: " + level.getBlockState(foot));

        Forest.Tree older = little(helper, seed, 0.6);
        for (int day = 0; day < 40; day++) {
            forest.inFire(level, java.util.List.of(foot.above()));
        }
        helper.assertTrue(forest.at(foot) == older && older.living() && !forest.killNow(level, older), "a fire killed one past its young look");

        Forest.Tree young = little(helper, seed, 0.3);
        breakAt(level, forest, foot.above());
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(forest.at(foot) == null && !young.fell, "a young tree cut through is still in the book");
            helper.assertTrue(count(level, foot, false) + count(level, foot, true) == 0, (count(level, foot, false) + count(level, foot, true)) + " blocks of it hang in the air");
            var items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(foot).inflate(12));
            helper.assertTrue(!items.isEmpty(), "its wood fell as nothing");
            items.forEach(net.minecraft.world.entity.Entity::discard);
            Forest.Tree tall = little(helper, seed, 0.6);
            TreePlacer.Placed shape = ShepherdPlacer.placed(seed, 0.6, TreeStage.LIVING);
            Set<BlockPos> cut = new HashSet<>();
            for (int i = 0; i < shape.size(); i++) {
                if (shape.ys()[i] == 1) {
                    cut.add(foot(tall, shape, i));
                }
            }
            cut.forEach(pos -> breakAt(level, forest, pos));
            helper.runAfterDelay(120 + TreeFall.CREAK + TreeFall.DROP + 40, () -> {
                helper.assertTrue(tall.placedStage == TreeStage.FALLEN && !forest.falling(tall), "cut through, it did not fall and lie: " + tall.placedStage.id);
                TreePlacer.Placed log = TreePlacer.rest(ShepherdPlacer.placed(seed, 0.6, TreeStage.FALLEN), foot, TreePlacer.ground(level, foot));
                String lies = liesWithout(level, log, foot, cubesIn(shape, foot, cut));
                helper.assertTrue(lies == null && count(level, foot, true) == 0, "it does not lie as its shape: " + lies + ", " + count(level, foot, true) + " leaves hang");
                forest.forgetInside(helper.getBounds());
                helper.succeed();
            });
        });
    }

    /** Where a ravine or a cave has opened under its foot or a root, new land puts no tree; a dip a block deep is no hole (BUGS 660). */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void noTreeIsPutOverARavine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        TreePlacer.Ground land = (x, z) -> foot.getY();
        var here = new net.minecraft.world.level.levelgen.structure.BoundingBox(foot.getX() & ~15, 0, foot.getZ() & ~15, foot.getX() | 15, 1, foot.getZ() | 15);
        TreePlacer.Placed tree = null;
        BlockPos root = null, none = null; // (the first tree with a root 2 blocks out, and a side of it with none)
        for (long seed = 1; seed < 200 && (root == null || none == null); seed++) {
            tree = ShepherdPlacer.placed(seed, 1, TreeStage.LIVING);
            root = none = null;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                boolean wood = false;
                for (int i = 0; i < tree.size(); i++) {
                    wood |= tree.ys()[i] == 0 && tree.xs()[i] == 2 * side.getStepX() && tree.zs()[i] == 2 * side.getStepZ();
                }
                root = wood ? foot.below().relative(side, 2) : root;
                none = wood ? none : foot.below().relative(side, 2);
            }
        }
        helper.assertTrue(root != null && none != null, "no tree of 200 has a root 2 blocks out");
        helper.assertTrue(!GiantTreePiece.cutAwayForTests(level, foot, tree, land, here), "sound ground was taken for a hole");
        for (int down = 0; down < 2; down++) {
            level.setBlock(none.below(down), Blocks.CAVE_AIR.defaultBlockState(), 2);
        }
        helper.assertTrue(!GiantTreePiece.cutAwayForTests(level, foot, tree, land, here), "a hole beside it, with none of its wood over it, was taken for one under it");
        for (BlockPos under : new BlockPos[] {foot.below(), root}) {
            BlockState top = level.getBlockState(under), deep = level.getBlockState(under.below());
            level.setBlock(under, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(under.below(), Blocks.DIRT.defaultBlockState(), 2);
            helper.assertTrue(!GiantTreePiece.cutAwayForTests(level, foot, tree, land, here), "a dip a block deep was taken for a hole");
            level.setBlock(under.below(), Blocks.CAVE_AIR.defaultBlockState(), 2);
            helper.assertTrue(GiantTreePiece.cutAwayForTests(level, foot, tree, land, here), "a hole at " + under.subtract(foot).toShortString() + " was not seen");
            helper.assertTrue(!GiantTreePiece.cutAwayForTests(level, foot, tree, land, here.moved(48, 0, 0)), "it looked past the 3 by 3 chunks round the one being made");
            level.setBlock(under.below(), deep, 2);
            level.setBlock(under, top, 2);
        }
        helper.succeed();
    }

    private static BlockPos foot(Forest.Tree t, TreePlacer.Placed shape, int i) {
        return t.foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]);
    }
}
