package com.antcolonies.savanna.tree.leadwood;

import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.cube.CubeTree;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** A dead leadwood's cubes ({@link LeadwoodShape}) as the game's blocks, for the dead forest ({@code worldgen/DeadForestFeature}) and the tree book. */
public final class LeadwoodPlacer {
    /** The kind's name in the tree book ({@code data/antcolonies/tree_kind/leadwood.json}). */
    public static final String KIND = "leadwood";

    private LeadwoodPlacer() {
    }

    /** The tree of this seed as the tree book keeps it: standing at any stage but the fallen one. */
    public static TreePlacer.Placed placed(long seed, TreeStage stage) {
        if (stage != TreeStage.FALLEN) {
            return blocks(LeadwoodShape.grown(LeadwoodShape.form(seed), seed), null, 0, 0);
        }
        CubeTree.Fallen fallen = LeadwoodShape.fallen(seed);
        Direction way = fallen.way();
        return blocks(fallen.log(), fallen.stump(), way.getStepX(), way.getStepZ());
    }

    /** A trunk lying in new land, dead and down for centuries (it goes into no book: nothing ever happens to it). */
    public static TreePlacer.Placed trunk(long seed) {
        double az = LeadwoodShape.lies(seed);
        return blocks(LeadwoodShape.grown(LeadwoodShape.Form.TRUNK, seed), null, Math.cos(az), Math.sin(az));
    }

    private static TreePlacer.Placed blocks(LongOpenHashSet cells, LongOpenHashSet stump, double dx, double dz) {
        return CubeTree.blocks(cells, stump, dx, dz, LeadwoodBlocks.LIMB.get().defaultBlockState(), 0);
    }
}
