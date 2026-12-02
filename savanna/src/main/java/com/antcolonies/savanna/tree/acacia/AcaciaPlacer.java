package com.antcolonies.savanna.tree.acacia;

import com.antcolonies.savanna.block.AcaciaHangingBlock;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.AcaciaRootBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.registry.AcaciaBlocks;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sets a new acacia ({@link AcaciaTree}) into the world as its blocks (the remake's step 4; only the test command and the
 * tests use it till the trees grow by themselves in step 5). The trunk's bark is the shape's, with the page's drawing
 * rule for the furrowed rib: on a living or standing dead tree from the age 0.7, trunk columns picked by
 * {@code hash3(x, 0, z, 61)} (a quarter of the umbrella thorn's, a third of the camel thorn's) between y 1 and 7 show the
 * rib (a dead tree's the peeling bark). A limb cube's block keeps its cubes; a leaf sharing a limb block's cell is kept
 * on the limb block.
 */
public final class AcaciaPlacer {
    private AcaciaPlacer() {
    }

    /** What was put: whole blocks, limb blocks and their cubes, leaf cells (rims among them), root steps, hanging. */
    public record Placed(int trunk, int limbBlocks, int cubes, int leaves, int rims, int leafLimbs, int roots, int hanging) {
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

    /**
     * Puts the tree with its foot at {@code foot}. {@code age} is the age it was shaped at (for a dead tree the age it
     * died at), {@code how} how it is dead (or not).
     */
    public static Placed place(Level level, BlockPos foot, boolean umbrella, AcaciaTree tree, AcaciaTree.Dead how, double age,
            int flags) {
        AcaciaBlocks.Kind kind = AcaciaBlocks.kind(umbrella);
        boolean dead = how != AcaciaTree.Dead.NONE, fallen = how == AcaciaTree.Dead.FALLEN;
        int trunk = 0, roots = 0, leaves = 0, rims = 0, leafLimbs = 0, hanging = 0, cubes = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

        for (AcaciaTree.Wood w : tree.trunk) {
            boolean rib = rib(umbrella, fallen, age, w.x(), w.y(), w.z());
            level.setBlock(at.setWithOffset(foot, w.x(), w.y(), w.z()),
                    kind.trunk().get().defaultBlockState().setValue(AcaciaTrunkBlock.BARK, bark(w.tile(), rib, dead)), flags);
            trunk++;
        }
        for (AcaciaTree.Root r : tree.roots) {
            level.setBlock(at.setWithOffset(foot, r.x(), 0, r.z()),
                    kind.root().get().defaultBlockState().setValue(AcaciaRootBlock.STEP, r.step()).setValue(AcaciaRootBlock.DEAD, dead), flags);
            roots++;
        }

        // Limb cubes by block.
        Long2ObjectLinkedOpenHashMap<LimbCubes.Builder> limbs = new Long2ObjectLinkedOpenHashMap<>();
        for (AcaciaTree.Cube c : tree.limbs) {
            int bx = Math.floorDiv(c.ix(), 4), by = Math.floorDiv(c.iy(), 4), bz = Math.floorDiv(c.iz(), 4);
            limbs.computeIfAbsent(AcaciaTree.key(bx, by, bz), k -> new LimbCubes.Builder())
                    .put(c.ix() - bx * 4, c.iy() - by * 4, c.iz() - bz * 4, c.tile());
            cubes++;
        }
        Long2ObjectLinkedOpenHashMap<AcaciaTree.Leaf> leafAt = new Long2ObjectLinkedOpenHashMap<>();
        for (AcaciaTree.Leaf lf : tree.leaves) {
            leafAt.put(AcaciaTree.key(lf.x(), lf.y(), lf.z()), lf);
        }
        for (var e : limbs.long2ObjectEntrySet()) {
            long k = e.getLongKey();
            int x = unX(k), y = unY(k), z = unZ(k);
            AcaciaTree.Leaf lf = leafAt.get(k);
            AcaciaLimbBlock.Leaf leaf = lf != null ? limbLeaf(lf) : AcaciaLimbBlock.Leaf.NONE;
            BlockPos p = foot.offset(x, y, z);
            level.setBlock(p, kind.limb().get().defaultBlockState().setValue(AcaciaLimbBlock.LEAF, leaf), flags);
            if (level.getBlockEntity(p) instanceof AcaciaLimbBlockEntity be) {
                be.setCubes(e.getValue().build());
            }
            if (lf != null) {
                leafLimbs++;
            }
        }
        for (var e : leafAt.long2ObjectEntrySet()) {
            if (limbs.containsKey(e.getLongKey())) {
                continue;
            }
            AcaciaTree.Leaf lf = e.getValue();
            level.setBlock(at.setWithOffset(foot, lf.x(), lf.y(), lf.z()), leafState(kind, lf), flags);
            leaves++;
            if (lf.rim()) {
                rims++;
            }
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
            level.setBlock(at.setWithOffset(foot, h.x(), h.y(), h.z()), b.defaultBlockState(), flags);
            hanging++;
        }
        return new Placed(trunk, limbs.size(), cubes, leaves + leafLimbs, rims, leafLimbs, roots, hanging);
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
