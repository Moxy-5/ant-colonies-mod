package com.antcolonies.savanna.tree.steppe;

import java.util.Random;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.registry.SteppeTreeBlocks;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.acacia.AcaciaTiles;
import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.tree.cube.CubeKind;
import com.antcolonies.savanna.tree.cube.CubeTree;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Leaf;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Shape;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Tree;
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
 * The corkwood and the rock fig ({@link SteppeTreeShape}) as the game's blocks, for the tree book, new land and the command.
 *
 * @param name   the kind's name in the tree book, and its form there ({@code data/antcolonies/tree_kind})
 * @param blocks its blocks
 */
public record SteppeTreePlacer(Tree tree, String name, SteppeTreeBlocks.Kind blocks) implements CubeKind {
    public static final SteppeTreePlacer CORKWOOD = new SteppeTreePlacer(Tree.CORKWOOD, Tree.CORKWOOD.kind, SteppeTreeBlocks.CORKWOOD);
    public static final SteppeTreePlacer ROCK_FIG = new SteppeTreePlacer(Tree.ROCK_FIG, Tree.ROCK_FIG.kind, SteppeTreeBlocks.ROCK_FIG);
    /** The barks' tile numbers in the limbs' models (Neon's: the acacias' own number for dead wood, so it chars as theirs). */
    private static final int BARK = 0, ANCIENT_BARK = 3, DEAD_BARK = AcaciaTiles.DEAD_SILVER;
    /** Round a dead one lie this many of its branches, so far off (Neon's card: 2 or 3). */
    private static final int BRANCHES_LEAST = 2, BRANCHES_MOST = 3;
    private static final double BRANCHES_FROM = 1.5, BRANCHES_TO = 3.8;

    public static SteppeTreePlacer of(Tree tree) {
        return tree == Tree.CORKWOOD ? CORKWOOD : ROCK_FIG;
    }

    @Override
    public TreePlacer.Placed placed(long seed, double age, TreeStage stage) {
        if (age < TreeLife.YOUNG) {
            return CubeTree.placed(new int[1], new int[1], new int[1], new BlockState[] {seedling().defaultBlockState()}, null, null);
        }
        if (stage == TreeStage.FALLEN) {
            CubeTree.Fallen fallen = SteppeTreeShape.fallen(tree, seed, age);
            Direction way = fallen.way();
            return CubeTree.blocks(fallen.log(), fallen.stump(), way.getStepX(), way.getStepZ(), limb().defaultBlockState(),
                    bark(SteppeTreeShape.form(tree, seed), age >= TreeShapes.GROWN && SteppeTreeShape.dead(tree, seed)));
        }
        return placed(SteppeTreeShape.at(tree, seed, age));
    }

    private static int bark(SteppeTreeShape.Form form, boolean dead) {
        return dead ? DEAD_BARK : form == SteppeTreeShape.Form.ANCIENT ? ANCIENT_BARK : BARK;
    }

    /** A tree as it stands. */
    public TreePlacer.Placed placed(Shape shape) {
        Long2ObjectRBTreeMap<LimbCubes.Builder> wood = new Long2ObjectRBTreeMap<>();
        int bark = bark(shape.form(), shape.dead());
        shape.wood().forEach((long c) -> CubeTree.put(wood, c, bark));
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
                        case FLUSH -> AcaciaLimbBlock.Leaf.TOP;
                        case MAIN -> AcaciaLimbBlock.Leaf.MID;
                        case SHADE -> AcaciaLimbBlock.Leaf.SHADE;
                    })
                    : leaf == null ? SteppeTreeBlocks.ROCK_FIG_DRAPE.get().defaultBlockState()
                    : leaves().defaultBlockState().setValue(AcaciaLeavesBlock.TONE, switch (leaf) {
                        case FLUSH -> AcaciaLeavesBlock.Tone.TOP;
                        case MAIN -> AcaciaLeavesBlock.Tone.MID;
                        case SHADE -> AcaciaLeavesBlock.Tone.SHADE;
                    });
        }
        return CubeTree.placed(xs, ys, zs, states, cubes, null);
    }

    @Override
    public LongOpenHashSet held(long seed, double age) {
        return SteppeTreeShape.held(tree, seed, age);
    }

    /** Round a dead corkwood some of its branches; round a green tree nothing. */
    @Override
    public TreePlacer.Placed litter(long seed, double age, BlockPos foot, TreePlacer.Ground ground) {
        CubeTree.Loose round = new CubeTree.Loose(placed(seed, TreeShapes.GROWN, TreeStage.LIVING));
        if (SteppeTreeShape.dead(tree, seed)) {
            Random r = TreeLife.dice(seed, -504);
            for (int i = BRANCHES_LEAST + r.nextInt(BRANCHES_MOST - BRANCHES_LEAST + 1); i > 0; i--) {
                round.drop(r, BRANCHES_FROM, BRANCHES_TO, fallenBranch());
            }
        }
        return round.lay(null, foot, ground);
    }

    /** A fig sends its roots over the rock it stands on as it grows. */
    @Override
    public void grown(ServerLevel level, BlockPos foot, long seed, double age) {
        if (tree == Tree.ROCK_FIG && age >= TreeLife.YOUNG) {
            LongOpenHashSet roots = FigRoots.ROOTS.cells(seed, age, FigRoots.ROOTS.world(level, foot));
            if (!roots.isEmpty()) {
                TreePlacer.place(level, FigRoots.ROOTS.placed(roots), foot, BoundingBox.infinite(), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    public long growing(long number) {
        return SteppeTreeShape.growing(tree, number);
    }

    @Override
    public TreeStage stands(long seed) {
        return SteppeTreeShape.dead(tree, seed) ? TreeStage.SHED : TreeStage.LIVING;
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
