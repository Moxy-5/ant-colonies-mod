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
 * floodplain) rolls a hive one time in {@link #ONE_IN} (a dice from its foot). Where it goes is worked out from the
 * tree's own blocks ({@link #site}), so every chunk the tree crosses finds the same place, and the chunk holding it puts
 * it in:
 * <ul>
 * <li>a <b>hollow</b> in the trunk of a baobab (the classic bee tree) or of an ancient acacia (age 1 or more): two
 * trunk blocks with wood on both sides, {@link #HOLLOW_LOW} to {@link #HOLLOW_HIGH} blocks up, the entrance facing open
 * air ({@link #FRONT} free cells in front, so never into a baobab's own hollow), the hollow's bark taken from the trunk
 * by its picture (stage 1);</li>
 * <li>else a <b>hanging comb</b> under a limb in the crown: wood whose solid reaches its underside at the middle (stage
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
    /** A big living tree rolls a hive one time in this many. */
    static final int ONE_IN = 2;
    /** One laid hive in this many is an old empty comb. */
    static final int EMPTY_ONE_IN = 6;
    /** A hanging comb's upper block at least this many blocks over the tree's foot. */
    static final int HANG_LOW = 4;
    /** A hollow's lower block from this many blocks up, its upper block to this many. */
    static final int HOLLOW_LOW = 3, HOLLOW_HIGH = 9;
    /** Free cells in front of a hollow's entrance (out of the trunk, not into a baobab's own hollow). */
    static final int FRONT = 6;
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

    /** Whether the tree with this foot has a hive (the dice). */
    public static boolean rolls(BlockPos foot) {
        return dice(foot).nextInt(ONE_IN) == 0;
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
    static void lay(WorldGenLevel level, GiantTreeStructure.Pick pick, TreePlacer.Placed tree, BlockPos foot, BoundingBox box) {
        if (!mayHold(pick, tree) || !rolls(foot)) {
            return;
        }
        String key = pick.kind() + "|" + pick.seed() + "|" + pick.age() + "|" + foot.asLong();
        Site site = kept(key, () -> site(tree, pick.kind(), pick.age(), foot));
        settle(level, site, foot, box);
    }

    /** A sycamore fig of the floodplain, grown: a hanging comb under its limbs, if it rolls one. */
    static void layFig(WorldGenLevel level, FloodplainTreeStructure.Tree tree, FloodplainTreePiece.Shape shape, BoundingBox box) {
        if (!tree.kind().equals("fig") || !(tree.age().equals("grown") || tree.age().equals("mature")) || !rolls(tree.foot())) {
            return;
        }
        String key = "fig|" + tree.seed() + "|" + tree.age() + "|" + tree.foot().asLong();
        Site site = kept(key, () -> {
            Long2ObjectOpenHashMap<BlockState> at = new Long2ObjectOpenHashMap<>(shape.blocks());
            return site(at, new Long2ObjectOpenHashMap<>(), null, tree.foot());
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

    /** The hive of a giant tree's shape (null: none fits), its kind of hollow by the tree's kind and age. */
    @Nullable
    public static Site site(TreePlacer.Placed tree, String kind, double age, BlockPos foot) {
        Long2ObjectOpenHashMap<BlockState> at = new Long2ObjectOpenHashMap<>(tree.size());
        Long2ObjectOpenHashMap<LimbCubes> cubes = new Long2ObjectOpenHashMap<>();
        for (int i = 0; i < tree.size(); i++) {
            long k = BlockPos.asLong(tree.xs()[i], tree.ys()[i], tree.zs()[i]);
            at.put(k, tree.states()[i]);
            if (tree.cubesAt(i) != null) {
                cubes.put(k, tree.cubesAt(i));
            }
        }
        Kind hollow = TreePlacer.kind(kind).isBaobab() ? Kind.BAOBAB_HOLLOW : age >= 1.0 ? Kind.ACACIA_HOLLOW : null;
        return site(at, cubes, hollow, foot);
    }

    /**
     * The hive in a tree's blocks round its foot at (0, 0, 0) ({@code cubes}: a new acacia's limbs' wood): a hollow of
     * the kind given if one fits, else a hanging comb, else null; its stage, facing and age by the dice from its foot.
     */
    @Nullable
    static Site site(Long2ObjectMap<BlockState> at, Long2ObjectMap<LimbCubes> cubes, @Nullable Kind hollow, BlockPos foot) {
        RandomSource dice = dice(foot);
        dice.nextInt(ONE_IN);                                   // (the roll itself)
        boolean empty = dice.nextInt(EMPTY_ONE_IN) == 0;
        int settled = dice.nextInt(SETTLED_MOST + 1);
        if (hollow != null) {
            List<BlockPos[]> holes = hollows(at);
            if (!holes.isEmpty()) {
                BlockPos[] pick = holes.get(dice.nextInt(holes.size()));
                Direction facing = Direction.from2DDataValue(pick[1].getX());
                int roll = dice.nextInt(4);
                HiveStage stage = empty ? HiveStage.ABANDONED : roll == 0 ? HiveStage.STAGE_3 : roll == 1 ? HiveStage.STAGE_5 : HiveStage.STAGE_6;
                return new Site(pick[0], hollow, facing, stage, settled);
            }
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
     * Every place a hollow fits in the trunk: {upper block, (facing's 2D value, 0, 0)}: the two blocks and those over and
     * under them full wood, wood on both sides of each, {@link #FRONT} free cells in front of each; sorted alike for
     * every chunk.
     */
    static List<BlockPos[]> hollows(Long2ObjectMap<BlockState> at) {
        List<BlockPos[]> out = new ArrayList<>();
        for (int y = HOLLOW_LOW + 1; y <= HOLLOW_HIGH; y++) {
            for (Long2ObjectMap.Entry<BlockState> e : at.long2ObjectEntrySet()) {
                long k = e.getLongKey();
                if (BlockPos.getY(k) != y) {
                    continue;
                }
                int x = BlockPos.getX(k), z = BlockPos.getZ(k);
                boolean trunk = true;
                for (int d = -2; d <= 1 && trunk; d++) {
                    trunk = EagleNests.fullWood(at.get(BlockPos.asLong(x, y + d, z)));
                }
                if (!trunk) {
                    continue;
                }
                for (Direction f : Direction.Plane.HORIZONTAL) {
                    Direction side = f.getClockWise();
                    boolean fits = true;
                    for (int d = 0; d <= 1 && fits; d++) {
                        int yy = y - d;
                        fits = EagleNests.fullWood(at.get(BlockPos.asLong(x + side.getStepX(), yy, z + side.getStepZ())))
                                && EagleNests.fullWood(at.get(BlockPos.asLong(x - side.getStepX(), yy, z - side.getStepZ())));
                        for (int r = 1; r <= FRONT && fits; r++) {
                            fits = !at.containsKey(BlockPos.asLong(x + f.getStepX() * r, yy, z + f.getStepZ() * r));
                        }
                    }
                    if (fits) {
                        out.add(new BlockPos[] {new BlockPos(x, y, z), new BlockPos(f.get2DDataValue(), 0, 0)});
                    }
                }
            }
        }
        out.sort((a, b) -> a[0].getY() != b[0].getY() ? Integer.compare(a[0].getY(), b[0].getY())
                : a[0].getX() != b[0].getX() ? Integer.compare(a[0].getX(), b[0].getX())
                : a[0].getZ() != b[0].getZ() ? Integer.compare(a[0].getZ(), b[0].getZ()) : Integer.compare(a[1].getX(), b[1].getX()));
        return out;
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
                if (!EagleNests.fullWood(level.getBlockState(p)) || !HiveHomes.free(level, p.relative(site.facing()))) {
                    return false;
                }
            }
        }
        BlockState top = block.upperState(site.stage(), site.facing(), HiveWall.FULL);
        boolean two = block.twoBlocks(top);
        level.setBlock(upper, top, Block.UPDATE_CLIENTS);
        if (two) {
            level.setBlock(upper.below(), top.setValue(HiveBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
        }
        if (book) {
            HiveBook.laid(level.getLevel(), upper, site.settledDaysAgo());
        }
        return true;
    }
}
