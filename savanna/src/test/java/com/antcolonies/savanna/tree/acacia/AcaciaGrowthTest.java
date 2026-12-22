package com.antcolonies.savanna.tree.acacia;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaRootBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.tree.TreeKind;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * The new acacias grow as the tree book grows them (the remake's step 5, docs/plans/acacia-remake.md): for the 12
 * reference trees, the game's blocks ({@link AcaciaPlacer#shape}, what {@code TreePlacer} puts and grows) at every
 * shape age the book uses (0.06 to 1.25 by 0.01, {@code TreeLife.shapeAge}) never lose wood from one age to the next
 * (a trunk block's whole block and a limb block's cubes, at quarter-block steps), but what the page drops (the sapling's
 * pruned twigs, the ancient tree's dead bough end: fallen branches in the game); the wood is never floating (every
 * cube joined face to face to the ground) at the page's stage ages; the same seed is the same tree; and the book's
 * kinds ({@code umbrella_thorn_v2}, {@code camel_thorn_v2}) are the page's tree of their form and seed, a seedling below
 * the young look. Also (the trunk rings look, 2026-12-03) a trunk block or root step, once grown, stays one at every
 * later age: a trunk block lost or turned to a limb block would leave its neighbours' inside sides bare. Writes
 * {@code build/acacia_growth.txt} (with the trunk's measured radius, the kinds' sticks' reach).
 */
class AcaciaGrowthTest {
    private static final int[][] N6 = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };

    /** A quarter cube's key. */
    static long q(int x, int y, int z) {
        return AcaciaTree.key(x, y, z);
    }

    /** The wood of a placed shape as quarter cubes: a trunk block's 64, a limb block's own. */
    static LongOpenHashSet wood(TreePlacer.Placed p) {
        LongOpenHashSet out = new LongOpenHashSet();
        for (int i = 0; i < p.size(); i++) {
            int bx = p.xs()[i] * 4, by = p.ys()[i] * 4, bz = p.zs()[i] * 4;
            if (p.states()[i].getBlock() instanceof AcaciaTrunkBlock) {
                for (int b = 0; b < 64; b++) {
                    out.add(q(bx + (b & 3), by + ((b >> 2) & 3), bz + (b >> 4)));
                }
            } else if (p.states()[i].getBlock() instanceof AcaciaLimbBlock && p.cubesAt(i) != null) {
                long all = p.cubesAt(i).all();
                for (int lx = 0; lx < 4; lx++) {
                    for (int ly = 0; ly < 4; ly++) {
                        for (int lz = 0; lz < 4; lz++) {
                            if ((all & (1L << LimbCubes.bit(lx, ly, lz))) != 0) {
                                out.add(q(bx + lx, by + ly, bz + lz));
                            }
                        }
                    }
                }
            }
        }
        return out;
    }

    /** A placed shape's blocks of one kind (trunk or root steps), by place. */
    static it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<net.minecraft.world.level.block.state.BlockState> blocks(TreePlacer.Placed p) {
        it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<net.minecraft.world.level.block.state.BlockState> out = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
        for (int i = 0; i < p.size(); i++) {
            out.put(q(p.xs()[i], p.ys()[i], p.zs()[i]), p.states()[i]);
        }
        return out;
    }

    static TreePlacer.Placed shapeAt(boolean umbrella, char form, int seed, double age) {
        return AcaciaPlacer.shape(umbrella, AcaciaTree.living(umbrella, form, seed, age), AcaciaTree.Dead.NONE, age);
    }

    /** Wood cubes not joined face to face to the ground (y 0) through other wood. */
    static int floating(LongOpenHashSet wood) {
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayList stack = new LongArrayList();
        wood.forEach(k -> {
            if (AcaciaPlacer.unY(k) == 0 && seen.add(k)) {
                stack.add(k);
            }
        });
        while (!stack.isEmpty()) {
            long k = stack.removeLong(stack.size() - 1);
            int x = AcaciaPlacer.unX(k), y = AcaciaPlacer.unY(k), z = AcaciaPlacer.unZ(k);
            for (int[] d : N6) {
                long n = q(x + d[0], y + d[1], z + d[2]);
                if (wood.contains(n) && seen.add(n)) {
                    stack.add(n);
                }
            }
        }
        return wood.size() - seen.size();
    }

    @Test
    void theNewAcaciasGrowWithoutLosingWood() throws Exception {
        StringBuilder sb = new StringBuilder("New acacias growing as the tree book grows them (the game's blocks, ages 0.06 to 1.25 by 0.01)\n");
        List<String> wrong = new ArrayList<>();
        double[] stages = { 0.06, 0.16, 0.44, 0.74, 1.0, 1.25 };
        for (boolean umbrella : new boolean[] { true, false }) {
            for (char form : new char[] { 'A', 'B' }) {
                for (int seed = 1; seed <= 3; seed++) {
                    String name = (umbrella ? "umbrella_" : "camel_") + form + "_s" + seed;
                    LongOpenHashSet before = null;
                    it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<net.minecraft.world.level.block.state.BlockState> blocksBefore = null;
                    int lostSteps = 0, lostCubes = 0, worst = 0, droppedCubes = 0;
                    int trunkLost = 0, rootLost = 0, strippedSides = 0;
                    StringBuilder trunkLostAt = new StringBuilder();
                    double worstAge = 0;
                    for (int a = 6; a <= 125; a++) {
                        double age = a / 100.0;
                        AcaciaTree t = AcaciaTree.living(umbrella, form, seed, age);
                        TreePlacer.Placed placed = AcaciaPlacer.shape(umbrella, t, AcaciaTree.Dead.NONE, age);
                        LongOpenHashSet now = wood(placed);
                        // The trunk's sides (the trunk rings look, 2026-12-03): a trunk block, once grown, stays one, and a
                        // root step stays one or grows into the trunk's flaring foot (at about 0.65); a trunk block gone (or
                        // turned to a limb block) would leave its neighbours' inside sides bare, wood where bark belongs.
                        var blocksNow = blocks(placed);
                        if (blocksBefore != null) {
                            for (var e : blocksBefore.long2ObjectEntrySet()) {
                                var was = e.getValue().getBlock();
                                var is = blocksNow.get(e.getLongKey());
                                boolean trunk = was instanceof AcaciaTrunkBlock, root = was instanceof AcaciaRootBlock;
                                if (!trunk && !root || is != null && is.getBlock().getClass() == was.getClass()
                                        || root && is != null && is.getBlock() instanceof AcaciaTrunkBlock) {
                                    continue;   // the same, or a root step grown into the trunk's flaring foot (wood added)
                                }
                                long k = e.getLongKey();
                                int x = AcaciaPlacer.unX(k), y = AcaciaPlacer.unY(k), z = AcaciaPlacer.unZ(k);
                                if (trunk) {
                                    trunkLost++;
                                    for (int[] d : N6) {
                                        var n = blocksNow.get(q(x + d[0], y + d[1], z + d[2]));
                                        if (n != null && n.getBlock() instanceof AcaciaTrunkBlock) {
                                            strippedSides++;
                                        }
                                    }
                                } else {
                                    rootLost++;
                                }
                                if (trunkLostAt.length() < 300) {
                                    trunkLostAt.append(String.format(" %s (%d,%d,%d) at %.2f to %s;", trunk ? "trunk" : "root", x, y, z, age,
                                            is == null ? "nothing" : is.getBlock().getClass().getSimpleName()));
                                }
                            }
                        }
                        blocksBefore = blocksNow;
                        LongOpenHashSet dropped = new LongOpenHashSet();
                        t.dropped.forEach(c -> dropped.add(q(c.ix(), c.iy(), c.iz())));
                        if (before != null) {
                            int lost = 0, drop = 0;
                            for (long k : before) {
                                if (!now.contains(k)) {
                                    if (dropped.contains(k)) {
                                        drop++;
                                    } else {
                                        lost++;
                                    }
                                }
                            }
                            droppedCubes += drop;
                            if (lost > 0) {
                                lostSteps++;
                                lostCubes += lost;
                                if (lost > worst) {
                                    worst = lost;
                                    worstAge = age;
                                }
                            }
                        }
                        before = now;
                    }
                    StringBuilder floats = new StringBuilder();
                    for (double age : stages) {
                        int f = floating(wood(shapeAt(umbrella, form, seed, age)));
                        if (f > 0) {
                            floats.append(String.format(" %.2f: %d", age, f));
                            wrong.add(name + " age " + age + ": " + f + " wood cubes floating");
                        }
                    }
                    // the trunk's radius a block over the foot, out to its bark (grown)
                    TreePlacer.Placed grown = shapeAt(umbrella, form, seed, 1.0);
                    double radius = 0;
                    for (int i = 0; i < grown.size(); i++) {
                        if (grown.ys()[i] == 2 && grown.states()[i].getBlock() instanceof AcaciaTrunkBlock) {
                            radius = Math.max(radius, Math.hypot(grown.xs()[i], grown.zs()[i]) + 0.5);
                        }
                    }
                    // cells the page draws twice (a limb's cubes or a leaf in a trunk block, a root step on one): the first kept
                    AcaciaTree gt = AcaciaTree.living(umbrella, form, seed, 1.0);
                    LongOpenHashSet trunk = new LongOpenHashSet(), limbCells = new LongOpenHashSet();
                    gt.trunk.forEach(w -> trunk.add(q(w.x(), w.y(), w.z())));
                    gt.limbs.forEach(c -> limbCells.add(q(Math.floorDiv(c.ix(), 4), Math.floorDiv(c.iy(), 4), Math.floorDiv(c.iz(), 4))));
                    long limbInTrunk = limbCells.longStream().filter(trunk::contains).count();
                    long leafInTrunk = gt.leaves.stream().filter(l -> trunk.contains(q(l.x(), l.y(), l.z()))).count();
                    long rootInTrunk = gt.roots.stream().filter(r -> trunk.contains(q(r.x(), 0, r.z()))).count();
                    sb.append(String.format("%-14s lost wood at %d of 119 steps, %d cubes (worst %d at %.2f); %d cubes dropped as fallen"
                            + " branches; floating at the stages:%s; grown trunk radius %.2f; grown cells in the trunk: %d limb, %d leaf,"
                            + " %d root%n", name, lostSteps, lostCubes, worst, worstAge, droppedCubes, floats.length() == 0 ? " none" : floats,
                            radius, limbInTrunk, leafInTrunk, rootInTrunk));
                    sb.append(String.format("%-14s trunk sides: %d trunk blocks and %d root steps lost or turned, %d trunk sides left bare%s%n",
                            "", trunkLost, rootLost, strippedSides, trunkLostAt));
                    if (trunkLost + rootLost > 0) {
                        wrong.add(name + ": " + trunkLost + " trunk blocks and " + rootLost + " root steps lost or turned as it grew ("
                                + strippedSides + " trunk sides left bare):" + trunkLostAt);
                    }
                    if (lostCubes > 0) {
                        wrong.add(name + ": " + lostCubes + " wood cubes lost over " + lostSteps + " steps (worst " + worst + " at " + worstAge + ")");
                    }
                }
            }
        }
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build", "acacia_growth.txt"), sb.toString());
        assertTrue(wrong.isEmpty(), "the new acacias' growing:\n  " + String.join("\n  ", wrong));
    }

    @Test
    void theBooksKindsAreThePagesTrees() {
        for (String kindName : new String[] { "umbrella_thorn_v2", "camel_thorn_v2" }) {
            TreeKind kind = TreePlacer.kind(kindName);
            assertTrue(kind.isAcaciaV2() && !kind.hollowsOut(), kindName + " is a new acacia, its hollows off");
            boolean umbrella = kindName.startsWith("umbrella");
            for (char form : new char[] { 'A', 'B' }) {
                long seed = AcaciaPlacer.gameSeed(kind, form, 2);
                assertEquals(2, AcaciaPlacer.pageSeed(seed), kindName + " " + form + ": the page's seed");
                assertEquals(form, AcaciaPlacer.form(kind, seed), kindName + " " + form + ": the form");
                TreePlacer.Placed book = TreePlacer.placed(kindName, seed, 0.74, TreeStage.LIVING);
                TreePlacer.Placed page = shapeAt(umbrella, form, 2, 0.74);
                assertArrayEquals(page.xs(), book.xs(), kindName + " " + form + ": the book's tree is the page's");
                assertArrayEquals(page.states(), book.states(), kindName + " " + form + ": its blocks");
                assertArrayEquals(page.cubes(), book.cubes(), kindName + " " + form + ": its cubes");
                TreePlacer.Placed again = AcaciaPlacer.placed(kind, seed, 0.74, TreeStage.LIVING);
                assertArrayEquals(book.states(), again.states(), kindName + " " + form + ": the same seed is the same tree");
                assertArrayEquals(book.cubes(), again.cubes(), kindName + " " + form + ": the same cubes");
                TreePlacer.Placed seedling = TreePlacer.placed(kindName, seed, TreeLife.YOUNG - 0.01, TreeStage.LIVING);
                assertEquals(1, seedling.size(), kindName + ": a seedling is one block");
                assertEquals(kind.blocks().seedling(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(seedling.states()[0].getBlock()).toString(),
                        kindName + ": its kind's seedling");
            }
        }
    }
}
