package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.tree.TreeHoles;
import com.antcolonies.savanna.tree.TreeStage;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wild hives in new land, the balance (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 7): how many of new
 * land's big living trees have a place for a hive ({@link WildHives#site}), by kind and age, how many of those are
 * hollows (in the tree's first hole since the tree holes' step 4) and empty old combs, and how high the combs hang. Written to {@code build/wild_hive_balance.txt} (in the
 * JUnit game folder); the sum of hives a land is in the plan's "Stage 7, as built".
 */
public class WildHiveBalanceTest {
    @Test
    void placesForHives() throws java.io.IOException {
        StringBuilder out = new StringBuilder();
        int n = 40;
        for (String kind : new String[] {"umbrella_thorn_v2", "camel_thorn_v2", "baobab"}) {
            for (double age : new double[] {0.6, 0.8, 1.0, 1.2}) {
                int sites = 0, hollows = 0, empty = 0, height = 0;
                for (long seed = 1; seed <= n; seed++) {
                    TreePlacer.Placed placed = TreePlacer.placed(kind, seed, age, TreeStage.LIVING);
                    List<TreeHoles.Place> holes = TreeHoles.newLand(new GiantTreeStructure.Pick(kind, seed, age, TreeStage.LIVING), placed);
                    WildHives.Site s = WildHives.site(placed, kind, age, new BlockPos((int) seed * 97, 0, (int) seed * 31), holes);
                    if (s != null) {
                        sites++;
                        hollows += s.kind() == WildHives.Kind.HANGING ? 0 : 1;
                        empty += s.empty() ? 1 : 0;
                        height += s.at().getY();
                    }
                }
                out.append(String.format("%s %.1f: a place in %d of %d (%d hollows, %d empty combs), %.1f blocks up%n",
                        kind, age, sites, n, hollows, empty, sites == 0 ? 0.0 : (double) height / sites));
                assertTrue(sites * 3 >= n, kind + " " + age + ": a place in only " + sites + " of " + n);
            }
        }
        for (String age : new String[] {"mature", "grown"}) {
            int sites = 0, height = 0, m = 12;
            for (int seed = 1; seed <= m; seed++) {
                BlockPos foot = new BlockPos(seed * 97, 0, seed * 31);
                FloodplainTreePiece.Shape shape = FloodplainTreePiece.shape(new FloodplainTreeStructure.Tree("fig", seed, age, foot));
                WildHives.Site s = WildHives.site(new Long2ObjectOpenHashMap<BlockState>(shape.blocks()), new Long2ObjectOpenHashMap<>(), foot);
                if (s != null) {
                    sites++;
                    height += s.at().getY();
                }
            }
            out.append(String.format("fig %s: a place in %d of %d, %.1f blocks up%n", age, sites, m, sites == 0 ? 0.0 : (double) height / sites));
        }
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build/wild_hive_balance.txt"), out.toString());
    }
}
