package com.antcolonies.savanna.worldgen;

import com.antcolonies.colony.GroundTop;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.animal.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ImpalaEntity;
import com.antcolonies.savanna.animal.LandShares;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * New land's impala herds (the impala's step 2, part A, 2026-12-06, {@code docs/plans/impala-game.md}): laid with the land
 * and kept for good, as the warthogs, the buffalo and the lions are, never from the world's spawner. A site is a chunk of
 * savanna land (open savanna or the floodplain, not the river) in a big savanna, about one to every {@link #APART} blocks,
 * with water in reach (a river chunk, an oxbow site or a pan site within {@link #WATER_CHUNKS} chunks: real impala drink
 * every day), but no pan within {@link #PAN_CHUNKS} chunks (a pan's ring is its buffalo's and lions'), no warthog site
 * within {@link #WARTHOG_CHUNKS} (homes keep apart, the land plan's "no zoo"), and not a spider's or a dry wallow's chunk
 * (laid in the same last step of new land, so they keep apart). On the deadwood flats only one pan in four holds water, so
 * herds are few there: about 7 to a square of 1,000 by 1,000 blocks, where the gold plains have about 24 (worked out from
 * these rules for endless flats, 2026-12-22; the map test logs the real count).
 * <p>
 * On a site, inside its chunk: one herd in {@link #BACHELOR_ONE_IN} a bachelor herd of {@link #FEWEST_RAMS} to
 * {@link #MOST_RAMS} rams, the others a breeding herd (a herd ram, {@link #FEWEST_EWES} to {@link #MOST_EWES} ewes and up to
 * {@link #MOST_FAWNS} fawns of one age, each fawn its own mother's, in her coat); all {@link #APART_IN_HERD} or more apart
 * within {@link #HERD_REACH} of the herd's middle stand, facing about one way, their home that stand. Numbers my picks.
 */
public class ImpalaHerds extends Feature<NoneFeatureConfiguration> {
    /** No two sites nearer than this (blocks): about one herd to a square 160 on a side (the plan's pick). */
    public static final int APART = 160;
    /** Water within this many chunks of a site's chunk (about 64 to 72 blocks: the herd's drink reach, 64). */
    public static final int WATER_CHUNKS = 4;
    /**
     * No pan site within this many chunks (about 40 blocks of its middle), and no warthog site's chunk beside (the plan's 3
     * chunks would have kept impala off about 86% of savanna land: warthog sites lie about 121 blocks apart, and a square
     * 7 chunks on a side round each is 112 blocks; my pick 2026-12-06: their chunks never touch).
     */
    public static final int PAN_CHUNKS = 2, WARTHOG_CHUNKS = 1;
    /** One site in this many is a bachelor herd's. */
    static final int BACHELOR_ONE_IN = 4;
    /** A bachelor herd's rams, and a breeding herd's ewes and fawns, at random between these. */
    public static final int FEWEST_RAMS = 2, MOST_RAMS = 5, FEWEST_EWES = 4, MOST_EWES = 7, MOST_FAWNS = 3;
    /** Stands keep this far inside the chunk (blocks): a ram's 3 by 3 columns and some to spare. */
    static final int EDGE = 2;
    /** The grown stand within this many blocks of the herd's middle, this far apart at least (blocks). */
    public static final double HERD_REACH = 6.0, APART_IN_HERD = 2.0;
    /** A fawn stands this far from its mother at most, and this far from every other at least (blocks). */
    public static final double FAWN_FAR = 2.5, FAWN_APART = 1.2;
    /** Each faces the herd's way give or take this much (degrees). */
    static final float FACING_SPREAD = 40.0F;

    private static final RiverSites SITES = new RiverSites(APART, 0x696D70616C6121L, ImpalaHerds::candidate);
    /**
     * Whether a chunk's middle is river, remembered per world by the sites' own store (each candidate asks 81 chunks round
     * it, and its neighbours ask most of the same: read from the noise once each, the map test ran no faster till then).
     */
    private static final RiverSites RIVER_CHUNKS = new RiverSites(16, 0x72697665727321L,
            (biomes, sampler, seed, cx, cz) -> MudSites.riverAt(biomes, sampler, cx * 16 + 8, cz * 16 + 8));

    public ImpalaHerds(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    /** Whether the chunk {@code cx, cz} is an impala site (its land's share of them, {@link LandShares}). */
    public static boolean site(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        return SITES.site(biomes, sampler, seed, cx, cz) && LandShares.lays(SavannaEntities.IMPALA.get(),
                SavannaLands.at(biomes, sampler, cx * 16 + 8, cz * 16 + 8), seed, cx, cz);
    }

    /**
     * Whether a chunk may hold a site, by the noise alone: its middle savanna land in a big savanna, not a spider's or a dry
     * wallow's chunk, water near, no pan or warthog site beside.
     */
    static boolean candidate(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        int x = cx * 16 + 8, z = cz * 16 + 8;
        if (!land(SiteBiomes.at(biomes, sampler, x, z))
                || !BigSavanna.livesAt(biomes, sampler, x, z)
                || SpiderBurrowFeature.site(biomes, sampler, seed, cx, cz) || MudSites.dry(biomes, sampler, seed, cx, cz)) {
            return false;
        }
        // what keeps it off first (a pan within PAN_CHUNKS, a warthog site within WARTHOG_CHUNKS)
        int keep = Math.max(PAN_CHUNKS, WARTHOG_CHUNKS);
        for (int dx = -keep; dx <= keep; dx++) {
            for (int dz = -keep; dz <= keep; dz++) {
                int ring = Math.max(Math.abs(dx), Math.abs(dz));
                if (ring <= PAN_CHUNKS && PanSites.wet(biomes, sampler, seed, cx + dx, cz + dz)
                        || ring <= WARTHOG_CHUNKS && WarthogFamilyFeature.site(biomes, sampler, seed, cx + dx, cz + dz)) {
                    return false;
                }
            }
        }
        // then water near: a river chunk (the noise alone, cheap), else an oxbow or a pan site
        for (int dx = -WATER_CHUNKS; dx <= WATER_CHUNKS; dx++) {
            for (int dz = -WATER_CHUNKS; dz <= WATER_CHUNKS; dz++) {
                if (RIVER_CHUNKS.candidate(biomes, sampler, seed, cx + dx, cz + dz)) {
                    return true;
                }
            }
        }
        for (int dx = -WATER_CHUNKS; dx <= WATER_CHUNKS; dx++) {
            for (int dz = -WATER_CHUNKS; dz <= WATER_CHUNKS; dz++) {
                if (OxbowSites.site(biomes, sampler, seed, cx + dx, cz + dz)
                        || Math.max(Math.abs(dx), Math.abs(dz)) > PAN_CHUNKS && PanSites.wet(biomes, sampler, seed, cx + dx, cz + dz)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Land impala live on, by the lands' table. */
    public static boolean land(Holder<Biome> biome) {
        return LandShares.lives(SavannaEntities.IMPALA.get(), biome);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        Holder<Biome> here = level.getBiome(new BlockPos(x0 + 8, level.getSeaLevel(), z0 + 8));
        if (!land(here) || !BigSavanna.lives(level.getLevel(), here, x0 + 8, z0 + 8)) {
            return false;
        }
        var source = level.getLevel().getChunkSource();
        if (!site(source.getGenerator().getBiomeSource(), source.randomState().sampler(), level.getSeed(), x0 >> 4, z0 >> 4)) {
            return false;
        }
        List<ImpalaEntity> laid = lay(level, context.random(), x0, z0);
        SavannaMod.LOGGER.info("[world animals] impala site at {} {}: {}", x0 + 8, z0 + 8, words(laid));
        return !laid.isEmpty();
    }

    /**
     * Lays a site's herd in the chunk whose corner is {@code x0, z0} (a bachelor herd, or a breeding herd), on the free stands
     * it finds there; the impala laid (none when the chunk has no stand). Also the game tests' way in.
     */
    public static List<ImpalaEntity> lay(WorldGenLevel level, RandomSource random, int x0, int z0) {
        List<BlockPos> stands = new ArrayList<>();
        for (int x = x0 + EDGE; x <= x0 + 15 - EDGE; x++) {
            for (int z = z0 + EDGE; z <= z0 + 15 - EDGE; z++) {
                BlockPos s = stand(level, x, z);
                if (s != null) {
                    stands.add(s);
                }
            }
        }
        if (stands.isEmpty()) {
            return List.of();
        }
        // the herd's middle: the stand nearest the chunk's middle (its home); the others within reach, shuffled
        BlockPos middle = stands.stream().min(Comparator.comparingDouble(s -> flat(s, x0 + 8, z0 + 8))).orElseThrow();
        List<BlockPos> near = new ArrayList<>();
        for (BlockPos s : stands) {
            if (s != middle && flat(s, middle.getX(), middle.getZ()) <= HERD_REACH && Math.abs(s.getY() - middle.getY()) <= 1) {
                near.add(s);
            }
        }
        for (int i = near.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            near.set(i, near.set(j, near.get(i)));
        }
        boolean bachelors = random.nextInt(BACHELOR_ONE_IN) == 0;
        int grown = bachelors ? FEWEST_RAMS + random.nextInt(MOST_RAMS - FEWEST_RAMS + 1)
                : 1 + FEWEST_EWES + random.nextInt(MOST_EWES - FEWEST_EWES + 1);
        List<BlockPos> taken = new ArrayList<>(List.of(middle));
        for (BlockPos s : near) {
            if (taken.size() >= grown) {
                break;
            }
            if (taken.stream().allMatch(t -> flat(s, t.getX(), t.getZ()) >= APART_IN_HERD)) {
                taken.add(s);
            }
        }
        float heading = random.nextFloat() * 360.0F;
        List<ImpalaEntity> herd = new ArrayList<>();
        List<ImpalaEntity> ewes = new ArrayList<>();
        for (int k = 0; k < taken.size(); k++) {
            // a bachelor herd all rams; a breeding herd its ram on the middle, then ewes
            Sex sex = bachelors || k == 0 ? Sex.MALE : Sex.FEMALE;
            ImpalaEntity i = add(level, random, taken.get(k), middle, heading, false, sex, -1, null);
            if (i != null) {
                herd.add(i);
                if (sex == Sex.FEMALE) {
                    ewes.add(i);
                }
            }
        }
        if (bachelors || ewes.isEmpty()) {
            return herd;
        }
        // the fawns: up to one a ewe, of one age, each at its own mother's side
        int fawns = Math.min(random.nextInt(MOST_FAWNS + 1), ewes.size()), age = -1;
        List<BlockPos> used = new ArrayList<>(taken);
        for (int k = 0; k < fawns; k++) {
            ImpalaEntity mother = ewes.get(k);
            BlockPos at = null;
            for (BlockPos s : stands) {
                if (flat(s, mother.getX() - 0.5, mother.getZ() - 0.5) <= FAWN_FAR && Math.abs(s.getY() - mother.getBlockY()) <= 1
                        && used.stream().allMatch(t -> flat(s, t.getX(), t.getZ()) >= FAWN_APART)) {
                    at = s;
                    break;
                }
            }
            ImpalaEntity fawn = at == null ? null : add(level, random, at, middle, mother.getYRot(), true, null, age, mother);
            if (fawn != null) {
                used.add(at);
                age = fawn.life().age();                 // one age: every fawn the first one's
                herd.add(fawn);
            }
        }
        return herd;
    }

    /** One impala on its stand, facing about the herd's way, its home the herd's middle; a fawn of {@code age} when that is set, knowing its mother. */
    @Nullable
    private static ImpalaEntity add(WorldGenLevel level, RandomSource random, BlockPos at, BlockPos home, float heading,
            boolean young, @Nullable Sex sex, int age, @Nullable ImpalaEntity mother) {
        ImpalaEntity i = SavannaEntities.IMPALA.get().create(level.getLevel());
        if (i == null) {
            return null;
        }
        float yaw = heading + (random.nextFloat() * 2.0F - 1.0F) * FACING_SPREAD;
        i.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0F);
        i.setYBodyRot(yaw);
        i.setYHeadRot(yaw);
        i.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.CHUNK_GENERATION, null);
        i.life().setUp(young, sex, random);
        if (age >= 0) {
            i.life().setAge(age);
        }
        i.life().apply();
        i.fitHealth();
        i.setHealth(i.getMaxHealth());
        i.refreshDimensions();
        i.setHome(home);
        if (!young) {
            i.setCoat(random.nextBoolean() ? ImpalaEntity.COAT_B : ImpalaEntity.COAT_A);
        }
        if (mother != null) {
            mother.adopt(i);                                 // before it is added: new land writes it down there and then (review R14-12)
        }
        level.addFreshEntity(i);
        return i;
    }

    /**
     * The feet cell over the ground at a column, or null when an impala cannot stand there: the ground grass, soil or sand
     * (not water, mud, a mound, a log or leaves), and the cell and the two over it with their 8 neighbours free of
     * anything solid (a ram's horns reach 2.5 blocks up), with no water.
     */
    static BlockPos stand(WorldGenLevel level, int x, int z) {
        int y = GroundTop.y(level, x, z);
        BlockPos feet = new BlockPos(x, y, z);
        BlockState ground = level.getBlockState(feet.below());
        if (!(ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(Blocks.GRASS_BLOCK)) || ground.is(Blocks.MUD)) {
            return null;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy <= 2; dy++) {
                    BlockPos p = feet.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (!s.getFluidState().isEmpty() || !s.getCollisionShape(level, p).isEmpty() || s.is(BlockTags.LEAVES)) {
                        return null;
                    }
                }
            }
        }
        return feet;
    }

    /** A herd laid, as words for the log. */
    static String words(List<ImpalaEntity> herd) {
        if (herd.isEmpty()) {
            return "no room for a herd";
        }
        long rams = herd.stream().filter(i -> i.grownUp() && i.life().isMale()).count();
        long ewes = herd.stream().filter(i -> i.grownUp() && !i.life().isMale()).count();
        long fawns = herd.size() - rams - ewes;
        return ewes == 0 ? "a bachelor herd of " + rams + " rams" : "a herd of " + rams + " ram, " + ewes + " ewes and " + fawns + " fawns";
    }

    private static double flat(BlockPos a, double x, double z) {
        double dx = a.getX() - x, dz = a.getZ() - z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
