package com.antcolonies.savanna.tree;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.hole.TreeHoleBlock;
import com.antcolonies.savanna.registry.TreeHoleBlocks;
import com.antcolonies.savanna.tree.acacia.TrunkCuts;
import com.antcolonies.savanna.worldgen.EagleNests;
import com.antcolonies.savanna.worldgen.TreePlacer;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The tree holes (the tree holes' plan {@code docs/plans/tree-holes.md}, step 1): the list of every empty hole in a world,
 * and the one rule of where a hole fits.
 *
 * <p><b>The list</b> holds each hole's upper block and the way it faces. It is written only by the hole's own block, when
 * its upper block is put and when it goes ({@link TreeHoleBlock}'s {@code onPlace} and {@code onRemove}, as the hive book
 * is by the hives), so a player breaking one, a blast, a command or bees moving in can never leave it wrong. The bees and
 * the moth will ask it (steps 4 and 5); nothing searches the world for holes.
 *
 * <p><b>The rule</b> ({@link #fits}) is the bees' hollow rule of before, now shared: the hole's two blocks and the block
 * over and under them whole wood, whole wood on both sides of both blocks, and {@link #FRONT} open cells in front of
 * each (out of the trunk, never into another trunk or a baobab's own hollow core). It reads its cells through
 * {@link Cells}, so the same rule judges a tree's shape before it stands ({@link #places}, the bees' hollows too) and the world.
 *
 * <p><b>A tree's holes</b> (step 2): how many it has ({@link #wanted}: heart rot's hollow stage in a new acacia, any grown
 * baobab), where ({@link #places}, its lower block {@link #LOWEST} or more up, picked by the tree's own
 * dice, {@link #next}); opened by the tree book out of sight ({@link #open}), laid by new land with the tree
 * ({@link #lay}), the tree's record counting them.
 */
public final class TreeHoles extends SavedData {
    private static final String DATA_NAME = SavannaMod.MODID + "_tree_holes";
    /** Open cells in front of a hole (and a bee hollow) out from the trunk. */
    public static final int FRONT = 6;

    /** Each hole's upper block, and the way it faces. */
    private final Long2ObjectMap<Direction> holes = new Long2ObjectOpenHashMap<>();
    /** New land's holes waiting for their land to be ready before they go on the list (saved, as the hive book's). */
    private final Long2ObjectMap<Direction> pending = new Long2ObjectOpenHashMap<>();

    /** A hole new land put (any thread): its upper block and facing. */
    private record Laid(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, long upper, Direction facing) {
    }

    /** New land's holes from the world making threads, taken onto the waiting list on the server thread. */
    private static final java.util.concurrent.ConcurrentLinkedQueue<Laid> LAID = new java.util.concurrent.ConcurrentLinkedQueue<>();

    public static TreeHoles get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(TreeHoles::new, TreeHoles::load, null), DATA_NAME);
    }

    // ---------------------------------------------------------------- the list

    /** A hole's upper block was put here (by its block only). */
    public void placed(BlockPos upper, Direction facing) {
        if (holes.put(upper.asLong(), facing) != facing) {
            setDirty();
        }
    }

    /** A hole's upper block here went (by its block only). */
    public void removed(BlockPos upper) {
        if (holes.remove(upper.asLong()) != null) {
            setDirty();
        }
    }

    /** The way the hole whose upper block is here faces; null if no hole is listed here. */
    public @Nullable Direction at(BlockPos upper) {
        return holes.get(upper.asLong());
    }

    public int size() {
        return holes.size();
    }

    /** Every listed hole's upper block within {@code range} blocks of {@code centre} (straight line). */
    public List<BlockPos> near(BlockPos centre, double range) {
        List<BlockPos> out = new ArrayList<>();
        double r2 = range * range;
        for (long k : holes.keySet()) {
            BlockPos p = BlockPos.of(k);
            if (p.distSqr(centre) <= r2) {
                out.add(p);
            }
        }
        return out;
    }

    /**
     * The trunk block a two-block hole or bee hollow whose upper block is at {@code upper} sits in: the block over its upper
     * block, else the block under its lower one, a whole solid block (not a hive or a hole, which let light through); null
     * if neither is. One block for both halves (a lightning scar chars one column only). Read by the drawing
     * ({@code client/TrunkLook}: the bark and the paint) and by the bees (a swarm moving in makes a baobab's hollow in a
     * baobab, step 4).
     */
    public static @Nullable BlockState trunk(BlockGetter level, BlockPos upper) {
        for (BlockPos p : new BlockPos[] {upper.above(), upper.below(2)}) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof com.antcolonies.savanna.block.hive.HiveBlock) && !TreeHoleBlock.is(s) && s.isSolidRender(level, p)) {
                return s;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- where a hole fits

    /** A tree's cells as the rule reads them: the block in a cell (null for none of the tree), and whether a cell is open. */
    public interface Cells {
        @Nullable
        BlockState at(int x, int y, int z);

        boolean open(int x, int y, int z);
    }

    /** The world's cells: open is air or a plant a tree would grow through. */
    public static Cells world(BlockGetter level) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        return new Cells() {
            @Override
            public BlockState at(int x, int y, int z) {
                return level.getBlockState(p.set(x, y, z));
            }

            @Override
            public boolean open(int x, int y, int z) {
                return TreePlacer.isOpen(level.getBlockState(p.set(x, y, z)));
            }
        };
    }

    /**
     * Whether a hole (or a bee hollow) whose upper block is at {@code x, y, z} fits facing {@code facing}: its two blocks
     * and the one over and the one under them whole wood, whole wood on both sides of both, and {@link #FRONT} open
     * cells in front of each.
     */
    public static boolean fits(Cells at, int x, int y, int z, Direction facing) {
        for (int d = -2; d <= 1; d++) {
            if (!EagleNests.fullWood(at.at(x, y + d, z))) {
                return false;
            }
        }
        Direction side = facing.getClockWise();
        for (int d = 0; d <= 1; d++) {
            int yy = y - d;
            if (!EagleNests.fullWood(at.at(x + side.getStepX(), yy, z + side.getStepZ()))
                    || !EagleNests.fullWood(at.at(x - side.getStepX(), yy, z - side.getStepZ()))) {
                return false;
            }
            for (int r = 1; r <= FRONT; r++) {
                if (!at.open(x + facing.getStepX() * r, yy, z + facing.getStepZ() * r)) {
                    return false;
                }
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- a tree's holes (step 2)

    /** A hole's place in a tree: its upper block from the tree's foot at (0, 0, 0), and the way it faces. */
    public record Place(BlockPos upper, Direction facing) {
        /** Whether a hole with its upper block at {@code other} would touch this one (side, corner, over or under). */
        public boolean near(BlockPos other) {
            return Math.abs(other.getX() - upper.getX()) <= 1 && Math.abs(other.getZ() - upper.getZ()) <= 1
                    && Math.abs(other.getY() - upper.getY()) <= 2;
        }
    }

    /** A hole's lower block at least this many blocks over the tree's foot (the user's call: "the minimum height is 4 blocks"). */
    public static final int LOWEST = 4;
    /** Rot days a camel thorn opens its second hole (my pick: 16 days after its first, its trunk the thickest). */
    static final double SECOND_FROM = HeartRot.HOLLOW_FROM + 16;
    /**
     * A grown baobab (past {@link TreeLife#YOUNG_END}) has 1 to this many holes by its seed (my pick after measuring: from
     * its hollow core's age, 1.1, only 3 of 42 new land's baobabs had one; a baobab is the classic hole tree).
     */
    static final int BAOBAB_MOST = 3;

    /** Places worked out, kept per shape (a tree with no place does not search again until its shape changes). */
    private static final java.util.Map<TreePlacer.Placed, List<Place>> PLACES =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * Every place a hole fits in a tree's shape ({@link #fits}, open being no block of the tree), its lower block
     * {@link #LOWEST} or more up: lowest first, then by x, z and facing, so every chunk and every day sorts them alike.
     */
    public static List<Place> places(TreePlacer.Placed shape) {
        return PLACES.computeIfAbsent(shape, s -> {
            Long2ObjectOpenHashMap<BlockState> at = new Long2ObjectOpenHashMap<>(s.size());
            for (int i = 0; i < s.size(); i++) {
                at.put(BlockPos.asLong(s.xs()[i], s.ys()[i], s.zs()[i]), s.states()[i]);
            }
            return List.copyOf(places(at));
        });
    }

    /** {@link #places} in a tree's blocks round its foot at (0, 0, 0). */
    public static List<Place> places(Long2ObjectMap<BlockState> at) {
        Cells cells = new Cells() {
            @Override
            public BlockState at(int x, int y, int z) {
                return at.get(BlockPos.asLong(x, y, z));
            }

            @Override
            public boolean open(int x, int y, int z) {
                return !at.containsKey(BlockPos.asLong(x, y, z));
            }
        };
        List<Place> out = new ArrayList<>();
        for (long k : at.keySet()) {
            int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
            if (y - 1 < LOWEST) {
                continue;
            }
            for (Direction f : Direction.Plane.HORIZONTAL) {
                if (fits(cells, x, y, z, f)) {
                    out.add(new Place(new BlockPos(x, y, z), f));
                }
            }
        }
        out.sort((a, b) -> a.upper.getY() != b.upper.getY() ? Integer.compare(a.upper.getY(), b.upper.getY())
                : a.upper.getX() != b.upper.getX() ? Integer.compare(a.upper.getX(), b.upper.getX())
                : a.upper.getZ() != b.upper.getZ() ? Integer.compare(a.upper.getZ(), b.upper.getZ())
                : Integer.compare(a.facing.get2DDataValue(), b.facing.get2DDataValue()));
        return out;
    }

    /**
     * How many holes a living tree has opened by now: a new acacia one once its heart rot is hollow ({@code rotDays} from
     * {@link HeartRot#HOLLOW_FROM}; NaN: no rot), a camel thorn a second from {@link #SECOND_FROM}; a grown baobab 1 to
     * {@link #BAOBAB_MOST} (by its seed). A dead tree opens none (it keeps those it has).
     */
    public static int wanted(String kind, long seed, double age, boolean living, double rotDays) {
        if (!living) {
            return 0;
        }
        TreeKind k = TreePlacer.kind(kind);
        if (k.isBaobab()) {
            return age >= TreeLife.YOUNG_END ? 1 + TreeLife.dice(seed, -91).nextInt(BAOBAB_MOST) : 0;
        }
        if (!k.isAcaciaV2() || Double.isNaN(rotDays) || rotDays < HeartRot.HOLLOW_FROM) {
            return 0;
        }
        return kind.startsWith("camel_thorn") && rotDays >= SECOND_FROM ? 2 : 1;
    }

    /**
     * How many holes a tree of new land has: as {@link #wanted} by its new-land rot; a dead standing one one (a snag is full
     * of holes; my pick after measuring, the plan's one in 2 left too few), a log none.
     */
    public static int newLand(String kind, long seed, double age, TreeStage stage) {
        if (stage == TreeStage.LIVING) {
            return wanted(kind, seed, age, true, HeartRot.newLandRotDays(TreePlacer.kind(kind), seed, age, true));
        }
        return stage != TreeStage.FALLEN ? 1 : 0;
    }

    /**
     * The tree's next hole among {@code free} places (the tree's own dice by how many it has opened, so new land and the
     * book pick alike); null if none is free.
     */
    @Nullable
    public static Place next(List<Place> free, long seed, int opened) {
        return free.isEmpty() ? null : free.get(TreeLife.dice(seed, -97 - opened).nextInt(free.size()));
    }

    /** A tree's first {@code count} holes in its shape, as the pure rule picks them (new land; the tests). */
    public static List<Place> pick(TreePlacer.Placed shape, long seed, int count) {
        List<Place> out = new ArrayList<>();
        List<Place> free = new ArrayList<>(places(shape));
        while (out.size() < count) {
            Place p = next(free, seed, out.size());
            if (p == null) {
                break;
            }
            out.add(p);
            free.removeIf(q -> p.near(q.upper));
        }
        return out;
    }

    /**
     * A tree in the world opens its next hole (the tree book's daily update): among the places in its shape where the
     * world still fits the rule and no hole or hollow is near, by its own dice. Whether one was opened.
     */
    public static boolean open(ServerLevel level, BlockPos foot, TreePlacer.Placed shape, long seed, int opened) {
        Place p = next(free(level, foot, shape), seed, opened);
        if (p == null) {
            return false;
        }
        put(level, foot.offset(p.upper()), p.facing());
        return true;
    }

    /** The tree's places where an empty hole is on the list now, lowest first (the {@code hive wild} command puts its hive in the first). */
    public static List<Place> listed(ServerLevel level, BlockPos foot, TreePlacer.Placed shape) {
        TreeHoles list = get(level);
        List<Place> out = new ArrayList<>();
        for (Place p : places(shape)) {
            if (list.at(foot.offset(p.upper())) == p.facing()) {
                out.add(p);
            }
        }
        return out;
    }

    /** The places in a tree's shape where a hole would open now: the world still fits the rule there, and no hole or hollow touches it. */
    public static List<Place> free(BlockGetter level, BlockPos foot, TreePlacer.Placed shape) {
        Cells world = world(level);
        List<Place> free = new ArrayList<>();
        for (Place p : places(shape)) {
            BlockPos upper = foot.offset(p.upper());
            if (fits(world, upper.getX(), upper.getY(), upper.getZ(), p.facing()) && !homeNear(level, upper)) {
                free.add(p);
            }
        }
        return free;
    }

    /** Whether a hole or a bee hollow touches a hole whose upper block would be at {@code upper} ({@link Place#near}). */
    static boolean homeNear(BlockGetter level, BlockPos upper) {
        for (BlockPos q : BlockPos.betweenClosed(upper.offset(-1, -3, -1), upper.offset(1, 2, 1))) {
            BlockState s = level.getBlockState(q);
            if (TreeHoleBlock.is(s) || s.getBlock() instanceof com.antcolonies.savanna.block.hive.CavityHiveBlock) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- new land (step 2)

    /** A tree of new land's holes, as the pure rule picks them in its shape (none in a log lying). */
    public static List<Place> newLand(com.antcolonies.savanna.worldgen.GiantTreeStructure.Pick pick, TreePlacer.Placed tree) {
        int count = tree.lying() != null ? 0 : newLand(pick.kind(), pick.seed(), pick.age(), pick.stage());
        return count == 0 ? List.of() : pick(tree, pick.seed(), count);
    }

    /**
     * New land: a tree's holes put by the chunk being made ({@code box}) where its trunk stands as its shape said, all
     * but the one at {@code taken} (its wild hive's hollow is put there), and handed to the waiting list. Chunks being made
     * run no block code, so the list learns of them here.
     */
    public static void lay(net.minecraft.world.level.WorldGenLevel level, List<Place> holes, @Nullable BlockPos taken, BlockPos foot,
                           net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        TreeHoleBlock block = TreeHoleBlocks.TREE_HOLE.get();
        for (Place h : holes) {
            BlockPos upper = foot.offset(h.upper());
            if (h.upper().equals(taken) || !box.isInside(upper) || !box.isInside(upper.below())
                    || !EagleNests.fullWood(level.getBlockState(upper)) || !EagleNests.fullWood(level.getBlockState(upper.below()))) {
                continue;
            }
            TrunkCuts.hush(true);
            try {
                level.setBlock(upper.below(), block.half(h.facing(), false), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                level.setBlock(upper, block.half(h.facing(), true), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            } finally {
                TrunkCuts.hush(false);
            }
            LAID.add(new Laid(level.getLevel().dimension(), upper.asLong(), h.facing()));
        }
    }

    /** A world is closing, after its last save: the holes laid since the last look go onto the saved list (review R15-2). */
    public static void closing(ServerLevel level) {
        if (get(level).takeLaid(level)) {
            level.getDataStorage().save();
        }
    }

    /** The server has stopped: nothing laid is kept for the next world opened. */
    public static void forgetAll() {
        LAID.clear();
    }

    private boolean takeLaid(ServerLevel level) {
        boolean any = false;
        for (java.util.Iterator<Laid> it = LAID.iterator(); it.hasNext(); ) {
            Laid l = it.next();
            if (l.dimension() == level.dimension()) {
                it.remove();
                pending.put(l.upper(), l.facing());
                setDirty();
                any = true;
            }
        }
        return any;
    }

    /** Each server second: new land's holes onto the waiting list, and those whose land is ready onto the list. */
    public void second(ServerLevel level) {
        takeLaid(level);
        if (pending.isEmpty()) {
            return;
        }
        for (long at : pending.keySet().toLongArray()) {
            BlockPos upper = BlockPos.of(at);
            if (com.antcolonies.colony.LandReady.at(level, upper)) {
                Direction facing = pending.remove(at);
                setDirty();
                BlockState s = level.getBlockState(upper);
                if (TreeHoleBlock.is(s) && TreeHoleBlock.upper(s)) {
                    placed(upper, facing);
                }
            }
        }
    }

    /** New land's holes not on the list yet (the tests). */
    public int pendingCount() {
        return pending.size();
    }

    // ---------------------------------------------------------------- putting one in

    /**
     * A hole put in the trunk with its upper block at {@code upper}, facing {@code facing}: both halves at once, the trunk
     * round it left uncut (taking trunk away would mark the trunk beside it cut and show rings round the hole).
     */
    public static void put(ServerLevel level, BlockPos upper, Direction facing) {
        TreeHoleBlock block = TreeHoleBlocks.TREE_HOLE.get();
        TrunkCuts.hush(true);
        try {
            TreeHoleBlock.setPair(level, upper, block.half(facing, true), block.half(facing, false));
        } finally {
            TrunkCuts.hush(false);
        }
    }

    /** A hole whose half is at {@code pos} goes with the wood round it (a tree falling): both halves, to air. */
    public static void goes(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!TreeHoleBlock.is(s)) {
            return;
        }
        BlockPos upper = TreeHoleBlock.upper(s) ? pos : pos.above();
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        TreeHoleBlock.setPair(level, upper, air, air);
    }

    // ---------------------------------------------------------------- saving

    private TreeHoles() {
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        long[] at = new long[holes.size()];
        byte[] facing = new byte[holes.size()];
        int i = 0;
        for (Long2ObjectMap.Entry<Direction> e : holes.long2ObjectEntrySet()) {
            at[i] = e.getLongKey();
            facing[i++] = (byte) e.getValue().get2DDataValue();
        }
        tag.putLongArray("at", at);
        tag.putByteArray("facing", facing);
        long[] waiting = new long[pending.size()];
        byte[] waitingFacing = new byte[pending.size()];
        i = 0;
        for (Long2ObjectMap.Entry<Direction> e : pending.long2ObjectEntrySet()) {
            waiting[i] = e.getLongKey();
            waitingFacing[i++] = (byte) e.getValue().get2DDataValue();
        }
        tag.putLongArray("pending", waiting);
        tag.putByteArray("pendingFacing", waitingFacing);
        return tag;
    }

    private static TreeHoles load(CompoundTag tag, HolderLookup.Provider registries) {
        TreeHoles list = new TreeHoles();
        long[] at = tag.getLongArray("at");
        byte[] facing = tag.getByteArray("facing");
        for (int i = 0; i < at.length && i < facing.length; i++) {
            list.holes.put(at[i], Direction.from2DDataValue(facing[i]));
        }
        long[] waiting = tag.getLongArray("pending");
        byte[] waitingFacing = tag.getByteArray("pendingFacing");
        for (int i = 0; i < waiting.length && i < waitingFacing.length; i++) {
            list.pending.put(waiting[i], Direction.from2DDataValue(waitingFacing[i]));
        }
        return list;
    }
}
