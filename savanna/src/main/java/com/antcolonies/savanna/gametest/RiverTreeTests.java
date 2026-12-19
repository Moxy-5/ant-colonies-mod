package com.antcolonies.savanna.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.HangingLeafBlock;
import com.antcolonies.savanna.block.WaterberryLeavesBlock;
import com.antcolonies.savanna.registry.RiverTreeBlocks;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.registry.SteppeTreeBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.river.RiverTreePlacer;
import com.antcolonies.savanna.tree.river.RiverTreeShape;
import com.antcolonies.savanna.worldgen.GiantTreePiece;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The highland rivers' five trees in the tree book ({@code docs/plans/highland.md}, step 5), on the steppe trees' test land: standing for
 * good, a waterberry's berries picked and growing back, growing up, felled. (Their shapes against Neon's page: {@code
 * RiverTreeShapeTest}; where they stand in new land: {@link HighlandTests}.)
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class RiverTreeTests {
    private static final List<RiverTreePlacer> KINDS = List.of(RiverTreePlacer.WILLOW, RiverTreePlacer.WATERBERRY, RiverTreePlacer.OLIVE, RiverTreePlacer.BUSHWILLOW, RiverTreePlacer.FEVER_TREE);

    private static Forest.Tree stand(GameTestHelper helper, RiverTreePlacer kind, long seed, double age, BlockPos foot) {
        GiantTreePiece.put(helper.getLevel(), new GiantTreeStructure.Pick(kind.name(), seed, age, age < 1 ? TreeStage.LIVING : kind.stands(seed)), foot);
        Forest.Tree t = Forest.get(helper.getLevel()).at(foot);
        helper.assertTrue(t != null && t.placedAge >= 0, "the " + kind.name() + " is not in the tree book as it stands");
        return t;
    }

    private static long numbered(RiverTreeShape.Form form) {
        long seed = 1;
        while (RiverTreeShape.form(seed) != form) {
            seed++;
        }
        return seed;
    }

    /** Every kind in every grown form, dead too: as its shape, the same 2,000 days later, and nobody's termite food; a waterberry on the level has no roots but its flare. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void theRiversTreesStandForGood(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        for (RiverTreePlacer kind : KINDS) {
            for (RiverTreeShape.Form form : new RiverTreeShape.Form[] {RiverTreeShape.Form.FORM_A, RiverTreeShape.Form.FORM_B, RiverTreeShape.Form.ANCIENT, RiverTreeShape.Form.DEAD}) {
                long seed = numbered(form);
                Forest.Tree t = stand(helper, kind, seed, 1, SteppeTreeTests.land(helper, false));
                TreePlacer.Placed shape = kind.placed(seed, 1, TreeStage.LIVING);
                String name = kind.name() + " " + form;
                helper.assertTrue(t.stays() && t.dead() == (form == RiverTreeShape.Form.DEAD) && ShepherdTreeTests.wrong(level, shape, t.foot, Set.of()) == 0, name + " does not stand as its shape");
                for (int days : new int[] {1, 2000}) {
                    forest.update(level, t, Forest.today(level) + days, Forest.today(level) + days + 0.5);
                }
                helper.assertTrue(forest.at(t.foot) == t && ShepherdTreeTests.wrong(level, shape, t.foot, Set.of()) == 0, "2,000 days changed the " + name);
            }
        }
        TagKey<net.minecraft.world.level.block.Block> wood = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "termite_wood"));
        TagKey<net.minecraft.world.item.Item> food = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "termite_food"));
        for (SteppeTreeBlocks.Kind kind : RiverTreeBlocks.ALL) {
            for (var block : List.of(kind.limb(), kind.leaves(), kind.log(), kind.deadWood(), kind.fallenBranch())) {
                helper.assertTrue(!block.get().defaultBlockState().is(wood) && !new net.minecraft.world.item.ItemStack(block.get()).is(food), block.getId() + " is termite food");
            }
        }
        SteppeTreeTests.forget(helper);
        helper.succeed();
    }

    /** A hand picks a fruiting leaf block's berries, one to three, once; plain leaves have none; a day of the tree's leaves it picked; in time it fruits again. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void waterberriesArePickedAndGrowBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        BlockPos foot = SteppeTreeTests.land(helper, false);
        Forest.Tree t = stand(helper, RiverTreePlacer.WATERBERRY, numbered(RiverTreeShape.Form.FORM_A), 1, foot);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        int fruiting = 0, plain = 0;
        BlockPos fruit = null, bare = null;
        for (BlockPos p : ShepherdTreeTests.around(foot)) {
            BlockState s = level.getBlockState(p);
            if (s.is(RiverTreeBlocks.WATERBERRY.leaves().get())) {
                boolean ripe = WaterberryLeavesBlock.fruiting(s);
                fruiting += ripe ? 1 : 0;
                plain += ripe ? 0 : 1;
                fruit = ripe ? p.immutable() : fruit;
                bare = ripe ? bare : p.immutable();
            }
        }
        helper.assertTrue(fruiting >= 5 && plain > fruiting, fruiting + " fruiting leaf blocks and " + plain + " plain ones");
        for (BlockPos p : new BlockPos[] {fruit, fruit, bare}) {
            level.getBlockState(p).useWithoutItem(level, player, new BlockHitResult(p.getCenter(), Direction.UP, p, false));
        }
        int berries = 0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(foot).inflate(20))) {
            berries += item.getItem().is(SavannaItems.WATERBERRY.get()) ? item.getItem().getCount() : 0;
            item.discard();
        }
        helper.assertTrue(berries >= 1 && berries <= 3, berries + " berries from one block picked twice and a plain one");
        forest.update(level, t, Forest.today(level) + 1, Forest.today(level) + 1.5);
        helper.assertTrue(!WaterberryLeavesBlock.fruiting(level.getBlockState(fruit)) && level.getBlockState(fruit).is(RiverTreeBlocks.WATERBERRY.leaves().get()), "the tree's day put the berries back");
        int ticks = 0;
        while (!WaterberryLeavesBlock.fruiting(level.getBlockState(fruit)) && ticks < 1000) {
            level.getBlockState(fruit).randomTick(level, fruit, level.random);
            ticks++;
        }
        helper.assertTrue(ticks < 1000, "no new berries");
        SteppeTreeTests.forget(helper);
        helper.succeed();
    }

    /** From a seedling to the grown tree a day at a time: a willow on the level, a waterberry at an edge, whose roots go down the face to the ground. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void theRiversTreesGrowUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        for (RiverTreePlacer kind : List.of(RiverTreePlacer.WILLOW, RiverTreePlacer.WATERBERRY)) {
            boolean edge = kind == RiverTreePlacer.WATERBERRY;
            BlockPos foot = SteppeTreeTests.land(helper, false);
            BlockState seedling = kind.seedling().defaultBlockState();
            helper.assertTrue(seedling.canSurvive(level, foot), "a " + kind.name() + " seedling cannot be planted");
            foot = edge ? SteppeTreeTests.land(helper, true) : foot;
            long today = Forest.today(level), seed = SteppeTreeTests.lives(kind, today);
            SteppeTreeTests.forget(helper);
            Forest.Tree t = forest.add(new Forest.Tree(kind.name(), foot, seed, 0, TreeStage.LIVING, -1, today));
            int days = 0;
            while (t.age < 1 && days < 60) {
                days++;
                forest.update(level, t, today + days);
                helper.assertTrue(forest.at(foot) == t && t.living(), "on day " + days + " the " + kind.name() + " died");
                TreePlacer.Placed shape = kind.placed(seed, TreeLife.shapeAge(t.age), TreeStage.LIVING);
                Set<BlockPos> rooted = new HashSet<>(); // (a low leaf may give way to a root on the ledge, and a flare of the trunk share its block with one)
                for (int i = 0; i < shape.size(); i++) {
                    BlockPos p = foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]);
                    if (shape.ys()[i] <= 0 && level.getBlockEntity(p) instanceof com.antcolonies.savanna.block.AcaciaLimbBlockEntity there
                            && (shape.cubesAt(i) == null || there.cubes().all() != shape.cubesAt(i).all() && (shape.cubesAt(i).all() & ~there.cubes().all()) == 0)) {
                        rooted.add(p);
                    }
                }
                helper.assertTrue(rooted.size() <= 4 && ShepherdTreeTests.wrong(level, shape, foot, rooted) == 0, "day " + days + ": the " + kind.name() + " is not as its shape");
            }
            helper.assertTrue(t.age >= 1 && t.stays(), "after " + days + " days the " + kind.name() + " is " + t.age + " old");
            if (edge) {
                int lowest = 0;
                for (BlockPos p : BlockPos.betweenClosed(foot.offset(-6, -9, -6), foot.offset(6, -1, 6))) {
                    lowest = level.getBlockState(p).is(kind.limb()) ? Math.min(lowest, p.getY() - foot.getY()) : lowest;
                }
                helper.assertTrue(lowest == -6, "a waterberry's roots at a ledge 6 high reach " + lowest);
            }
        }
        SteppeTreeTests.forget(helper);
        helper.succeed();
    }

    /** Cut through, a willow falls with all its leaves and strings, and lies as its shape. */
    @GameTest(template = "arena", timeoutTicks = 500)
    public static void aWillowFallsWhenCutThrough(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest forest = Forest.get(level);
        RiverTreePlacer kind = RiverTreePlacer.WILLOW;
        long seed = numbered(RiverTreeShape.Form.FORM_A);
        BlockPos foot = SteppeTreeTests.land(helper, false);
        Forest.Tree t = stand(helper, kind, seed, 1, foot);
        TreePlacer.Placed shape = kind.placed(seed, 1, TreeStage.LIVING);
        Set<BlockPos> cut = new HashSet<>();
        for (int i = 0; i < shape.size(); i++) {
            if (shape.ys()[i] == 1 && shape.cubesAt(i) != null) {
                cut.add(foot.offset(shape.xs()[i], 1, shape.zs()[i]));
            }
        }
        cut.forEach(p -> ShepherdTreeTests.breakAt(level, forest, p));
        helper.runAfterDelay(120 + TreeFall.CREAK + TreeFall.DROP + 40, () -> {
            int green = 0;
            for (BlockPos p : ShepherdTreeTests.around(foot)) {
                BlockState s = level.getBlockState(p);
                green += s.getBlock() instanceof AcaciaLeavesBlock || s.getBlock() instanceof HangingLeafBlock ? 1 : 0;
            }
            helper.assertTrue(green == 0, green + " leaves hang in the air over a felled willow");
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "the willow did not land: " + t.placedStage.id);
            TreePlacer.Placed log = TreePlacer.rest(kind.placed(seed, 1, TreeStage.FALLEN), foot, TreePlacer.ground(level, foot));
            helper.assertTrue(ShepherdTreeTests.wrong(level, log, foot, cut) == 0, "the willow does not lie as its shape");
            SteppeTreeTests.forget(helper);
            helper.succeed();
        });
    }
}
