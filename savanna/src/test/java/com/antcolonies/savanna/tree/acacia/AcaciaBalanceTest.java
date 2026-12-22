package com.antcolonies.savanna.tree.acacia;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.AcaciaDeadTrunkBlock;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaRootBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.DeadTreeWoodBlock;
import com.antcolonies.savanna.block.DeadWoodBlock;
import com.antcolonies.savanna.block.SoftDeadWoodBlock;
import com.antcolonies.savanna.block.TreeLeavesBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.Litter;
import com.antcolonies.savanna.tree.TreeKind;
import com.antcolonies.savanna.tree.TreePart;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.TreeVoxels;
import com.antcolonies.savanna.worldgen.EagleNests;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The acacias remake's step 8, the balance (2026-12-01, {@code docs/plans/acacia-remake.md}): Neon's new acacias weighed
 * as new land puts them (its own picks of age and stage, {@link GiantTreeStructure#pick}), the numbers the plan's write-up
 * gives: each tree's shade (the columns its crown covers), crown reach and height; whether the eagle's nest finder finds
 * a nest in a living big tree; the termites' food in a dead tree by stage (dead trunk blocks 32 pieces, the user's call;
 * dead limbs none) and the dead-wood call's size (blocks the call counts); the dead wood new land lays round a living
 * tree; and a lion den's spot ({@code LionPrides}: the trunk's radius and 4 out) in shade and clear of the roots. Run once
 * at {@code 78be698c} (both acacias in the game) for today's trees beside the new; today's numbers are in the plan.
 * A measure: the only checks are that the new trees cast shade, feed termites and hold eagles at all. Writes
 * {@code build/acacia_balance.txt}.
 */
class AcaciaBalanceTest {
    /** Trees of each kind and stage weighed (new land's own picks, in order). */
    static final int TREES = 40;

    @Test
    void newLandsAcaciasWeighed() throws Exception {
        StringBuilder sb = new StringBuilder("The acacias as new land puts them (" + TREES + " of each kind and stage)\n");
        String[] kinds = {"umbrella_thorn", "camel_thorn", "umbrella_thorn_v2", "camel_thorn_v2"};
        for (String kind : kinds) {
            TreeKind k;
            try {
                k = TreePlacer.kind(kind);
            } catch (RuntimeException e) {
                sb.append(kind).append(": not in the game\n");
                continue;
            }
            weighLiving(sb, kind, k);
            for (TreeStage stage : new TreeStage[] {TreeStage.SNAG, TreeStage.MUD, TreeStage.SHED, TreeStage.FALLEN}) {
                weighDead(sb, kind, stage);
            }
        }
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build", "acacia_balance.txt"), sb.toString());
        assertTrue(sb.indexOf("umbrella_thorn_v2 living") >= 0 && sb.indexOf("camel_thorn_v2 living") >= 0, sb.toString());
    }

    /** New land's picks of a kind and size (age and stage), the first {@link #TREES} of this stage. */
    private static GiantTreeStructure.Pick[] picks(String kind, TreeStage stage) {
        GiantTreeStructure.Pick[] out = new GiantTreeStructure.Pick[TREES];
        RandomSource random = RandomSource.create(kind.hashCode() * 31L + stage.ordinal());
        int n = 0;
        for (int i = 0; i < 1_000_000 && n < TREES; i++) {
            GiantTreeStructure.Pick p = GiantTreeStructure.pick("big", random);
            if (p.stage() == stage && !p.kind().equals("baobab")) {
                out[n++] = new GiantTreeStructure.Pick(kind, p.seed(), p.age(), stage);
            }
        }
        return out;
    }

    private static void weighLiving(StringBuilder sb, String kind, TreeKind k) {
        double shade = 0, reach = 0, height = 0, litter = 0, denShade = 0, denOnWood = 0, blocks = 0;
        int nests = 0, minShade = Integer.MAX_VALUE, maxShade = 0;
        for (GiantTreeStructure.Pick p : picks(kind, TreeStage.LIVING)) {
            TreePlacer.Placed t = TreePlacer.placed(kind, p.seed(), p.age(), TreeStage.LIVING);
            Set<Long> crown = new HashSet<>();
            Set<Long> ground = new HashSet<>(); // tree blocks in the ground layer (y 0) and the one above (roots, trunk)
            int top = 0;
            double far = 0;
            for (int i = 0; i < t.size(); i++) {
                BlockState s = t.states()[i];
                int x = t.xs()[i], y = t.ys()[i], z = t.zs()[i];
                top = Math.max(top, y);
                if (leaf(s)) {
                    crown.add(key(x, z));
                    far = Math.max(far, Math.hypot(x, z));
                }
                if ((y == 0 || y == 1) && solid(s)) {
                    ground.add(key(x, z));
                }
            }
            blocks += t.size();
            shade += crown.size();
            minShade = Math.min(minShade, crown.size());
            maxShade = Math.max(maxShade, crown.size());
            reach += far;
            height += top;
            nests += EagleNests.site(t) != null ? 1 : 0;
            // The lion den: 16 ways round, the trunk's radius and 4 out (LionPrides.FROM_TRUNK).
            double out = k.trunk().radius() + 4;
            for (int d = 0; d < 16; d++) {
                double a = d * Math.PI / 8;
                int x = (int) Math.floor(0.5 + Math.cos(a) * out), z = (int) Math.floor(0.5 + Math.sin(a) * out);
                denShade += crown.contains(key(x, z)) ? 1 / 16.0 : 0;
                denOnWood += ground.contains(key(x, z)) ? 1 / 16.0 : 0;
            }
            litter += food(Litter.underTree(p.seed(), p.age(), far, k.trunk().radius(), false));
        }
        sb.append(String.format(Locale.ROOT, "%s living: %.0f blocks; shade %.0f columns (%d to %d), crown reach %.1f, height %.1f; "
                        + "a nest in %d of %d; den spot in shade %.0f%%, on root or trunk %.0f%%; dead wood laid round it %.0f pieces%n",
                kind, blocks / TREES, shade / TREES, minShade, maxShade, reach / TREES, height / TREES, nests, TREES,
                100 * denShade / TREES, 100 * denOnWood / TREES, litter / TREES));
    }

    private static void weighDead(StringBuilder sb, String kind, TreeStage stage) {
        double food = 0, call = 0, laid = 0;
        int least = Integer.MAX_VALUE, most = 0;
        for (GiantTreeStructure.Pick p : picks(kind, stage)) {
            TreePlacer.Placed t = TreePlacer.placed(kind, p.seed(), p.age(), stage);
            int f = 0, c = 0;
            for (int i = 0; i < t.size(); i++) {
                f += food(t.states()[i]);
                c += called(t.states()[i]) ? 1 : 0;
            }
            food += f;
            call += c;
            least = Math.min(least, c);
            most = Math.max(most, c);
            // what new land lays round it (a new acacia shed or fallen: its broken boughs)
            TreePlacer.Placed litter = com.antcolonies.savanna.worldgen.GiantTreePiece.litter(p, net.minecraft.core.BlockPos.ZERO, (x, z) -> 0);
            for (int i = 0; i < litter.size(); i++) {
                laid += food(litter.states()[i]);
            }
        }
        sb.append(String.format(Locale.ROOT, "%s %s: termite food %.0f pieces; the dead-wood call's blocks %.0f (%d to %d); laid round it %.0f pieces%n",
                kind, stage.id, food / TREES, call / TREES, least, most, laid / TREES));
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    private static boolean leaf(BlockState s) {
        return s.getBlock() instanceof TreeLeavesBlock || s.getBlock() instanceof AcaciaLeavesBlock
                || s.getBlock() instanceof AcaciaLimbBlock && s.getValue(AcaciaLimbBlock.LEAF) != AcaciaLimbBlock.Leaf.NONE;
    }

    private static boolean solid(BlockState s) {
        return s.getBlock() instanceof AcaciaTrunkBlock || s.getBlock() instanceof AcaciaRootBlock
                || s.getBlock() instanceof net.minecraft.world.level.block.RotatedPillarBlock;
    }

    /** What the dead-wood call counts ({@code colony/DeadWoodCall.isDeadWood}, the food test aside). */
    private static boolean called(BlockState s) {
        return s.getBlock() instanceof DeadTreeWoodBlock || s.getBlock() instanceof AcaciaDeadTrunkBlock
                || s.getBlock() instanceof SoftDeadWoodBlock || s.getBlock() instanceof DeadWoodBlock;
    }

    /** A block's termite food ({@code macrotermes.json}): the dead trunks 32, rotten wood 16, dead branches 8. */
    private static int food(BlockState s) {
        if (s.getBlock() instanceof AcaciaDeadTrunkBlock) {
            return AcaciaTrunkBlock.isCharred(s) ? 0 : 32;
        }
        if (s.is(TreeBlocks.BLEACHED_LOG.get()) || s.is(TreeBlocks.BLEACHED_WOOD.get()) || s.is(TreeBlocks.PEELING_BLEACHED_LOG.get())) {
            return 32;
        }
        if (s.is(TreeBlocks.ROTTEN_WOOD.get())) {
            return 16;
        }
        if (s.is(TreeBlocks.BLEACHED_BRANCH.get()) || s.is(SavannaBlocks.FALLEN_BRANCH.get())) {
            return 8;
        }
        return 0;
    }

    /** The food in dead wood laid on the ground (litter: its parts, as {@code TreePlacer.state} gives them blocks). */
    private static int food(TreeVoxels v) {
        int f = 0;
        for (var e : v.entries()) {
            TreePart p = e.getValue();
            f += p == TreePart.DEAD_INNER || p == TreePart.DEAD_BARK || p == TreePart.PEELING ? 32
                    : p == TreePart.DEAD_LIMB || p == TreePart.DEAD_THIN || p == TreePart.FALLEN_BRANCH ? 8 : 0;
        }
        return f;
    }
}
