package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.List;
import java.util.Set;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.LeafLitterBlock;
import com.antcolonies.savanna.block.MistletoeBlock;
import com.antcolonies.savanna.block.MopaneLeavesBlock;
import com.antcolonies.savanna.registry.MopaneBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.mopane.MopanePlacer;
import com.antcolonies.savanna.tree.mopane.MopaneShape;
import com.antcolonies.savanna.worldgen.DeadGroves;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.MopaneGroves;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The red thornveld's mopane in the tree book ({@code docs/plans/red-thornveld.md}, step 2): it stands for good on its leaf carpet, grows
 * up from its seedling, loses a bough with its leaves, and cut through falls and lies. Where new land puts it: {@link SavannaWorldTests}.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class MopaneTests {
    private static final int MIDDLE = 32;

    private static BlockPos bare(GameTestHelper helper) {
        NewAcaciaTests.grassland(helper);
        Forest.shapesAtOnce = true;
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        around(foot).forEach(p -> helper.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), 2)); // (the arena's ceiling, and the tree before)
        Forest.get(helper.getLevel()).forgetInside(helper.getBounds());
        return foot;
    }

    /** The first seed of a form, green or dead, with mistletoe where asked. */
    private static long seed(MopaneShape.Form form, boolean dead, boolean mistletoe) {
        for (long seed = 1; ; seed++) {
            if (MopaneShape.form(seed) == form && MopaneShape.dead(seed) == dead && (!mistletoe || !MopaneShape.mistletoe(seed, MopaneShape.grown(seed)).isEmpty())) {
                return seed;
            }
        }
    }

    /** A grown one in the middle of the arena, put as the command puts it. */
    private static Forest.Tree stand(GameTestHelper helper, long seed) {
        BlockPos foot = bare(helper);
        DeadGroves.put(helper.getLevel(), MopaneGroves.standing(new GiantTreeStructure.Pick(MopanePlacer.KIND, seed, 1, MopanePlacer.stands(seed)), foot));
        Forest.Tree t = Forest.get(helper.getLevel()).at(foot);
        helper.assertTrue(t != null && t.dead() == MopaneShape.dead(seed) && t.stays() && t.placedAge >= 0, "the mopane is not in the tree book as it stands");
        return t;
    }

    /** One growing up, at this age. */
    private static Forest.Tree little(GameTestHelper helper, long seed, double age) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = bare(helper);
        Forest forest = Forest.get(level);
        Forest.Tree t = forest.add(new Forest.Tree(MopanePlacer.KIND, foot, seed, age, TreeStage.LIVING, -1, Forest.today(level)));
        forest.update(level, t, Forest.today(level));
        helper.assertTrue(wrong(level, MopanePlacer.placed(seed, age, TreeStage.LIVING), foot, Set.of()) == 0, "a mopane of age " + age + " does not stand as its shape");
        return t;
    }

    private static Iterable<BlockPos> around(BlockPos foot) {
        return BlockPos.betweenClosed(foot.offset(-14, 0, -14), foot.offset(14, 14, 14));
    }

    private static BlockPos at(BlockPos foot, TreePlacer.Placed shape, int i) {
        return foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]);
    }

    /** Blocks of a shape missing from the world, those of {@code except} aside. */
    private static int wrong(ServerLevel level, TreePlacer.Placed shape, BlockPos foot, Set<BlockPos> except) {
        int wrong = 0;
        for (int i = 0; i < shape.size(); i++) {
            BlockPos pos = at(foot, shape, i);
            if (!except.contains(pos) && level.getBlockState(pos) != shape.states()[i]) {
                wrong++;
                SavannaMod.LOGGER.info("[trees] not as the shape: {} from the foot is {}, should be {}", pos.subtract(foot).toShortString(), level.getBlockState(pos), shape.states()[i]);
            }
        }
        return wrong;
    }

    private static int count(ServerLevel level, BlockPos foot, java.util.function.Predicate<BlockState> what) {
        int n = 0;
        for (BlockPos p : around(foot)) {
            n += what.test(level.getBlockState(p)) ? 1 : 0;
        }
        return n;
    }

    private static int wood(ServerLevel level, BlockPos foot) {
        return count(level, foot, MopaneBlocks::isWood);
    }

    private static int leaves(ServerLevel level, BlockPos foot) {
        return count(level, foot, s -> s.getBlock() instanceof MopaneLeavesBlock);
    }

    private static int sprigs(ServerLevel level, BlockPos foot) {
        return count(level, foot, s -> s.getBlock() instanceof MistletoeBlock);
    }

    private static void breakAt(ServerLevel level, Forest forest, BlockPos pos) {
        level.destroyBlock(pos, false);
        forest.brokenAt(pos);
    }

    /**
     * Every form, green and dead, stands block for block as its shape on its litter and 2,000 days later the same; under a
     * green one lies its leaf carpet, thick by the trunk, and there is shade to stand in. A trunk beside a dust hollow is rubbed
     * to a man's height. Nothing of it is termite food.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aMopaneStandsForGoodOnItsLeafCarpet(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        for (int look = 0; look < 2 * MopaneShape.Form.values().length; look++) {
            MopaneShape.Form form = MopaneShape.Form.values()[look / 2];
            boolean dead = look % 2 == 1;
            if (dead && form == MopaneShape.Form.SCRUB) {
                continue; // (none of those dies)
            }
            Forest.Tree t = stand(helper, seed(form, dead, !dead && form != MopaneShape.Form.SCRUB));
            TreePlacer.Placed shape = MopanePlacer.placed(t.seed, 1, TreeStage.LIVING);
            helper.assertTrue(wrong(level, shape, t.foot, Set.of()) == 0, "the " + form + " tree is not as its shape");
            long today = Forest.today(level);
            for (int days : new int[] {1, 60, 2000}) {
                forest.update(level, t, today + days, today + days + 0.5);
            }
            helper.assertTrue(forest.at(t.foot) == t && t.dead() == dead && !t.fell && !forest.killNow(level, t) && wrong(level, shape, t.foot, Set.of()) == 0, "2,000 days changed the " + form + " tree");
            int carpet = count(level, t.foot, s -> s.getBlock() instanceof LeafLitterBlock), thick = count(level, t.foot, s -> s.getBlock() instanceof LeafLitterBlock && LeafLitterBlock.isThick(s)),
                    branches = count(level, t.foot, s -> s.is(MopaneBlocks.FALLEN_BRANCH.get())), twigs = count(level, t.foot, s -> s.is(MopaneBlocks.TWIGS.get()));
            int shaded = 0;
            for (BlockPos p : BlockPos.betweenClosed(t.foot.offset(-5, 0, -5), t.foot.offset(5, 0, 5))) {
                shaded += level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) > t.foot.getY() + 2 && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() ? 1 : 0;
            }
            SavannaMod.LOGGER.info("[trees] a mopane ({}{}): {} blocks, {} of mistletoe, leaf litter {} ({} thick), {} branches, {} twigs, shade to stand in {}", form, dead ? ", dead" : "", shape.size(),
                    sprigs(level, t.foot), carpet, thick, branches, twigs, shaded);
            helper.assertTrue(dead ? carpet == 0 && branches >= 1 && branches <= 3 : carpet >= 20 && thick >= 6 && branches == 0, "its litter is off: " + carpet + " of leaves, " + branches + " branches");
            helper.assertTrue(dead || form == MopaneShape.Form.SCRUB || shaded >= 20 && sprigs(level, t.foot) > 0, "only " + shaded + " blocks of shade under the " + form + " tree, or no mistletoe");
        }
        long seed = MopaneShape.rubbed(seed(MopaneShape.Form.BUSHVELD, false, false));
        BlockPos foot = stand(helper, seed).foot;
        helper.assertTrue(level.getBlockState(foot).is(MopaneBlocks.LOG_RUBBED.get()) && level.getBlockState(foot.above()).is(MopaneBlocks.LOG_RUBBED.get())
                && level.getBlockState(foot.above(2)).is(MopaneBlocks.LOG.get()), "the trunk by the hollow is not rubbed two blocks up");
        var eaten = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "termite_wood"));
        for (Block b : List.of(MopaneBlocks.LOG.get(), MopaneBlocks.WOOD.get(), MopaneBlocks.LOG_RUBBED.get(), MopaneBlocks.DEAD_WOOD.get(), MopaneBlocks.FALLEN_BRANCH.get(), MopaneBlocks.TWIGS.get())) {
            helper.assertTrue(!b.defaultBlockState().is(eaten), b + " is termite wood");
        }
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /** A planted seedling is in the tree book, one that will be green; one that lives is as its shape every day, and grown about a month on it stays so. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aMopaneGrowsUpFromItsSeedling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        BlockPos foot = bare(helper);
        BlockState seedling = MopaneBlocks.SEEDLING.get().defaultBlockState();
        for (Block ground : List.of(com.antcolonies.savanna.registry.GroundBlocks.RED_EARTH.get(), com.antcolonies.savanna.registry.GroundBlocks.STRAW_TURF.get())) {
            level.setBlock(foot.below(), ground.defaultBlockState(), 3);
            helper.assertTrue(seedling.canSurvive(level, foot), "a seedling cannot be planted on " + ground);
        }
        level.setBlock(foot, seedling, 3);
        seedling.getBlock().setPlacedBy(level, foot, seedling, null, new net.minecraft.world.item.ItemStack(MopaneBlocks.SEEDLING.get()));
        Forest.Tree planted = forest.at(foot);
        helper.assertTrue(planted != null && planted.kind.equals(MopanePlacer.KIND) && planted.living() && !planted.stays() && !MopaneShape.dead(planted.seed), "the planted seedling is not in the tree book");

        long today = Forest.today(level), seed = 1;
        for (boolean lives = false; !lives; seed += lives ? 0 : 1) {
            double a = 0;
            lives = !MopaneShape.dead(seed) && MopaneShape.form(seed) != MopaneShape.Form.SCRUB;
            for (int d = 1; d <= 60 && lives && a < TreeLife.YOUNG_END; d++) {
                double next = TreeLife.grow(a, TreeLife.speed(seed));
                lives = TreeLife.dice(seed, today + d).nextDouble() >= TreeLife.deathChance(a, next);
                a = next;
            }
        }
        Forest.Tree t = little(helper, seed, 0);
        int days = 0;
        StringBuilder ages = new StringBuilder();
        while (t.age < 1 && days < 60) {
            days++;
            forest.update(level, t, today + days);
            TreePlacer.Placed shape = MopanePlacer.placed(seed, TreeLife.shapeAge(t.age), TreeStage.LIVING);
            helper.assertTrue(forest.at(foot) == t && t.living() && wrong(level, shape, foot, Set.of()) == 0
                    && wood(level, foot) + leaves(level, foot) + sprigs(level, foot) == (t.placedAge < TreeLife.YOUNG ? 0 : shape.size()), "day " + days + ": not as its shape at " + t.age);
            ages.append(days % 5 == 0 ? String.format(" day %d %.2f (%d blocks)", days, t.age, shape.size()) : "");
        }
        SavannaMod.LOGGER.info("[trees] a mopane grown up in {} days:{}", days, ages);
        helper.assertTrue(t.age >= 1 && days >= 20 && days <= 45 && t.stays(), "after " + days + " days it is " + t.age + " old");
        forest.update(level, t, today + days + 500);
        helper.assertTrue(wrong(level, MopanePlacer.placed(seed, 1, TreeStage.LIVING), foot, Set.of()) == 0, "grown, it did not stay its grown self");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * A bough cut off comes down with its leaves and the mistletoe on them, the rest standing on; the trunk cut through, the tree creaks and
     * is drawn falling, and lies beside its stump as its shape says, nothing left in the air; a year later it still lies there.
     */
    @GameTest(template = "arena", timeoutTicks = 600)
    public static void aMopaneCutThroughFallsAndABoughComesDownAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest.Tree t = stand(helper, seed(MopaneShape.Form.CATHEDRAL, false, true));
        BlockPos foot = t.foot;
        Forest forest = Forest.get(level);
        TreePlacer.Placed standing = MopanePlacer.placed(t.seed, 1, TreeStage.LIVING);
        int wood = wood(level, foot), leaves = leaves(level, foot);
        BlockPos bough = null;
        for (int i = 0; i < standing.size(); i++) { // (its lowest bough block off the trunk)
            if (MopaneBlocks.isWood(standing.states()[i]) && (standing.xs()[i] != 0 || standing.zs()[i] != 0) && (bough == null || at(foot, standing, i).getY() < bough.getY())) {
                bough = at(foot, standing, i);
            }
        }
        BlockPos cut = bough;
        breakAt(level, forest, cut);
        helper.runAfterDelay(45, () -> {
            int w = wood(level, foot), l = leaves(level, foot);
            SavannaMod.LOGGER.info("[trees] a mopane, a bough cut off: wood {} to {}, leaves {} to {}", wood, w, leaves, l);
            helper.assertTrue(forest.at(foot) == t && !t.fell && t.living(), "a bough cut off felled the whole tree");
            helper.assertTrue(w >= wood / 2 && w < wood && l > leaves / 4 && l < leaves, "after a bough was cut off stand " + w + " of " + wood + " wood, " + l + " of " + leaves + " leaves");
            breakAt(level, forest, foot.above());
        });
        helper.runAfterDelay(45 + 45 + TreeFall.CREAK + 5, () -> {
            helper.assertTrue(t.fell || forest.falling(t), "cut through, it stands on");
            var drawn = level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(foot).inflate(20), d -> d.getTags().contains(TreeFall.TAG));
            SavannaMod.LOGGER.info("[trees] a mopane falling: {} displays", drawn.size());
            helper.assertTrue(t.placedStage == TreeStage.FALLEN || drawn.size() > 15, drawn.size() + " displays draw its fall");
        });
        helper.runAfterDelay(45 + 45 + TreeFall.CREAK + TreeFall.DROP + 40, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "it did not land: " + t.placedStage.id);
            for (int look = 0; look < 2; look++) {
                TreePlacer.Placed log = TreePlacer.rest(MopanePlacer.placed(t.seed, 1, TreeStage.FALLEN), foot, TreePlacer.ground(level, foot));
                int wrong = wrong(level, woodOf(log), foot, Set.of(cut, foot.above())), lies = wood(level, foot), hang = leaves(level, foot) + sprigs(level, foot);
                SavannaMod.LOGGER.info("[trees] a mopane down{}: {} of wood, {} of leaf litter", look == 0 ? "" : ", 400 days on", lies, count(level, foot, s -> s.getBlock() instanceof LeafLitterBlock));
                helper.assertTrue(wrong == 0 && lies >= 3 && hang == 0, "it lies with " + wrong + " blocks wrong, " + lies + " of wood, " + hang + " leaves in the air");
                forest.lookForLogNow(level, t);
                helper.assertTrue(forest.at(foot) == t, "the book forgot a log that lies there");
                t.died -= 400; // (over a year later)
                forest.update(level, t, Forest.today(level));
                helper.assertTrue(t.stays(), "its log would weather away");
            }
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /** The wood of a lying shape alone (its leaves are the ground's, walked over and blown about). */
    private static TreePlacer.Placed woodOf(TreePlacer.Placed shape) {
        int[] keep = java.util.stream.IntStream.range(0, shape.size()).filter(i -> MopaneBlocks.isWood(shape.states()[i])).toArray();
        return com.antcolonies.savanna.tree.cube.CubeTree.placed(java.util.Arrays.stream(keep).map(i -> shape.xs()[i]).toArray(), java.util.Arrays.stream(keep).map(i -> shape.ys()[i]).toArray(),
                java.util.Arrays.stream(keep).map(i -> shape.zs()[i]).toArray(), java.util.Arrays.stream(keep).mapToObj(i -> shape.states()[i]).toArray(BlockState[]::new), null, null);
    }

    /** A little one cut through leaves nothing hanging; a fire kills it, its own branch left lying; a grown one chars, browns and greens again. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void aMopaneCutYoungLeavesNothingAndAGrownOneLivesThroughFire(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        long seed = seed(MopaneShape.Form.BUSHVELD, false, false);
        Forest.Tree burnt = little(helper, seed, 0.3);
        BlockPos foot = burnt.foot;
        forest.inFire(level, List.of(foot.above()));
        helper.assertTrue(forest.at(foot) == null && wood(level, foot) + leaves(level, foot) == 0, "a fire at a young mopane left it standing");
        helper.assertTrue(level.getBlockState(foot).is(MopaneBlocks.FALLEN_BRANCH.get()), "it left no branch of its own: " + level.getBlockState(foot));

        Forest.Tree t = stand(helper, seed);
        TreePlacer.Placed shape = MopanePlacer.placed(seed, 1, TreeStage.LIVING);
        BlockPos leaf = null;
        for (int i = 0; i < shape.size(); i++) {
            if (shape.states()[i].getBlock() instanceof MopaneLeavesBlock && (leaf == null || at(foot, shape, i).getY() < leaf.getY())) {
                leaf = at(foot, shape, i);
            }
        }
        BlockState was = level.getBlockState(leaf);
        level.setBlock(leaf.below(2), Blocks.STONE.defaultBlockState(), 3); // (a fire in thin air goes out at once)
        level.setBlock(leaf.below(), Blocks.FIRE.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(leaf).getValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED), "the fire did not brown the leaf over it: " + level.getBlockState(leaf));
        level.setBlock(leaf.below(), Blocks.AIR.defaultBlockState(), 3);
        for (int day = 0; day < 40; day++) {
            forest.inFire(level, List.of(foot));
        }
        helper.assertTrue(t.living() && forest.at(foot) == t && wood(level, foot) > 0, "a fire killed a grown mopane");
        for (int i = 0; i < 4000 && level.getBlockState(leaf).getValue(com.antcolonies.savanna.block.TreeLeavesBlock.SCORCHED); i++) {
            level.getBlockState(leaf).randomTick(level, leaf, level.getRandom());
        }
        helper.assertTrue(level.getBlockState(leaf) == was, "the scorched leaf did not green again: " + level.getBlockState(leaf));

        little(helper, seed, 0.3);
        breakAt(level, forest, foot.above());
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(forest.at(foot) == null && wood(level, foot) + leaves(level, foot) == 0, (wood(level, foot) + leaves(level, foot)) + " blocks of a young mopane hang in the air");
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /** Mistletoe drops when what it grows on is broken, and turns from leaf to flower to berry on random ticks. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void mistletoeHoldsToItsTreeAndGoesRound(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos log = bare(helper).above(3);
        level.setBlock(log, MopaneBlocks.LOG.get().defaultBlockState(), 3);
        BlockState sprig = MopaneBlocks.MISTLETOE.get().defaultBlockState();
        level.setBlock(log.below(), sprig, 3);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            level.setBlock(log.relative(d), sprig.setValue(MistletoeBlock.MOUNT, MistletoeBlock.Mount.SIDE).setValue(MistletoeBlock.FACING, d.getOpposite()), 3);
        }
        helper.assertTrue(sprigs(level, log.below(3)) == 5, sprigs(level, log.below(3)) + " of 5 hold to the log");
        Set<MistletoeBlock.Stage> seen = new java.util.HashSet<>();
        for (int i = 0; i < 2000 && seen.size() < 3; i++) {
            seen.add(level.getBlockState(log.below()).getValue(MistletoeBlock.STAGE));
            level.getBlockState(log.below()).randomTick(level, log.below(), level.getRandom());
        }
        helper.assertTrue(seen.size() == 3, "it shows only " + seen);
        level.destroyBlock(log, false);
        helper.assertTrue(sprigs(level, log.below(3)) == 0, sprigs(level, log.below(3)) + " hang on in the air");
        helper.succeed();
    }
}
