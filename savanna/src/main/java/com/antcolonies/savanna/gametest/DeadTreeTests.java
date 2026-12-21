package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.HollowLogBlock;
import com.antcolonies.savanna.block.LeadwoodLimbBlock;
import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.leadwood.LeadwoodPlacer;
import com.antcolonies.savanna.tree.leadwood.LeadwoodShape;
import com.antcolonies.savanna.worldgen.DeadForest;
import com.antcolonies.savanna.worldgen.DeadForestFeature;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The dead trees of the deadwood flats ({@code docs/plans/deadwood-flats.md}, step 2 and "The dead forest"): a leadwood stands
 * as it is for good, in no tree book till the first chop; cut through it falls and lies whole, cut higher it loses only its
 * bough. Where new land puts them: {@code DeadForestTest}, {@link SavannaWorldTests}.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DeadTreeTests {
    private static final int MIDDLE = 32;

    /** The foot of a leadwood stood in the arena as new land and the command stand it. */
    private static BlockPos stand(GameTestHelper helper, LeadwoodShape.Form form, long dice, int x, int z) {
        Forest.shapesAtOnce = true;
        BlockPos at = helper.absolutePos(new BlockPos(x, SURFACE, z)), foot = DeadForestFeature.stand(helper.getLevel(), LeadwoodShape.seed(form, dice), at.getX(), at.getZ());
        helper.assertTrue(at.equals(foot), "no leadwood on level ground");
        helper.assertTrue(Forest.get(helper.getLevel()).at(foot) == null, "a tree of the forest is in the tree book before anyone touched it");
        return foot;
    }

    /** The tree as it stands in the tree book once its wood was chopped at. */
    private static Forest.Tree woken(GameTestHelper helper, BlockPos foot, LeadwoodShape.Form form) {
        Forest.Tree t = Forest.get(helper.getLevel()).at(foot);
        helper.assertTrue(t != null && t.stays() && t.placedStage == TreeStage.SHED && LeadwoodShape.form(t.seed) == form, "the chopped leadwood is not in the tree book as it stands: " + t);
        return t;
    }

    /** A block goes as by a player's axe. */
    private static void chop(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(level, pos, level.getBlockState(pos),
                helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)));
        level.destroyBlock(pos, false);
    }

    /** Blocks of a shape missing from the world, or with other cubes than the shape's (those of {@code except} aside). */
    private static int wrong(ServerLevel level, TreePlacer.Placed shape, BlockPos foot, java.util.Set<BlockPos> except) {
        int wrong = 0;
        for (int i = 0; i < shape.size(); i++) {
            BlockPos pos = foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]);
            if (level.getBlockState(pos).is(Blocks.BARRIER) || except.contains(pos)) {
                continue; // (the arena's ceiling)
            }
            long want = shape.cubesAt(i).all(), there = level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be ? be.cubes().all() : 0;
            if (!level.getBlockState(pos).is(shape.states()[i].getBlock()) || there != want) {
                wrong++;
                SavannaMod.LOGGER.info("[trees] not as the shape: {} from the foot is {} with cubes {}, should be {}", pos.subtract(foot).toShortString(),
                        level.getBlockState(pos), Long.toHexString(there), Long.toHexString(want));
            }
        }
        return wrong;
    }

    private static int wood(ServerLevel level, BlockPos foot) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(foot.offset(-16, 0, -16), foot.offset(16, 16, 16))) {
            n += level.getBlockState(p).getBlock() instanceof LeadwoodLimbBlock ? 1 : 0;
        }
        return n;
    }

    /**
     * A sentinel and a trunk lying since before the world began: every cube where its shape says. 2,000 days later the
     * sentinel stands the same; none of its wood is termite food, nor burns.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aLeadwoodStandsAsItIsForGoodAndIsNoFood(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        BlockPos stands = stand(helper, LeadwoodShape.Form.SENTINEL, 5, MIDDLE, MIDDLE);
        Forest forest = Forest.get(level);
        DeadForestFeature.wakeNearest(level, stands, 4);
        Forest.Tree t = woken(helper, stands, LeadwoodShape.Form.SENTINEL);
        TreePlacer.Placed shape = LeadwoodPlacer.placed(t.seed, TreeStage.SHED);
        int wrong = wrong(level, shape, t.foot, java.util.Set.of());
        helper.assertTrue(wrong == 0, wrong + " of the sentinel's " + shape.size() + " blocks are not as its shape");
        BlockPos at = helper.absolutePos(new BlockPos(MIDDLE - 20, SURFACE, MIDDLE - 20));
        TreePlacer.Placed lies = LeadwoodPlacer.trunk(77);
        TreePlacer.place(level, TreePlacer.rest(lies, at, TreePlacer.ground(level, at)), at, net.minecraft.world.level.levelgen.structure.BoundingBox.infinite(), Block.UPDATE_CLIENTS);
        helper.assertTrue(wrong(level, lies, at, java.util.Set.of()) == 0, "the lying trunk is not as its shape on level ground");
        long today = Forest.today(level);
        for (int days : new int[] {1, 60, 2000}) {
            forest.update(level, t, today + days, today + days + 0.5);
        }
        helper.assertTrue(forest.at(t.foot) == t && t.stage == TreeStage.SHED && !t.fell && wrong(level, shape, t.foot, java.util.Set.of()) == 0, "2,000 days changed the leadwood");
        var eaten = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "termite_wood"));
        for (Block b : List.of(LeadwoodBlocks.LIMB.get(), LeadwoodBlocks.DEAD_WOOD.get(), LeadwoodBlocks.DEAD_STUMP.get(), LeadwoodBlocks.BARK_CURLS.get(), LeadwoodBlocks.BROKEN_BOUGH.get(), LeadwoodBlocks.HOLLOW_LOG.get())) {
            helper.assertTrue(!b.defaultBlockState().is(eaten) && !b.defaultBlockState().is(net.minecraft.tags.BlockTags.LOGS), b + " is termite wood");
            helper.assertTrue(!b.defaultBlockState().isFlammable(level, t.foot, net.minecraft.core.Direction.UP), b + " burns");
        }
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * A chop high in a sentinel brings down only what hung on it, the tree standing on; its foot cut away, it creaks, is
     * drawn swinging over, and lies whole beside its stump, as its shape says, the rotten logs in its way crushed, where it stays till it is taken: then its
     * record ends.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aLeadwoodCutThroughFallsAndABoughComesDownAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        BlockPos foot = stand(helper, LeadwoodShape.Form.SENTINEL, 9, MIDDLE, MIDDLE);
        Forest forest = Forest.get(level);
        TreePlacer.Placed standing = DeadForestFeature.shape(LeadwoodShape.seed(LeadwoodShape.Form.SENTINEL, 9));
        int all = wood(level, foot), high = 0;
        for (int i = 0; i < standing.size(); i++) {
            high = Math.max(high, standing.ys()[i]);
        }
        int cutAt = high - 2, above = 0;
        for (int i = 0; i < standing.size(); i++) {
            above += standing.ys()[i] > cutAt ? 1 : 0;
        }
        for (int i = 0; i < standing.size(); i++) { // everything in one layer near the top, cut through
            if (standing.ys()[i] == cutAt) {
                chop(helper, foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]));
            }
        }
        Forest.Tree t = woken(helper, foot, LeadwoodShape.Form.SENTINEL);
        int over = above;
        java.util.Set<BlockPos> cut = new java.util.HashSet<>();
        helper.runAfterDelay(120, () -> {
            int left = 0;
            for (int i = 0; i < standing.size(); i++) {
                left += standing.ys()[i] > cutAt && level.getBlockState(foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i])).getBlock() instanceof LeadwoodLimbBlock ? 1 : 0;
            }
            helper.assertTrue(left == 0, left + " of " + over + " blocks cut off still hang in the air");
            helper.assertTrue(forest.at(foot) == t && !t.fell && t.placedStage == TreeStage.SHED, "a bough cut off felled the whole tree");
            helper.assertTrue(wood(level, foot) > all / 2, "only " + wood(level, foot) + " of " + all + " blocks stand after its top was cut off");
            for (int i = 0; i < standing.size(); i++) {
                if (standing.ys()[i] == 1) { // the trunk, waist high
                    BlockPos pos = foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
                    cut.add(pos);
                    chop(helper, pos);
                }
            }
        });
        for (int[] off : new int[][] {{4, -2, 0, 1}, {-4, -2, 0, 1}, {-2, 4, 1, 0}, {-2, -4, 1, 0}}) { // a rotten log on every side: whichever way it falls, it lies on the ground and not on the log
            for (int i = 0; i < HollowLogBlock.LENGTH; i++) {
                BlockPos p = foot.offset(off[0] + i * off[2], 0, off[1] + i * off[3]);
                if (level.getBlockState(p).canBeReplaced() || level.getBlockState(p).is(LeadwoodBlocks.BARK_CURLS.get())) {
                    level.setBlock(p, LeadwoodBlocks.HOLLOW_LOG.get().defaultBlockState(), 2);
                }
            }
        }
        int[] drawn = new int[1]; // (the most displays drawn at once: when it falls depends on how busy the server is, BUGS 661)
        helper.onEachTick(() -> {
            if (helper.getTick() % 5 == 0 && forest.falling(t)) {
                var now = level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(foot).inflate(30), d -> d.getTags().contains(TreeFall.TAG));
                drawn[0] = Math.max(drawn[0], now.size());
            }
        });
        helper.runAfterDelay(120 + 120 + TreeFall.CREAK + TreeFall.DROP + 40, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "it did not land: " + t.placedStage.id);
            SavannaMod.LOGGER.info("[trees] a leadwood falling: {} displays", drawn[0]);
            helper.assertTrue(drawn[0] > 20 && drawn[0] <= 2500, drawn[0] + " displays draw its fall");
            TreePlacer.Placed log = TreePlacer.rest(LeadwoodPlacer.placed(t.seed, TreeStage.FALLEN), foot, TreePlacer.ground(level, foot));
            int lowest = 99;
            for (int i = 0; i < log.size(); i++) {
                if (Math.max(Math.abs(log.xs()[i]), Math.abs(log.zs()[i])) == 4) {
                    lowest = Math.min(lowest, log.ys()[i]);
                }
            }
            helper.assertTrue(lowest == 0, "it lies " + lowest + " blocks over the ground where a hollow log was");
            java.util.Set<BlockPos> chopped = new java.util.HashSet<>(cut); // (its top, cut off before, is not on the log: review R18-7)
            for (int i = 0; i < standing.size(); i++) {
                if (standing.ys()[i] >= cutAt) {
                    chopped.add(foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]));
                }
            }
            String lies = ShepherdTreeTests.liesWithout(level, log, foot, ShepherdTreeTests.cubesIn(standing, foot, chopped));
            helper.assertTrue(lies == null, "it does not lie as its shape: " + lies);
            forest.lookForLogNow(level, t);
            helper.assertTrue(forest.at(foot) == t, "the book forgot a log that lies there");
            for (BlockPos p : BlockPos.betweenClosed(foot.offset(-16, 0, -16), foot.offset(16, 16, 16))) {
                if (level.getBlockState(p).getBlock() instanceof LeadwoodLimbBlock) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            forest.lookForLogNow(level, t);
            helper.assertTrue(forest.at(foot) == null, "the book still holds a log that was taken away");
            helper.succeed();
        });
    }

    /**
     * An old giant, a slim pole and a snapped one cut through a block over the ground each fall and lie whole too; and the pole beside the giant,
     * whose bough grows through the giant's, keeps every cube of its own as the giant goes, its own place in no book till it is chopped itself.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void everySizeFallsAndLeavesWhatItsBoughsCross(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        BlockPos giant = stand(helper, LeadwoodShape.Form.GIANT, 11, 22, 22), pole = stand(helper, LeadwoodShape.Form.POLE, 12, 46, 46);
        // one whose wood crosses the giant's in some block, its trunk clear of it
        TreePlacer.Placed big = DeadForestFeature.shape(LeadwoodShape.seed(LeadwoodShape.Form.GIANT, 11));
        java.util.Set<BlockPos> bigs = blocks(big, giant);
        BlockPos beside = null;
        long its = 0;
        for (int dice = 0; beside == null && dice < 400; dice++) {
            its = LeadwoodShape.seed(LeadwoodShape.Form.SENTINEL, dice);
            BlockPos at = giant.offset(5 + dice % 3, 0, dice % 5 - 2);
            java.util.Set<BlockPos> both = blocks(DeadForestFeature.shape(its), at);
            both.retainAll(bigs);
            boolean low = both.stream().anyMatch(b -> b.getY() < at.getY() + 4);
            beside = !both.isEmpty() && !low ? DeadForestFeature.stand(level, its, at.getX(), at.getZ()) : null;
        }
        helper.assertTrue(beside != null, "no tree whose bough crosses the giant's");
        Forest forest = Forest.get(level);
        BlockPos near = beside;
        TreePlacer.Placed second = DeadForestFeature.shape(its);
        for (BlockPos foot : new BlockPos[] {giant, pole}) {
            TreePlacer.Placed shape = foot == giant ? big : DeadForestFeature.shape(LeadwoodShape.seed(LeadwoodShape.Form.POLE, 12));
            for (int i = 0; i < shape.size(); i++) {
                if (shape.ys()[i] == 1) {
                    chop(helper, foot.offset(shape.xs()[i], 1, shape.zs()[i]));
                }
            }
        }
        Forest.Tree first = woken(helper, giant, LeadwoodShape.Form.GIANT), slim = woken(helper, pole, LeadwoodShape.Form.POLE);
        helper.assertTrue(forest.at(near) == null, "the giant's chop put the tree beside it into the book");
        helper.runAfterDelay(120 + TreeFall.CREAK + TreeFall.DROP + 60, () -> {
            for (Forest.Tree t : new Forest.Tree[] {first, slim}) {
                helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, LeadwoodShape.form(t.seed) + " did not land: " + t.placedStage.id);
            }
            int wrong = wrong(level, second, near, java.util.Set.of());
            helper.assertTrue(wrong == 0, "the giant's fall took wood of the tree beside it: " + wrong + " of its " + second.size() + " blocks are not as its shape");
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    private static java.util.Set<BlockPos> blocks(TreePlacer.Placed shape, BlockPos foot) {
        java.util.Set<BlockPos> blocks = new java.util.HashSet<>();
        for (int i = 0; i < shape.size(); i++) {
            blocks.add(foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]));
        }
        return blocks;
    }

    /** A blast at a dead tree's foot counts as a chop: it falls, none of it hangs in the air. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aBlastBringsADeadTreeDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        BlockPos foot = stand(helper, LeadwoodShape.Form.POLE, 21, MIDDLE, MIDDLE);
        level.explode(null, foot.getX() + 0.5, foot.getY() + 1.5, foot.getZ() + 1.5, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        Forest.Tree t = woken(helper, foot, LeadwoodShape.Form.POLE);
        helper.runAfterDelay(120 + TreeFall.CREAK + TreeFall.DROP + 60, () -> {
            helper.assertTrue(!Forest.get(level).falling(t) && t.placedStage == TreeStage.FALLEN, "blown through at the foot, it stands on: " + t.placedStage.id);
            for (BlockPos p : BlockPos.betweenClosed(foot.offset(-3, 4, -3), foot.offset(3, 9, 3))) {
                helper.assertTrue(!(level.getBlockState(p).getBlock() instanceof LeadwoodLimbBlock), "wood hangs in the air at " + p.subtract(foot).toShortString());
            }
            Forest.get(level).forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /**
     * The forest as new land plants it, chunk by chunk, seeing only the land round each chunk (BUGS 656): every tree whole, every cube
     * of it there where boughs cross too; none where the land is kept open; every foot a block that keeps its tree's seed.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void theForestStandsWhole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        BlockPos a = helper.absolutePos(new BlockPos(0, SURFACE, 0)), b = helper.absolutePos(new BlockPos(64, SURFACE, 64));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, planted = 0, wanted = 0;
        // the middle chunk and what its neighbours have within reach; a bed runs open along x
        for (int c : new int[] {4, 0, 8, 2, 6, 1, 3, 5, 7}) {
            int cx = (x0 >> 4) + c % 3, cz = (z0 >> 4) + c / 3;
            net.minecraft.world.level.WorldGenLevel view = c == 4 ? NewLandView.of(level, x0, z0) : level;
            planted += DeadForestFeature.byCommand(view, cx, cz, (x, z) -> x < x0 + 3 || x > x0 + 44 || z < z0 + 3 || z > z0 + 44 || Math.abs(z - z0 - 24) < 5 ? 0 : 64);
            wanted += DeadForest.number(level.getSeed(), cx, cz);
        }
        int standing = 0, sharing = 0, wrong = 0;
        java.util.Map<BlockPos, Long> all = new java.util.HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(x0 - 16, a.getY(), z0 - 16, x0 + 63, a.getY() + 2, z0 + 63)) {
            BlockPos foot = level.getBlockEntity(p) instanceof AcaciaLimbBlockEntity be ? be.treeHere() : null;
            if (foot == null) {
                continue;
            }
            standing++;
            helper.assertTrue(Math.abs(foot.getZ() - z0 - 24) >= 5, "a tree stands in the open bed");
            TreePlacer.Placed shape = DeadForestFeature.shape(((AcaciaLimbBlockEntity) level.getBlockEntity(p)).treeSeed());
            for (int i = 0; i < shape.size(); i++) {
                BlockPos at = foot.offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]);
                long want = shape.cubesAt(i).all(), there = level.getBlockEntity(at) instanceof AcaciaLimbBlockEntity be ? be.cubes().all() : 0;
                wrong += (want & ~there) != 0 ? 1 : 0;
                sharing += all.merge(at, want, (x, y) -> x | y) != want ? 1 : 0;
            }
        }
        for (java.util.Map.Entry<BlockPos, Long> e : all.entrySet()) {
            wrong += level.getBlockEntity(e.getKey()) instanceof AcaciaLimbBlockEntity be && be.cubes().all() == e.getValue() ? 0 : 1;
        }
        SavannaMod.LOGGER.info("[trees] the forest on 9 chunks: {} of {} trees, {} standing, {} blocks shared by two, {} wrong", planted, wanted, standing, sharing, wrong);
        helper.assertTrue(planted >= wanted / 3 && standing >= 3 && standing <= planted, planted + " trees of " + wanted + " planted, " + standing + " of them standing");
        helper.assertTrue(wrong == 0, wrong + " blocks of the forest are not as their trees' shapes");
        helper.succeed();
    }
}
