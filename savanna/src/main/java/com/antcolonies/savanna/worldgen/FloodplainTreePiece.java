package com.antcolonies.savanna.worldgen;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.antcolonies.savanna.block.BracketFungusBlock;
import com.antcolonies.savanna.block.DoumBlockEntity;
import com.antcolonies.savanna.block.DoumLook;
import com.antcolonies.savanna.block.HangingFruit;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.DoumShape;
import com.antcolonies.savanna.tree.FigShape;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * One sycamore fig or doum palm of the floodplain in new land (see {@link FloodplainTreeStructure}): saved as its record
 * (kind, the viewer's seed, age and foot), so each chunk it crosses works out the same tree and puts in its own part of it:
 * into open ground only (air, grass), its roots (below the foot) into soil too, its wood through another tree's leaves,
 * never into water. What lies on the ground (a fallen trunk or stem, broken limbs, dead fronds, seedlings and young palms) lies on the
 * land as it is there, column by column ({@link #rest}). Not in the tree book: these trees do not grow or die in play yet (step 8).
 */
public class FloodplainTreePiece extends StructurePiece {
    private final FloodplainTreeStructure.Tree tree;

    public FloodplainTreePiece(FloodplainTreeStructure.Tree tree, BoundingBox box) {
        super(SavannaStructures.FLOODPLAIN_TREE_PIECE.get(), 0, box);
        this.tree = tree;
    }

    public FloodplainTreePiece(CompoundTag tag) {
        super(SavannaStructures.FLOODPLAIN_TREE_PIECE.get(), tag);
        tree = new FloodplainTreeStructure.Tree(tag.getString("kind"), tag.getInt("seed"), tag.getString("age"),
                new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z")));
    }

    public FloodplainTreeStructure.Tree tree() {
        return tree;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("kind", tree.kind());
        tag.putInt("seed", tree.seed());
        tag.putString("age", tree.age());
        tag.putInt("x", tree.foot().getX());
        tag.putInt("y", tree.foot().getY());
        tag.putInt("z", tree.foot().getZ());
    }

    /**
     * A tree's blocks round its foot at (0, 0, 0), in order (wood first), the doum's sculpted pieces' recipes, and which
     * blocks lie on the ground (the shape's own ground is flat: fallen wood is laid on the land's, {@link #rest}).
     */
    public record Shape(Long2ObjectLinkedOpenHashMap<BlockState> blocks, Long2ObjectLinkedOpenHashMap<DoumLook> looks, LongOpenHashSet laid) {
        /** Whether this block follows the land's own ground: fallen wood, a frond on the ground, a seedling or a young palm. */
        public boolean lies(long at, BlockState state) {
            return laid.contains(at) || state.is(TreeBlocks.DOUM_FRONDS) || state.getBlock() instanceof BushBlock;
        }

        /** The box the tree fills with its foot at {@code foot}. */
        public BoundingBox box(BlockPos foot) {
            int x0 = 0, y0 = 0, z0 = 0, x1 = 0, y1 = 0, z1 = 0;
            for (long k : blocks.keySet()) {
                int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
                x0 = Math.min(x0, x);
                y0 = Math.min(y0, y);
                z0 = Math.min(z0, z);
                x1 = Math.max(x1, x);
                y1 = Math.max(y1, y);
                z1 = Math.max(z1, z);
            }
            return new BoundingBox(foot.getX() + x0, foot.getY() + y0, foot.getZ() + z0,
                    foot.getX() + x1, foot.getY() + y1, foot.getZ() + z1);
        }
    }

    /** Shapes being put in round the players, kept while their chunks are made (each chunk would work it out the same). */
    private static final Map<String, Shape> SHAPES = Collections.synchronizedMap(new LinkedHashMap<>(512, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Shape> eldest) {
            return size() > 256;
        }
    });

    /** The server has stopped: nothing is kept for the next world opened (review R7-7). */
    public static void forgetShapes() {
        SHAPES.clear();
    }

    /** The tree's shape (worked out once, kept for its chunks). */
    public static Shape shape(FloodplainTreeStructure.Tree tree) {
        String key = tree.kind() + "|" + tree.seed() + "|" + tree.age();
        Shape kept = SHAPES.get(key);
        if (kept == null) {
            if (tree.kind().equals("fig")) {
                FigShape fig = FigShape.make(tree.seed(), FigShape.Age.byId(tree.age()));
                kept = new Shape(fig.states(), new Long2ObjectLinkedOpenHashMap<>(), fig.laid());
            } else {
                DoumShape.Placed placed = DoumShape.make(tree.seed(), DoumShape.Age.byId(tree.age())).placed();
                kept = new Shape(placed.blocks(), placed.looks(), placed.laid());
            }
            SHAPES.put(key, kept);
        }
        return kept;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
                            BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        long start = System.nanoTime();
        try {
            putDown(level, tree, box);
            // a grown fig's wild honey bee hive under a limb (the bees' plan, stage 7), none in a savanna too small to live in
            if (tree.kind().equals("fig") && WildHives.figRolls(tree.foot()) && BigSavanna.livesInLand(level.getLevel(), tree.foot())
                    && WildHives.landLets(level.getLevel(), tree.foot())) {
                WildHives.layFig(level, tree, shape(tree), box);
            }
        } finally {
            com.antcolonies.debug.Perf.newLand(com.antcolonies.debug.Perf.NewLand.PLACING, System.nanoTime() - start);
        }
    }

    /** What lies on the ground is laid up to this much over the tree's foot, or under it; on a higher bank or down a cliff there is none. */
    private static final int REST_UP = 3, REST_DOWN = 6;
    private static final int NO_REST = Integer.MIN_VALUE;

    /**
     * Where a piece lying on the ground lies in this column: the first free cell over the land as it is now (banks, pans
     * and oxbows are cut before the trees), or {@link #NO_REST} over water, or where the land lies too high or too low.
     * Only this column is read, so every chunk of the tree gives its own columns the right answer.
     */
    private static int rest(WorldGenLevel level, BlockPos foot, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = foot.getY() + REST_UP; y >= foot.getY() - REST_DOWN - 1; y--) {
            BlockState s = level.getBlockState(at.set(x, y, z));
            if (!s.getFluidState().isEmpty()) {
                return NO_REST;
            }
            if (s.isFaceSturdy(level, at, Direction.UP) && !TreePlacer.isTreeOwn(s)) { // (mud too: its top is lower than a full block's)
                return y == foot.getY() + REST_UP ? NO_REST : y + 1;
            }
        }
        return NO_REST;
    }

    /** A lying frond's recipe with its block this far over the ground: it is drawn on the ground, wherever its block found room. */
    private static DoumLook onGround(DoumLook l, int over) {
        return l == null || l.cy() == over ? l : new DoumLook(l.grown(), l.state(), l.tx(), l.ty(), l.tz(), l.cx(), over, l.cz(), l.size(),
                l.old(), l.dead(), l.bunches(), l.bunch());
    }

    /** Puts the part of a tree that lies in this box into the land. */
    public static void putDown(WorldGenLevel level, FloodplainTreeStructure.Tree tree, BoundingBox box) {
        Shape shape = shape(tree);
        BlockPos foot = tree.foot();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        // the ground under what lies, read before any of the tree is down (its own roots take the place of the soil)
        Long2IntOpenHashMap rests = new Long2IntOpenHashMap();
        for (var e : shape.blocks().long2ObjectEntrySet()) {
            long k = e.getLongKey();
            int x = foot.getX() + BlockPos.getX(k), z = foot.getZ() + BlockPos.getZ(k);
            if (x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ() && shape.lies(k, e.getValue())) {
                rests.computeIfAbsent(BlockPos.asLong(x, 0, z), c -> rest(level, foot, x, z));
            }
        }
        for (var e : shape.blocks().long2ObjectEntrySet()) {
            long k = e.getLongKey();
            pos.set(foot.getX() + BlockPos.getX(k), foot.getY() + BlockPos.getY(k), foot.getZ() + BlockPos.getZ(k));
            DoumLook look = shape.looks().get(k);
            long column = BlockPos.asLong(pos.getX(), 0, pos.getZ());
            if (rests.containsKey(column) && shape.lies(k, e.getValue())) {
                int ground = rests.get(column);
                if (ground == NO_REST) {
                    continue;
                }
                if (e.getValue().is(TreeBlocks.DOUM_FRONDS)) {
                    pos.setY(ground);
                    while (pos.getY() < ground + 2 && level.getBlockState(pos).is(TreeBlocks.TREE_WOOD)) {
                        pos.move(Direction.UP); // (over the fallen stem or the root there)
                    }
                    look = onGround(look, pos.getY() - ground);
                } else {
                    pos.setY(ground + BlockPos.getY(k));
                }
                if (!e.getValue().canSurvive(level, pos) && !(e.getValue().getBlock() instanceof BracketFungusBlock
                        && !box.isInside(pos.relative(e.getValue().getValue(BracketFungusBlock.FACING).getOpposite())))) {
                    continue; // a young palm on river sand, a bracket whose wood lies a step lower (wood in the next chunk may not be there yet)
                }
            }
            if (!box.isInside(pos)) {
                continue;
            }
            BlockState there = level.getBlockState(pos);
            // open ground, roots into soil too, and wood through a neighbour's leaves (palms in a grove, a palm by a fig:
            // a stem never broken by another tree's crown)
            boolean wood = e.getValue().is(TreeBlocks.TREE_WOOD) && there.is(TreeBlocks.TREE_LEAVES);
            if (!TreePlacer.isOpen(there) && !(BlockPos.getY(k) < 0 && TreePlacer.isSoil(there)) && !wood) {
                continue;
            }
            level.setBlock(pos, e.getValue(), Block.UPDATE_CLIENTS);
            if (look != null && level.getBlockEntity(pos) instanceof DoumBlockEntity piece) {
                piece.setLook(look);
            }
        }
        com.antcolonies.savanna.tree.RootedGround.under(level, shape.blocks(), foot, box, Block.UPDATE_CLIENTS);
        // the fruit this tree's crop has already dropped, now its blocks are down (each fruit block in this chunk's columns)
        for (var e : shape.blocks().long2ObjectEntrySet()) {
            long k = e.getLongKey();
            pos.set(foot.getX() + BlockPos.getX(k), foot.getY() + BlockPos.getY(k), foot.getZ() + BlockPos.getZ(k));
            if (box.isInside(pos) && HangingFruit.of(e.getValue()) != null && level.getBlockState(pos) == e.getValue()) {
                HangingFruit.litter(level, pos.immutable(), e.getValue(), Block.UPDATE_CLIENTS);
            }
        }
    }
}
