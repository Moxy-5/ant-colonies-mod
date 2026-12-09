package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaDeadTrunkBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlockEntity;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeKind;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.acacia.AcaciaPlacer;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The trunk rings in the world (step 1 of {@code docs/plans/trunk-rings.md}): a new acacia's trunk remembers each side
 * whose wood went, with its tree's rings; a player's chop stays fresh, a break nobody made weathers; the cut stays as the
 * tree grows and dies, and a chop is never grown over, while a gap the trunk never grew into is. (The stump's top after
 * a fall: {@code NewAcaciaTests.aNewAcaciaFallsInSight}.)
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TrunkRingsTests {
    private static final int MIDDLE = 32;

    /** A grown umbrella thorn of the new acacias in the tree book, in the middle of open grassland. */
    private static Forest.Tree grownTree(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        String kind = "umbrella_thorn_v2";
        long seed = AcaciaPlacer.gameSeed(TreePlacer.kind(kind), 'A', 1);
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        Forest.Tree t = forest.add(new Forest.Tree(kind, foot, seed, 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        helper.assertTrue(t.placedAge == 1.0, "the grown tree was not placed: " + t.placedAge);
        return t;
    }

    /**
     * A trunk block of the tree with trunk on its four sides (inside the trunk), the first {@code y} up or higher, or null
     * (a grown umbrella thorn's trunk is 1 to 2 blocks thick: only its foot has one, 1 and 2 up).
     */
    private static BlockPos inner(ServerLevel level, Forest.Tree t, int fromY) {
        TreePlacer.Placed shape = t.placedShape();
        for (int y = fromY; y < fromY + 6; y++) {
            BlockPos found = innerAt(level, t, shape, y);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static BlockPos innerAt(ServerLevel level, Forest.Tree t, TreePlacer.Placed shape, int y) {
        for (int i = 0; i < shape.size(); i++) {
            if (shape.ys()[i] != y || !(shape.states()[i].getBlock() instanceof AcaciaTrunkBlock)) {
                continue;
            }
            BlockPos pos = t.foot.offset(shape.xs()[i], y, shape.zs()[i]);
            boolean inside = true;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                inside &= level.getBlockState(pos.relative(d)).getBlock() instanceof AcaciaTrunkBlock;
            }
            if (inside) {
                return pos;
            }
        }
        return null;
    }

    /** The trunk blocks beside {@code gone} and their rings, each checked cut on the side that faced it. */
    private static Map<BlockPos, AcaciaTrunkBlockEntity.Rings> cutAround(GameTestHelper helper, BlockPos gone, boolean weathered) {
        ServerLevel level = helper.getLevel();
        Map<BlockPos, AcaciaTrunkBlockEntity.Rings> out = new LinkedHashMap<>();
        for (Direction d : Direction.values()) {
            BlockPos n = gone.relative(d);
            BlockState s = level.getBlockState(n);
            if (!(s.getBlock() instanceof AcaciaTrunkBlock)) {
                continue;
            }
            helper.assertTrue(AcaciaTrunkBlock.isCut(s), "the trunk block " + d.getName() + " of the gone one is not cut: " + s);
            AcaciaTrunkBlockEntity be = level.getBlockEntity(n) instanceof AcaciaTrunkBlockEntity e ? e : null;
            helper.assertTrue(be != null && be.isCut(d.getOpposite()), "the trunk block " + d.getName() + " of the gone one is not cut on its "
                    + d.getOpposite().getName() + " side");
            boolean w = (be.weathered() >> d.getOpposite().get3DDataValue() & 1) != 0;
            helper.assertTrue(w == weathered, "the cut " + d.getName() + " of the gone one is " + (w ? "weathered" : "fresh") + ", not "
                    + (weathered ? "weathered" : "fresh"));
            helper.assertTrue(be.rings() != null, "the cut block " + d.getName() + " has no rings");
            out.put(n.immutable(), be.rings());
        }
        return out;
    }

    /**
     * A grown umbrella thorn's trunk, a block broken out of its middle 2 up (by nobody: a blast's way): every trunk block beside it is
     * cut on the side that faced it, weathered, with its tree's rings (several rings, a grown tree's heartwood), the
     * trunk's middle line passing inside its slice and the same line for its neighbours level with it, the gone block
     * kept in the slice. A player's chop beside it leaves fresh cuts, and the blocks it cuts have the first gone block
     * in their slice (the cut blocks remember the slice as it grew).
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aCutTrunkRemembersItsCutSidesAndRings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest.Tree t = grownTree(helper);
        BlockPos gone = inner(level, t, 2);
        helper.assertTrue(gone != null, "no trunk block inside the trunk 2 up or higher");
        level.destroyBlock(gone, false);
        Map<BlockPos, AcaciaTrunkBlockEntity.Rings> cut = cutAround(helper, gone, true);
        helper.assertTrue(cut.size() >= 4, "only " + cut.size() + " trunk blocks were cut round the gone one");
        double[] middle = null;
        for (var e : cut.entrySet()) {
            BlockPos n = e.getKey();
            AcaciaTrunkBlockEntity.Rings r = e.getValue();
            helper.assertTrue(r.count() >= 3 && r.heart() > 0.4, "a grown tree's cut has " + r.count() + " rings and heartwood " + r.heart());
            helper.assertTrue(r.in((int) Math.floor(r.ax()), (int) Math.floor(r.az())), "the middle line passes outside the slice at "
                    + n.toShortString() + ": " + r.ax() + ", " + r.az());
            if (n.getY() == gone.getY()) {
                helper.assertTrue(r.in(gone.getX() - n.getX(), gone.getZ() - n.getZ()), "the slice at " + n.toShortString() + " forgot the gone block");
                double[] m = { n.getX() + r.ax(), n.getZ() + r.az() };
                if (middle != null) {
                    helper.assertTrue(Math.abs(m[0] - middle[0]) < 1e-3 && Math.abs(m[1] - middle[1]) < 1e-3, "two cut blocks level with each other "
                            + "put the trunk's middle at different places");
                }
                middle = m;
            }
        }
        // a player's chop beside it: fresh cuts, the first gone block still in the slice of the blocks it cuts
        BlockPos chop = null;                             // a block beside the gap with more trunk beside it
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (Direction e : Direction.Plane.HORIZONTAL) {
                if (chop == null && e != d.getOpposite()
                        && level.getBlockState(gone.relative(d).relative(e)).getBlock() instanceof AcaciaTrunkBlock) {
                    chop = gone.relative(d);
                }
            }
        }
        helper.assertTrue(chop != null, "no trunk block beside the gap with more trunk beside it");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(player.gameMode.destroyBlock(chop), "the player could not chop the trunk");
        int fresh = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = chop.relative(d);
            if (n.equals(gone) || !(level.getBlockState(n).getBlock() instanceof AcaciaTrunkBlock)) {
                continue;
            }
            AcaciaTrunkBlockEntity be = level.getBlockEntity(n) instanceof AcaciaTrunkBlockEntity e ? e : null;
            helper.assertTrue(be != null && be.isCut(d.getOpposite()) && (be.weathered() >> d.getOpposite().get3DDataValue() & 1) == 0,
                    "the player's chop did not leave a fresh cut " + d.getName() + " of it");
            helper.assertTrue(be.rings() != null && be.rings().in(gone.getX() - n.getX(), gone.getZ() - n.getZ()),
                    "the slice " + d.getName() + " of the chop forgot the block gone before");
            fresh++;
        }
        helper.assertTrue(fresh > 0, "the chop beside the gap cut nothing");
        SavannaMod.LOGGER.info("[trees] trunk rings: {} blocks cut round a gap, the chop beside it cut {} fresh", cut.size(), fresh);
        Forest.get(level).forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * An umbrella thorn grows from 0.66 to 0.75 (the rib bark comes at 0.7: 4 of its trunk blocks change, 1 to 7 up), a chop in one of those
     * blocks and a gap where a stone stood as it grew (taken away since): the chop stays open, its cut neighbours keep
     * their cut and rings through the change, and the gap the trunk never grew into is grown.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void growthKeepsCutsAndLeavesChopsOpen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        String name = "umbrella_thorn_v2";
        TreeKind kind = TreePlacer.kind(name);
        long seed = AcaciaPlacer.gameSeed(kind, 'A', 1);
        TreePlacer.Placed young = TreePlacer.placed(name, seed, 0.66, TreeStage.LIVING), older = TreePlacer.placed(name, seed, 0.75, TreeStage.LIVING);
        Map<Long, BlockState> before = new java.util.HashMap<>();
        for (int i = 0; i < young.size(); i++) {
            before.put(BlockPos.asLong(young.xs()[i], young.ys()[i], young.zs()[i]), young.states()[i]);
        }
        List<BlockPos> changing = new ArrayList<>();
        for (int i = 0; i < older.size(); i++) {
            BlockState was = before.get(BlockPos.asLong(older.xs()[i], older.ys()[i], older.zs()[i]));
            if (older.ys()[i] >= 1 && older.ys()[i] <= 7 && was != null && was.getBlock() instanceof AcaciaTrunkBlock
                    && older.states()[i].getBlock() instanceof AcaciaTrunkBlock && !was.equals(older.states()[i])) {
                changing.add(new BlockPos(older.xs()[i], older.ys()[i], older.zs()[i]));
            }
        }
        helper.assertTrue(changing.size() >= 2, "only " + changing.size() + " trunk blocks change from 0.66 to 0.75");
        BlockPos a = changing.get(0), b = a;
        for (BlockPos c : changing) {
            if (c.distManhattan(a) > b.distManhattan(a)) {
                b = c;                                    // the farthest from the chop
            }
        }
        helper.assertTrue(b.distManhattan(a) >= 2, "no two changing trunk blocks that are not side by side");
        BlockPos foot = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        BlockPos chop = foot.offset(a), gap = foot.offset(b);
        level.setBlock(gap, Blocks.STONE.defaultBlockState(), 2);                // in the way as it grows
        TreePlacer.place(level, young, foot, BoundingBox.infinite(), 2);
        helper.assertTrue(level.getBlockState(gap).is(Blocks.STONE), "the tree grew into the stone");
        level.setBlock(gap, Blocks.AIR.defaultBlockState(), 2);                  // taken away: a gap lined with bark
        level.destroyBlock(chop, false);
        Map<BlockPos, AcaciaTrunkBlockEntity.Rings> cut = cutAround(helper, chop, true);
        TreePlacer.grow(level, young, older, foot, 2, new ArrayList<>());
        helper.assertTrue(level.getBlockState(chop).isAir(), "the chop was grown over: " + level.getBlockState(chop));
        helper.assertTrue(level.getBlockState(gap).getBlock() instanceof AcaciaTrunkBlock, "the gap the trunk never grew into was not grown: "
                + level.getBlockState(gap));
        for (var e : cut.entrySet()) {
            BlockState s = level.getBlockState(e.getKey());
            helper.assertTrue(AcaciaTrunkBlock.isCut(s), "a cut block lost its cut as the tree grew: " + s);
            helper.assertTrue(level.getBlockEntity(e.getKey()) instanceof AcaciaTrunkBlockEntity be && e.getValue().equals(be.rings()),
                    "a cut block lost its rings as the tree grew");
        }
        AcaciaPlacer.clear(level, foot, 12, 2, 20, 2);
        helper.succeed();
    }

    /**
     * A grown umbrella thorn with a block broken out 2 up dies: two days on, a standing snag, the blocks round the gap are
     * dead trunk, still cut with the same rings (the block entity goes over), and the gap is not filled with dead wood.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aCutGoesOverToTheDeadTree(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Forest.Tree t = grownTree(helper);
        Forest forest = Forest.get(level);
        BlockPos gone = inner(level, t, 2);
        helper.assertTrue(gone != null, "no trunk block inside the trunk 2 up");
        level.destroyBlock(gone, false);
        Map<BlockPos, AcaciaTrunkBlockEntity.Rings> cut = cutAround(helper, gone, true);
        helper.assertTrue(forest.killNow(level, t) && t.dead(), "the tree was not killed");
        long died = t.died;
        forest.update(level, t, died + 2, died + 2.0);
        helper.assertTrue(t.placedStage == TreeStage.SNAG, "two days dead it is not a snag: " + t.placedStage.id);
        helper.assertTrue(level.getBlockState(gone).isAir(), "the gap was filled as the tree died: " + level.getBlockState(gone));
        for (var e : cut.entrySet()) {
            BlockState s = level.getBlockState(e.getKey());
            helper.assertTrue(s.getBlock() instanceof AcaciaDeadTrunkBlock && AcaciaTrunkBlock.isCut(s), "a cut block of the dead tree is " + s);
            helper.assertTrue(level.getBlockEntity(e.getKey()) instanceof AcaciaTrunkBlockEntity be && e.getValue().equals(be.rings()),
                    "a cut block lost its rings as the tree died");
        }
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }
}
