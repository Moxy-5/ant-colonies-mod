package com.antcolonies.savanna.tree.acacia;

import static com.antcolonies.savanna.tree.acacia.AcaciaGrowthTest.floating;
import static com.antcolonies.savanna.tree.acacia.AcaciaGrowthTest.q;
import static com.antcolonies.savanna.tree.acacia.AcaciaGrowthTest.wood;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.AcaciaHangingBlock;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.tree.TreeKind;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A new acacia dies as the tree book kills it (the remake's step 6, docs/plans/acacia-remake.md): for the 12 reference
 * trees dead at the ages the book's trees die (0.45 young enough to die of old age, 0.74, 1.0, 1.25): the snag holds
 * the wood the living tree held at that age, no more and no less; the shedding stage's 8 steps only take wood away, all
 * of it the page's dropped boughs, and leave nothing floating; the fallen log, stump and stubs float nowhere; the day of
 * death withers the leaves on the living shape (some dry, then all gone) without touching the wood. Writes {@code
 * build/acacia_death.txt}: each stage's blocks, and the stubs the fall draws (limb blocks and their cubes left on the
 * shed snag).
 */
class AcaciaDeathTest {
    private static final double[] DEATH_AGES = { 0.45, 0.74, 1.0, 1.25 };

    static TreePlacer.Placed dead(boolean umbrella, char form, int seed, AcaciaTree.Dead how, double age, double shedT) {
        return AcaciaPlacer.shape(umbrella, AcaciaTree.dead(umbrella, form, seed, how, age, shedT), how, age);
    }

    @Test
    void theNewAcaciasDieKeepingTheirWood() throws Exception {
        StringBuilder sb = new StringBuilder("New acacias dying as the tree book kills them (the game's blocks)\n");
        List<String> wrong = new ArrayList<>();
        int mostStubBlocks = 0, mostStubCubes = 0;
        for (boolean umbrella : new boolean[] { true, false }) {
            for (char form : new char[] { 'A', 'B' }) {
                for (int seed = 1; seed <= 3; seed++) {
                    String name = (umbrella ? "umbrella_" : "camel_") + form + "_s" + seed;
                    for (double age : DEATH_AGES) {
                        String at = name + " dead at " + age;
                        LongOpenHashSet living = wood(AcaciaGrowthTest.shapeAt(umbrella, form, seed, age));
                        TreePlacer.Placed snagShape = dead(umbrella, form, seed, AcaciaTree.Dead.SNAG, age, 0);
                        LongOpenHashSet snag = wood(snagShape);
                        int lost = 0, gained = 0;
                        for (long k : living) {
                            lost += snag.contains(k) ? 0 : 1;
                        }
                        for (long k : snag) {
                            gained += living.contains(k) ? 0 : 1;
                        }
                        if (lost + gained > 0) {
                            wrong.add(at + ": the snag lost " + lost + " and gained " + gained + " wood cubes against the living tree");
                        }
                        for (int i = 0; i < snagShape.size(); i++) {
                            BlockState s = snagShape.states()[i];
                            if (s.getBlock() instanceof AcaciaLeavesBlock || s.getBlock() instanceof AcaciaHangingBlock
                                    || s.getBlock() instanceof AcaciaLimbBlock && s.getValue(AcaciaLimbBlock.LEAF) != AcaciaLimbBlock.Leaf.NONE) {
                                wrong.add(at + ": the snag has leaves or hanging");
                                break;
                            }
                        }
                        // shedding, step by step as the book shows it
                        LongOpenHashSet before = snag;
                        TreePlacer.Placed shed = null;
                        for (int step = 0; step <= TreeLife.STEPS; step++) {
                            AcaciaTree t = AcaciaTree.dead(umbrella, form, seed, AcaciaTree.Dead.SHED, age, step / (double) TreeLife.STEPS);
                            shed = AcaciaPlacer.shape(umbrella, t, AcaciaTree.Dead.SHED, age);
                            LongOpenHashSet now = wood(shed);
                            LongOpenHashSet dropped = new LongOpenHashSet();
                            t.dropped.forEach(c -> dropped.add(q(c.ix(), c.iy(), c.iz())));
                            int notDropped = 0, added = 0;
                            for (long k : before) {
                                if (!now.contains(k) && !dropped.contains(k)) {
                                    notDropped++;
                                }
                            }
                            for (long k : now) {
                                added += before.contains(k) ? 0 : 1;
                            }
                            if (notDropped + added > 0) {
                                wrong.add(at + " shed step " + step + ": " + notDropped + " cubes gone not dropped, " + added + " added");
                            }
                            int f = floating(now);
                            if (f > 0) {
                                wrong.add(at + " shed step " + step + ": " + f + " cubes floating");
                            }
                            before = now;
                        }
                        int stubBlocks = 0, stubCubes = 0, trunkBlocks = 0;
                        for (int i = 0; i < shed.size(); i++) {
                            if (shed.states()[i].getBlock() instanceof AcaciaLimbBlock) {
                                stubBlocks++;
                                stubCubes += shed.cubesAt(i) == null ? 0 : shed.cubesAt(i).count();
                            } else if (shed.states()[i].getBlock() instanceof AcaciaTrunkBlock) {
                                trunkBlocks++;
                            }
                        }
                        mostStubBlocks = Math.max(mostStubBlocks, stubBlocks);
                        mostStubCubes = Math.max(mostStubCubes, stubCubes);
                        TreePlacer.Placed fallen = dead(umbrella, form, seed, AcaciaTree.Dead.FALLEN, age, 0);
                        int f = floating(wood(fallen));
                        if (f > 0) {
                            wrong.add(at + " fallen: " + f + " cubes floating");
                        }
                        // laid on the land by slices: the stump fixed and holding, the log in slices along the way it fell
                        int fixed = 0, sliced = 0, holding = 0;
                        for (int i = 0; i < fallen.size(); i++) {
                            int sl = fallen.lying() == null ? Integer.MIN_VALUE : fallen.lying().slice()[i];
                            fixed += sl == TreePlacer.FIXED ? 1 : 0;
                            sliced += sl >= 0 ? 1 : 0;
                            holding += fallen.holds()[i] ? 1 : 0;
                        }
                        if (fixed == 0 || sliced == 0 || holding == 0 || fixed + sliced != fallen.size()) {
                            wrong.add(at + " fallen: not laid by slices (" + fixed + " fixed, " + sliced + " in slices, " + holding + " holding, of "
                                    + fallen.size() + ")");
                        }
                        int fallenBlocks = 0;
                        for (int i = 0; i < fallen.size(); i++) {
                            if (fallen.states()[i].getBlock() instanceof AcaciaTrunkBlock) {
                                fallenBlocks++;
                            } else if (fallen.states()[i].getBlock() instanceof AcaciaLimbBlock) {
                                wrong.add(at + " fallen: a limb block");
                                break;
                            }
                        }
                        sb.append(String.format("%-24s living %5d cubes, snag %5d; shed: %3d trunk blocks, stubs %3d limb blocks (%4d cubes);"
                                + " fallen %3d blocks%n", at, living.size(), snag.size(), trunkBlocks, stubBlocks, stubCubes, fallenBlocks));
                    }
                }
            }
        }
        sb.append("most stubs on a shed snag: ").append(mostStubBlocks).append(" limb blocks, ").append(mostStubCubes).append(" cubes\n");
        // the death day's withering, on two grown trees: the wood untouched, the leaves drying then gone
        for (boolean umbrella : new boolean[] { true, false }) {
            TreeKind kind = TreePlacer.kind(umbrella ? "umbrella_thorn_v2" : "camel_thorn_v2");
            long seed = AcaciaPlacer.gameSeed(kind, 'A', 1);
            TreePlacer.Placed living = AcaciaPlacer.placed(kind, seed, 1.0, TreeStage.LIVING, -1);
            LongOpenHashSet wood = wood(living);
            int[] before = leaves(living);
            for (int step = 1; step <= TreeLife.STEPS; step++) {
                TreePlacer.Placed day = AcaciaPlacer.placed(kind, seed, 1.0, TreeStage.LIVING, step);
                if (!wood(day).equals(wood)) {
                    wrong.add((umbrella ? "umbrella" : "camel") + " withering step " + step + ": its wood changed");
                }
                int[] n = leaves(day);
                sb.append(String.format("%s withering step %d: %d green, %d dry, %d hanging (of %d leaves, %d hanging)%n",
                        umbrella ? "umbrella" : "camel", step, n[0], n[1], n[2], before[0], before[2]));
                if (step == TreeLife.STEPS / 2 && (n[0] == 0 || n[1] == 0 || n[0] + n[1] >= before[0])) {
                    wrong.add((umbrella ? "umbrella" : "camel") + " half through its death day: " + n[0] + " green, " + n[1] + " dry of " + before[0]);
                }
                if (step == TreeLife.STEPS && n[0] + n[1] + n[2] > 0) {
                    wrong.add((umbrella ? "umbrella" : "camel") + " at its death day's end: " + (n[0] + n[1]) + " leaves, " + n[2] + " hanging left");
                }
            }
        }
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build", "acacia_death.txt"), sb.toString());
        assertTrue(wrong.isEmpty(), "the new acacias' dying:\n  " + String.join("\n  ", wrong));
    }

    /** A shape's leaves: green, dry (whole leaves, rims and those on limb blocks), and its hanging blocks. */
    private static int[] leaves(TreePlacer.Placed p) {
        int[] n = new int[3];
        for (int i = 0; i < p.size(); i++) {
            BlockState s = p.states()[i];
            if (s.getBlock() instanceof AcaciaLeavesBlock) {
                n[s.getValue(AcaciaLeavesBlock.TONE) == AcaciaLeavesBlock.Tone.DRY ? 1 : 0]++;
            } else if (s.getBlock() instanceof AcaciaLimbBlock && s.getValue(AcaciaLimbBlock.LEAF) != AcaciaLimbBlock.Leaf.NONE) {
                AcaciaLimbBlock.Leaf l = s.getValue(AcaciaLimbBlock.LEAF);
                n[l == AcaciaLimbBlock.Leaf.DRY || l == AcaciaLimbBlock.Leaf.DRY_RIM ? 1 : 0]++;
            } else if (s.getBlock() instanceof AcaciaHangingBlock) {
                n[2]++;
            }
        }
        return n;
    }
}
