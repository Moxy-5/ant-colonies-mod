package com.antcolonies.savanna.tree.river;

import java.util.Random;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.WillowDrapeBlock;
import com.antcolonies.savanna.registry.RiverTreeBlocks;
import com.antcolonies.savanna.registry.SteppeTreeBlocks;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.acacia.AcaciaTiles;
import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.tree.cube.CubeKind;
import com.antcolonies.savanna.tree.cube.CubeTree;
import com.antcolonies.savanna.tree.cube.RockRoots;
import com.antcolonies.savanna.tree.river.RiverTreeShape.Form;
import com.antcolonies.savanna.tree.river.RiverTreeShape.Leaf;
import com.antcolonies.savanna.tree.river.RiverTreeShape.Shape;
import com.antcolonies.savanna.tree.river.RiverTreeShape.Tree;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.Long2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongRBTreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The highland rivers' five trees ({@link RiverTreeShape}) as the game's blocks, for the tree book, new land and the command.
 *
 * @param blocks its blocks
 * @param roots  its roots over an edge of rock (Neon's card: a waterberry's grip the ledge by a fall), or null
 */
public record RiverTreePlacer(Tree tree, SteppeTreeBlocks.Kind blocks, @Nullable RockRoots roots) implements CubeKind {
    public static final RiverTreePlacer WILLOW = new RiverTreePlacer(Tree.RIVER_WILLOW, RiverTreeBlocks.RIVER_WILLOW, null);
    public static final RiverTreePlacer WATERBERRY = new RiverTreePlacer(Tree.WATERBERRY, RiverTreeBlocks.WATERBERRY,
            new RockRoots(() -> RiverTreeBlocks.WATERBERRY.limb().get(), 0, (seed, age, dice) -> age < RiverTreeShape.SAPLING_END ? 1 : 2 + dice.nextInt(2),
                    (seed, age) -> RiverTreeShape.at(Tree.WATERBERRY, seed, age).wood()));
    public static final RiverTreePlacer OLIVE = new RiverTreePlacer(Tree.WILD_OLIVE, RiverTreeBlocks.WILD_OLIVE, null);
    public static final RiverTreePlacer BUSHWILLOW = new RiverTreePlacer(Tree.RIVER_BUSHWILLOW, RiverTreeBlocks.RIVER_BUSHWILLOW, null);
    public static final RiverTreePlacer FEVER_TREE = new RiverTreePlacer(Tree.FEVER_TREE, RiverTreeBlocks.FEVER_TREE, null);
    /** The barks' tile numbers in the limbs' models (the acacias' own number for dead wood, so it chars as theirs). */
    private static final int BARK = 0, DEAD_BARK = AcaciaTiles.DEAD_SILVER;
    /** Round a dead one lie this many of its branches, so far off (as the corkwood's). */
    private static final int BRANCHES_LEAST = 2, BRANCHES_MOST = 3;
    private static final double BRANCHES_FROM = 1.5, BRANCHES_TO = 3.8;

    @Override
    public String name() {
        return tree.kind;
    }

    @Override
    public TreePlacer.Placed placed(long seed, double age, TreeStage stage) {
        if (age < TreeLife.YOUNG) {
            return CubeTree.placed(new int[1], new int[1], new int[1], new BlockState[] {seedling().defaultBlockState()}, null, null);
        }
        if (stage == TreeStage.FALLEN) {
            CubeTree.Fallen fallen = RiverTreeShape.fallen(tree, seed, age);
            Direction way = fallen.way();
            return CubeTree.blocks(fallen.log(), fallen.stump(), way.getStepX(), way.getStepZ(), limb().defaultBlockState(),
                    age >= TreeShapes.GROWN && RiverTreeShape.form(seed) == Form.DEAD ? DEAD_BARK : BARK);
        }
        return placed(RiverTreeShape.at(tree, seed, age));
    }

    /** A tree as it stands. */
    private TreePlacer.Placed placed(Shape shape) {
        Long2ObjectRBTreeMap<LimbCubes.Builder> wood = new Long2ObjectRBTreeMap<>();
        shape.wood().forEach((long c) -> CubeTree.put(wood, c, shape.dead() ? DEAD_BARK : BARK));
        LongRBTreeSet all = new LongRBTreeSet(wood.keySet());
        all.addAll(shape.leaves().keySet());
        all.addAll(shape.hanging());
        int n = all.size(), i = 0;
        int[] xs = new int[n], ys = new int[n], zs = new int[n];
        BlockState[] states = new BlockState[n];
        LimbCubes[] cubes = new LimbCubes[n];
        for (long at : all) {
            xs[i] = BlockPos.getX(at);
            ys[i] = BlockPos.getY(at);
            zs[i] = BlockPos.getZ(at);
            Leaf leaf = shape.leaves().get(at);
            LimbCubes.Builder of = wood.get(at);
            cubes[i] = of == null ? null : of.build();
            states[i++] = of != null ? limb().defaultBlockState().setValue(AcaciaLimbBlock.LEAF, leaf == null ? AcaciaLimbBlock.Leaf.NONE
                    : switch (leaf) {
                        case ODD -> AcaciaLimbBlock.Leaf.TOP;
                        case MAIN -> AcaciaLimbBlock.Leaf.MID;
                        case SHADE -> AcaciaLimbBlock.Leaf.SHADE;
                    })
                    : leaf == null ? RiverTreeBlocks.RIVER_WILLOW_DRAPE.get().defaultBlockState().setValue(WillowDrapeBlock.TIP, !shape.hanging().contains(BlockPos.offset(at, Direction.DOWN)))
                    : leaves().defaultBlockState().setValue(AcaciaLeavesBlock.TONE, switch (leaf) {
                        case ODD -> AcaciaLeavesBlock.Tone.TOP;
                        case MAIN -> AcaciaLeavesBlock.Tone.MID;
                        case SHADE -> AcaciaLeavesBlock.Tone.SHADE;
                    });
        }
        return CubeTree.placed(xs, ys, zs, states, cubes, null);
    }

    @Override
    public LongOpenHashSet held(long seed, double age) {
        return RiverTreeShape.held(tree, seed, age);
    }

    /** Round a dead one some of its branches; a waterberry's roots over the edge it stands by. */
    @Override
    public TreePlacer.Placed litter(long seed, double age, BlockPos foot, TreePlacer.Ground ground) {
        CubeTree.Loose round = new CubeTree.Loose(placed(seed, age, TreeStage.LIVING));
        if (age >= TreeShapes.GROWN && RiverTreeShape.form(seed) == Form.DEAD) {
            Random r = TreeLife.dice(seed, -524);
            for (int i = BRANCHES_LEAST + r.nextInt(BRANCHES_MOST - BRANCHES_LEAST + 1); i > 0; i--) {
                round.drop(r, BRANCHES_FROM, BRANCHES_TO, fallenBranch());
            }
        }
        LongOpenHashSet over = roots == null ? new LongOpenHashSet() : roots.cells(seed, age, new RockRoots.Rock() {
            @Override
            public boolean open(int x, int y, int z) {
                return foot.getY() + y >= ground.freeY(foot.getX() + x, foot.getZ() + z);
            }

            @Override
            public boolean whole(int x, int y, int z) {
                return !open(x, y, z) && !ground.wet(foot.getX() + x, foot.getZ() + z); // (no root lies on the water)
            }
        });
        return round.lay(over.isEmpty() ? null : roots.placed(over), foot, ground);
    }

    @Override
    public void grown(ServerLevel level, BlockPos foot, long seed, double age) {
        if (roots != null && age >= TreeLife.YOUNG) {
            LongOpenHashSet over = roots.cells(seed, age, roots.world(level, foot));
            if (!over.isEmpty()) {
                TreePlacer.place(level, roots.placed(over), foot, BoundingBox.infinite(), Block.UPDATE_ALL);
            }
            roots.meet(level, foot, placed(seed, age, TreeStage.LIVING));
        }
    }

    @Override
    public long growing(long number) {
        return RiverTreeShape.growing(number);
    }

    @Override
    public TreeStage stands(long seed) {
        return RiverTreeShape.form(seed) == Form.DEAD ? TreeStage.SHED : TreeStage.LIVING;
    }

    @Override
    public Block limb() {
        return blocks.limb().get();
    }

    @Override
    public Block leaves() {
        return blocks.leaves().get();
    }

    @Override
    public Block seedling() {
        return blocks.seedling().get();
    }

    @Override
    public BlockState fallenBranch() {
        return blocks.fallenBranch().get().defaultBlockState();
    }

    @Override
    public BlockState wood(boolean dead) {
        return (dead ? blocks.deadWood() : blocks.log()).get().defaultBlockState();
    }
}
