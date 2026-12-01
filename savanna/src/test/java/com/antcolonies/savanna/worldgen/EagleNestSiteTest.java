package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;

import com.antcolonies.savanna.tree.TreeStage;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where an eagle tree's nest goes (2026-11-30, {@code docs/plans/eagle-nest.md}, {@link EagleNests#site}): over the real
 * giant trees' shapes, most grown umbrella and camel thorns have a place in their fork, and every place found is sound:
 * not in wood, wood under it, no wood in the two cells over it, low in the tree.
 */
@ResourceLock(value = "TreeDraw", mode = ResourceAccessMode.READ) // works out trees, which read TreeDraw's trial switches
class EagleNestSiteTest {
    @Test
    void grownThornTreesHaveASoundPlaceInTheirFork() {
        StringBuilder report = new StringBuilder();
        for (String kind : new String[] {"umbrella_thorn", "camel_thorn", "baobab"}) {
            int trees = 0, nests = 0;
            for (long seed = 1; seed <= 10; seed++) {
                for (double age : new double[] {0.6, 0.8, 1.0, 1.3}) {
                    TreePlacer.Placed tree = TreePlacer.placed(kind, seed, age, TreeStage.LIVING);
                    trees++;
                    BlockPos site = EagleNests.site(tree);
                    if (site == null) {
                        continue;
                    }
                    nests++;
                    Map<Long, BlockState> at = new HashMap<>();
                    int top = 0;
                    for (int i = 0; i < tree.size(); i++) {
                        at.put(BlockPos.asLong(tree.xs()[i], tree.ys()[i], tree.zs()[i]), tree.states()[i]);
                        top = Math.max(top, tree.ys()[i]);
                    }
                    String what = kind + " seed " + seed + " age " + age + ": nest at " + site.toShortString();
                    assertFalse(EagleNests.wood(at.get(site.asLong())), what + " is in wood");
                    assertTrue(EagleNests.wood(at.get(site.below().asLong())), what + " has no wood under it");
                    assertFalse(EagleNests.wood(at.get(site.above().asLong())) || EagleNests.wood(at.get(site.above(2).asLong())),
                            what + " has wood over it");
                    assertTrue(site.getY() >= 4 && site.getY() < top, what + " is not in the tree's fork (top " + top + ")");
                }
            }
            report.append(kind).append(' ').append(nests).append('/').append(trees).append("; ");
            if (!kind.equals("baobab")) {
                assertTrue(nests * 3 >= trees * 2, "too few " + kind + " have a nest place: " + report);
            }
        }
        System.out.println("eagle nest places: " + report);
    }

    /**
     * New land's nests (2026-11-30 night, step 5): about one in four is still being built (step 4 to 24, nothing in it
     * yet: its pair will be seen fetching sticks), the rest lined (or old); a lined one holds an egg, a chick or nothing.
     */
    @Test
    void aboutOneNestInFourIsStillBeingBuilt() {
        int building = 0, n = 4000;
        for (int i = 0; i < n; i++) {
            BlockPos foot = new BlockPos(i * 37 - 70000, 64, (i * 7919) % 50000);
            int b = EagleNests.build(foot);
            if (b < com.antcolonies.savanna.block.EagleNestBlock.LINED) {
                building++;
                assertTrue(b >= EagleNests.BUILDING_FROM && b <= EagleNests.BUILDING_TO, "a half-built nest at step " + b);
                assertTrue(EagleNests.holds(foot) == EagleNests.Holds.NOTHING, "a half-built nest holds an egg or chick");
            } else {
                assertTrue(b == com.antcolonies.savanna.block.EagleNestBlock.LINED || b == com.antcolonies.savanna.block.EagleNestBlock.OLD,
                        "a built nest at step " + b);
            }
        }
        double share = building / (double) n;
        assertTrue(share > 0.21 && share < 0.29, "half-built nests " + share + " of new land's, not about a quarter");
    }
}
