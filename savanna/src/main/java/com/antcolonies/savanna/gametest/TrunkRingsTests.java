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
import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.acacia.AcaciaPlacer;
import com.antcolonies.savanna.tree.acacia.LyingWood;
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
        return grownTree(helper, "umbrella_thorn_v2", 'A');
    }

    private static Forest.Tree grownTree(GameTestHelper helper, String kind, char form) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        long seed = AcaciaPlacer.gameSeed(TreePlacer.kind(kind), form, 1);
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
                double[] m = { n.getX() + (double) r.ax(), n.getZ() + (double) r.az() };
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

    // ---------------------------------------------------------------- step 3: lying wood

    /**
     * A grown camel thorn dies and falls out of sight (step 3): its log lies with its broken ends as its shape lays them
     * (the log's foot and the stubs' tips cut and weathered, with lying rings, the same as the shape's), its stump's top
     * cut with the standing trunk's rings, and no other block of the log cut (none took a standing trunk's cut or rings).
     * A player's chop into the log's middle leaves fresh cuts on the blocks along the log either side, their rings on the
     * log's own line (as its foot remembers it), the chopped block in their wood.
     */
    @GameTest(template = "arena", timeoutTicks = 300)
    public static void aFallenAcaciaLiesWithItsBrokenEnds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String kind = "camel_thorn_v2";
        Forest.Tree t = grownTree(helper, kind, 'B');
        Forest forest = Forest.get(level);
        BlockPos high = inner(level, t, 3);                        // a chop in the standing trunk, to fall with it
        if (high != null) {
            level.destroyBlock(high, false);
        }
        helper.assertTrue(forest.killNow(level, t) && t.dead(), "the tree was not killed");
        double lies = t.died + TreeLife.stageFrom(TreePlacer.kind(kind), t.seed, TreeStage.FALLEN) + TreeLife.RAIN_WAIT + 0.5;
        forest.update(level, t, (long) Math.floor(lies), lies);
        helper.assertTrue(t.placedStage == TreeStage.FALLEN, "it does not lie: " + t.placedStage.id);
        TreePlacer.Placed lying = TreePlacer.rest(TreePlacer.placed(kind, t.seed, t.placedAge, TreeStage.FALLEN), t.foot,
                TreePlacer.ground(level, t.foot));
        int ends = 0, tops = 0, plain = 0;
        BlockPos end = null;
        AcaciaTrunkBlockEntity.Rings endRings = null;
        List<BlockPos> log = new ArrayList<>();
        for (int i = 0; i < lying.size(); i++) {
            AcaciaTrunkBlockEntity.Laid laid = lying.laidAt(i);
            if (laid == null) {
                continue;
            }
            BlockPos pos = t.foot.offset(lying.xs()[i], lying.ys()[i], lying.zs()[i]);
            BlockState s = level.getBlockState(pos);
            helper.assertTrue(s.getBlock() instanceof AcaciaDeadTrunkBlock, "no dead trunk where its shape lays wood: " + s);
            AcaciaTrunkBlockEntity be = level.getBlockEntity(pos) instanceof AcaciaTrunkBlockEntity e ? e : null;
            if (laid.faces() == 0) {
                helper.assertTrue(!AcaciaTrunkBlock.isCut(s) && be == null, "a block of the log with no broken end is cut: " + s);
                plain++;
                log.add(pos);
                continue;
            }
            helper.assertTrue(AcaciaTrunkBlock.isCut(s) && be != null && be.rings() != null, "a broken end is not cut: " + s);
            helper.assertTrue((be.faces() & laid.faces()) == laid.faces() && (be.weathered() & laid.faces()) == laid.faces(),
                    "a broken end's sides are not cut and weathered");
            if (laid.lying()) {
                helper.assertTrue(be.rings().lying() && be.rings().equals(laid.rings()), "a broken end of the log has other rings than its shape's");
                ends++;
                // the log's own foot: of the lying pieces the log runs longest
                if (endRings == null || be.rings().a1() - be.rings().a0() > endRings.a1() - endRings.a0() + 1e-3) {
                    end = pos;
                    endRings = be.rings();
                }
            } else {
                helper.assertTrue(!be.rings().lying() && be.isCut(Direction.UP), "the stump's top has no standing rings or is not cut on top");
                tops++;
            }
        }
        helper.assertTrue(ends >= 3 && tops >= 1 && plain >= 10, "its log lies with " + ends + " broken end blocks, " + tops
                + " stump top blocks and " + plain + " plain log blocks");
        // a player's chop into the log's middle: its plain block nearest the middle of its line with log either side
        LyingWood.Line line = LyingWood.Line.of(endRings, end.getX(), end.getY(), end.getZ());
        BlockPos chop = null;
        double mid = Double.MAX_VALUE, flat = Math.hypot(line.ux(), line.uz()), half = (line.a0() + line.a1()) / 2;
        Direction along = Math.abs(line.ux()) > Math.abs(line.uz()) ? Direction.EAST : Direction.SOUTH;
        for (BlockPos p : log) {
            boolean both = level.getBlockState(p.relative(along)).getBlock() instanceof AcaciaDeadTrunkBlock
                    && level.getBlockState(p.relative(along.getOpposite())).getBlock() instanceof AcaciaDeadTrunkBlock;
            double across = ((p.getX() + 0.5 - line.ax()) * line.ux() + (p.getZ() + 0.5 - line.az()) * line.uz()) / flat;
            double d = Math.abs(across - half) + line.reach(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
            if (both && d < mid) {
                mid = d;
                chop = p;
            }
        }
        helper.assertTrue(chop != null, "no block of the log with log either side");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(player.gameMode.destroyBlock(chop), "the player could not chop the log");
        int cut = 0;
        for (Direction d : Direction.values()) {
            BlockPos n = chop.relative(d);
            if (!(level.getBlockState(n).getBlock() instanceof AcaciaDeadTrunkBlock)) {
                continue;
            }
            AcaciaTrunkBlockEntity be = level.getBlockEntity(n) instanceof AcaciaTrunkBlockEntity e ? e : null;
            helper.assertTrue(be != null && be.isCut(d.getOpposite()) && (be.weathered() >> d.getOpposite().get3DDataValue() & 1) == 0,
                    "the chop did not leave a fresh cut " + d.getName() + " of it");
            helper.assertTrue(be.rings().lying(), "the log's block " + d.getName() + " of the chop has standing rings");
            LyingWood.Line got = LyingWood.Line.of(be.rings(), n.getX(), n.getY(), n.getZ());
            helper.assertTrue(got.same(line), "the log's block " + d.getName() + " of the chop has rings off the log's line: " + got + " against " + line);
            helper.assertTrue(be.rings().in(chop.getX() - n.getX(), chop.getY() - n.getY(), chop.getZ() - n.getZ()),
                    "the block " + d.getName() + " of the chop forgot the chopped wood");
            cut++;
        }
        helper.assertTrue(cut >= 2, "the chop into the log cut " + cut + " blocks");
        SavannaMod.LOGGER.info("[trees] trunk rings: a fallen camel thorn lies with {} broken end blocks, {} stump top blocks; a chop into its log cut {}",
                ends, tops, cut);
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /**
     * Dead wood no tree owns (a log laid before the trunk rings, a hand-built post): a log of dead camel thorn trunk 8 long
     * and 2 by 2 across, chopped by a player, gives its blocks rings lying along it (the way its wood runs), the blocks
     * either side of the chop on one line; a post of it 5 high, chopped, gives standing rings. A living trunk block
     * touching the log's end is not cut when that end is broken (only wood of one block cuts its own).
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void deadWoodNobodyOwnsTakesItsWayFromItsWood(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NewAcaciaTests.grassland(helper);
        BlockState dead = AcaciaBlocks.CAMEL_THORN.deadTrunk().get().defaultBlockState();
        BlockPos o = helper.absolutePos(new BlockPos(MIDDLE - 4, SURFACE, MIDDLE));
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 2; y++) {
                for (int z = 0; z < 2; z++) {
                    level.setBlock(o.offset(x, y, z), dead, 2);
                }
            }
        }
        BlockPos living = o.offset(8, 0, 0);
        level.setBlock(living, AcaciaBlocks.CAMEL_THORN.trunk().get().defaultBlockState(), 2);
        BlockPos post = o.offset(0, 0, 6);
        for (int y = 0; y < 5; y++) {
            level.setBlock(post.above(y), dead, 2);
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos chop = o.offset(4, 1, 0);
        helper.assertTrue(player.gameMode.destroyBlock(chop), "the player could not chop the log");
        LyingWood.Line first = null;
        for (Direction d : new Direction[] { Direction.EAST, Direction.WEST, Direction.DOWN, Direction.SOUTH }) {
            BlockPos n = chop.relative(d);
            AcaciaTrunkBlockEntity be = level.getBlockEntity(n) instanceof AcaciaTrunkBlockEntity e ? e : null;
            helper.assertTrue(be != null && be.isCut(d.getOpposite()) && be.rings() != null, "the log is not cut " + d.getName() + " of the chop");
            helper.assertTrue(be.rings().lying() && Math.abs(be.rings().ux()) > 0.95, "the log's rings " + d.getName() + " of the chop do not lie "
                    + "along it: " + be.rings().ux() + ", " + be.rings().uy() + ", " + be.rings().uz());
            LyingWood.Line l = LyingWood.Line.of(be.rings(), n.getX(), n.getY(), n.getZ());
            if (first == null) {
                first = l;
            } else {
                helper.assertTrue(l.same(first), "two blocks round the chop put the log's middle line at different places");
            }
        }
        level.destroyBlock(o.offset(7, 0, 0), false);                // the log's end beside the living trunk
        helper.assertTrue(!AcaciaTrunkBlock.isCut(level.getBlockState(living)), "a living trunk was cut by dead wood going beside it");
        helper.assertTrue(player.gameMode.destroyBlock(post.above(2)), "the player could not chop the post");
        AcaciaTrunkBlockEntity top = level.getBlockEntity(post.above(3)) instanceof AcaciaTrunkBlockEntity e ? e : null;
        helper.assertTrue(top != null && top.rings() != null && !top.rings().lying(), "the post's chop does not have standing rings");
        for (int x = -1; x < 10; x++) {
            for (int y = 0; y < 6; y++) {
                for (int z = -1; z < 8; z++) {
                    level.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        helper.succeed();
    }
}
