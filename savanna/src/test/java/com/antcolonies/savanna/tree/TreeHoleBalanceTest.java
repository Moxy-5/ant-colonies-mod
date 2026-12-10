package com.antcolonies.savanna.tree;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.TreePlacer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/**
 * The tree holes in new land, the balance (the tree holes' plan {@code docs/plans/tree-holes.md}, step 2): where holes fit
 * in each kind of tree by age and stage, and over new land's own spread of big trees how many have holes, how many holes,
 * how high, and how many a hive takes. Written to {@code build/tree_hole_balance.txt} (in the JUnit game folder).
 *
 * <p>The targets (the plan, set before measuring): (a) a free hole within the moth's reach (64 blocks) of 2 random spots in
 * 3, (b) most wild hives in holes, (c) about as many hives as before. (b) and the share of holes the hives take are step
 * 4's to set; here they are measured and reported. Measured 2026-12-09: 17% of big trees with holes (the thick-trunked
 * camel thorns and baobabs, and dead snags; an umbrella thorn's trunk is too thin for one till it is ancient), a free
 * hole within 64 blocks of a third of spots and within 112 of 2 in 3: the moth's reach is set at 112 for step 5. The density of big trees, about {@link #BIG_TREES_A_KM2} a square
 * kilometre, is the plan's count from the maps.
 */
public class TreeHoleBalanceTest {
    /** Big trees a square kilometre of woodland (the plan's count: 95 grown, 16 ancient, 43 dead acacias, 17 baobabs). */
    static final double BIG_TREES_A_KM2 = 171;
    /** The moth's reach for a hole (the plan's step 5, to start). */
    static final double MOTH_REACH = 64;
    /** New land's big trees' kinds ({@code KINDS}). */
    static final String[] KINDS = {"umbrella_thorn_v2", "camel_thorn_v2", "baobab"};

    @Test
    void placesByKindAndAge() throws java.io.IOException {
        StringBuilder out = new StringBuilder("Places a hole fits, 30 trees each (trees with a place, places a tree, lowest lower block):\n");
        for (String kind : KINDS) {
            for (double age : new double[] {0.5, 0.6, 0.8, 1.0, 1.1, 1.25}) {
                out.append(placesLine(kind, age, TreeStage.LIVING));
            }
            for (TreeStage dead : TreePlacer.kind(kind).isBaobab() ? new TreeStage[] {TreeStage.SLUMP}
                    : new TreeStage[] {TreeStage.SNAG, TreeStage.MUD, TreeStage.SHED}) {
                out.append(placesLine(kind, 0.9, dead));
            }
        }
        out.append(newLand());
        Files.writeString(Path.of("build/tree_hole_balance.txt"), out.toString());
    }

    private static String placesLine(String kind, double age, TreeStage stage) {
        int n = 30, with = 0, places = 0, lowest = 0;
        for (long seed = 1; seed <= n; seed++) {
            List<TreeHoles.Place> p = TreeHoles.places(TreePlacer.placed(kind, seed, age, stage));
            if (!p.isEmpty()) {
                with++;
                places += p.size();
                lowest += p.get(0).upper().getY() - 1;
            }
        }
        return String.format("  %s %.2f %s: %d of %d, %.1f places, lowest %.1f up%n", kind, age, stage.id, with, n,
                with == 0 ? 0.0 : (double) places / with, with == 0 ? 0.0 : (double) lowest / with);
    }

    /** New land's own spread of big trees: their holes, and the hives. */
    private static String newLand() {
        RandomSource random = RandomSource.create(20261209L);
        int n = 500, withHoles = 0, holes = 0, rolled = 0, hollows = 0, inHoles = 0, height = 0;
        int[] byKind = new int[KINDS.length], byKindWith = new int[KINDS.length];
        int living = 0, livingWith = 0, dead = 0, deadWith = 0;
        for (int i = 0; i < n; i++) {
            GiantTreeStructure.Pick pick = GiantTreeStructure.pick("big", random);
            TreePlacer.Placed tree = TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
            List<TreeHoles.Place> h = TreeHoles.newLand(pick, tree);
            int k = List.of(KINDS).indexOf(pick.kind());
            byKind[k]++;
            boolean alive = pick.stage() == TreeStage.LIVING;
            living += alive ? 1 : 0;
            dead += alive ? 0 : 1;
            if (!h.isEmpty()) {
                withHoles++;
                byKindWith[k]++;
                holes += h.size();
                livingWith += alive ? 1 : 0;
                deadWith += alive ? 0 : 1;
                for (TreeHoles.Place p : h) {
                    height += p.upper().getY() - 1;
                }
            }
            // the hive, as new land rolls it (a foot of its own for the dice)
            net.minecraft.core.BlockPos foot = new net.minecraft.core.BlockPos(i * 97, 64, i * 31);
            com.antcolonies.savanna.worldgen.WildHives.Site site = com.antcolonies.savanna.worldgen.WildHives.planned(pick, tree, foot, h);
            if (site != null) {
                rolled++;
                if (site.kind() != com.antcolonies.savanna.worldgen.WildHives.Kind.HANGING) {
                    hollows++;
                    inHoles += !h.isEmpty() && site.at().equals(h.get(0).upper()) ? 1 : 0;
                }
            }
        }
        double holesA = (double) holes / n, freeA = (double) (holes - inHoles) / n;
        double freePerBlock = BIG_TREES_A_KM2 * freeA / 1_000_000;
        double near = within(freePerBlock, MOTH_REACH);
        StringBuilder out = new StringBuilder(String.format("%nNew land, %d big trees by its own dice:%n", n));
        for (int k = 0; k < byKind.length; k++) {
            out.append(String.format("  %s: %d of %d with holes%n", KINDS[k], byKindWith[k], byKind[k]));
        }
        out.append(String.format("  living: %d of %d with holes; dead standing or lying: %d of %d%n", livingWith, living, deadWith, dead));
        out.append(String.format("  %d trees with holes (%.0f%%), %d holes (%.2f a big tree), lower block %.1f up on average%n",
                withHoles, 100.0 * withHoles / n, holes, holesA, holes == 0 ? 0.0 : (double) height / holes));
        out.append(String.format("  hives: %d rolled, %d hollows, %d of them in the tree's hole; %d holes left free (%.2f a big tree)%n",
                rolled, hollows, inHoles, holes - inHoles, freeA));
        out.append(String.format("  at %.0f big trees a square km: %.0f trees with holes, %.0f free holes a square km; a free hole within %.0f"
                        + " blocks of %.0f%% of spots (target 67%%)%n", BIG_TREES_A_KM2, BIG_TREES_A_KM2 * withHoles / n, BIG_TREES_A_KM2 * freeA,
                MOTH_REACH, 100 * near));
        out.append(String.format("  (a free hole within 96 blocks of %.0f%%, within 112 of %.0f%%, within 128 of %.0f%%)%n",
                100 * within(freePerBlock, 96), 100 * within(freePerBlock, 112), 100 * within(freePerBlock, 128)));
        // what was measured on 2026-12-09 (17% of big trees with holes, 0.17 free holes a big tree) holds within reason
        assertTrue(withHoles * 8 >= n, "only " + withHoles + " of " + n + " big trees have a hole");
        assertTrue(within(freePerBlock, 112) >= 0.6, "a free hole within 112 blocks of only " + Math.round(100 * within(freePerBlock, 112)) + "% of spots");
        return out.toString();
    }

    /** The share of random spots with a free hole within {@code reach}, holes scattered at {@code perBlock} a square block. */
    private static double within(double perBlock, double reach) {
        return 1 - Math.exp(-perBlock * Math.PI * reach * reach);
    }
}
