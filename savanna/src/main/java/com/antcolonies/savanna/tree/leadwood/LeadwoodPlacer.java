package com.antcolonies.savanna.tree.leadwood;

import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.cube.CubeTree;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** A dead leadwood's cubes ({@link LeadwoodShape}) as the game's blocks, for the tree book, new land and the command. */
public final class LeadwoodPlacer {
    /** The kind's name in the tree book ({@code data/antcolonies/tree_kind/leadwood.json}). */
    public static final String KIND = "leadwood";

    private LeadwoodPlacer() {
    }

    /** The tree of this seed as the tree book keeps it: standing at any stage but the fallen one. */
    public static TreePlacer.Placed placed(long seed, TreeStage stage) {
        if (stage != TreeStage.FALLEN) {
            return blocks(LeadwoodShape.grown(LeadwoodShape.standing(seed), seed), null, 0, 0);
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

    /** How many curls of shed bark lie round a leadwood's foot at most, how far off, and the chance and place of an old stump (my picks, after Neon's page). */
    private static final int CURLS = 3, CURLS_OFF = 3, STUMP_FROM = 4, STUMP_TO = 8;
    private static final double STUMP_CHANCE = 0.3;

    /**
     * What lies round a leadwood of new land, on the land given: curls of its shed bark near the foot, at times the stump of
     * a tree long gone some blocks off; {@code lies}: the lying trunk itself too ({@link #trunk}, laid with what lies, as it
     * goes into no book).
     */
    public static TreePlacer.Placed litter(long seed, boolean lies, BlockPos foot, TreePlacer.Ground ground) {
        java.util.Random r = com.antcolonies.savanna.tree.TreeLife.dice(seed, -301);
        TreePlacer.Placed tree = lies ? trunk(seed) : null;
        CubeTree.Loose round = new CubeTree.Loose(lies ? tree : placed(seed, TreeStage.SHED));
        for (int i = 1 + r.nextInt(CURLS); i > 0; i--) {
            round.drop(r, 1.5, CURLS_OFF, LeadwoodBlocks.BARK_CURLS.get().defaultBlockState());
        }
        if (r.nextDouble() < STUMP_CHANCE) {
            round.drop(r, STUMP_FROM, STUMP_TO, LeadwoodBlocks.DEAD_STUMP.get().defaultBlockState());
        }
        return round.lay(tree, foot, ground);
    }

    private static TreePlacer.Placed blocks(LongOpenHashSet cells, LongOpenHashSet stump, double dx, double dz) {
        return CubeTree.blocks(cells, stump, dx, dz, LeadwoodBlocks.LIMB.get().defaultBlockState(), 0);
    }
}
