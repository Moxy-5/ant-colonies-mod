package com.antcolonies.savanna.tree.shepherd;

import java.util.Random;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.ShepherdLimbBlock;
import com.antcolonies.savanna.block.ground.Turf;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.ShepherdBlocks;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.acacia.AcaciaTiles;
import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.tree.cube.CubeTree;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.Long2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.longs.LongRBTreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** A shepherd's tree ({@link ShepherdShape}) as the game's blocks, for the tree book, new land and the command. */
public final class ShepherdPlacer {
    /** The kind's name in the tree book ({@code data/antcolonies/tree_kind/shepherds_tree.json}). */
    public static final String KIND = "shepherds_tree";
    /** The barks' tile numbers in {@code models/block/shepherds_tree_limb.json} (Neon's: the acacias' own number for dead wood, so it chars as theirs). */
    private static final int BARK = 0, ANCIENT_BARK = 3, DEAD_BARK = AcaciaTiles.DEAD_SILVER;
    /** The bare ring of worn earth at its foot: how far out it reaches on the whole, and how far its edge wanders (Neon's page). */
    private static final double RING = 2.25, WANDERS = 0.55;
    /** The most the ring reaches out, in blocks (a tree's piece of new land takes it in). */
    public static final int RING_REACH = 2;
    /** Round a dead one lie this many of its branches, so far off (Neon's card: 2 to 4). */
    private static final int BRANCHES_LEAST = 2, BRANCHES_MOST = 4;
    private static final double BRANCHES_FROM = 1.5, BRANCHES_TO = 3.8;

    private ShepherdPlacer() {
    }

    /** The stage the tree of this seed stands in, in new land and by the command. */
    public static TreeStage stands(long seed) {
        return ShepherdShape.dead(seed) ? TreeStage.SHED : TreeStage.LIVING;
    }

    /** The leaf block drawn round a limb of a shepherd's tree that grows through its leaves (null: no leaf, or another tree's limb). */
    public static @Nullable BlockState leafOf(BlockState limb) {
        if (!(limb.getBlock() instanceof ShepherdLimbBlock)) {
            return null;
        }
        return switch (limb.getValue(AcaciaLimbBlock.LEAF)) {
            case TOP -> leaf(AcaciaLeavesBlock.Tone.TOP);
            case MID -> leaf(AcaciaLeavesBlock.Tone.MID);
            case SHADE -> leaf(AcaciaLeavesBlock.Tone.SHADE);
            default -> null;
        };
    }

    private static BlockState leaf(AcaciaLeavesBlock.Tone tone) {
        return ShepherdBlocks.LEAVES.get().defaultBlockState().setValue(AcaciaLeavesBlock.TONE, tone);
    }

    private static int bark(ShepherdShape.Form form, boolean dead) {
        return dead ? DEAD_BARK : form == ShepherdShape.Form.ANCIENT ? ANCIENT_BARK : BARK;
    }

    /**
     * The tree of this seed as the tree book keeps it: a seedling, then standing as it looks at its age, green or (grown)
     * a bleached snag, at any stage but the fallen one, then its bare wood lying.
     */
    public static TreePlacer.Placed placed(long seed, double age, TreeStage stage) {
        if (age < TreeLife.YOUNG) {
            return CubeTree.placed(new int[1], new int[1], new int[1], new BlockState[] {ShepherdBlocks.SEEDLING.get().defaultBlockState()}, null, null);
        }
        if (stage == TreeStage.FALLEN) {
            CubeTree.Fallen fallen = ShepherdShape.fallen(seed, age);
            Direction way = fallen.way();
            return CubeTree.blocks(fallen.log(), fallen.stump(), way.getStepX(), way.getStepZ(), ShepherdBlocks.LIMB.get().defaultBlockState(),
                    bark(ShepherdShape.form(seed), age >= TreeShapes.GROWN && ShepherdShape.dead(seed)));
        }
        return placed(ShepherdShape.at(seed, age));
    }

    /** A tree as it stands. */
    public static TreePlacer.Placed placed(ShepherdShape.Tree tree) {
        Long2ObjectRBTreeMap<LimbCubes.Builder> wood = new Long2ObjectRBTreeMap<>();
        int bark = bark(tree.form(), tree.dead());
        tree.wood().forEach((long c) -> CubeTree.put(wood, c, bark));
        LongRBTreeSet all = new LongRBTreeSet(wood.keySet());
        all.addAll(tree.leaves().keySet());
        int n = all.size(), i = 0;
        int[] xs = new int[n], ys = new int[n], zs = new int[n];
        BlockState[] states = new BlockState[n];
        LimbCubes[] cubes = new LimbCubes[n];
        BlockState limb = ShepherdBlocks.LIMB.get().defaultBlockState();
        for (long at : all) {
            xs[i] = BlockPos.getX(at);
            ys[i] = BlockPos.getY(at);
            zs[i] = BlockPos.getZ(at);
            ShepherdShape.Leaf leaf = tree.leaves().get(at);
            LimbCubes.Builder of = wood.get(at);
            cubes[i] = of == null ? null : of.build();
            states[i++] = of != null ? limb.setValue(AcaciaLimbBlock.LEAF, leaf == null ? AcaciaLimbBlock.Leaf.NONE
                    : switch (leaf) {
                        case FLUSH -> AcaciaLimbBlock.Leaf.TOP;
                        case MAIN -> AcaciaLimbBlock.Leaf.MID;
                        case SHADE -> AcaciaLimbBlock.Leaf.SHADE;
                    })
                    : leaf(switch (leaf) {
                        case FLUSH -> AcaciaLeavesBlock.Tone.TOP;
                        case MAIN -> AcaciaLeavesBlock.Tone.MID;
                        case SHADE -> AcaciaLeavesBlock.Tone.SHADE;
                    });
        }
        return CubeTree.placed(xs, ys, zs, states, cubes, null);
    }

    /** What lies round a dead one, on the land given: some of its branches, bleached as it is. Nothing lies round a green one. */
    public static TreePlacer.Placed litter(long seed, BlockPos foot, TreePlacer.Ground ground) {
        CubeTree.Loose round = new CubeTree.Loose(placed(seed, TreeShapes.GROWN, TreeStage.LIVING));
        if (ShepherdShape.dead(seed)) {
            Random r = TreeLife.dice(seed, -404);
            for (int i = BRANCHES_LEAST + r.nextInt(BRANCHES_MOST - BRANCHES_LEAST + 1); i > 0; i--) {
                round.drop(r, BRANCHES_FROM, BRANCHES_TO, ShepherdBlocks.FALLEN_BRANCH.get().defaultBlockState());
            }
        }
        return round.lay(null, foot, ground);
    }

    /**
     * Wears the turf at a tree's foot down to a small ragged ring of ochre earth (Neon's page; real: what rests in its
     * shade tramples and browses it bare), the part of it inside {@code box}.
     */
    public static void ring(LevelAccessor level, BlockPos foot, BoundingBox box, int flags) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -RING_REACH; dx <= RING_REACH; dx++) {
            for (int dz = -RING_REACH; dz <= RING_REACH; dz++) {
                int x = foot.getX() + dx, z = foot.getZ() + dz;
                double edge = (ShepherdShape.hash(x * 11, z * 13) - 0.5) * 2 * WANDERS;
                if (Math.hypot(dx, dz) + edge >= RING || !box.isInside(at.set(x, foot.getY(), z))) {
                    continue;
                }
                for (int y = foot.getY() + 1; y >= foot.getY() - 2; y--) {
                    if (!Turf.is(level.getBlockState(at.set(x, y, z)))) {
                        continue;
                    }
                    for (int up = 2; up >= 1; up--) { // (the tuft on it, its upper half first)
                        BlockState over = level.getBlockState(at.set(x, y + up, z));
                        if (!over.isAir() && over.canBeReplaced() && over.getFluidState().isEmpty()) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), flags);
                        }
                    }
                    level.setBlock(at.set(x, y, z), GroundBlocks.OCHRE_EARTH.get().defaultBlockState(), flags);
                    break;
                }
            }
        }
    }
}
