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
 * {@link Cells}, so the same rule judges a tree's shape before it stands ({@code WildHives.hollows}) and the world.
 */
public final class TreeHoles extends SavedData {
    private static final String DATA_NAME = SavannaMod.MODID + "_tree_holes";
    /** Open cells in front of a hole (and a bee hollow) out from the trunk. */
    public static final int FRONT = 6;

    /** Each hole's upper block, and the way it faces. */
    private final Long2ObjectMap<Direction> holes = new Long2ObjectOpenHashMap<>();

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
        return tag;
    }

    private static TreeHoles load(CompoundTag tag, HolderLookup.Provider registries) {
        TreeHoles list = new TreeHoles();
        long[] at = tag.getLongArray("at");
        byte[] facing = tag.getByteArray("facing");
        for (int i = 0; i < at.length && i < facing.length; i++) {
            list.holes.put(at[i], Direction.from2DDataValue(facing[i]));
        }
        return list;
    }
}
