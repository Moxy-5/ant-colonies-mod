package com.antcolonies.savanna.worldgen;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The night's monsters on a savanna's edge (BUGS 615, 2026-12-08). Minecraft lets each player have 70 monsters on the land
 * within 128 blocks of them, and the whole world 70 for every 289 chunks round its players: with one player that land is
 * about 200 chunks, so about 48 monsters spread over it. The savannas spawn no monsters ({@code no_vanilla_mobs.json}), but
 * Minecraft still counts their chunks as room: near a savanna's edge all of a player's monsters crowd into the strip of
 * beach, sea or woodland that still spawns them (the user's report, 2026-12-06: 23 of 25 monsters on 4 beach chunks).
 *
 * <p>The one rule here: where a savanna is in a player's reach, their monster limit is Minecraft's own 70 for every 289
 * chunks, counted over the land where monsters may spawn ({@link #open}: a chunk's share of its column outside the
 * savannas, so the caves under a savanna still count). The strip then gets as many monsters as any other land of its
 * size; deep in a savanna, none but in the caves under it; away from savannas Minecraft's rule is untouched. The count of
 * a player's monsters is Minecraft's own ({@link LocalMobCapCalculator}, opened in {@code accesstransformer.cfg}).
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class MonsterCap {
    /** Minecraft's spawning reach: a chunk is a player's when its middle is within 128 blocks of them. */
    static final double REACH = 128.0;
    /** Minecraft's own 17 by 17 chunks (NaturalSpawner.MAGIC_NUMBER): the land each 70 monsters are given. */
    static final int CHUNKS_PER_CAP = 289;
    /** How often a player's land is weighed again while they stay in one chunk (10 s), as chunks load round them. */
    private static final int REFRESH_TICKS = 200;
    /** A chunk's column is read every 16 blocks from the floor of the world to its surface. */
    private static final int COLUMN_STEP = 16;

    /** How much of a chunk monsters may spawn in, 0 to 1; below 0 when it is not loaded (it holds no spawning then). */
    @FunctionalInterface
    interface ChunkWeight {
        double open(int chunkX, int chunkZ);
    }

    private record Weighed(long chunk, long tick, int limit) {}

    private static final Map<ServerPlayer, Weighed> WEIGHED = new WeakHashMap<>();

    private MonsterCap() {}

    /**
     * Fired by Minecraft for every spawn try (and its check) with the mobs that may spawn there: a monster is refused when
     * every player it would count for has reached their limit, as Minecraft's own local limit does at 70.
     */
    @SubscribeEvent
    public static void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.MONSTER || event.getSpawnerDataList().isEmpty()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        NaturalSpawner.SpawnState state = level.getChunkSource().getLastSpawnState();
        if (state == null) {
            return;
        }
        LocalMobCapCalculator counts = state.localMobCapCalculator;
        List<ServerPlayer> near = counts.getPlayersNear(new ChunkPos(event.getPos()));
        if (near.isEmpty()) {
            return;
        }
        for (ServerPlayer player : near) {
            LocalMobCapCalculator.MobCounts theirs = counts.playerMobCounts.get(player);
            int have = theirs == null ? 0 : theirs.counts.getInt(MobCategory.MONSTER);
            if (have < limit(level, player)) {
                return;
            }
        }
        event.setCanceled(true);
    }

    /** The player's monster limit, weighed again when they enter another chunk and every 10 s. */
    private static int limit(ServerLevel level, ServerPlayer player) {
        long chunk = player.chunkPosition().toLong();
        long now = level.getGameTime();
        Weighed w = WEIGHED.get(player);
        if (w == null || w.chunk() != chunk || now - w.tick() >= REFRESH_TICKS) {
            w = new Weighed(chunk, now, limit(player.getX(), player.getZ(), MobCategory.MONSTER.getMaxInstancesPerChunk(),
                    (cx, cz) -> open(level, cx, cz)));
            WEIGHED.put(player, w);
        }
        return w.limit();
    }

    /**
     * The monster limit of a player standing at {@code x, z}: Minecraft's {@code cap} (70) when no chunk in reach is
     * closed to monsters, else {@code cap} for every 289 chunks of the land in reach where monsters may spawn, rounded up
     * and never above {@code cap}.
     */
    static int limit(double x, double z, int cap, ChunkWeight weigh) {
        int cx = (int) Math.floor(x) >> 4, cz = (int) Math.floor(z) >> 4;
        int r = (int) Math.ceil(REACH / 16.0);
        double open = 0;
        int loaded = 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double mx = (cx + dx) * 16 + 8 - x, mz = (cz + dz) * 16 + 8 - z;
                if (mx * mx + mz * mz >= REACH * REACH) {
                    continue;
                }
                double w = weigh.open(cx + dx, cz + dz);
                if (w < 0) {
                    continue;
                }
                loaded++;
                open += w;
            }
        }
        if (open >= loaded - 1e-9) {
            return cap;
        }
        return Math.min(cap, (int) Math.ceil(cap * open / CHUNKS_PER_CAP - 1e-9));
    }

    /**
     * How much of a loaded chunk monsters may spawn in: the share of its column (every 16 blocks from the world's floor to
     * its surface, where Minecraft's spawner picks its heights) whose biome is not a savanna's; -1 when it is not loaded.
     */
    static double open(ServerLevel level, int chunkX, int chunkZ) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk == null) {
            return -1;
        }
        int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 8, 8) + 1;
        int qx = QuartPos.fromBlock(chunkX * 16 + 8), qz = QuartPos.fromBlock(chunkZ * 16 + 8);
        int heights = 0, open = 0;
        for (int y = level.getMinBuildHeight(); y <= top; y += COLUMN_STEP) {
            heights++;
            if (!chunk.getNoiseBiome(qx, QuartPos.fromBlock(y), qz).is(RiverBankFeature.WATERS)) {
                open++;
            }
        }
        return heights == 0 ? 1.0 : (double) open / heights;
    }
}
