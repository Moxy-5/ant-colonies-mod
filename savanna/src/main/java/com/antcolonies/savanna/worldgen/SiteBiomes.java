package com.antcolonies.savanna.worldgen;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/**
 * The surface biome by the noise alone (at {@link SavannaSpawn#SAMPLE_Y}), as new land's picks read it: the river sites
 * ({@link RiverSites} and every kind on it), the big savanna gate ({@link BigSavanna}) and the spawn search. One answer
 * per spot (a quart, 4 by 4 blocks) and world, read once and kept.
 *
 * <p>Why kept (BUGS 649): Minecraft's biome lookup starts from the last answer it gave on the thread and keeps it on a
 * tie, and where two biomes' climate boxes meet exactly (the savanna's slices into river, floodplain and savanna share
 * their edges) both are a tie: such a spot reads savanna after a savanna and floodplain after a floodplain. A pick that
 * read a spot twice could then disagree with itself (a spider site on a chunk its own test, read again, called
 * floodplain), and any change in the order of reads moved a few picks. Read once, every pick agrees with every other in
 * the world. Kept also because the picks read the same spots many times (a pan's rings, a warthog's look for mud, an
 * impala's look for water): each spot's noise is worked out once.
 *
 * <p>Kept per biome source (by identity, let go with it), so a test's made-up land and the running world never share
 * answers; at most {@link #MOST} spots a world (then emptied: the lesson of BUGS 222), about 30 MB at most.
 */
public final class SiteBiomes {
    private static final int MOST = 400_000;

    private record Store(Climate.Sampler sampler, ConcurrentHashMap<Long, Holder<Biome>> at) {
    }

    private static final Map<BiomeSource, Store> STORES = Collections.synchronizedMap(new WeakHashMap<>());

    private SiteBiomes() {
    }

    /** The server has stopped: no world's answers are kept for the next one opened. */
    public static void forget() {
        STORES.clear();
    }

    /**
     * The land over block {@code x, z}, read at the top of the world, or null where that tells nothing. For asking "is this
     * its land at all?" before a place's ground is worked out (BUGS 685: a ground height costs about 3 ms, this about a
     * hundredth of one): a place whose land is surely not the asker's needs no ground. Not kept: asked once a place.
     * <p>
     * Why it is the ground's own biome: only the depth of a spot changes with its height, every surface biome of Minecraft's
     * table asks for the same depths, so the same one wins at any height; from the ground down a column reads that biome or a
     * cave biome (lush caves, dripstone caves, the deep dark), never another land. The one land that asks for no depth is the
     * rocky steppe (a place, not a climate: {@code SavannaRegion}): far above the ground, where every other land is a long way
     * off its depth, it wins over land it does not hold (found by {@code SavannaLoadingTests}: steppe overhead, ocean at the
     * ground). So a steppe overhead is no answer, and the asker works out its ground as before.
     */
    public static @org.jetbrains.annotations.Nullable Holder<Biome> overhead(BiomeSource biomes, Climate.Sampler sampler, net.minecraft.world.level.LevelHeightAccessor heights, int x, int z) {
        Holder<Biome> land = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(heights.getMaxBuildHeight() - 1), QuartPos.fromBlock(z), sampler);
        return land.is(Drylands.ROCKY_STEPPE) ? null : land;
    }

    /** The surface biome at block {@code x, z} by the noise, the same answer every time in this world. */
    public static Holder<Biome> at(BiomeSource biomes, Climate.Sampler sampler, int x, int z) {
        Store s = STORES.get(biomes);
        if (s == null || s.sampler != sampler) {
            s = new Store(sampler, new ConcurrentHashMap<>());
            STORES.put(biomes, s);
        }
        int qx = QuartPos.fromBlock(x), qz = QuartPos.fromBlock(z);
        long key = (long) qx << 32 ^ (qz & 0xFFFFFFFFL);
        Holder<Biome> known = s.at.get(key);
        if (known != null) {
            return known;
        }
        if (s.at.size() > MOST) {
            s.at.clear();
        }
        Holder<Biome> read = biomes.getNoiseBiome(qx, QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), qz, sampler);
        Holder<Biome> first = s.at.putIfAbsent(key, read); // two threads at once: both keep the first
        return first != null ? first : read;
    }
}
