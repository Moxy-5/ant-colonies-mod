package com.antcolonies.savanna.tree.acacia;

import com.antcolonies.savanna.block.AcaciaHangingBlock;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaRootBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.registry.AcaciaBlocks;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.tree.TreeKind;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A new acacia ({@link AcaciaTree}) as blocks: a {@link TreePlacer.Placed} the tree book grows and places as it does
 * today's trees (the remake's step 5; step 4 put them straight into the world). The trunk's bark is the shape's, with the
 * page's drawing rule for the furrowed rib: on a living or standing dead tree from the age 0.7, trunk columns picked by
 * {@code hash3(x, 0, z, 61)} (a quarter of the umbrella thorn's, a third of the camel thorn's) between y 1 and 7 show the
 * rib (a dead tree's the peeling bark). A limb cube's block keeps its cubes ({@link TreePlacer.Placed#cubes}); a leaf
 * sharing a limb block's cell is kept on the limb block. Below the young look ({@link TreeLife#YOUNG}) a tree is its
 * kind's seedling, today's seedling block (the page's own seedling is the same cross).
 */
public final class AcaciaPlacer {
    /** The page's seeds: a game seed {@code s} is the page's tree {@code 1 + floorMod(s, PAGE_SEEDS)} (the remake's pick 2). */
    public static final int PAGE_SEEDS = 100_000;

    private AcaciaPlacer() {
    }

    /** What a placed shape holds: whole blocks, limb blocks and their cubes, leaf cells (rims and those on limbs among them), root steps, hanging. */
    public record Counts(int trunk, int limbBlocks, int cubes, int leaves, int rims, int leafLimbs, int roots, int hanging) {
        public int blocks() {
            return trunk + limbBlocks + leaves - leafLimbs + roots + hanging;
        }
    }

    /** The page's tree for a game seed. */
    public static int pageSeed(long seed) {
        return 1 + (int) Math.floorMod(seed, (long) PAGE_SEEDS);
    }

    /** Whether a new acacia kind is an umbrella thorn (else a camel thorn). */
    public static boolean umbrella(TreeKind kind) {
        return kind.form().startsWith("umbrella");
    }

    /** The page's form (A or B) a tree of this kind and game seed has. */
    public static char form(TreeKind kind, long seed) {
        return kind.shapeFor(seed).name().charAt(0);
    }

    /** The lowest game seed that is the page's tree {@code pageSeed} in form {@code form}. */
    public static long gameSeed(TreeKind kind, char form, int pageSeed) {
        return gameSeed(kind, form, pageSeed, Double.NaN, 0);
    }

    /**
     * The lowest game seed that is the page's tree {@code pageSeed} in form {@code form} and, planted at {@code age} on
     * day {@code today}, lives to be grown (the tree book's daily dice, {@link TreeLife#deathChance}: 4 seedlings in 5
     * and half the young die); age NaN: any. The test command's trees, so one planted to watch it grow does grow.
     */
    public static long gameSeed(TreeKind kind, char form, int pageSeed, double age, long today) {
        for (long k = 0; k < 4096; k++) {
            long s = Math.floorMod(pageSeed - 1, PAGE_SEEDS) + PAGE_SEEDS * k;
            if (form(kind, s) == form && (Double.isNaN(age) || livesToGrown(s, age, today))) {
                return s;
            }
        }
        throw new IllegalStateException("no seed of form " + form);
    }

    /** Whether a tree of this seed, at this age on this day, lives to be grown (the book's own dice day by day). */
    static boolean livesToGrown(long seed, double age, long today) {
        double a = age, speed = TreeLife.speed(seed);
        for (long d = 1; a < 1.0 && d < 1000; d++) {
            double next = TreeLife.grow(a, speed);
            if (TreeLife.dice(seed, today + d).nextDouble() < TreeLife.deathChance(a, next)) {
                return false;
            }
            a = next;
        }
        return true;
    }

    /**
     * The tree of this new acacia kind, game seed, age and stage as blocks (the tree book's shapes: {@code
     * TreePlacer.placed}). Till the remake's step 6 a new acacia does not die (the book's {@code kill}); a dead stage asked
     * for anyway (a cut trunk working out its fall) is the page's dead tree, dead at this age.
     */
    public static TreePlacer.Placed placed(TreeKind kind, long seed, double age, TreeStage stage) {
        boolean umbrella = umbrella(kind);
        if (age < TreeLife.YOUNG) {
            BlockState seedling = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(kind.blocks().seedling())).defaultBlockState();
            return new TreePlacer.Placed(new int[] {0}, new int[] {0}, new int[] {0}, new BlockState[] {seedling}, new boolean[1],
                    0, 0, 0, 0, 0, 0, null, null);
        }
        AcaciaTree.Dead how = switch (stage) {
            case LIVING -> AcaciaTree.Dead.NONE;
            case SHED -> AcaciaTree.Dead.SHED;
            case FALLEN -> AcaciaTree.Dead.FALLEN;
            default -> AcaciaTree.Dead.SNAG;
        };
        double a = Math.min(age, 1.25);
        AcaciaTree tree = how == AcaciaTree.Dead.NONE ? AcaciaTree.living(umbrella, form(kind, seed), pageSeed(seed), a)
                : AcaciaTree.dead(umbrella, form(kind, seed), pageSeed(seed), how, a, 1.0);
        return shape(umbrella, tree, how, a);
    }

    /**
     * The tree as blocks round its foot: trunk, root steps, limb blocks with their cubes, leaves, hanging. {@code age} is
     * the age it was shaped at (a dead tree's, the age it died at), {@code how} how it is dead (or not). The trunk's
     * blocks at the ground hold the tree up (the trunk goes down to meet a dip under it).
     */
    public static TreePlacer.Placed shape(boolean umbrella, AcaciaTree tree, AcaciaTree.Dead how, double age) {
        AcaciaBlocks.Kind kind = AcaciaBlocks.kind(umbrella);
        boolean dead = how != AcaciaTree.Dead.NONE, fallen = how == AcaciaTree.Dead.FALLEN;
        Cells put = new Cells();

        for (AcaciaTree.Wood w : tree.trunk) {
            boolean rib = rib(umbrella, fallen, age, w.x(), w.y(), w.z());
            put.add(w.x(), w.y(), w.z(),
                    kind.trunk().get().defaultBlockState().setValue(AcaciaTrunkBlock.BARK, bark(w.tile(), rib, dead)), null, w.y() == 0 && !fallen);
        }
        for (AcaciaTree.Root r : tree.roots) {
            put.add(r.x(), 0, r.z(),
                    kind.root().get().defaultBlockState().setValue(AcaciaRootBlock.STEP, r.step()).setValue(AcaciaRootBlock.DEAD, dead), null, false);
        }
        // Limb cubes by block.
        Long2ObjectLinkedOpenHashMap<LimbCubes.Builder> limbs = new Long2ObjectLinkedOpenHashMap<>();
        for (AcaciaTree.Cube c : tree.limbs) {
            int bx = Math.floorDiv(c.ix(), 4), by = Math.floorDiv(c.iy(), 4), bz = Math.floorDiv(c.iz(), 4);
            limbs.computeIfAbsent(AcaciaTree.key(bx, by, bz), k -> new LimbCubes.Builder())
                    .put(c.ix() - bx * 4, c.iy() - by * 4, c.iz() - bz * 4, c.tile());
        }
        Long2ObjectLinkedOpenHashMap<AcaciaTree.Leaf> leafAt = new Long2ObjectLinkedOpenHashMap<>();
        for (AcaciaTree.Leaf lf : tree.leaves) {
            leafAt.put(AcaciaTree.key(lf.x(), lf.y(), lf.z()), lf);
        }
        for (var e : limbs.long2ObjectEntrySet()) {
            long k = e.getLongKey();
            AcaciaTree.Leaf lf = leafAt.get(k);
            AcaciaLimbBlock.Leaf leaf = lf != null ? limbLeaf(lf) : AcaciaLimbBlock.Leaf.NONE;
            put.add(unX(k), unY(k), unZ(k),
                    kind.limb().get().defaultBlockState().setValue(AcaciaLimbBlock.LEAF, leaf), e.getValue().build(), false);
        }
        for (var e : leafAt.long2ObjectEntrySet()) {
            if (limbs.containsKey(e.getLongKey())) {
                continue;
            }
            AcaciaTree.Leaf lf = e.getValue();
            put.add(lf.x(), lf.y(), lf.z(), leafState(kind, lf), null, false);
        }
        for (AcaciaTree.Hanging h : tree.hanging) {
            if (limbs.containsKey(AcaciaTree.key(h.x(), h.y(), h.z()))) {
                continue;
            }
            Block b = switch (h.kind()) {
                case WISP -> kind.wisp().get();
                case PODS -> AcaciaBlocks.CAMEL_THORN_HANGING_PODS.get();
                default -> AcaciaBlocks.HANGING_THORNS.get();
            };
            put.add(h.x(), h.y(), h.z(), b.defaultBlockState(), null, false);
        }

        return put.placed();
    }

    /**
     * A shape's cells as they are added: trunk, roots, limbs, leaves, hanging; a cell already taken keeps its block (a
     * limb's cubes inside a trunk block are hidden in it, as the page draws the whole trunk block over them; a leaf in a
     * trunk block, a cross in a leaf).
     */
    private static final class Cells {
        private final List<int[]> at = new ArrayList<>();
        private final List<BlockState> states = new ArrayList<>();
        private final List<LimbCubes> cubes = new ArrayList<>();
        private final List<Boolean> holds = new ArrayList<>();
        private final Long2IntOpenHashMap index = new Long2IntOpenHashMap();

        Cells() {
            index.defaultReturnValue(-1);
        }

        void add(int x, int y, int z, BlockState state, LimbCubes c, boolean hold) {
            if (index.putIfAbsent(AcaciaTree.key(x, y, z), at.size()) >= 0) {
                return;
            }
            at.add(new int[] {x, y, z});
            states.add(state);
            cubes.add(c);
            holds.add(hold);
        }

        TreePlacer.Placed placed() {
            int n = at.size();
            int[] xs = new int[n], ys = new int[n], zs = new int[n];
            boolean[] hold = new boolean[n];
            int minX = 0, minY = 0, minZ = 0, maxX = 0, maxY = 0, maxZ = 0;
            for (int i = 0; i < n; i++) {
                xs[i] = at.get(i)[0];
                ys[i] = at.get(i)[1];
                zs[i] = at.get(i)[2];
                hold[i] = holds.get(i);
                minX = Math.min(minX, xs[i]);
                minY = Math.min(minY, ys[i]);
                minZ = Math.min(minZ, zs[i]);
                maxX = Math.max(maxX, xs[i]);
                maxY = Math.max(maxY, ys[i]);
                maxZ = Math.max(maxZ, zs[i]);
            }
            return new TreePlacer.Placed(xs, ys, zs, states.toArray(BlockState[]::new), hold, minX, minY, minZ, maxX, maxY, maxZ, null,
                    cubes.toArray(LimbCubes[]::new));
        }
    }

    /** What a new acacia's shape holds, by its blocks. */
    public static Counts count(TreePlacer.Placed p) {
        int trunk = 0, limbBlocks = 0, cubes = 0, leaves = 0, rims = 0, leafLimbs = 0, roots = 0, hanging = 0;
        for (int i = 0; i < p.size(); i++) {
            BlockState s = p.states()[i];
            Block b = s.getBlock();
            if (b instanceof AcaciaTrunkBlock) {
                trunk++;
            } else if (b instanceof AcaciaLimbBlock) {
                limbBlocks++;
                cubes += p.cubesAt(i) == null ? 0 : p.cubesAt(i).count();
                if (s.getValue(AcaciaLimbBlock.LEAF) != AcaciaLimbBlock.Leaf.NONE) {
                    leaves++;
                    leafLimbs++;
                    rims += s.getValue(AcaciaLimbBlock.LEAF) == AcaciaLimbBlock.Leaf.RIM ? 1 : 0;
                }
            } else if (b instanceof AcaciaLeavesBlock) {
                leaves++;
                rims += b == AcaciaBlocks.UMBRELLA_THORN_RIM.get() ? 1 : 0;
            } else if (b instanceof AcaciaRootBlock) {
                roots++;
            } else if (b instanceof AcaciaHangingBlock) {
                hanging++;
            }
        }
        return new Counts(trunk, limbBlocks, cubes, leaves, rims, leafLimbs, roots, hanging);
    }

    /** The trunk block's bark for a shape's tile (and the page's rib rule). */
    static AcaciaTrunkBlock.Bark bark(int tile, boolean rib, boolean dead) {
        if (rib) {
            return dead ? AcaciaTrunkBlock.Bark.DEAD_PEEL : AcaciaTrunkBlock.Bark.RIB;
        }
        return switch (tile) {
            case AcaciaTiles.UMB_BARK1, AcaciaTiles.CAM_BARK1 -> AcaciaTrunkBlock.Bark.LIVE_2;
            case AcaciaTiles.UMB_ANCIENT, AcaciaTiles.CAM_ANCIENT -> AcaciaTrunkBlock.Bark.ANCIENT;
            case AcaciaTiles.UMB_RIB, AcaciaTiles.CAM_RIB -> AcaciaTrunkBlock.Bark.RIB;
            case AcaciaTiles.DEAD_SILVER -> AcaciaTrunkBlock.Bark.DEAD_SILVER;
            case AcaciaTiles.DEAD_PEEL -> AcaciaTrunkBlock.Bark.DEAD_PEEL;
            default -> AcaciaTrunkBlock.Bark.LIVE_0;
        };
    }

    /** The page's {@code useRib}: a trunk column showing the furrowed rib. */
    static boolean rib(boolean umbrella, boolean fallen, double age, int x, int y, int z) {
        return !fallen && JsMath.clamp(age, 0, 1) >= 0.7 && y >= 1 && y <= 7
                && JsMath.hash3(x, 0, z, 61) < (umbrella ? 0.25 : 0.35);
    }

    private static AcaciaLimbBlock.Leaf limbLeaf(AcaciaTree.Leaf lf) {
        if (lf.rim()) {
            return AcaciaLimbBlock.Leaf.RIM;
        }
        return switch (lf.tile()) {
            case AcaciaTiles.UMB_L_TOP, AcaciaTiles.CAM_L_TOP -> AcaciaLimbBlock.Leaf.TOP;
            case AcaciaTiles.UMB_L_SHADE, AcaciaTiles.CAM_L_SHADE -> AcaciaLimbBlock.Leaf.SHADE;
            default -> AcaciaLimbBlock.Leaf.MID;
        };
    }

    private static BlockState leafState(AcaciaBlocks.Kind kind, AcaciaTree.Leaf lf) {
        if (lf.rim()) {
            return AcaciaBlocks.UMBRELLA_THORN_RIM.get().defaultBlockState();
        }
        AcaciaLeavesBlock.Tone tone = switch (lf.tile()) {
            case AcaciaTiles.UMB_L_TOP, AcaciaTiles.CAM_L_TOP -> AcaciaLeavesBlock.Tone.TOP;
            case AcaciaTiles.UMB_L_SHADE, AcaciaTiles.CAM_L_SHADE -> AcaciaLeavesBlock.Tone.SHADE;
            default -> AcaciaLeavesBlock.Tone.MID;
        };
        return kind.leaves().get().defaultBlockState().setValue(AcaciaLeavesBlock.TONE, tone);
    }

    /** Takes away every new-acacia block within {@code reach} blocks across and {@code below} to {@code above} up of foot. */
    public static int clear(Level level, BlockPos foot, int reach, int below, int above, int flags) {
        int n = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                for (int y = -below; y <= above; y++) {
                    Block b = level.getBlockState(at.setWithOffset(foot, x, y, z)).getBlock();
                    if (b instanceof AcaciaTrunkBlock || b instanceof AcaciaLimbBlock || b instanceof AcaciaLeavesBlock
                            || b instanceof AcaciaRootBlock || b instanceof AcaciaHangingBlock) {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), flags);
                        n++;
                    }
                }
            }
        }
        return n;
    }

    static int unX(long k) {
        return (int) ((k >>> 42) & 0x1FFFFF) - 0x100000;
    }

    static int unY(long k) {
        return (int) ((k >>> 21) & 0x1FFFFF) - 0x100000;
    }

    static int unZ(long k) {
        return (int) (k & 0x1FFFFF) - 0x100000;
    }
}
