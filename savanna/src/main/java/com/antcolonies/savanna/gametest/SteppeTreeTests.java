package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.GrownLimbBlock;
import com.antcolonies.savanna.block.HangingLeafBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SteppeTreeBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.steppe.SteppeTreePlacer;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape;
import com.antcolonies.savanna.worldgen.GiantTreePiece;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.KopjeStructure;
import com.antcolonies.savanna.worldgen.TreePlacer;
import com.antcolonies.savanna.worldgen.kopje.Kopje;
import com.antcolonies.savanna.worldgen.kopje.KopjeShape;
import com.antcolonies.savanna.worldgen.kopje.KopjeTrees;
import com.antcolonies.savanna.worldgen.kopje.Kopjes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The rocky steppe's two trees in the tree book ({@code docs/plans/rocky-steppe.md}, step 4): the corkwood on the soil and the rock
 * fig on the rock, its roots down the real face under it; growing up, felled on the level and off a cliff; and a kopje with
 * its trees. (Their shapes against Neon's page: {@code SteppeTreeShapeTest}; where a kopje's trees stand: {@code KopjeTreesTest}.)
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SteppeTreeTests {
    private static final int MIDDLE = 32, CLIFF = 6;

    /** The arena's grass with nothing on it, and a block of stone {@code CLIFF} high with a level top if {@code cliff}; the tree's foot: on the grass, or on the stone one block from its east edge. */
    static BlockPos land(GameTestHelper helper, boolean cliff) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        Forest.shapesAtOnce = true;
        forget(helper);
        BlockPos ground = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-18, 0, -18), ground.offset(18, 24, 18))) {
            boolean stone = cliff && p.getY() < ground.getY() + CLIFF && Math.abs(p.getX() - ground.getX() + 5) <= 6 && Math.abs(p.getZ() - ground.getZ()) <= 6;
            level.setBlock(p, (stone ? Blocks.DRIPSTONE_BLOCK : Blocks.AIR).defaultBlockState(), 2 | 16);
        }
        return cliff ? ground.above(CLIFF) : ground;
    }

    /** The trees of the arena out of the book, those up on the rock too (its own bounds end below them). */
    static void forget(GameTestHelper helper) {
        Forest.get(helper.getLevel()).forgetInside(helper.getBounds().expandTowards(0, 40, 0));
    }

    private static Forest.Tree stand(GameTestHelper helper, SteppeTreePlacer kind, long seed, double age, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        GiantTreePiece.put(level, new GiantTreeStructure.Pick(kind.name(), seed, age, age < 1 ? TreeStage.LIVING : kind.stands(seed)), foot);
        Forest.Tree t = Forest.get(level).at(foot);
        helper.assertTrue(t != null && t.placedAge >= 0, "the " + kind.name() + " is not in the tree book as it stands");
        return t;
    }

    /** The first number whose tree has this form, dead or not; -1: none has. */
    private static long numbered(SteppeTreePlacer kind, SteppeTreeShape.Form form, boolean dead) {
        long seed = 1;
        while (seed < 5000 && (SteppeTreeShape.form(kind.tree(), seed) != form || SteppeTreeShape.dead(kind.tree(), seed) != dead)) {
            seed++;
        }
        return seed < 5000 ? seed : -1;
    }

    /** The fig's root wood: its limb blocks that are not its shape's, all of them joined to its foot, each against stone or over another. */
    private static Set<BlockPos> roots(GameTestHelper helper, Forest.Tree t, TreePlacer.Placed shape) {
        ServerLevel level = helper.getLevel();
        Set<BlockPos> own = new HashSet<>(), roots = new HashSet<>(), met = new HashSet<>();
        for (int i = 0; i < shape.size(); i++) {
            own.add(t.foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]));
        }
        for (BlockPos p : BlockPos.betweenClosed(t.foot.offset(-6, -12, -6), t.foot.offset(6, 0, 6))) {
            if (level.getBlockState(p).is(SteppeTreeBlocks.ROCK_FIG.limb().get()) && !own.contains(p)) {
                roots.add(p.immutable());
            }
        }
        ArrayDeque<BlockPos> next = new ArrayDeque<>(own); // (a root may leave from the trunk's flare)
        while (!next.isEmpty()) {
            BlockPos p = next.poll();
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                if (roots.contains(q) && met.add(q.immutable())) {
                    next.add(q.immutable());
                }
            }
        }
        helper.assertTrue(met.size() == roots.size(), (roots.size() - met.size()) + " of " + roots.size() + " root blocks hang apart from the fig");
        for (BlockPos p : roots) {
            boolean holds = roots.contains(p.below());
            for (Direction d : Direction.values()) {
                holds |= d != Direction.UP && level.getBlockState(p.relative(d)).isSolidRender(level, p.relative(d));
            }
            helper.assertTrue(holds, "a root hangs in the air at " + p.subtract(t.foot).toShortString());
        }
        return roots;
    }

    /**
     * Every form of both, the corkwood dead too: every block and cube where its shape says, the same 2,000 days later, and nobody's
     * termite food. On level ground a fig has no roots; a dead corkwood has two or three of its branches round it.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void theSteppesTreesStandForGood(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        for (SteppeTreeShape.Form form : SteppeTreeShape.Form.values()) {
            if (form == SteppeTreeShape.Form.SAPLING || form == SteppeTreeShape.Form.YOUNG || form == SteppeTreeShape.Form.FIG_SAPLING) {
                continue;
            }
            SteppeTreePlacer kind = SteppeTreePlacer.of(form.tree);
            for (boolean dead : form.tree == SteppeTreeShape.Tree.CORKWOOD ? new boolean[] {false, true} : new boolean[] {false}) {
                long seed = numbered(kind, form, dead);
                if (dead && seed < 0) {
                    continue; // (Neon's dead corkwoods have one form)
                }
                Forest.Tree t = stand(helper, kind, seed, 1, land(helper, false));
                TreePlacer.Placed shape = kind.placed(seed, 1, TreeStage.LIVING);
                helper.assertTrue(t.stays() && t.dead() == dead && ShepherdTreeTests.wrong(level, shape, t.foot, Set.of()) == 0, form + " does not stand as its shape");
                for (int days : new int[] {1, 2000}) {
                    forest.update(level, t, Forest.today(level) + days, Forest.today(level) + days + 0.5);
                }
                helper.assertTrue(forest.at(t.foot) == t && t.dead() == dead && ShepherdTreeTests.wrong(level, shape, t.foot, Set.of()) == 0, "2,000 days changed the " + form);
                int branches = 0;
                for (BlockPos p : ShepherdTreeTests.around(t.foot)) {
                    branches += level.getBlockState(p).is(kind.fallenBranch().getBlock()) ? 1 : 0;
                }
                helper.assertTrue(dead ? branches >= 1 && branches <= 3 : branches == 0, branches + " fallen branches round a " + (dead ? "dead " : "") + form);
                helper.assertTrue(form.tree != SteppeTreeShape.Tree.ROCK_FIG || roots(helper, t, shape).isEmpty(), "a fig on level ground has roots hanging down");
            }
        }
        TagKey<net.minecraft.world.level.block.Block> wood = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "termite_wood"));
        TagKey<net.minecraft.world.item.Item> food = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "termite_food"));
        for (SteppeTreeBlocks.Kind kind : List.of(SteppeTreeBlocks.CORKWOOD, SteppeTreeBlocks.ROCK_FIG)) {
            for (var block : List.of(kind.limb(), kind.leaves(), kind.log(), kind.deadWood(), kind.fallenBranch())) {
                helper.assertTrue(!block.get().defaultBlockState().is(wood) && !new net.minecraft.world.item.ItemStack(block.get()).is(food), block.getId() + " is termite food");
            }
        }
        forget(helper);
        helper.succeed();
    }

    /**
     * From a planted seedling to the grown tree, a day at a time: the corkwood on soil and not on rock, the fig on a kopje's stone at
     * a cliff's edge, its roots going down the face as it grows, down to the ground in the end; each day as its shape.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aFigGrowsUpOnTheRockAndItsRootsFollowTheFace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        for (SteppeTreePlacer kind : List.of(SteppeTreePlacer.CORKWOOD, SteppeTreePlacer.ROCK_FIG)) {
            boolean fig = kind == SteppeTreePlacer.ROCK_FIG;
            BlockPos foot = land(helper, true);
            BlockState seedling = kind.seedling().defaultBlockState();
            helper.assertTrue(seedling.canSurvive(level, foot) == fig, "a " + kind.name() + " seedling on rock: " + !fig);
            if (!fig) {
                foot = land(helper, false);
            }
            helper.assertTrue(seedling.canSurvive(level, foot), "a " + kind.name() + " seedling cannot be planted");
            level.setBlock(foot, seedling, 3);
            seedling.getBlock().setPlacedBy(level, foot, seedling, null, new net.minecraft.world.item.ItemStack(kind.seedling()));
            Forest.Tree planted = forest.at(foot);
            helper.assertTrue(planted != null && planted.kind.equals(kind.name()) && !planted.stays() && !SteppeTreeShape.dead(kind.tree(), planted.seed), "the planted " + kind.name() + " is not in the tree book, or would die");

            long today = Forest.today(level), seed = lives(kind, today);
            forget(helper);
            Forest.Tree t = forest.add(new Forest.Tree(kind.name(), foot, seed, 0, TreeStage.LIVING, -1, today));
            int days = 0, roots = 0;
            StringBuilder said = new StringBuilder();
            while (t.age < 1 && days < 60) {
                days++;
                forest.update(level, t, today + days);
                helper.assertTrue(forest.at(foot) == t && t.living(), "on day " + days + " the " + kind.name() + " died");
                TreePlacer.Placed shape = kind.placed(seed, TreeLife.shapeAge(t.age), TreeStage.LIVING);
                Set<BlockPos> rooted = new HashSet<>(); // (a low leaf of a little one's crown gives way to a root on the ledge)
                for (int i = 0; i < shape.size(); i++) {
                    BlockPos p = foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]);
                    if (shape.ys()[i] <= 0 && shape.cubesAt(i) == null && level.getBlockState(p).is(kind.limb())) {
                        rooted.add(p);
                    }
                }
                helper.assertTrue(rooted.size() <= 4 && ShepherdTreeTests.wrong(level, shape, foot, rooted) == 0, "day " + days + ": the " + kind.name() + " is not as its shape");
                if (fig) {
                    int now = roots(helper, t, shape).size();
                    helper.assertTrue(now >= roots - 3, "its roots shrank from " + roots + " to " + now + " blocks");
                    roots = now;
                }
                said.append(days % 6 == 0 ? String.format(" day %d %.2f (%d blocks, %d of roots)", days, t.age, shape.size(), roots) : "");
            }
            SavannaMod.LOGGER.info("[trees] a {} grown up in {} days:{}", kind.name(), days, said);
            helper.assertTrue(t.age >= 1 && t.stays(), "after " + days + " days the " + kind.name() + " is " + t.age + " old");
            if (fig) {
                int lowest = roots(helper, t, kind.placed(seed, 1, TreeStage.LIVING)).stream().mapToInt(p -> p.getY()).min().orElse(foot.getY());
                helper.assertTrue(lowest == foot.getY() - CLIFF, "the roots of a grown fig end " + (lowest - foot.getY() + CLIFF) + " blocks over the ground");
            }
        }
        forget(helper);
        helper.succeed();
    }

    static long lives(com.antcolonies.savanna.tree.cube.CubeKind kind, long today) {
        for (long seed = 1; ; seed++) {
            double a = 0;
            boolean lives = kind.growing(seed) == seed;
            for (int d = 1; d <= 60 && lives && a < TreeLife.YOUNG_END; d++) {
                double next = TreeLife.grow(a, TreeLife.speed(seed));
                lives = TreeLife.dice(seed, today + d).nextDouble() >= TreeLife.deathChance(a, next);
                a = next;
            }
            if (lives) {
                return seed;
            }
        }
    }

    /** Cut through on the level, both fall and lie as their shape; a fig cut through at a cliff's edge breaks up where it comes down: none of its crown hangs in the air, and its record is gone. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void theSteppesTreesFallWhenCutThrough(GameTestHelper helper) {
        cut(helper, 0);
    }

    private static void cut(GameTestHelper helper, int look) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        if (look == 3) {
            forget(helper);
            helper.succeed();
            return;
        }
        boolean cliff = look == 2;
        SteppeTreePlacer kind = look == 0 ? SteppeTreePlacer.CORKWOOD : SteppeTreePlacer.ROCK_FIG;
        long seed = numbered(kind, look == 0 ? SteppeTreeShape.Form.FORM_A : SteppeTreeShape.Form.CLIFF_HUGGER, false);
        if (cliff) { // (one that falls over the edge, to the east)
            while (SteppeTreeShape.fallen(kind.tree(), seed, 1).way() != Direction.EAST || SteppeTreeShape.form(kind.tree(), seed) != SteppeTreeShape.Form.CLIFF_HUGGER) {
                seed++;
            }
        }
        BlockPos foot = land(helper, cliff);
        Forest.Tree t = stand(helper, kind, seed, 1, foot);
        kind.grown(level, foot, seed, 1);
        TreePlacer.Placed shape = kind.placed(seed, 1, TreeStage.LIVING);
        Set<BlockPos> cut = new HashSet<>();
        for (int i = 0; i < shape.size(); i++) {
            if (shape.ys()[i] == 1 && shape.cubesAt(i) != null) {
                cut.add(foot.offset(shape.xs()[i], 1, shape.zs()[i]));
            }
        }
        cut.forEach(p -> ShepherdTreeTests.breakAt(level, forest, p));
        long number = seed;
        helper.runAfterDelay(120 + TreeFall.CREAK + TreeFall.DROP + 40, () -> {
            int green = 0, high = 0;
            for (BlockPos p : BlockPos.betweenClosed(foot.offset(-18, -CLIFF, -18), foot.offset(18, 16, 18))) {
                BlockState s = level.getBlockState(p);
                green += s.getBlock() instanceof AcaciaLeavesBlock || s.getBlock() instanceof HangingLeafBlock ? 1 : 0;
                high += s.getBlock() instanceof GrownLimbBlock && p.getY() > foot.getY() ? 1 : 0;
            }
            helper.assertTrue(green == 0, green + " leaves hang in the air over a felled " + kind.name());
            if (cliff) {
                SavannaMod.LOGGER.info("[trees] a fig cut through at a cliff's edge: {} limbs left over its foot, in the book {}", high, forest.at(foot) == t);
                helper.assertTrue(high == 0, high + " blocks of a fig cut through at a cliff's edge hang in the air");
            } else {
                helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "the " + kind.name() + " did not land: " + t.placedStage.id);
                TreePlacer.Placed log = TreePlacer.rest(kind.placed(number, 1, TreeStage.FALLEN), foot, TreePlacer.ground(level, foot));
                String lies = ShepherdTreeTests.liesWithout(level, log, foot, ShepherdTreeTests.cubesIn(shape, foot, cut));
                helper.assertTrue(lies == null, "the " + kind.name() + " does not lie as its shape: " + lies);
            }
            cut(helper, look + 1);
        });
    }

    /** A kopje put up in a world has its trees, each in the tree book: the fig whole but for what the rock beside it takes, on its pocket of grit with its roots down the face; the corkwoods on grit at its foot. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aKopjeHasItsTrees(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        Forest.shapesAtOnce = true;
        int grass = WarthogBurrowTests.GRASS, figs = 0, corkwoods = 0;
        BlockPos middle = helper.absolutePos(new BlockPos(MIDDLE, grass + 1, MIDDLE));
        Map<String, Integer> lost = new HashMap<>();
        for (KopjeShape.Kind shape : new KopjeShape.Kind[] {KopjeShape.Kind.CASTLE_KOPJE, KopjeShape.Kind.WHALEBACK_CROWN}) {
            int number = 1;
            while (Kopje.of(KopjeStructure.numbered(shape, number)).trees().stream().noneMatch(KopjeTrees.Planted::fig)
                    || Kopje.of(KopjeStructure.numbered(shape, number)).trees().stream().anyMatch(t -> Math.max(Math.abs(t.x()), Math.abs(t.z())) > 20)) {
                number++;
            }
            forget(helper);
            for (BlockPos p : BlockPos.betweenClosed(middle.offset(-30, -9, -30), middle.offset(30, 30, 30))) {
                level.setBlock(p, (p.getY() >= middle.getY() ? Blocks.AIR : p.getY() == middle.getY() - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2 | 16);
            }
            Kopje k = Kopje.of(KopjeStructure.numbered(shape, number));
            BlockPos foot = KopjeStructure.put(level, new Kopjes.Place(k.pick, middle.getX(), middle.getZ()), middle.getY(), true);
            for (KopjeTrees.Planted p : k.trees()) {
                BlockPos at = foot.offset(p.x(), p.y(), p.z());
                Forest.Tree t = forest.at(at);
                helper.assertTrue(t != null && t.kind.equals(p.pick().kind()), shape + " " + number + " has no " + p.pick().kind() + " at " + at.toShortString());
                BlockState under = level.getBlockState(at.below());
                helper.assertTrue(under.is(GroundBlocks.STEPPE_GRIT.get()) || !p.fig() && under.is(GroundBlocks.PEBBLE_GRIT.get()), "a " + t.kind + " stands on " + level.getBlockState(at.below()));
                TreePlacer.Placed tree = TreePlacer.placed(t.kind, t.seed, TreeLife.shapeAge(t.age), t.placedStage);
                int gone = 0;
                for (int i = 0; i < tree.size(); i++) {
                    gone += level.getBlockState(at.offset(tree.xs()[i], tree.ys()[i], tree.zs()[i])) != tree.states()[i] ? 1 : 0;
                }
                lost.merge(t.kind, 100 * gone / tree.size(), Math::max);
                helper.assertTrue(gone <= tree.size() * (p.fig() ? 0.4 : 0.15), gone + " of the " + tree.size() + " blocks of a " + t.kind + " are not there");
                if (p.fig()) {
                    figs++;
                    Set<BlockPos> roots = new HashSet<>(); // (that they hang together and hold to the rock: KopjeTreesTest)
                    for (long c : p.roots()) {
                        roots.add(at.offset(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2));
                    }
                    helper.assertTrue(roots.size() >= 2, "a kopje's fig has hardly a root on the rock");
                    for (BlockPos r : roots) {
                        helper.assertTrue(level.getBlockState(r).is(SteppeTreeBlocks.ROCK_FIG.limb().get()), "no root of the fig at " + r.subtract(at).toShortString() + " but " + level.getBlockState(r));
                    }
                } else {
                    corkwoods++;
                }
            }
        }
        SavannaMod.LOGGER.info("[trees] two kopjes with {} figs and {} corkwoods; of a tree at most so many in a hundred blocks are lost to the rock: {}", figs, corkwoods, lost);
        helper.assertTrue(figs >= 2 && corkwoods >= 1, figs + " figs and " + corkwoods + " corkwoods on two kopjes");
        forget(helper);
        helper.succeed();
    }
}
