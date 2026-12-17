package com.antcolonies.savanna.tree.cube;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.GrownLimbBlock;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.river.RiverTreePlacer;
import com.antcolonies.savanna.tree.shepherd.ShepherdPlacer;
import com.antcolonies.savanna.tree.steppe.SteppeTreePlacer;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the tree book, new land and the falling tree ask of a kind of tree made whole of cubes ({@link CubeTree}) that grows
 * up from a seedling: the shepherd's tree, the steppe's corkwood and rock fig, the highland rivers' five, one row each in {@link Kinds}. Past its young look
 * such a tree stands as long as nothing cuts it ({@code Forest.Tree#stays}).
 */
public interface CubeKind {
    /** In a class of its own: loading a kind loads this interface first, before the kind is there to be listed. */
    final class Kinds {
        private static final List<CubeKind> ALL = List.of(ShepherdPlacer.TREE, SteppeTreePlacer.CORKWOOD, SteppeTreePlacer.ROCK_FIG,
                RiverTreePlacer.WILLOW, RiverTreePlacer.WATERBERRY, RiverTreePlacer.OLIVE, RiverTreePlacer.BUSHWILLOW, RiverTreePlacer.FEVER_TREE);

        private Kinds() {
        }
    }

    /** Every kind. */
    static List<CubeKind> all() {
        return Kinds.ALL;
    }

    /** Its name in the tree book ({@code data/antcolonies/tree_kind}). */
    String name();

    /** Its form in that file. */
    default String form() {
        return name();
    }

    /** The tree of this number as the book keeps it at an age and a stage. */
    TreePlacer.Placed placed(long seed, double age, TreeStage stage);

    /** The cells of its trunk it hangs by ({@link CubeTree#held}). */
    LongOpenHashSet held(long seed, double age);

    /** What lies round one of new land of this age, on the land given. */
    TreePlacer.Placed litter(long seed, double age, BlockPos foot, TreePlacer.Ground ground);

    /** A number like this one whose tree can grow up from a seedling. */
    long growing(long number);

    /** The stage the tree of this number stands in, in new land. */
    TreeStage stands(long seed);

    /** The tree of this number stands in the world as it is at this age, its shape just put there ({@code Forest}): what it does to the land round it. */
    default void grown(ServerLevel level, BlockPos foot, long seed, double age) {
    }

    Block limb();

    Block leaves();

    Block seedling();

    BlockState fallenBranch();

    /** A block of its wood, living or dead: what a thick piece gives, and what the falling tree's pieces are drawn in. */
    BlockState wood(boolean dead);

    /** The kind drawn in this form, or null: no tree of cubes that grows up. */
    static @Nullable CubeKind drawn(String form) {
        for (CubeKind kind : all()) {
            if (kind.form().equals(form)) {
                return kind;
            }
        }
        return null;
    }

    /** The kind whose wood, leaf or seedling a block is, or null. */
    static @Nullable CubeKind of(BlockState state) {
        for (CubeKind kind : all()) {
            if (state.is(kind.limb()) || state.is(kind.leaves()) || state.is(kind.seedling())) {
                return kind;
            }
        }
        return null;
    }

    /** The leaf block drawn round a limb that grows through its tree's leaves (null: no leaf, or another tree's limb). */
    static @Nullable BlockState leafOf(BlockState limb) {
        if (!(limb.getBlock() instanceof GrownLimbBlock)) {
            return null;
        }
        AcaciaLeavesBlock.Tone tone = switch (limb.getValue(AcaciaLimbBlock.LEAF)) {
            case TOP -> AcaciaLeavesBlock.Tone.TOP;
            case MID -> AcaciaLeavesBlock.Tone.MID;
            case SHADE -> AcaciaLeavesBlock.Tone.SHADE;
            default -> null;
        };
        return tone == null ? null : of(limb).leaves().defaultBlockState().setValue(AcaciaLeavesBlock.TONE, tone);
    }
}
