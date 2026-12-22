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
 * The tree holes in new land, the balance (the tree holes' plan {@code docs/plans/tree-holes.md}, steps 2 and 4): where
 * holes fit in each kind of tree by age and stage, and over new land's own spread of big trees how many have holes, how
 * many holes, how high, and (step 4) where the wild hives go and how many holes stay free for the moth. Written to
 * {@code build/tree_hole_balance.txt} (in the JUnit game folder).
 *
 * <p>The targets (the plan, set before measuring): (a) a free hole within the moth's reach of 2 random spots in 3, (b) most
 * wild hives in holes, (c) about as many hives as before. Step 2 measured (2026-12-09) 17% of big trees with holes (the
 * thick-trunked camel thorns and baobabs, and dead snags; an umbrella thorn's trunk is too thin for one till it is
 * ancient). Step 4 (2026-12-09) lays the land out ({@link #land}): every big living tree with a hole rolls a hive in it,
 * one with none a hanging comb one time in 5 ({@code WildHives.HOLE_ONE_IN}, {@code ONE_IN}); the hives kept 100 apart in
 * a random order as new land's chunks come, a hive taken away leaving its hole free. The density of big trees, about
 * {@link #BIG_TREES_A_KM2} a square kilometre, is the plan's count from the maps.
 */
public class TreeHoleBalanceTest {
    /** Big trees a square kilometre of woodland (the plan's count: 95 grown, 16 ancient, 43 dead acacias, 17 baobabs). */
    static final double BIG_TREES_A_KM2 = 171;
    /** The reaches the moth's could be, for a free hole (the plan's step 5 sets it). */
    static final int[] REACHES = {64, 96, 112, 128};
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
        out.append(land());
        Files.createDirectories(Path.of("build"));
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
        StringBuilder out = new StringBuilder(String.format("%nNew land, %d big trees by its own dice:%n", n));
        for (int k = 0; k < byKind.length; k++) {
            out.append(String.format("  %s: %d of %d with holes%n", KINDS[k], byKindWith[k], byKind[k]));
        }
        out.append(String.format("  living: %d of %d with holes; dead standing or lying: %d of %d%n", livingWith, living, deadWith, dead));
        out.append(String.format("  %d trees with holes (%.0f%%), %d holes (%.2f a big tree), lower block %.1f up on average%n",
                withHoles, 100.0 * withHoles / n, holes, (double) holes / n, holes == 0 ? 0.0 : (double) height / holes));
        out.append(String.format("  hives rolled: %d, %d of them hollows, %d in the tree's first hole%n", rolled, hollows, inHoles));
        // what was measured on 2026-12-09 (17% of big trees with holes) holds within reason
        assertTrue(withHoles * 8 >= n, "only " + withHoles + " of " + n + " big trees have a hole");
        // step 4: a hollow only ever in its tree's first hole
        assertTrue(hollows == inHoles, (hollows - inHoles) + " hollows of new land not in their tree's hole");
        return out.toString();
    }

    /** One big tree of the land laid out: where it stands, its holes, and the hive new land plans for it (or null). */
    private record Tree(int x, int z, List<TreeHoles.Place> holes, com.antcolonies.savanna.worldgen.WildHives.Site hive) {
    }

    /**
     * Step 4's measure: a few square kilometres of new land's big trees (a jittered grid at {@link #BIG_TREES_A_KM2} a
     * square km) with their holes and hives by new land's own dice; the living hives kept at least 100 apart in a random
     * order (as the hive book takes them in), a hive taken away leaving its hole free; then the free holes' spread.
     */
    private static String land() {
        int side = 4096;
        double grid = 1000 / Math.sqrt(BIG_TREES_A_KM2), km2 = side * (double) side / 1e6;
        RandomSource random = RandomSource.create(20261209L);
        java.util.Random jitter = new java.util.Random(7);
        List<Tree> trees = new java.util.ArrayList<>();
        for (double gx = grid / 2; gx < side; gx += grid) {
            for (double gz = grid / 2; gz < side; gz += grid) {
                int x = (int) (gx + (jitter.nextDouble() - 0.5) * grid * 0.8), z = (int) (gz + (jitter.nextDouble() - 0.5) * grid * 0.8);
                GiantTreeStructure.Pick pick = GiantTreeStructure.pick("big", random);
                TreePlacer.Placed shape = TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
                List<TreeHoles.Place> holes = TreeHoles.newLand(pick, shape);
                trees.add(new Tree(x, z, holes, com.antcolonies.savanna.worldgen.WildHives.planned(pick, shape, new net.minecraft.core.BlockPos(x, 64, z), holes)));
            }
        }
        List<Tree> laid = new java.util.ArrayList<>(trees.stream().filter(t -> t.hive() != null).toList());
        java.util.Collections.shuffle(laid, new java.util.Random(5));
        List<Tree> living = new java.util.ArrayList<>();
        java.util.Set<Tree> taken = new java.util.HashSet<>();
        int emptyHole = 0, emptyHang = 0, rolledHole = 0;
        for (Tree t : laid) {
            boolean inHole = t.hive().kind() != com.antcolonies.savanna.worldgen.WildHives.Kind.HANGING;
            rolledHole += inHole ? 1 : 0;
            if (t.hive().empty()) {
                emptyHole += inHole ? 1 : 0;
                emptyHang += inHole ? 0 : 1;
                if (inHole) {
                    taken.add(t);
                }
                continue;
            }
            if (living.stream().noneMatch(o -> (o.x() - t.x()) * (double) (o.x() - t.x()) + (o.z() - t.z()) * (double) (o.z() - t.z()) < 100 * 100)) {
                living.add(t);
                if (inHole) {
                    taken.add(t);
                }
            }
        }
        int livingHole = (int) living.stream().filter(taken::contains).count(), livingHang = living.size() - livingHole;
        List<int[]> free = new java.util.ArrayList<>();
        for (Tree t : trees) {
            for (int k = taken.contains(t) ? 1 : 0; k < t.holes().size(); k++) {
                free.add(new int[] {t.x(), t.z()});
            }
        }
        java.util.Random spots = new java.util.Random(3);
        int[] within = new int[REACHES.length];
        int n = 3000;
        for (int s = 0; s < n; s++) {
            int x = 256 + spots.nextInt(side - 512), z = 256 + spots.nextInt(side - 512);
            double best = Double.MAX_VALUE;
            for (int[] f : free) {
                best = Math.min(best, (f[0] - x) * (double) (f[0] - x) + (f[1] - z) * (double) (f[1] - z));
            }
            for (int k = 0; k < REACHES.length; k++) {
                within[k] += best <= REACHES[k] * (double) REACHES[k] ? 1 : 0;
            }
        }
        double inHoles = (double) livingHole / Math.max(1, living.size()), density = living.size() / km2;
        StringBuilder out = new StringBuilder(String.format("%nNew land laid out, %d big trees on %.1f square km (step 4):%n", trees.size(), km2));
        out.append(String.format("  hives rolled: %d in holes, %d hanging; %d empty old combs (%d in holes, %d hanging)%n",
                rolledHole, laid.size() - rolledHole, emptyHole + emptyHang, emptyHole, emptyHang));
        out.append(String.format("  living hives kept 100 apart: %d in holes, %d hanging (%.0f%% in holes), %.1f a square km (one every %.0f blocks)%n",
                livingHole, livingHang, 100 * inHoles, density, 1000 / Math.sqrt(density)));
        out.append(String.format("  free holes: %.1f a square km; a free hole within", free.size() / km2));
        for (int k = 0; k < REACHES.length; k++) {
            out.append(String.format(" %d blocks of %.0f%%%s", REACHES[k], 100.0 * within[k] / n, k + 1 < REACHES.length ? "," : " of spots (target 67%)\n"));
        }
        // (b) most living hives in holes; (c) about as many hives as stage 7's (26.6 a square km measured the same way)
        assertTrue(inHoles > 0.5, "only " + Math.round(100 * inHoles) + "% of living wild hives in holes");
        assertTrue(density > 20, "only " + density + " living wild hives a square km");
        // (a) a free hole within the moth's reach: 2 spots in 3 at 128 blocks (measured 70%), 60% at 112
        assertTrue(within[3] * 100 >= 65 * n, "a free hole within 128 blocks of only " + (100 * within[3] / n) + "% of spots");
        assertTrue(within[2] * 100 >= 55 * n, "a free hole within 112 blocks of only " + (100 * within[2] / n) + "% of spots");
        return out.toString();
    }

}
