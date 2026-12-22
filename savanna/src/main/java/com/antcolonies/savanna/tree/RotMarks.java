package com.antcolonies.savanna.tree;

import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.registry.TreeBlocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Heart rot marks on a trunk's bark (dead wood for the raids, part 4, the looks picked by the user 2026-10-26): a log
 * may be spore-dusted (under a grown bracket) or the wound (where the rot got in). A marked log is the same wood as its
 * plain log for everything else: the tree's own block when it grows, dies, burns or falls ({@code TreePlacer.same}),
 * and when its wood changes (a living log turning bleached as the tree dies, or charred in a fire) the mark goes with it.
 * A new acacia's living trunk keeps its mark in its own block ({@code AcaciaTrunkBlock.ROT}, the remake's step 7); its
 * dead trunk takes none (Neon painted the marks on the living bark), so the mark goes as the tree dies.
 */
public final class RotMarks {
    public enum Mark { SPORES, WOUND }

    private RotMarks() {
    }

    /** The plain log a marked one marks; the block itself if it is not marked. */
    public static Block base(Block b) {
        for (TreeBlocks.RotBark r : TreeBlocks.ROT_BARKS) {
            if (b == r.spores().get() || b == r.wound().get()) {
                return r.base().get();
            }
        }
        return b;
    }

    /** The mark on this block, or null. */
    public static Mark mark(Block b) {
        for (TreeBlocks.RotBark r : TreeBlocks.ROT_BARKS) {
            if (b == r.spores().get()) {
                return Mark.SPORES;
            }
            if (b == r.wound().get()) {
                return Mark.WOUND;
            }
        }
        return null;
    }

    /** This plain log with a mark; null if that log takes no marks. */
    public static Block marked(Block base, Mark mark) {
        for (TreeBlocks.RotBark r : TreeBlocks.ROT_BARKS) {
            if (base == r.base().get()) {
                return mark == Mark.SPORES ? r.spores().get() : r.wound().get();
            }
        }
        return null;
    }

    /** A plain log state given a mark (its axis and other properties kept); null if it is marked already or takes none. */
    public static BlockState marked(BlockState plain, Mark mark) {
        if (plain.hasProperty(AcaciaTrunkBlock.ROT)) {
            return plain.getValue(AcaciaTrunkBlock.ROT) != AcaciaTrunkBlock.Rot.NONE ? null : plain.setValue(AcaciaTrunkBlock.ROT, rot(mark));
        }
        if (mark(plain.getBlock()) != null) {
            return null;
        }
        Block m = marked(plain.getBlock(), mark);
        return m == null ? null : m.withPropertiesOf(plain);
    }

    /** The mark on a block in the world (a new acacia's trunk's own, or today's marked logs'), or null. */
    public static Mark mark(BlockState state) {
        if (state.hasProperty(AcaciaTrunkBlock.ROT)) {
            return switch (state.getValue(AcaciaTrunkBlock.ROT)) {
                case SPORES -> Mark.SPORES;
                case WOUND -> Mark.WOUND;
                default -> null;
            };
        }
        return mark(state.getBlock());
    }

    private static AcaciaTrunkBlock.Rot rot(Mark mark) {
        return mark == Mark.SPORES ? AcaciaTrunkBlock.Rot.SPORES : AcaciaTrunkBlock.Rot.WOUND;
    }

    /** {@code state}, the tree's new block where {@code there} stands: with {@code there}'s mark on it if it takes one. */
    public static BlockState keep(BlockState there, BlockState state) {
        if (there.hasProperty(AcaciaTrunkBlock.ROT) || state.hasProperty(AcaciaTrunkBlock.ROT)) {
            Mark m = mark(there);
            return m != null && state.hasProperty(AcaciaTrunkBlock.ROT) ? state.setValue(AcaciaTrunkBlock.ROT, rot(m)) : state;
        }
        Mark mark = mark(there.getBlock());
        if (mark == null) {
            return state;
        }
        Block m = marked(base(state.getBlock()), mark);
        return m == null ? state : m.withPropertiesOf(state);
    }
}
