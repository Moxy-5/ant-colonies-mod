package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.LeadwoodLimbBlock;
import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.leadwood.LeadwoodPlacer;
import com.antcolonies.savanna.tree.leadwood.LeadwoodShape;
import com.antcolonies.savanna.worldgen.DeadGroves;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The dead trees of the deadwood flats in the tree book ({@code docs/plans/deadwood-flats.md}, step 2): a leadwood stands
 * as it is for good, cut through it falls and lies whole, cut higher it loses only its bough; a dead camel thorn out there
 * stands as long. Where new land puts them: {@link SavannaWorldTests}.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DeadTreeTests {
    private static final int MIDDLE = 32;

    /** A leadwood of a form in the middle of the arena, put as new land and the command put it, its seed from {@code dice}. */
    private static DeadGroves.Planned stand(GameTestHelper helper, LeadwoodShape.Form form, long dice) {
        NewAcaciaTests.grassland(helper);
        Forest.shapesAtOnce = true;
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        DeadGroves.Land here = DeadGroves.here(level, at);
        DeadGroves.Planned tree = DeadGroves.one(RandomSource.create(dice), form, at, new DeadGroves.Land() { // (the arena has a ceiling)
            @Override
            public int free(int x, int z) {
                return at.getY();
            }

            @Override
            public double into(int x, int z) {
                return here.into(x, z);
            }

            @Override
            public boolean open(net.minecraft.world.level.levelgen.structure.BoundingBox box) {
                return true;
            }

            @Override
            public TreePlacer.Ground ground() {
                return here.ground();
            }
        });
        helper.assertTrue(tree != null && tree.foot().equals(at), "no leadwood on level ground");
        DeadGroves.put(level, tree);
        return tree;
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
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aLeadwoodStandsAsItIsForGoodAndIsNoFood(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DeadGroves.Planned sentinel = stand(helper, LeadwoodShape.Form.SENTINEL, 5);
        Forest forest = Forest.get(level);
        Forest.Tree t = forest.at(sentinel.foot());
        helper.assertTrue(t != null && t.stays() && t.placedStage == TreeStage.SHED, "the leadwood is not in the tree book as it stands");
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
        for (Block b : List.of(LeadwoodBlocks.LIMB.get(), LeadwoodBlocks.DEAD_WOOD.get(), LeadwoodBlocks.DEAD_STUMP.get(), LeadwoodBlocks.BARK_CURLS.get())) {
            helper.assertTrue(!b.defaultBlockState().is(eaten) && !b.defaultBlockState().is(net.minecraft.tags.BlockTags.LOGS), b + " is termite wood");
            helper.assertTrue(!b.defaultBlockState().isFlammable(level, t.foot, net.minecraft.core.Direction.UP), b + " burns");
        }
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * A chop high in a sentinel brings down only what hung on it, the tree standing on; its foot cut away, it creaks, is
     * drawn swinging over, and lies whole beside its stump, as its shape says, where it stays till it is taken: then its
     * record ends.
     */
    @GameTest(template = "arena", timeoutTicks = 600)
    public static void aLeadwoodCutThroughFallsAndABoughComesDownAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DeadGroves.Planned sentinel = stand(helper, LeadwoodShape.Form.SENTINEL, 9);
        BlockPos foot = sentinel.foot();
        Forest forest = Forest.get(level);
        Forest.Tree t = forest.at(foot);
        TreePlacer.Placed standing = LeadwoodPlacer.placed(t.seed, TreeStage.SHED);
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
                BlockPos pos = foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
                level.destroyBlock(pos, false);
                forest.brokenAt(pos);
            }
        }
        int over = above;
        java.util.Set<BlockPos> cut = new java.util.HashSet<>();
        helper.runAfterDelay(45, () -> {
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
                    level.destroyBlock(pos, false);
                    forest.brokenAt(pos);
                }
            }
        });
        helper.runAfterDelay(45 + 45 + TreeFall.CREAK + 5, () -> {
            helper.assertTrue(t.fell || forest.falling(t), "cut through at the foot, it stands on");
            int drawn = level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(foot).inflate(30), d -> d.getTags().contains(TreeFall.TAG)).size();
            SavannaMod.LOGGER.info("[trees] a leadwood falling: {} displays", drawn);
            helper.assertTrue(t.placedStage == TreeStage.FALLEN || drawn > 20, "only " + drawn + " displays draw its fall");
            helper.assertTrue(drawn <= 2500, drawn + " displays draw one tree");
        });
        helper.runAfterDelay(45 + 45 + TreeFall.CREAK + TreeFall.DROP + 40, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "it did not land: " + t.placedStage.id);
            TreePlacer.Placed log = TreePlacer.rest(LeadwoodPlacer.placed(t.seed, TreeStage.FALLEN), foot, TreePlacer.ground(level, foot));
            int wrong = wrong(level, log, foot, cut), there = wood(level, foot); // (what was chopped out of the stump stays out)
            helper.assertTrue(wrong == 0 && there <= log.size() && there >= log.size() - cut.size(),
                    "it lies with " + wrong + " blocks wrong, " + there + " blocks of wood there, its shape " + log.size());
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
     * Ten groves planned on level ground as new land plans them, two of them side by side along one river: 7 to 10 trees
     * wanted, every one a leadwood (the user, 2026-12-13: no thorns on the flats), along both banks with the bed left
     * open, no tree's wood in another's, its neighbour grove's neither. No leadwood reaches farther than the groves reckon with.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aGroveStandsWithRoomForEachTree(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        BlockPos middle = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        DeadGroves.Land flat = new DeadGroves.Land() {
            @Override
            public int free(int x, int z) {
                return middle.getY();
            }

            @Override
            public double into(int x, int z) {
                return 64;
            }

            @Override
            public boolean open(net.minecraft.world.level.levelgen.structure.BoundingBox box) {
                return true;
            }

            @Override
            public TreePlacer.Ground ground() {
                return (x, z) -> middle.getY();
            }
        };
        int trees = 0, lying = 0, wanted = 0, crowded = 0;
        for (long seed = 0; seed < 400; seed++) {
            TreePlacer.Placed shape = LeadwoodPlacer.placed(seed * 7919 + 13, TreeStage.SHED);
            helper.assertTrue(Math.max(Math.max(-shape.minX(), shape.maxX()), Math.max(-shape.minZ(), shape.maxZ())) <= DeadGroves.MOST_REACH, "leadwood " + seed + " reaches too far");
        }
        DeadGroves.OldRiver river = DeadGroves.OldRiver.of((x, z) -> 0.8 * (z - middle.getZ()) - 0.6 * (x - middle.getX()));
        for (int g = 0; g < 10; g++) {
            RandomSource random = RandomSource.create(1000 + g);
            int count = DeadGroves.FEWEST + random.nextInt(DeadGroves.MOST - DeadGroves.FEWEST + 1), next = 30 + 3 * g; // (blocks along the river to the next grove's middle)
            DeadGroves.Place here = new DeadGroves.Place(new net.minecraft.world.level.ChunkPos(middle), middle.getX(), middle.getZ(), count, true, random);
            DeadGroves.Place beside = new DeadGroves.Place(new net.minecraft.world.level.ChunkPos(here.from().x + 1, here.from().z), (int) (middle.getX() + 0.8 * next),
                    (int) (middle.getZ() + 0.6 * next), DeadGroves.MOST, true, RandomSource.create(2000 + g));
            List<DeadGroves.Planned> grove = new java.util.ArrayList<>(DeadGroves.plan(here, river, flat, List.of(beside)));
            wanted += count;
            trees += grove.size();
            helper.assertTrue(grove.size() >= 3, "a grove of " + count + " came to " + grove.size() + " on level ground, the next one " + next + " blocks off");
            for (DeadGroves.Planned p : grove) {
                crowded += Math.abs(river.at(p.foot().getX(), p.foot().getZ()).offset()) < DeadGroves.BANK_FROM - 1 ? 1 : 0;
            }
            grove.addAll(DeadGroves.plan(beside, river, flat, List.of(here)));
            java.util.Map<Long, Integer> whose = new java.util.HashMap<>();
            for (int k = 0; k < grove.size(); k++) {
                DeadGroves.Planned p = grove.get(k);
                GiantTreeStructure.Pick pick = p.pick();
                helper.assertTrue(pick.kind().equals(LeadwoodPlacer.KIND), "a " + pick.kind() + " in a grove of the flats");
                lying += pick.stage() == TreeStage.FALLEN ? 1 : 0;
                TreePlacer.Placed shape = pick.age() < 1 ? LeadwoodPlacer.trunk(pick.seed()) : TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
                for (int i = 0; i < shape.size(); i++) {
                    if (shape.ys()[i] < 0) {
                        continue; // (its roots' blocks in the soil)
                    }
                    Integer other = whose.put(p.foot().offset(shape.xs()[i], shape.ys()[i], shape.zs()[i]).asLong(), k);
                    helper.assertTrue(other == null || other == k, "grove " + g + ": the wood of tree " + k + " (" + pick + ") and " + other + " meet");
                }
            }
        }
        SavannaMod.LOGGER.info("[trees] ten groves on level ground, another beside each: {} trees of {} wanted, {} down of both, {} in the old bed", trees, wanted, lying, crowded);
        helper.assertTrue(trees >= wanted * 0.6 && lying >= 6 && crowded == 0, trees + " trees of " + wanted + ", " + lying + " down, " + crowded + " in the old bed");
        helper.succeed();
    }
}
