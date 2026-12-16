package com.antcolonies.savanna.tree;

import com.antcolonies.savanna.worldgen.SavannaRegion;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/**
 * Where each kind of tree may stand: the one place this is decided (floodplain trees, step 2, 2026-11-13,
 * {@code docs/plans/floodplain-trees.md}). The dry savanna trees (umbrella thorn, camel thorn, baobab) never stand on the
 * floodplain's greener ground (the user: "dry savanna trees no longer can grow on the greener dirt to make room for the new
 * trees"); the floodplain's own trees (the sycamore fig, {@code fig}, and the doum palm, {@code doum}; new land since step 7,
 * {@code worldgen/FloodplainTreeStructure}) stand only there. Real: the
 * acacias and the baobab are trees of the dry, well-drained savanna; by the rivers the wet ground belongs to the riverine
 * trees. Asked by new land's trees ({@code worldgen/GiantTreeStructure}), the seedlings after rain ({@link Forest#sproutIn})
 * and the trees new land puts on and by termite mounds ({@code colony/NewLandMounds}). A seedling a player plants grows
 * wherever it is put (my pick).
 *
 * <p>The drylands (the user, 2026-12-13: no umbrella or camel thorn on the deadwood flats, and so rare on the gold grass
 * plains "so 1 really sticks out in a big field"): {@link #mayStand} answers no on both, so whatever grows trees as the
 * woodland does leaves them bare. On the plains a tree stands only alone ({@link #alone}): new land's lone trees ({@code
 * GiantTreeStructure}, {@code lone}) and a seedling with no living tree for {@link Forest#LONE_ROOM} blocks round it. Only
 * the shepherd's trees stand thicker there ({@code GiantTreeStructure}, {@code shepherd}). In the red thornveld the mopanes are the
 * trees, over them a lone camel thorn or baobab here and there ({@link #overTheThornveld}).
 */
public final class TreeLands {
    private TreeLands() {
    }

    /** Whether a tree of this kind may stand (come up, be put in new land) on ground of this biome. */
    public static boolean mayStand(String kind, Holder<Biome> biome) {
        if (biome.is(com.antcolonies.savanna.worldgen.Drylands.DRYLANDS)) {
            return false;
        }
        boolean floodplain = biome.is(SavannaRegion.SAVANNA_FLOODPLAIN);
        return kind.equals("fig") || kind.equals("doum") ? floodplain : !floodplain;
    }

    /** Whether ground of this biome is the gold grass plain (the dry savanna), where a dry tree stands only alone, far from any other. */
    public static boolean alone(Holder<Biome> biome) {
        return biome.is(com.antcolonies.savanna.worldgen.Drylands.DRY_SAVANNA);
    }

    /**
     * Whether this kind is one of the red thornveld's lone giants ({@code worldgen/ThornveldTrees}) and the ground of this biome its
     * land: a camel thorn or a baobab, each far from the next ({@link Forest#THORNVELD_ROOM}), the mopanes under them.
     */
    public static boolean overTheThornveld(String kind, Holder<Biome> biome) {
        return biome.is(com.antcolonies.savanna.worldgen.Drylands.RED_THORNVELD) && (kind.equals("camel_thorn_v2") || kind.equals("baobab"));
    }

    /**
     * Whether this kind is the rocky steppe's one big tree and the ground of this biome its land ({@code worldgen/SteppeBaobabs}): a baobab
     * on the bare rock. Its other trees, the corkwood and the rock fig, stand by its kopjes ({@code worldgen/kopje/KopjeTrees}).
     */
    public static boolean overTheSteppe(String kind, Holder<Biome> biome) {
        return biome.is(com.antcolonies.savanna.worldgen.Drylands.ROCKY_STEPPE) && kind.equals("baobab");
    }

    /**
     * Whether ground of this biome is the savanna woodland, where the woodland's own plants grow (Neon's flowers and
     * bushes, {@code docs/plans/woodland-color.md} step 3). Every woodland thing is marked woodland from the day it is built
     * ({@code docs/plans/dry-savanna.md}): until the dry savanna is made the woodland is the whole savanna off the river and
     * its floodplain, so the dry savanna step changes only this. Not the red thornveld or the
     * rocky steppe: their bushes and flowers are their own.
     */
    public static boolean woodland(Holder<Biome> biome) {
        return com.antcolonies.savanna.worldgen.MudSites.grassLand(biome) && !biome.is(com.antcolonies.savanna.worldgen.Drylands.RED_THORNVELD)
                && !biome.is(com.antcolonies.savanna.worldgen.Drylands.ROCKY_STEPPE);
    }
}
