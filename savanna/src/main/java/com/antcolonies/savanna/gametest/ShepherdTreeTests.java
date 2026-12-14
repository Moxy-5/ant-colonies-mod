package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.HashSet;
import java.util.Set;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.ShepherdLimbBlock;
import com.antcolonies.savanna.registry.ShepherdBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.shepherd.ShepherdPlacer;
import com.antcolonies.savanna.tree.shepherd.ShepherdShape;
import com.antcolonies.savanna.worldgen.DeadGroves;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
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
 * tree"): it stands green for good, gives shade an animal can stand in, loses a bough with the leaves on it, and cut
 * through it falls and lies. Where new land puts it: {@link SavannaWorldTests}.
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
        DeadGroves.put(level, new DeadGroves.Planned(pick, foot, TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage()).box(foot), 0));
        Forest.Tree t = Forest.get(level).at(foot);
        helper.assertTrue(t != null && t.living() != dead && t.dead() == dead && t.stays() && t.placedAge >= 0, "the shepherd's tree is not in the tree book as it stands");
        return t;
    }

    /** All the blocks a tree can reach over the arena's ground, standing or lying. */
    private static Iterable<BlockPos> around(BlockPos foot) {
        return BlockPos.betweenClosed(foot.offset(-18, 0, -18), foot.offset(18, 16, 18));
    }

    /** Blocks of a shape missing from the world, or with other cubes than the shape's (those of {@code except} aside). */
    private static int wrong(ServerLevel level, TreePlacer.Placed shape, BlockPos foot, Set<BlockPos> except) {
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

    /** Blocks of the tree's wood and leaves in the arena. */
    private static int count(ServerLevel level, BlockPos foot, boolean leaves) {
        int n = 0;
        for (BlockPos p : around(foot)) {
            BlockState s = level.getBlockState(p);
            n += leaves ? s.getBlock() instanceof AcaciaLeavesBlock ? 1 : 0 : s.getBlock() instanceof ShepherdLimbBlock ? 1 : 0;
        }
        return n;
    }

    private static void breakAt(ServerLevel level, Forest forest, BlockPos pos) {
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
            TreePlacer.Placed shape = ShepherdPlacer.placed(t.seed, TreeStage.LIVING);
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
                if (level.getBlockState(p).getBlock() instanceof ShepherdLimbBlock || level.getBlockState(p).getBlock() instanceof AcaciaLeavesBlock) {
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
            if (level.getBlockState(p.above()).getBlock() instanceof ShepherdLimbBlock) {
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
        Forest forest = Forest.get(level);
        TreePlacer.Placed standing = ShepherdPlacer.placed(t.seed, TreeStage.LIVING);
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
        int[] left = new int[2];
        int hung = most;
        helper.runAfterDelay(45, () -> {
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
        });
        helper.runAfterDelay(45 + 45 + TreeFall.CREAK + 5, () -> {
            helper.assertTrue(t.fell || forest.falling(t), "cut through at the foot, it stands on");
            var drawn = level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(foot).inflate(30), d -> d.getTags().contains(TreeFall.TAG));
            long green = drawn.stream().filter(d -> d.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getCompound("block_state").getString("Name").equals("antcolonies:shepherds_tree_leaves")).count();
            SavannaMod.LOGGER.info("[trees] a shepherd's tree falling: {} displays, {} of them leaves", drawn.size(), green);
            helper.assertTrue(t.placedStage == TreeStage.FALLEN || drawn.size() > 20 && drawn.size() <= 2500 && green > 20, drawn.size() + " displays draw its fall, " + green + " of them leaves");
        });
        helper.runAfterDelay(45 + 45 + TreeFall.CREAK + TreeFall.DROP + 40, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "it did not land: " + t.placedStage.id);
            TreePlacer.Placed log = TreePlacer.rest(ShepherdPlacer.placed(t.seed, TreeStage.FALLEN), foot, TreePlacer.ground(level, foot));
            int wrong = wrong(level, log, foot, cut), there = count(level, foot, false), green = count(level, foot, true);
            helper.assertTrue(wrong == 0 && there <= log.size() && there >= log.size() - cut.size(),
                    "it lies with " + wrong + " blocks wrong, " + there + " blocks of wood there, its shape " + log.size());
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
        TreePlacer.Placed shape = ShepherdPlacer.placed(t.seed, TreeStage.LIVING);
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

    private static BlockPos foot(Forest.Tree t, TreePlacer.Placed shape, int i) {
        return t.foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]);
    }
}
