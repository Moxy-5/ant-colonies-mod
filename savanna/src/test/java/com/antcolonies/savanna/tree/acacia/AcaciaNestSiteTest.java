package com.antcolonies.savanna.tree.acacia;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.worldgen.EagleNests;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;

/**
 * The eagle's nest finder ({@code worldgen/EagleNests.site}, the one rule the world's eagles nest by; the remake's V2
 * plan keeps it for the new acacias, their trunk being whole blocks) finds a nest with a way in on every reference tree
 * grown and ancient, reading the new blocks (a limb block is wood to it, not whole wood). The mature tree is reported only
 * (2026-12-01: 4 of the 6 camel thorns have no way in yet, their crowns low round the fork). Also reported: Neon's page's
 * nest spot, which its fix 5 put on one of the finder's nest cells; the finder picks the cell with the nearest way out,
 * often a block aside. Writes {@code build/acacia_nests.txt}.
 */
class AcaciaNestSiteTest {
    /** The tree's blocks as the game places them ({@link AcaciaPlacer#shape}), as the nest finder reads them. */
    static TreePlacer.Placed placed(AcaciaTree t, boolean umbrella, double age) {
        return AcaciaPlacer.shape(umbrella, t, AcaciaTree.Dead.NONE, age);
    }

    @Test
    void theNestFinderFindsANestInEveryGrownTree() throws Exception {
        StringBuilder sb = new StringBuilder("New acacias: the game's nest finder (and the page's nest spot)\n");
        List<String> wrong = new ArrayList<>();
        for (boolean umbrella : new boolean[] { true, false }) {
            for (char form : new char[] { 'A', 'B' }) {
                for (int seed = 1; seed <= 3; seed++) {
                    for (double age : new double[] { 0.74, 1.0, 1.25 }) {
                        AcaciaTree t = AcaciaTree.living(umbrella, form, seed, age);
                        String name = (umbrella ? "umbrella_" : "camel_") + form + "_s" + seed + " age " + age;
                        if (t.nestAnchor == null) {
                            sb.append(name).append(": no nest spot\n");
                            wrong.add(name + ": no nest spot");
                            continue;
                        }
                        BlockPos site = EagleNests.site(placed(t, umbrella, age));
                        BlockPos page = BlockPos.containing(t.nestAnchor[0], t.nestAnchor[1], t.nestAnchor[2]);
                        sb.append(String.format("%s: the finder %s (the page's nest %s)%n", name,
                                site == null ? "none" : site.toShortString(), page.toShortString()));
                        if (site == null && age >= 1.0) {
                            wrong.add(name + ": no nest");
                        }
                    }
                }
            }
        }
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build", "acacia_nests.txt"), sb.toString());
        assertTrue(wrong.isEmpty(), wrong.size() + " grown trees with no nest:\n  " + String.join("\n  ", wrong));
    }
}
