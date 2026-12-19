package com.antcolonies.savanna.worldgen.kopje;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.antcolonies.savanna.tree.steppe.SteppeTreeShape;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Form;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Tree;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import org.junit.jupiter.api.Test;

/** The trees of the kopjes ({@link KopjeTrees}): their wood clear of the rock, the figs' roots in one piece on the stone all the way down, the corkwoods off it. */
class KopjeTreesTest {
    private static final int EACH = 60;

    private static boolean rock(Kopje k, int x, int y, int z) {
        return y < 0 || k.at(x, y, z) != KopjeShape.AIR;
    }

    @Test
    void treesStandClearOfTheRockAndRootsHoldToIt() {
        StringBuilder said = new StringBuilder("[kopje trees]\n");
        long longest = 0;
        int loose = 0, shut = 0;
        for (KopjeShape.Kind kind : KopjeShape.Kind.values()) {
            int with = 0, figs = 0, rooted = 0, old = 0, corkwoods = 0, dead = 0, little = 0, down = 0, lean = 0, spot = 0;
            long took = 0;
            for (int s = 0; s < EACH; s++) {
                Kopje k = Kopje.of(new Kopje.Pick(kind, 1000 + 37 * s, s & 3, (s & 4) != 0));
                long start = System.nanoTime();
                List<KopjeTrees.Planted> trees = k.trees();
                long ms = System.nanoTime() - start;
                took += ms;
                longest = Math.max(longest, ms);
                assertEquals(trees, KopjeTrees.of(k), "a kopje's trees are the same each time");
                boolean has = false;
                LongOpenHashSet trunks = new LongOpenHashSet();
                for (KopjeTrees.Planted t : trees) {
                    String name = kind + " " + s + "'s " + t.pick() + " at " + t.x() + " " + t.y() + " " + t.z();
                    SteppeTreeShape.Shape shape = SteppeTreeShape.at(t.fig() ? Tree.ROCK_FIG : Tree.CORKWOOD, t.pick().seed(), t.pick().age());
                    for (long c : t.fig() ? shape.trunk() : shape.wood()) {
                        assertTrue(!rock(k, t.x() + (BlockPos.getX(c) >> 2), t.y() + (BlockPos.getY(c) >> 2), t.z() + (BlockPos.getZ(c) >> 2)), name + " grows into the rock");
                    }
                    if (!t.fig()) {
                        corkwoods++;
                        dead += shape.dead() ? 1 : 0;
                        little += t.pick().age() < 1 ? 1 : 0;
                        lean += shape.form() == Form.FORM_B ? 1 : 0;
                        assertTrue(k.off(t.x(), t.z()) >= 2.5, name + " stands against the rock");
                        assertEquals(com.antcolonies.savanna.worldgen.DryGround.Kind.GRIT, KopjePlacer.ground(k, t.x(), t.z()), name + " has no soil");
                        continue;
                    }
                    has = true;
                    KopjeTrees.wood(trunks, t.pick(), t.x(), t.y(), t.z());
                    figs++;
                    old += shape.form().old() ? 1 : 0;
                    spot += k.at(t.x(), t.y() - 1, t.z()) == KopjeShape.SOIL ? 1 : 0;
                    assertTrue(rock(k, t.x(), t.y() - 1, t.z()), name + " stands on nothing");
                    LongOpenHashSet blocks = new LongOpenHashSet();
                    int low = 0;
                    for (long c : t.roots()) {
                        int x = t.x() + (BlockPos.getX(c) >> 2), y = t.y() + (BlockPos.getY(c) >> 2), z = t.z() + (BlockPos.getZ(c) >> 2);
                        assertTrue(!rock(k, x, y, z), name + "'s root runs into the rock");
                        blocks.add(BlockPos.asLong(x, y, z));
                        low = Math.min(low, BlockPos.getY(c) >> 2);
                    }
                    for (long b : blocks) {
                        boolean holds = false;
                        for (Direction d : Direction.values()) {
                            holds |= d != Direction.UP && rock(k, BlockPos.getX(b) + d.getStepX(), BlockPos.getY(b) + d.getStepY(), BlockPos.getZ(b) + d.getStepZ());
                        }
                        // (the block where it goes over the edge has the ledge under the block before it)
                        boolean edge = blocks.contains(BlockPos.asLong(BlockPos.getX(b), BlockPos.getY(b) - 1, BlockPos.getZ(b)));
                        assertTrue(holds || edge, name + "'s root hangs in the air at " + BlockPos.of(b));
                    }
                    // every cell of them joined, cell to cell, to the trunk
                    LongOpenHashSet all = new LongOpenHashSet(t.roots()), met = new LongOpenHashSet();
                    all.addAll(shape.wood());
                    it.unimi.dsi.fastutil.longs.LongArrayList next = new it.unimi.dsi.fastutil.longs.LongArrayList(shape.trunk());
                    met.addAll(shape.trunk());
                    for (int i = 0; i < next.size(); i++) {
                        for (Direction d : Direction.values()) {
                            long n = BlockPos.offset(next.getLong(i), d);
                            if (all.contains(n) && met.add(n)) {
                                next.add(n);
                            }
                        }
                    }
                    long apart = t.roots().longStream().filter(c -> !met.contains(c)).count();
                    if (apart > 0) {
                        loose++;
                        System.out.println("[loose] " + name + ": " + apart + " of " + t.roots().size() + " cells of its roots hang apart from it");
                    }
                    assertTrue(low <= -2, name + " has no root down the face");
                    rooted += blocks.size();
                    down -= low;
                }
                with += has ? 1 : 0;
                if (has) { // nobody's way up is shut by a fig
                    int[] free = k.climbed(), now = k.climbed(trunks);
                    if (!KopjeTrees.passable(free, now)) {
                        shut++;
                        System.out.println("[shut] " + kind + " " + s + ": " + now[1] + " of " + free[1] + " spots got at with its figs, up to " + now[2] / 2.0 + " of " + free[2] / 2.0);
                    }
                }
            }
            said.append(String.format("  %-16s with a fig %d of %d, figs %d (old %d, in a pocket %d), roots %.1f blocks, %.1f down; corkwoods %.1f each, leaning %d, dead %d, little %d; %.1f ms%n",
                    kind, with, EACH, figs, old, spot, rooted / (double) Math.max(1, figs), down / (double) Math.max(1, figs), corkwoods / (double) EACH, lean, dead, little, took / 1e6 / EACH));
            if (kind.hero) {
                assertTrue(with > EACH / 3, kind + " has hardly a fig");
            }
            assertTrue(corkwoods > 0, kind + " has no corkwoods");
        }
        assertEquals(0, shut, "kopjes whose way up a fig shuts");
        assertEquals(0, loose, "figs with a root that hangs apart from them");
        System.out.println(said + String.format("  longest %.1f ms", longest / 1e6));
    }
}
