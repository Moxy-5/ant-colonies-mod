package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveHomes;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.registry.HiveBlocks;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.acacia.LimbCubes;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * New land's wild honey bee hives (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 7; every number my pick,
 * fun first): laid with the big trees, kept for good (the real bees come only from them, stage 3). A big living tree
 * (an umbrella thorn, a camel thorn or a baobab of new land, past its young years, or a grown sycamore fig on the
 * floodplain) rolls a hive (a dice from its foot): one with a tree hole one time in {@link #HOLE_ONE_IN}, one without one
 * time in {@link #ONE_IN} (the tree holes' plan, step 4: most wild hives in holes). Where it goes is worked out from the
 * tree's own blocks ({@link #site}), so every chunk the tree crosses finds the same place, and the chunk holding it puts
 * it in:
 * <ul>
 * <li>a <b>hollow</b> in the tree's first hole ({@code TreeHoles.newLand}: real bees nest in a cavity the tree's rot
 * opened; a baobab's or an acacia's hollow by the tree), its bark taken from the trunk when drawn;</li>
 * <li>else (a tree with no hole) a <b>hanging comb</b> under a limb in the crown: wood whose solid reaches its underside at the middle (stage
 * 1's rule; a new acacia's limb by its cubes), the comb's two cells and one more under it free (a new acacia's hanging
 * thorns and wisps cleared for it), leaves within 6 over the wood (stage 6's free limb), at least {@link #HANG_LOW}
 * blocks up: in the new acacias mostly under the trunk where it leans or forks, its front to an open side; of those, one of the lowest
 * (within 3 blocks of the lowest), where a player sees it from the ground.</li>
 * </ul>
 * One laid hive in {@link #EMPTY_ONE_IN} is an old comb left empty (a home for a swarm, stage 6); the rest are living,
 * their comb by the dice (mostly mature), their bees and honey by {@code HiveLife.startAt} when the hive book takes them
 * in, founded 0 to {@link #SETTLED_MOST} days before (so they do not all swarm on the same day). The book takes them in
 * once their land is ready ({@link HiveBook#laid}); one within {@link HiveHomes#SPACING} blocks of a living hive is
 * taken away again (two hives' chases never overlap, as stage 6's swarms keep them). None in a savanna too
 * small to live in ({@link BigSavanna#livesInLand}): its trees grow, its animals stay out.
 *
 * <p>Balance: big standing trees stand about every 96 blocks (the eagles' count); half the living ones rolling a hive and
 * the spacing taking out the close ones gives about one living hive every 150 to 200 blocks of woodland (measured by
 * {@code WildHiveTests}), half stage 6's swarming limit (about one in every 100 blocks), so a new world's woodland fills
 * in by swarms over many game days. Every big tree stands in the woodland today ({@code TreeLands.woodland}: the whole
 * savanna off the river and floodplain), where a hive finds about 52 flower points within its 48 blocks (stage 2): fed,
 * growing and swarming. A fig's hive by the river finds the river lilies and the lotus; one short of flowers leaves in
 * a few days (stage 6), its comb kept for a swarm.
 */
public final class WildHives {
    /**
     * A big living tree with a hole has a hive in it one time in this many, one with none a hanging comb one time in
     * {@link #ONE_IN} (the tree holes' step 4, my picks after measuring, {@code TreeHoleBalanceTest}: stage 7's 1 in 2 for
     * every tree put 24 in 100 living hives in holes; these 61, with 12 in 100 fewer hives); a grown fig, which has no holes,
     * one time in {@link #FIG_ONE_IN} (stage 7's).
     */
    public static final int HOLE_ONE_IN = 1, ONE_IN = 5, FIG_ONE_IN = 2;
    /** One laid hive in this many is an old empty comb. */
    static final int EMPTY_ONE_IN = 6;
    /** A hanging comb's upper block at least this many blocks over the tree's foot. */
    static final int HANG_LOW = 4;
    /** Free cells in front of a hollow's entrance (out of the trunk, not into a baobab's own hollow): the tree holes' rule's. */
    static final int FRONT = com.antcolonies.savanna.tree.TreeHoles.FRONT;
    /** A living hive was founded up to this many days before the land was made. */
    static final int SETTLED_MOST = 11;
    /** The hanging comb's pick: among those within this many blocks of the lowest. */
    static final int LOWEST_BAND = 3;
    private static final long DICE = 0x3C6EF372FE94F82BL;

    /** What kind of hive. */
    public enum Kind { HANGING, ACACIA_HOLLOW, BAOBAB_HOLLOW }

    /**
     * A tree's hive: its upper block from the tree's foot, kind, facing (a hollow's entrance outward), stage
     * ({@code abandoned} for an old empty comb) and how many days ago it was founded.
     */
    public record Site(BlockPos at, Kind kind, Direction facing, HiveStage stage, int settledDaysAgo) {
        public boolean empty() {
            return stage == HiveStage.ABANDONED;
        }
    }

    /** Sites worked out, kept while the tree's chunks are made (each would work it out the same). */
    private static final Map<String, Object> KEPT = Collections.synchronizedMap(new LinkedHashMap<>(512, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Object> eldest) {
            return size() > 256;
        }
    });
    private static final Object NONE = new Object();

    /** What new land did, counted for the balance and logged when the server stops (the flight run reads it). */
    public enum Count { ROLLED, NO_PLACE, HANGING, HOLLOW, EMPTY, DIFFERED, LIVING_TAKEN_IN, TOO_NEAR }

    private static final java.util.concurrent.atomic.AtomicIntegerArray COUNTS = new java.util.concurrent.atomic.AtomicIntegerArray(Count.values().length);

    public static void count(Count c) {
        COUNTS.incrementAndGet(c.ordinal());
    }

    private WildHives() {
    }

    /** The server has stopped: nothing is kept for the next world. */
    public static void forget() {
        KEPT.clear();
        StringBuilder b = new StringBuilder();
        int any = 0;
        for (Count c : Count.values()) {
            int n = COUNTS.getAndSet(c.ordinal(), 0);
            any += n;
            b.append(' ').append(c.name().toLowerCase(java.util.Locale.ROOT)).append(' ').append(n);
        }
        if (any > 0) {
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[bees] wild hives of new land:{}", b);
        }
    }

    /** Whether the land a tree of new land stands in lets it have a hive: its share of the hives the trees roll ({@code animal/LandShares}). */
    static boolean landLets(net.minecraft.server.level.ServerLevel level, BlockPos foot) {
        float share = com.antcolonies.savanna.animal.LandShares.atTree(com.antcolonies.savanna.registry.SavannaEntities.HONEY_BEE.get(), level, foot);
        return share >= 1 || share > 0 && RandomSource.create(foot.asLong() ^ DICE).nextFloat() < share;
    }

    /** Whether the tree with this foot has a hive (the dice): {@code holed}, a tree with a hole for it. */
    public static boolean rolls(BlockPos foot, boolean holed) {
        return dice(foot).nextInt(oneIn(holed)) == 0;
    }

    /** Whether the grown fig with this foot has a hive (the dice). */
    public static boolean figRolls(BlockPos foot) {
        return dice(foot).nextInt(FIG_ONE_IN) == 0;
    }

    /** One time in how many a tree rolls a hive: in its hole, or (none) under a limb. */
    static int oneIn(boolean holed) {
        return holed ? HOLE_ONE_IN : ONE_IN;
    }

    private static RandomSource dice(BlockPos foot) {
        return new net.minecraft.world.level.levelgen.XoroshiroRandomSource(foot.asLong() ^ DICE);
    }

    /** Whether a giant tree of new land may hold a hive: big and living (an eagle's tree may too). */
    public static boolean mayHold(GiantTreeStructure.Pick pick, TreePlacer.Placed tree) {
        return pick.stage() == TreeStage.LIVING && pick.age() >= TreeLife.YOUNG_END && tree.lying() == null;
    }

    // ---------------------------------------------------------------- laying

    /** A giant tree of new land: its hive, if it rolls one, put in by the chunk ({@code box}) that holds it. */
    static void lay(WorldGenLevel level, GiantTreeStructure.Pick pick, TreePlacer.Placed tree, BlockPos foot, BoundingBox box,
                    List<com.antcolonies.savanna.tree.TreeHoles.Place> holes) {
        if (!mayHold(pick, tree) || !rolls(foot, !holes.isEmpty())) {
            return;
        }
        settle(level, planned(pick, tree, foot, holes), foot, box);
    }

    /**
     * A giant tree of new land's hive (null: it rolls none, or none fits), the same for every chunk: in the tree's first
     * hole ({@code holes}, the tree holes' step 2) when it has one, else as {@link #site}.
     */
    @Nullable
    public static Site planned(GiantTreeStructure.Pick pick, TreePlacer.Placed tree, BlockPos foot, List<com.antcolonies.savanna.tree.TreeHoles.Place> holes) {
        if (!mayHold(pick, tree) || !rolls(foot, !holes.isEmpty())) {
            return null;
        }
        String key = pick.kind() + "|" + pick.seed() + "|" + pick.age() + "|" + foot.asLong();
        return kept(key, () -> site(tree, pick.kind(), pick.age(), foot, holes));
    }

    /** A sycamore fig of the floodplain, grown: a hanging comb under its limbs, if it rolls one. */
    static void layFig(WorldGenLevel level, FloodplainTreeStructure.Tree tree, FloodplainTreePiece.Shape shape, BoundingBox box) {
        if (!tree.kind().equals("fig") || !(tree.age().equals("grown") || tree.age().equals("mature")) || !figRolls(tree.foot())) {
            return;
        }
        String key = "fig|" + tree.seed() + "|" + tree.age() + "|" + tree.foot().asLong();
        Site site = kept(key, () -> {
            Long2ObjectOpenHashMap<BlockState> at = new Long2ObjectOpenHashMap<>(shape.blocks());
            return site(at, new Long2ObjectOpenHashMap<>(), tree.foot());
        });
        settle(level, site, tree.foot(), box);
    }

    /** The site put in by the chunk that holds it (counted once, by that chunk; a tree with no place by its foot's). */
    private static void settle(WorldGenLevel level, @Nullable Site site, BlockPos foot, BoundingBox box) {
        if (site == null) {
            if (box.isInside(foot.getX(), box.minY(), foot.getZ())) {
                count(Count.ROLLED);
                count(Count.NO_PLACE);
            }
            return;
        }
        BlockPos upper = foot.offset(site.at());
        if (!box.isInside(upper) || !box.isInside(upper.below())) {
            return;
        }
        count(Count.ROLLED);
        if (put(level, site, foot, box, true)) {
            count(site.empty() ? Count.EMPTY : site.kind() == Kind.HANGING ? Count.HANGING : Count.HOLLOW);
        } else {
            count(Count.DIFFERED);
        }
    }

    @Nullable
    private static Site kept(String key, java.util.function.Supplier<Site> work) {
        Object got = KEPT.get(key);
        if (got == null) {
            Site s = work.get();
            got = s == null ? NONE : s;
            KEPT.put(key, got);
        }
        return got == NONE ? null : (Site) got;
    }

    /** The hive of a giant tree's shape with no hole (null: none fits): a hanging comb. */
    @Nullable
    public static Site site(TreePlacer.Placed tree, String kind, double age, BlockPos foot) {
        return site(tree, kind, age, foot, List.of());
    }

    /**
     * {@link #site(TreePlacer.Placed, String, double, BlockPos)} in a tree with these holes (the tree holes' steps 2 and 4):
     * a hollow goes into the first of them (a baobab's or an acacia's by the tree), a tree with none gets a hanging comb.
     * Real bees nest in a cavity the tree's rot opened, so the tree's holes are the one place a hollow can be.
     */
    @Nullable
    public static Site site(TreePlacer.Placed tree, String kind, double age, BlockPos foot, List<com.antcolonies.savanna.tree.TreeHoles.Place> holes) {
        Long2ObjectOpenHashMap<BlockState> at = new Long2ObjectOpenHashMap<>(tree.size());
        Long2ObjectOpenHashMap<LimbCubes> cubes = new Long2ObjectOpenHashMap<>();
        for (int i = 0; i < tree.size(); i++) {
            long k = BlockPos.asLong(tree.xs()[i], tree.ys()[i], tree.zs()[i]);
            at.put(k, tree.states()[i]);
            if (tree.cubesAt(i) != null) {
                cubes.put(k, tree.cubesAt(i));
            }
        }
        Kind hollow = holes.isEmpty() ? null : TreePlacer.kind(kind).isBaobab() ? Kind.BAOBAB_HOLLOW : Kind.ACACIA_HOLLOW;
        return site(at, cubes, hollow, holes.isEmpty() ? List.of() : holes.subList(0, 1), foot);
    }

    /** A hanging comb in a tree's blocks round its foot (a fig's; null: none fits). */
    @Nullable
    static Site site(Long2ObjectMap<BlockState> at, Long2ObjectMap<LimbCubes> cubes, BlockPos foot) {
        return site(at, cubes, null, List.of(), foot);
    }

    /**
     * The hive in a tree's blocks round its foot at (0, 0, 0) ({@code cubes}: a new acacia's limbs' wood): a hollow of
     * the kind given in one of {@code places} if there are any, else a hanging comb, else null; its stage, facing and age
     * by the dice from its foot.
     */
    @Nullable
    static Site site(Long2ObjectMap<BlockState> at, Long2ObjectMap<LimbCubes> cubes, @Nullable Kind hollow,
                     List<com.antcolonies.savanna.tree.TreeHoles.Place> places, BlockPos foot) {
        RandomSource dice = dice(foot);
        dice.nextInt(oneIn(hollow != null && !places.isEmpty()));   // (the roll itself)
        boolean empty = dice.nextInt(EMPTY_ONE_IN) == 0;
        int settled = dice.nextInt(SETTLED_MOST + 1);
        if (hollow != null && !places.isEmpty()) {
            com.antcolonies.savanna.tree.TreeHoles.Place pick = places.get(dice.nextInt(places.size()));
            int roll = dice.nextInt(4);
            HiveStage stage = empty ? HiveStage.ABANDONED : roll == 0 ? HiveStage.STAGE_3 : roll == 1 ? HiveStage.STAGE_5 : HiveStage.STAGE_6;
            return new Site(pick.upper(), hollow, pick.facing(), stage, settled);
        }
        List<BlockPos> hangs = hangings(at, cubes);
        if (hangs.isEmpty()) {
            return null;
        }
        int lowest = hangs.get(0).getY();
        List<BlockPos> low = new ArrayList<>();
        for (BlockPos p : hangs) {
            if (p.getY() <= lowest + LOWEST_BAND) {
                low.add(p);
            }
        }
        BlockPos pick = low.get(dice.nextInt(low.size()));
        Direction facing = openFacing(at, pick, dice);
        int roll = dice.nextInt(7);    // 3: 1, 4: 1, 5: 2, 6: 3 in 7
        HiveStage stage = empty ? HiveStage.ABANDONED : roll == 0 ? HiveStage.STAGE_3 : roll == 1 ? HiveStage.STAGE_4
                : roll <= 3 ? HiveStage.STAGE_5 : HiveStage.STAGE_6;
        return new Site(pick, Kind.HANGING, facing, stage, settled);
    }

    /**
     * The way a comb at {@code upper} faces (its front, where its wall of bees hangs): one of the sides open beside both its
     * blocks, by the dice (any side when none is: it hangs tucked in all round).
     */
    static Direction openFacing(Long2ObjectMap<BlockState> at, BlockPos upper, RandomSource dice) {
        List<Direction> open = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (passable(at.get(BlockPos.asLong(upper.getX() + d.getStepX(), upper.getY(), upper.getZ() + d.getStepZ())))
                    && passable(at.get(BlockPos.asLong(upper.getX() + d.getStepX(), upper.getY() - 1, upper.getZ() + d.getStepZ())))) {
                open.add(d);
            }
        }
        int roll = dice.nextInt(4);
        return open.isEmpty() ? Direction.from2DDataValue(roll) : open.get(roll % open.size());
    }

    /**
     * Every place a comb hangs under the tree's wood, lowest first (then by x and z, so every chunk sorts them alike): the
     * comb's two cells and one more under them clear of the tree (what nothing bumps into, a new acacia's hanging thorns
     * and wisps or a fig's fruit, is cleared for it), leaves within {@link HiveHomes#LEAVES_OVER} over the wood. Wood beside the comb is
     * fine: in the new acacias most places are under the trunk where it leans or forks, the comb tucked against it (their
     * limbs' wood mostly runs through the top of its cell, too high for a comb's collar to meet).
     */
    static List<BlockPos> hangings(Long2ObjectMap<BlockState> at, Long2ObjectMap<LimbCubes> cubes) {
        List<BlockPos> out = new ArrayList<>();
        for (Long2ObjectMap.Entry<BlockState> e : at.long2ObjectEntrySet()) {
            long k = e.getLongKey();
            int x = BlockPos.getX(k), y = BlockPos.getY(k) - 1, z = BlockPos.getZ(k);
            if (y < HANG_LOW || !holdsComb(e.getValue(), cubes.get(k))) {
                continue;
            }
            boolean clear = true;
            for (int d = 0; d < HiveHomes.AIR_UNDER && clear; d++) {
                clear = passable(at.get(BlockPos.asLong(x, y - d, z)));
            }
            if (clear && leavesOver(at, x, y + 1, z)) {
                out.add(new BlockPos(x, y, z));
            }
        }
        out.sort((a, b) -> a.getY() != b.getY() ? Integer.compare(a.getY(), b.getY())
                : a.getX() != b.getX() ? Integer.compare(a.getX(), b.getX()) : Integer.compare(a.getZ(), b.getZ()));
        return out;
    }

    /** Nothing of the tree, or a part of it nothing bumps into (a new acacia's hanging thorns and wisps, a fig's fruit). */
    static boolean passable(@Nullable BlockState s) {
        return s == null || !(s.getBlock() instanceof HiveBlock) && s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }

    /** {@link #passable} in the world: free (air, a plant that gives way) or something nothing bumps into, no water. */
    private static boolean passable(WorldGenLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return HiveHomes.free(level, p) || s.getFluidState().isEmpty() && passable(s) && !s.isAir() && s.getCollisionShape(level, p).isEmpty();
    }

    /** Whether a block of the tree holds a comb (stage 1's rule, read from its shape: a new acacia's limb by its cubes). */
    static boolean holdsComb(BlockState s, @Nullable LimbCubes limb) {
        if (s.getBlock() instanceof AcaciaLimbBlock) {
            if (limb == null) {
                return false;
            }
            for (int lx = 1; lx <= 2; lx++) {
                for (int lz = 1; lz <= 2; lz++) {
                    if ((limb.all() & (1L << LimbCubes.bit(lx, 0, lz))) != 0) {
                        return true;
                    }
                }
            }
            return false;
        }
        if (!EagleNests.wood(s) || s.is(BlockTags.LEAVES)) {
            return false;
        }
        for (AABB box : s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs()) {
            if (box.minY < 1.0 / 16 && box.minX <= 0.5 && box.maxX >= 0.5 && box.minZ <= 0.5 && box.maxZ >= 0.5) {
                return true;
            }
        }
        return false;
    }

    private static boolean leavesOver(Long2ObjectMap<BlockState> at, int x, int y, int z) {
        for (int dy = 1; dy <= HiveHomes.LEAVES_OVER; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (leafy(at.get(BlockPos.asLong(x + dx, y + dy, z + dz)))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean leafy(@Nullable BlockState s) {
        return s != null && (s.getBlock() instanceof com.antcolonies.savanna.block.TreeLeavesBlock
                || s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLeavesBlock || s.is(BlockTags.LEAVES) || s.is(TreeBlocks.TREE_LEAVES)
                || s.getBlock() instanceof AcaciaLimbBlock && s.getValue(AcaciaLimbBlock.LEAF) != AcaciaLimbBlock.Leaf.NONE);
    }

    /**
     * Puts the hive whose upper block is at {@code foot + site.at} if the chunk being made ({@code box}) holds it and the
     * world there is as the tree's shape said (its wood holds it, its cells free; a hollow's trunk still there, its front
     * open), then hands it to the hive book ({@code book}: false for the tests that take it in themselves). True if put.
     */
    public static boolean put(WorldGenLevel level, Site site, BlockPos foot, BoundingBox box, boolean book) {
        BlockPos upper = foot.offset(site.at());
        if (!box.isInside(upper) || !box.isInside(upper.below())) {
            return false;
        }
        HiveBlock block = switch (site.kind()) {
            case HANGING -> HiveBlocks.HANGING_HIVE.get();
            case ACACIA_HOLLOW -> HiveBlocks.ACACIA_CAVITY_HIVE.get();
            case BAOBAB_HOLLOW -> HiveBlocks.BAOBAB_CAVITY_HIVE.get();
        };
        if (site.kind() == Kind.HANGING) {
            if (!block.standsAt(level, upper)) {
                return false;
            }
            for (int d = 0; d < HiveHomes.AIR_UNDER; d++) {
                if (!passable(level, upper.below(d))) {
                    return false;
                }
            }
            for (int d = 0; d < HiveHomes.AIR_UNDER; d++) {
                if (!level.getBlockState(upper.below(d)).isAir()) {
                    level.setBlock(upper.below(d), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        } else {
            for (int d = 0; d <= 1; d++) {
                BlockPos p = upper.below(d);
                BlockState s = level.getBlockState(p);
                // (or the tree's hole itself, its upper half at the hive's upper block, facing the same way)
                boolean hole = com.antcolonies.savanna.block.hole.TreeHoleBlock.is(s) && com.antcolonies.savanna.block.hole.TreeHoleBlock.upper(s) == (d == 0)
                        && s.getValue(com.antcolonies.savanna.block.hole.TreeHoleBlock.FACING) == site.facing();
                if (!(EagleNests.fullWood(s) || hole) || !HiveHomes.free(level, p.relative(site.facing()))) {
                    return false;
                }
            }
        }
        BlockState top = block.upperState(site.stage(), site.facing(), HiveWall.FULL);
        boolean two = block.twoBlocks(top);
        if (com.antcolonies.savanna.block.hole.TreeHoleBlock.is(level.getBlockState(upper))) {
            // the tree's hole in loaded land (the command): both halves swapped at once, none lost on the way
            com.antcolonies.savanna.block.hole.TreeHoleBlock.setPair(level, upper, top, top.setValue(HiveBlock.HALF, DoubleBlockHalf.LOWER));
        } else {
            level.setBlock(upper, top, Block.UPDATE_CLIENTS);
            if (two) {
                level.setBlock(upper.below(), top.setValue(HiveBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
            }
        }
        if (book) {
            HiveBook.laid(level.getLevel(), upper, site.settledDaysAgo());
        }
        return true;
    }
}
