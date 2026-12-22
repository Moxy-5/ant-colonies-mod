package com.antcolonies.savanna.colony;

import java.util.Map;
import java.util.TreeMap;

import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.block.FungusCombBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Provenance only. Blocks and NestLedger remain the only stores of food. One bit per productive layer in
 * conveyor order (oldest ripe to newest fresh), and a count of verified tips. A layer ripening doesn't move
 * its bit. Going old removes its bit, with at most one tip gained from the oldest ripe layer. No item history.
 */
final class HarvestBeds {
    private record Marks(int layers, int tips, int shape) {}
    private static final Marks EMPTY = new Marks(0, 0, 0);
    private final Map<BlockPos, Marks> beds = new TreeMap<>();
    private int accepted;

    int accepted() { return accepted; }

    int verified() {
        return beds.values().stream().mapToInt(Marks::tips).sum();
    }

    /** Read only; bit zero is the physically lowest productive layer in this exact stack. */
    boolean bottomFromCut(BlockPos bed, BlockState state) {
        return (before(bed, state).layers() & 1) != 0;
    }

    int verifiedAt(BlockPos bed, BlockState state) {
        return before(bed, state).tips();
    }

    private static int shape(BlockState state) {
        if (!(state.getBlock() instanceof FungusCombBlock)) return 0;
        return (FungusCombBlock.layers(state) << 8) | (FungusCombBlock.old(state) << 4)
                | state.getValue(FungusCombBlock.NODULES);
    }

    private Marks before(BlockPos bed, BlockState state) {
        var prior = beds.get(bed);
        return prior != null && prior.shape() == shape(state) ? prior : EMPTY;
    }

    private void update(BlockPos bed, BlockState state, int layers, int tips) {
        if (!(state.getBlock() instanceof FungusCombBlock) || layers == 0 && tips == 0) {
            beds.remove(bed);
            return;
        }
        beds.put(bed.immutable(), new Marks(layers, tips, shape(state)));
    }

    void layerChanged(BlockPos bed, BlockState before, BlockState after, boolean cut) {
        var prior = before(bed, before);
        int marks = prior.layers();
        if (cut) {
            if (accepted < Integer.MAX_VALUE) accepted++;
            marks |= 1 << (FungusCombBlock.fresh(after) + FungusCombBlock.ripe(after) - 1);
        }
        update(bed, after, marks, prior.tips());
    }

    void age(BlockPos bed, BlockState before, BlockState after, int aged, boolean grew) {
        var prior = before(bed, before);
        int tips = prior.tips() + (grew ? prior.layers() & 1 : 0);
        update(bed, after, prior.layers() >>> aged, tips);
    }

    boolean withdraw(BlockPos bed, BlockState state, BlockState after) {
        var prior = before(bed, state);
        update(bed, after, prior.layers(), Math.max(0, prior.tips() - 1));
        return prior.tips() > 0;
    }

    void returned(BlockPos bed, BlockState state, BlockState after, boolean fromCut) {
        var prior = before(bed, state);
        update(bed, after, prior.layers(), prior.tips() + (fromCut ? 1 : 0));
    }

    void checkSupports(Level level) {
        beds.entrySet().removeIf(e -> LandReady.at(level, e.getKey())
                && shape(level.getBlockState(e.getKey())) != e.getValue().shape());
    }

    /** A counted withdrawal cannot identify a particular physical bed. Never certify its ambiguous remainder. */
    void countedWithdrawal() {
        beds.replaceAll((p, m) -> m.tips() == 0 ? m : new Marks(m.layers(), 0, m.shape()));
        beds.values().removeIf(m -> m.layers() == 0);
    }

    void save(CompoundTag seen) {
        seen.putInt("cutLayers", accepted);
        var rows = new ListTag();
        beds.forEach((bed, marks) -> {
            var tag = new CompoundTag();
            tag.putLong("bed", bed.asLong());
            tag.putInt("layers", marks.layers());
            tag.putInt("tips", marks.tips());
            tag.putInt("shape", marks.shape());
            rows.add(tag);
        });
        seen.put("plantBeds", rows);
    }

    void load(CompoundTag seen, boolean trial) {
        if (trial) {
            for (var key : new String[]{"combs", "fresh", "ripe", "old", "nodules", "cutLayers"}) {
                if (!seen.contains(key, Tag.TAG_INT) || seen.getInt(key) < 0)
                    throw new IllegalArgumentException("Invalid trial garden counter " + key);
            }
            if (!(seen.get("plantBeds") instanceof ListTag rows)
                    || !rows.isEmpty() && rows.getElementType() != Tag.TAG_COMPOUND
                    || seen.contains("allTipsVerified") && !seen.contains("allTipsVerified", Tag.TAG_BYTE)
                    || seen.contains("minimumLayers") && (!seen.contains("minimumLayers", Tag.TAG_INT)
                    || seen.getInt("minimumLayers") < 0 || seen.getInt("minimumLayers") > FungusCombBlock.MAX_COMB_LAYERS))
                throw new IllegalArgumentException("Invalid trial bed data");
        }
        accepted = Math.max(0, seen.getInt("cutLayers"));
        beds.clear();
        for (Tag row : seen.getList("plantBeds", Tag.TAG_COMPOUND)) {
            var tag = (CompoundTag) row;
            int shape = tag.getInt("shape");
            int productive = (shape >>> 8) - ((shape >>> 4) & 15);
            int mask = tag.getInt("layers"), tips = tag.getInt("tips");
            if (!tag.contains("bed", Tag.TAG_LONG) || !tag.contains("shape", Tag.TAG_INT)
                    || !tag.contains("layers", Tag.TAG_INT) || !tag.contains("tips", Tag.TAG_INT)
                    || (shape >>> 8) < 1 || (shape >>> 8) > FungusCombBlock.MAX_COMB_LAYERS
                    || (shape & 15) > FungusCombBlock.MAX_NODULES || productive < 0
                    || mask < 0 || mask >= (1 << productive) || tips < 0 || tips > (shape & 15)
                    || beds.containsKey(BlockPos.of(tag.getLong("bed")))) {
                if (trial) throw new IllegalArgumentException("Malformed trial bed");
                continue;
            }
            beds.put(BlockPos.of(tag.getLong("bed")), new Marks(mask, tips, shape));
        }
    }
}
