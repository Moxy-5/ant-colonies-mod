package com.antcolonies.speed;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Minecraft's spawner no longer tries, in a chunk, the mods' spawning groups that nothing near that chunk could spawn.
 *
 * <p>Every tick Minecraft tries every spawning group in every chunk within 128 blocks of a player: a random spot, then up
 * to three looks for a player, a biome and that biome's spawn list. It has 7 groups of its own; the mods add 25 more, each
 * with its own share of the room, and measured (2026-12-22, a player standing in the dry savanna, view 16) the spawner was
 * the dearest single thing in the tick, 3.4 ms of 15.3. More than half of those groups live in river water only: far
 * from any river every try finds an empty list and spawns nothing.
 *
 * <p>So each chunk keeps which of the mods' groups have a spawn list in any biome (or in any structure's own list) a try
 * from it could reach: a try wanders at most 20 blocks from its chunk before it asks for the list, so the chunks two
 * round it are looked at. The others are left out of the round. Nothing spawns more or less often for it: a try left out
 * is one that could only have ended with nothing. Where a chunk's surroundings are not loaded, every group is tried as before.
 * Minecraft's own groups are always tried (another mod may add to their lists as they are asked for).
 *
 * <p>Switched in by {@code mixin/SpawnReachMixin}. On the server's thread only.
 */
public final class SpawnReach {
    /** Whether groups are left out (false: Minecraft's own way; {@code watch/Flight} sets it to measure one against the other). */
    public static boolean on = !Boolean.getBoolean("antcolonies.spawnReachOff");
    /** Chunks round one that a try from it can ask the biome of: 4 steps of 5 blocks, and a biome's edge is drawn up to 4 blocks off. */
    static final int REACH = 2;
    /** A chunk's groups are worked out again after this long and up to twice it (ticks: 30 s to a minute), should its biomes be changed by a command. */
    static final int KEEP = 600;
    /** A chunk whose surroundings are not all loaded is looked at again this soon (ticks). */
    static final int KEEP_UNKNOWN = 20;

    private record Groups(MobCategory[] tried, long until) {
    }

    /** What is known of one world: each chunk's groups to try, and each chunk's own groups with a spawn list (bits by group). */
    private static final class Known {
        final Long2ObjectOpenHashMap<Groups> tried = new Long2ObjectOpenHashMap<>();
        final Long2LongOpenHashMap own = new Long2LongOpenHashMap();
        long clearedAt;
    }

    private static final Map<ServerLevel, Known> KNOWN = new WeakHashMap<>();
    private static final Map<Biome, Long> LISTS = new IdentityHashMap<>();
    /** One array for each set of groups, so chunks alike share it. */
    private static final Map<Long, MobCategory[]> ARRAYS = new java.util.HashMap<>();
    private static ServerLevel lastLevel;
    private static Known last;

    private SpawnReach() {
    }

    /** The groups the spawner tries in this chunk, out of {@code all} it would have tried. */
    public static MobCategory[] of(ServerLevel level, LevelChunk chunk, MobCategory[] all) {
        if (!on || MobCategory.values().length > Long.SIZE) {
            return all;
        }
        if (level != lastLevel) {
            lastLevel = level;
            last = KNOWN.computeIfAbsent(level, l -> new Known());
        }
        Known known = last;
        long now = level.getGameTime(), at = chunk.getPos().toLong();
        Groups mine = known.tried.get(at);
        if (mine == null || now >= mine.until || now < mine.until - 2L * KEEP) {
            if (now - known.clearedAt >= KEEP || now < known.clearedAt) {
                known.clearedAt = now;
                known.own.clear();
                known.tried.values().removeIf(g -> now >= g.until);
            }
            long reach = reach(level, chunk.getPos(), known);
            // (chunks do not all come due in one tick: each waits up to twice as long, by its place)
            mine = reach == -1L ? new Groups(all, now + KEEP_UNKNOWN) : new Groups(array(all, reach), now + KEEP + Math.floorMod(at * 31 + (at >>> 32) * 17, KEEP));
            known.tried.put(at, mine);
        }
        return mine.tried;
    }

    private static MobCategory[] array(MobCategory[] all, long reach) {
        return ARRAYS.computeIfAbsent(reach, bits -> Arrays.stream(all).filter(c -> !added(c) || (bits & 1L << c.ordinal()) != 0).toArray(MobCategory[]::new));
    }

    /** Whether a mod added this group (Minecraft's own have plain names, an added one's begins with its mod's). */
    private static boolean added(MobCategory group) {
        return group.getName().indexOf(':') >= 0;
    }

    /** The groups with a spawn list anywhere a try from this chunk can ask (bits by group), or -1: not all of it is loaded. */
    private static long reach(ServerLevel level, ChunkPos pos, Known known) {
        long bits = 0;
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                long at = ChunkPos.asLong(pos.x + dx, pos.z + dz);
                if (!known.own.containsKey(at)) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x + dx, pos.z + dz);
                    if (chunk == null) {
                        return -1L;
                    }
                    known.own.put(at, own(chunk));
                }
                bits |= known.own.get(at);
            }
        }
        return bits;
    }

    /** The groups with a spawn list in one of this chunk's biomes or of a structure on it (bits by group). */
    static long own(LevelChunk chunk) {
        long[] bits = {0};
        for (LevelChunkSection section : chunk.getSections()) {
            section.getBiomes().getAll(biome -> bits[0] |= lists(biome));
        }
        for (Structure structure : chunk.getAllReferences().keySet()) {
            for (MobCategory group : structure.spawnOverrides().keySet()) {
                bits[0] |= 1L << group.ordinal();
            }
        }
        return bits[0];
    }

    private static long lists(Holder<Biome> biome) {
        return LISTS.computeIfAbsent(biome.value(), b -> {
            long bits = 0;
            for (MobCategory group : MobCategory.values()) {
                if (!b.getMobSettings().getMobs(group).isEmpty()) {
                    bits |= 1L << group.ordinal();
                }
            }
            return bits;
        });
    }

    /** The server has stopped: the next world's biomes are other objects. */
    public static void clear() {
        KNOWN.clear();
        LISTS.clear();
        ARRAYS.clear();
        lastLevel = null;
        last = null;
    }
}
