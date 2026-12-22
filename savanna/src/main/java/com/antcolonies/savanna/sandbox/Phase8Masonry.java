package com.antcolonies.savanna.sandbox;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.block.TermiteRampBlock;
import com.antcolonies.savanna.block.TermiteSpireBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Only successful presses, reshapes and first bed placements by this parent. The parent's mound and the independently
 * saved arena each hold a copy. Neither grants permission on its own. Missing in earlier saves:
 * never backfill authority by scanning the world, the plan, or the elapsed construction time.
 */
public final class Phase8Masonry {
    public static final String KEY = "phase6MoundParentPressV1";
    public static final String SURFACE = "phase6MoundParentSurfaceV1";
    static final int RADIUS = 11;
    private BlockPos stableCenter;
    private static final int LIMIT = 4096;

    void prepareSurface(BlockPos center) { stableCenter = center.immutable(); }

    boolean sameSurface(Phase8Masonry other) { return java.util.Objects.equals(stableCenter, other.stableCenter); }

    boolean stableSurfaceAt(BlockPos cell) {
        return stableCenter != null && cell.getY() == stableCenter.getY() - 1
                && Math.abs(cell.getX() - stableCenter.getX()) <= RADIUS
                && Math.abs(cell.getZ() - stableCenter.getZ()) <= RADIUS;
    }
    private final Map<BlockPos, Integer> built = new LinkedHashMap<>();

    private static final int BED = 17;

    private static boolean inside(BlockPos center, BlockPos pos, int kind) {
        if (kind == BED) return pos.getY() == center.getY() - 3
                && Math.abs(pos.getX() - center.getX()) <= 14 && Math.abs(pos.getZ() - center.getZ()) <= 14;
        return Math.abs(pos.getX() - center.getX()) <= 14 && Math.abs(pos.getZ() - center.getZ()) <= 14
                && pos.getY() >= center.getY() && pos.getY() <= center.getY() + 13;
    }

    // Age, tunnel doors and chimney width change naturally; a replaced block invalidates its
    // receipt in onRemove. A mound layer added by a player is not the same amount of soil.
    private static int material(BlockState state) {
        // A bed is a living heap; fresh/ripe and layer counts change without replacing the block.
        if (state.is(SavannaBlocks.FUNGUS_COMB.get())) return BED;
        if (state.is(SavannaBlocks.TERMITE_MOUND.get())) return state.getValue(TermiteMoundBlock.LAYERS);
        if (state.is(SavannaBlocks.TERMITE_TUNNEL.get())) return 6;
        if (state.is(SavannaBlocks.TERMITE_COMPACT_MOUTH.get())) return 7;
        if (state.is(SavannaBlocks.TERMITE_SPIRE.get())) return 8 + state.getValue(TermiteSpireBlock.THICKNESS);
        if (state.is(SavannaBlocks.TERMITE_RAMP.get())) return 13 + state.getValue(TermiteRampBlock.FACING).get2DDataValue();
        return 0;
    }

    boolean matches(BlockPos pos, BlockState state) {
        Integer value = built.get(pos);
        return value != null && value == material(state);
    }

    boolean forget(BlockPos pos) {
        return built.remove(pos) != null;
    }

    boolean note(BlockPos center, BlockPos pos, BlockState state) {
        int kind = material(state);
        if (kind == 0 || !inside(center, pos, kind) || built.size() >= LIMIT && !built.containsKey(pos)) return false;
        built.put(pos.immutable(), kind);
        return true;
    }

    public void save(CompoundTag tag) {
        if (stableCenter != null) tag.putLong(SURFACE, stableCenter.asLong());
        if (built.isEmpty()) return;
        var entries = new ListTag();
        built.forEach((pos, kind) -> {
            var row = new CompoundTag();
            row.putLong("pos", pos.asLong());
            row.putInt("material", kind);
            entries.add(row);
        });
        tag.put(KEY, entries);
    }

    public boolean read(CompoundTag tag, BlockPos center) {
        if (tag.contains(SURFACE)) {
            if (!tag.contains(SURFACE, Tag.TAG_LONG) || tag.getLong(SURFACE) != center.asLong()) return false;
            prepareSurface(center);
        }
        if (!tag.contains(KEY)) return true;
        if (!(tag.get(KEY) instanceof ListTag entries) || entries.isEmpty() || entries.size() > LIMIT) return false;
        for (Tag raw : entries) {
            if (!(raw instanceof CompoundTag row) || !row.getAllKeys().equals(Set.of("pos", "material"))
                    || !row.contains("pos", Tag.TAG_LONG) || !row.contains("material", Tag.TAG_INT)) return false;
            BlockPos pos = BlockPos.of(row.getLong("pos"));
            int kind = row.getInt("material");
            if (!inside(center, pos, kind) || kind < 1 || kind > BED || built.putIfAbsent(pos, kind) != null) return false;
        }
        return true;
    }
}
