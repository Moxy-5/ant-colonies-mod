package com.antcolonies.savanna.sandbox;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The bounded disposable lineage arena. Creating this layout alone does not start any biological trial. */
final class Phase8Arena {
    static final int FORMAT = 6;
    static final int PLOTS = 3;
    private static final Set<String> ONE_PARENT_KEYS = Set.of("claims");
    private static final Set<String> TWO_PARENT_KEYS = Set.of("secondParent", "claims");
    private static final Set<String> CLAIM_KEYS = Set.of("plot", "pair", "daughter", "committed");
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private Phase8Arena() {}

    static BlockPos min(BlockPos origin) { return origin.offset(-42, -8, -19); }
    static BlockPos max(BlockPos origin) { return origin.offset(42, 18, 24); }
    static BlockPos observation(BlockPos origin) { return origin.offset(0, 0, -17); }
    static BlockPos parent(BlockPos origin, boolean second) { return origin.offset(second ? 20 : -20, 0, -4); }

    static BlockPos plot(BlockPos origin, int index) {
        if (index < 0 || index >= PLOTS) throw new IllegalArgumentException("Invalid lineage plot.");
        return origin.offset((index - 1) * 23, 0, 17);
    }

    /** Exact palette of the inert layout, used to refuse edits to the scene footprint at reset. */
    static BlockState preparedState(BlockPos origin, BlockPos cell, boolean twoParents) {
        int y = cell.getY() - origin.getY();
        if (y >= 0) return Blocks.AIR.defaultBlockState();
        if (y == -8) return Blocks.STONE.defaultBlockState();
        if (y < -1) return Blocks.DIRT.defaultBlockState();
        int x = cell.getX() - origin.getX();
        int z = cell.getZ() - origin.getZ();
        if (z == -4 && (x == -20 || twoParents && x == 20))
            return Blocks.CYAN_TERRACOTTA.defaultBlockState();
        if (z == -17 && x == 0) return Blocks.SMOOTH_STONE.defaultBlockState();
        if ((z == 11 || z == 23) && (x == -23 || x == 0 || x == 23))
            return Blocks.ORANGE_TERRACOTTA.defaultBlockState();
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    static void prepare(ServerLevel level, TermiteSandboxSession.Scene scene) {
        // Session already validated all bounds and ownership. Only write to the originally empty footprint.
        var origin = scene.origin();
        for (BlockPos cell : BlockPos.betweenClosed(scene.min(), origin.offset(42, -1, 24))) {
            var state = preparedState(origin, cell, scene.kind().twoParents());
            if (!level.setBlock(cell, state, FLAGS))
                throw new IllegalStateException("Could not prepare lineage arena at " + cell.toShortString() + ".");
        }
    }

    static boolean mayClear(TermiteSandboxSession.Scene scene, BlockPos cell, BlockState state) {
        // Treat a missing fixture block as harmless. Never erase a replacement or a block in an originally empty cell.
        return state.isAir() || state == preparedState(scene.origin(), cell,
                scene.kind().twoParents());
    }

    /**
     * Slot ownership only. The colony and encounter data will own biology and partner state.
     * Reserved IDs are known to this session but cannot authorize an entity join or a reset.
     */
    static final class Ownership {
        final UUID firstParent;
        final @Nullable UUID secondParent;
        private final List<Claim> claims = new ArrayList<>();

        Ownership(UUID firstParent, @Nullable UUID secondParent) {
            this.firstParent = firstParent;
            this.secondParent = secondParent;
        }

        boolean live(UUID id) {
            return firstParent.equals(id) || id.equals(secondParent)
                    || claims.stream().anyMatch(c -> c.committed() && id.equals(c.daughter()));
        }

        boolean reserved(UUID id) {
            return claims.stream().anyMatch(c -> !c.committed() && id.equals(c.daughter()));
        }

        List<UUID> liveIds() {
            var out = new ArrayList<UUID>();
            out.add(firstParent);
            if (secondParent != null) out.add(secondParent);
            claims.stream().filter(Claim::committed).map(Claim::daughter).forEach(out::add);
            return List.copyOf(out);
        }

        List<Claim> claims() { return List.copyOf(claims); }

        CompoundTag save() {
            var tag = new CompoundTag();
            if (secondParent != null) tag.putUUID("secondParent", secondParent);
            var list = new ListTag();
            for (var claim : claims) {
                var row = new CompoundTag();
                row.putInt("plot", claim.plot());
                row.putUUID("pair", claim.pair());
                row.putUUID("daughter", claim.daughter());
                row.putBoolean("committed", claim.committed());
                list.add(row);
            }
            tag.put("claims", list);
            return tag;
        }

        static @Nullable Ownership load(CompoundTag tag, UUID first, boolean two, Predicate<UUID> minted) {
            if (!tag.getAllKeys().equals(two ? TWO_PARENT_KEYS : ONE_PARENT_KEYS)
                    || two && !tag.hasUUID("secondParent")) return null;
            UUID second = two ? tag.getUUID("secondParent") : null;
            if (!minted.test(first) || second != null && (second.equals(first) || !minted.test(second))) return null;
            if (!(tag.get("claims") instanceof ListTag rows) || rows.size() > PLOTS) return null;
            var result = new Ownership(first, second);
            var plots = new HashSet<Integer>();
            var pairs = new HashSet<UUID>();
            var owners = new HashSet<>(result.liveIds());
            for (Tag row : rows) {
                if (!(row instanceof CompoundTag entry) || !entry.getAllKeys().equals(CLAIM_KEYS)
                        || !entry.contains("plot", Tag.TAG_INT) || !entry.hasUUID("pair")
                        || !entry.hasUUID("daughter") || !entry.contains("committed", Tag.TAG_BYTE)) return null;
                int plot = entry.getInt("plot");
                UUID pair = entry.getUUID("pair"), daughter = entry.getUUID("daughter");
                byte committed = entry.getByte("committed");
                if (plot < 0 || plot >= PLOTS || committed < 0 || committed > 1
                        || !minted.test(daughter) || !plots.add(plot) || !pairs.add(pair) || !owners.add(daughter))
                    return null;
                result.claims.add(new Claim(plot, pair, daughter, committed == 1));
            }
            return result;
        }
    }

    record Claim(int plot, UUID pair, UUID daughter, boolean committed) {}
}
