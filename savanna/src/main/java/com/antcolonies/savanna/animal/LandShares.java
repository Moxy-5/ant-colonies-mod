package com.antcolonies.savanna.animal;

import java.util.Map;
import java.util.Set;

import com.antcolonies.savanna.worldgen.RiverZones;
import com.antcolonies.savanna.worldgen.SavannaLands;
import com.antcolonies.savanna.worldgen.SavannaLands.Land;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;

/**
 * Who lives in which savanna land ({@code docs/plans/animal-lands.md}): the one table every land animal asks, as the river
 * animals ask {@link RiverZones}. A share is the part of the kind's usual number a land gets: 1 all of it, 0 none, 2 twice
 * as many (only the eagles' trees).
 * <ul>
 * <li><b>Animals the world's spawner sends</b> are in the spawn list of every land where their share is over 0
 * ({@code worldgen/LandAnimalsModifier}), and come there only up to their share of their group's cap ({@link #room}).</li>
 * <li><b>Animals laid with new land</b> (herds, prides, families, burrows, eagles, hives) roll a dice for each place they
 * would be laid at ({@link #lays}); a share changed here shows only in land made after.</li>
 * </ul>
 * River life is not here. To change where an animal lives, change its row and nothing else.
 */
public final class LandShares {
    /** A share is counted this far round a spot at most (blocks): as far as the land animals are kept round a player ({@link #reach}). */
    static final int REACH = 96;

    /**
     * The usual shares: a land with lots of an animal, some of it, few of it. My picks, from the plan's cast table and what
     * the survey counted ({@code docs/plans/animal-lands.md}, "Step 3, as built").
     */
    private static final float LOTS = 1, SOME = 0.5F, FEW = 0.2F;

    private static final Map<String, float[]> SHARES = Map.ofEntries(
            //                             woodland, open wood, floodplain, gold plains, flats, thornveld, steppe (none on the rivers)
            // laid with new land (no grazers on the steppe, and only warthogs, at the melons, on the thornveld: no green grass there yet; the user, 2026-12-21)
            // (on the flats a full share is still about a third of the plains' herds: they are laid only near water, and three of four pans there are dry; prey for the hyenas)
            row("impala",                  LOTS, LOTS, SOME, LOTS, LOTS, 0, 0),
            row("warthog",                 SOME, LOTS, SOME, SOME, 0, SOME, 0),
            row("buffalo",                 LOTS, LOTS, 0,    SOME, 0, 0,    0),       // by the pans, and the floodplain has none
            row("lion",                    LOTS, LOTS, 0,    LOTS, 0, 0,    0),       // a pride only by a pan with a herd: fewer where the herds are fewer
            row("african_elephant",        LOTS, LOTS, 0,    0,    0, 0,    0),       // the woodlands: trees and grass
            row("king_baboon_spider",      FEW,  SOME, 0,    LOTS, 0, SOME, 0),       // the floodplain floods
            row("martial_eagle",           LOTS, LOTS, 0,    2,    0, LOTS, LOTS),    // where big trees stand: one in four, on the plains one lone tree in two
            row("honey_bee",               LOTS, SOME, FEW,  LOTS, 0, SOME, LOTS),    // the same; the floodplain's flowers starve them, the steppe's feed them best
            // sent by the world's spawner
            row("scrub_hare",              0.75F, LOTS, FEW, LOTS, 0, SOME, FEW),     // the eagles' only prey: never none where an eagle is
            row("african_rock_python",     SOME, SOME, LOTS, FEW,  0, SOME, SOME),
            row("leopard_tortoise",        FEW,  SOME, 0,    LOTS, 0, LOTS, SOME),
            row("honey_badger",            LOTS, LOTS, LOTS, LOTS, 0, LOTS, LOTS),    // one roams, wherever it is
            row("cheetah",                 0,    0,    0,    LOTS, 0, 0,    0),       // the impala's hunter on the plains
            row("gemsbok",                 0,    0,    0,    0, LOTS, 0,    0),
            row("spotted_hyena",           0,    0,    0,    0, LOTS, 0,    0),       // the impala's hunter on the flats
            row("vulture",                 0,    0,    0,    0, LOTS, 0,    0),
            row("armored_ground_cricket",  SOME, SOME, FEW,  LOTS, 0, LOTS, FEW),
            row("picasso_shield_bug",      LOTS, SOME, SOME, FEW,  0, LOTS, 0),
            row("sun_beetle",              LOTS, SOME, SOME, FEW,  0, SOME, FEW),
            row("savanna_locust",          SOME, LOTS, SOME, LOTS, 0, FEW,  0),
            row("rhinoceros_beetle",       LOTS, LOTS, LOTS, LOTS, 0, LOTS, LOTS),    // where rotting wood lies
            row("deaths_head_hawk_moth",   SOME, FEW,  SOME, 0,    0, LOTS, FEW),     // the thornveld's night flowers
            // kept round a player (InsectStock): only whether they live there; they follow bark and grass
            row("cicada",                  1, 1, 1, 1, 1, 1, 1),
            row("field_cricket",           1, 1, 1, 1, 1, 1, 1));

    private LandShares() {
    }

    private static Map.Entry<String, float[]> row(String kind, float... shares) {
        if (shares.length != Land.ROCKY_STEPPE.ordinal() + 1) {
            throw new IllegalArgumentException(kind + " needs a share for each land");
        }
        return Map.entry(kind, shares);
    }

    /** Every kind in the table. */
    public static Set<String> kinds() {
        return SHARES.keySet();
    }

    /** A kind's share in a land; 0 on the rivers and outside our lands. */
    public static float share(EntityType<?> kind, Land land) {
        float[] shares = SHARES.get(name(kind));
        if (shares == null) {
            throw new IllegalArgumentException(name(kind) + " has no row in the lands' table");
        }
        return land.ordinal() < shares.length ? shares[land.ordinal()] : 0;
    }

    /** Whether a kind lives in the land a biome is, at whatever share. */
    public static boolean lives(EntityType<?> kind, Holder<Biome> biome) {
        return share(kind, SavannaLands.of(biome)) > 0;
    }

    // ---------------------------------------------------------------- laid with new land

    /** Whether one place in a land, of those a kind would be laid at, gets it (its dice, the same whoever asks). */
    public static boolean lays(EntityType<?> kind, Land land, long seed, int x, int z) {
        float share = share(kind, land);
        return share >= 1 || share > 0 && dice(kind, seed, x, z) < share;
    }

    /**
     * A kind's share round a tree of new land, by its foot. 1 where the land is none of ours (a tree put there by hand or by
     * a test: not ours to judge, as {@code BigSavanna#lives}).
     */
    public static float atTree(EntityType<?> kind, ServerLevel level, BlockPos foot) {
        Land land = SavannaLands.inLand(level, foot);
        return land == Land.NONE ? 1 : share(kind, land);
    }

    // ---------------------------------------------------------------- sent by the world's spawner

    /**
     * Whether the world's spawner may send one more of a kind to a spot: fewer of it within {@link #reach} than
     * its land's part of its group's cap. True for a kind not in the table, and in land that is none of ours (its spawn
     * list has said it may come).
     */
    public static boolean room(EntityType<?> kind, ServerLevelAccessor level, BlockPos pos) {
        if (!SHARES.containsKey(name(kind))) {
            return true;
        }
        Land land = SavannaLands.of(level.getBiome(pos));
        float share = land == Land.NONE ? 1 : share(kind, land);
        if (share >= 1 || share <= 0) {
            return share > 0;
        }
        int most = most(kind, share, level.getLevel().getSeed(), pos.getX(), pos.getZ());
        return most > 0 && level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(reach(kind)), e -> e.getType() == kind).size() < most;
    }

    /**
     * How many of a kind the spawner fills a place up to at a share: that part of its group's cap (of half the cap for a kind
     * that breeds, as {@link RiverZones#mostBySpawner}). What is left over a whole number is a dice for each square of land
     * twice {@link #reach} a side: a fifth of a cap of 2 is one animal in two squares of five and none in the others, so a
     * rare animal is rare however long the player stands there.
     */
    public static int most(EntityType<?> kind, float share, long seed, int x, int z) {
        boolean breeds = com.antcolonies.animal.AnimalLives.has(kind) && com.antcolonies.animal.AnimalLives.get(kind).breeds();
        float part = share * (breeds ? RiverZones.SPAWNER_SHARE : 1) * kind.getCategory().getMaxInstancesPerChunk();
        int whole = (int) part, cell = 2 * reach(kind);
        return whole + (dice(kind, seed, Math.floorDiv(x, cell), Math.floorDiv(z, cell)) < part - whole ? 1 : 0);
    }

    /**
     * How far round a spot a kind's share is counted (blocks): about the land its whole cap fills round one player. Counted
     * over less (the river's 64), a land with half the hares would fill up to all of them, half here and half next door.
     */
    static int reach(EntityType<?> kind) {
        return Math.min(REACH, kind.getCategory().getDespawnDistance());
    }

    /** A place's dice for a kind, 0 up to 1, from the world's seed alone. */
    private static float dice(EntityType<?> kind, long seed, int x, int z) {
        long h = seed ^ name(kind).hashCode() * 0x9E3779B97F4A7C15L ^ x * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h = (h ^ h >>> 33) * 0xFF51AFD7ED558CCDL;
        h = (h ^ h >>> 33) * 0xC4CEB9FE1A85EC53L;
        return ((h ^ h >>> 33) >>> 40) * 0x1.0p-24F;
    }

    private static String name(EntityType<?> kind) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(kind).getPath();
    }
}
