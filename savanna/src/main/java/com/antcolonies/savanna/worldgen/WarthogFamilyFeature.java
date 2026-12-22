package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.WarthogBurrow;
import com.antcolonies.savanna.animal.LandShares;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.antcolonies.savanna.block.SavannaMudBlock;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * New land's warthogs (2026-12-03, the user: "make it so it spawns naturally"; {@code docs/plans/warthog-game.md}): laid with
 * the land and kept for good, as the buffalo, the lions and the eagles are, never from the world's spawner. A site is a
 * chunk of savanna land (open savanna or the floodplain, not the river) in a big savanna, about one to every
 * {@link #APART} blocks, with mud in reach (a river mud site, a pan or a dry wallow within {@link #MUD_CHUNKS} chunks: real
 * warthogs live within a walk of their wallows and water, and the user's warthogs love the mud) but no pan within
 * {@link #PAN_CHUNKS} chunks (a pan's ring is its buffalo's and lions'). On a site: {@link #BOAR_ONE_IN} in so many a lone
 * boar, the others a sow with {@link #FEWEST_YOUNG} to {@link #MOST_YOUNG} piglets of one litter round her, all facing about
 * one way, their home the sow's (or boar's) spot, or their burrow's top where one is dug (step 2, part A). Numbers my picks.
 */
public class WarthogFamilyFeature extends Feature<NoneFeatureConfiguration> {
    /** No two sites nearer than this (blocks): about one family to a square 110 on a side (the land plan's "common"). */
    public static final int APART = 110;
    /** Mud within this many chunks of a site's chunk (river mud, a pan or a dry wallow): about 48 blocks, a family's day out. */
    public static final int MUD_CHUNKS = 3;
    /** No pan site within this many chunks (about 40 blocks of its middle). */
    public static final int PAN_CHUNKS = 2;
    /** One site in this many is a lone boar's. */
    static final int BOAR_ONE_IN = 3;
    /** A sow's litter, at random between these. */
    static final int FEWEST_YOUNG = 2, MOST_YOUNG = 4;
    /** Spots keep this far inside the chunk (blocks): a boar's body is 2 columns wide and some to spare. */
    static final int EDGE = 2;
    /** Her piglets stand this far from her at least and at most, and this far from each other at least (blocks). */
    static final double YOUNG_NEAR = 1.6, YOUNG_FAR = 3.5, YOUNG_APART = 1.2;
    /** A site tries this many stands for its burrow's top at most. */
    static final int BURROW_TRIES = 24;
    /** A burrow keeps this far from where a termite mound will stand (blocks; the plan's 16: a mound would bury it). */
    public static final int FROM_MOUNDS = 16;
    /** The sow (or boar) is laid on the stand nearest the burrow's top, if one lies within this many blocks. */
    static final double NEAR_TOP = 4.0;
    /** Each faces the family's way give or take this much (degrees). */
    static final float FACING_SPREAD = 50.0F;

    private static final RiverSites SITES = new RiverSites(APART, 0x77617274686F67L, WarthogFamilyFeature::candidate);

    public WarthogFamilyFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    /** Whether the chunk {@code cx, cz} is a warthog site (its land's share of them, {@link LandShares}). */
    public static boolean site(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        return SITES.site(biomes, sampler, seed, cx, cz) && LandShares.lays(SavannaEntities.WARTHOG.get(),
                SavannaLands.at(biomes, sampler, cx * 16 + 8, cz * 16 + 8), seed, cx, cz);
    }

    /** Whether a chunk may hold a site, by the noise alone: its middle savanna land in a big savanna, mud near, no pan beside. */
    static boolean candidate(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        int x = cx * 16 + 8, z = cz * 16 + 8;
        if (!land(SiteBiomes.at(biomes, sampler, x, z))
                || !BigSavanna.livesAt(biomes, sampler, x, z)) {
            return false;
        }
        boolean mud = false;
        for (int dx = -MUD_CHUNKS; dx <= MUD_CHUNKS; dx++) {
            for (int dz = -MUD_CHUNKS; dz <= MUD_CHUNKS; dz++) {
                boolean pan = PanSites.wet(biomes, sampler, seed, cx + dx, cz + dz);
                if (pan && Math.max(Math.abs(dx), Math.abs(dz)) <= PAN_CHUNKS) {
                    return false;
                }
                mud = mud || pan || MudSites.river(biomes, sampler, seed, cx + dx, cz + dz) || MudSites.dry(biomes, sampler, seed, cx + dx, cz + dz);
            }
        }
        return mud;
    }

    /** Land a warthog lives on, by the lands' table. */
    public static boolean land(Holder<Biome> biome) {
        return LandShares.lives(SavannaEntities.WARTHOG.get(), biome);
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
        int laid = lay(level, context.random(), x0, z0);
        SavannaMod.LOGGER.info("[world animals] warthog site at {} {}: {} laid", x0 + 8, z0 + 8, laid);
        return laid > 0;
    }

    /**
     * Lays a site's warthogs in the chunk whose corner is {@code x0, z0} (a lone boar, or a sow and her litter), on the
     * free stands it finds there; how many it laid (0 when the chunk has no stand). First it digs the family's burrow
     * ({@link #dig}) where one fits; the family is then laid round its top, their home the burrow. Also the game tests' way in.
     */
    public static int lay(WorldGenLevel level, RandomSource random, int x0, int z0) {
        return lay(level, random, x0, z0, level.getLevel().getSeaLevel());
    }

    /** {@link #lay} with the sea level its burrow keeps over (the game tests' arena lies under the test world's sea). */
    public static int lay(WorldGenLevel level, RandomSource random, int x0, int z0, int sea) {
        List<BlockPos> stands = stands(level, x0, z0);
        if (stands.isEmpty()) {
            return 0;
        }
        WarthogBurrow.Site burrow = dig(level, random, stands, sea);
        if (burrow != null) {
            stands = stands(level, x0, z0);                       // the bank and trench took some
            BlockPos top = burrow.top();
            stands.sort(java.util.Comparator.comparingDouble(st -> flat(st, top)));
            if (stands.isEmpty() || flat(stands.get(0), top) > NEAR_TOP) {
                stands = new ArrayList<>(List.of(top));             // the top itself is always clear
            }
        }
        BlockPos home = burrow != null ? stands.get(0) : stands.get(random.nextInt(stands.size()));
        BlockPos familyHome = burrow != null ? burrow.top() : home;
        float heading = random.nextFloat() * 360.0F;
        if (random.nextInt(BOAR_ONE_IN) == 0) {
            return add(level, random, home, familyHome, burrow, heading, false, Sex.MALE, -1, null) != null ? 1 : 0;
        }
        WarthogEntity sow = add(level, random, home, familyHome, burrow, heading, false, Sex.FEMALE, -1, null);
        if (sow == null) {
            return 0;
        }
        int laid = 1, want = FEWEST_YOUNG + random.nextInt(MOST_YOUNG - FEWEST_YOUNG + 1), age = -1;
        List<BlockPos> taken = new ArrayList<>(List.of(home));
        for (int i = stands.size() - 1; i > 0; i--) {              // her litter round her, anywhere in reach: shuffled
            int j = random.nextInt(i + 1);
            stands.set(i, stands.set(j, stands.get(i)));
        }
        for (BlockPos s : stands) {
            if (laid > want) {
                break;
            }
            double d = flat(s, home);
            if (d < YOUNG_NEAR || d > YOUNG_FAR || Math.abs(s.getY() - home.getY()) > 1
                    || taken.stream().anyMatch(t -> flat(s, t) < YOUNG_APART)) {
                continue;
            }
            WarthogEntity piglet = add(level, random, s, familyHome, burrow, heading, true, null, age, sow.getUUID());
            if (piglet != null) {
                age = piglet.life().age();                          // one litter: every piglet the first one's age
                taken.add(s);
                laid++;
            }
        }
        return laid;
    }

    /** The free stands in the chunk whose corner is {@code x0, z0}. */
    private static List<BlockPos> stands(WorldGenLevel level, int x0, int z0) {
        List<BlockPos> stands = new ArrayList<>();
        for (int x = x0 + EDGE; x <= x0 + 15 - EDGE; x++) {
            for (int z = z0 + EDGE; z <= z0 + 15 - EDGE; z++) {
                BlockPos s = stand(level, x, z);
                if (s != null) {
                    stands.add(s);
                }
            }
        }
        return stands;
    }

    /**
     * Digs the site's burrow (step 2, part A): its top on one of the stands, tried in a shuffled order (at most
     * {@link #BURROW_TRIES}), facing where the ground lies flattest along it, where the soil is deep and the roof firm
     * ({@link WarthogBurrow#unfit}), at least {@link #FROM_MOUNDS} blocks from where a termite mound will stand (a mound
     * built later would bury it) and off the trees planned round it, put up yet or not (review R21-52); null when none fits (the family digs one itself, part D).
     */
    @org.jetbrains.annotations.Nullable
    public static WarthogBurrow.Site dig(WorldGenLevel level, RandomSource random, List<BlockPos> stands, int sea) {
        List<BlockPos> tries = new ArrayList<>(stands);
        java.util.Collections.shuffle(tries, new java.util.Random(random.nextLong()));
        RaisinBushFeature.Area kept = null;
        for (int i = 0; i < Math.min(BURROW_TRIES, tries.size()); i++) {
            WarthogBurrow.Site site = WarthogBurrow.best(level, tries.get(i), sea, random);
            if (site != null && !nearMound(level, site.top().getX(), site.top().getZ())) {
                kept = kept != null ? kept : RaisinBushFeature.near(level, site.top().getX() & ~15, site.top().getZ() & ~15).kept();
                RaisinBushFeature.Area free = kept;
                if (!WarthogBurrow.cells(site).stream().allMatch(c -> free.in(c.getX(), c.getZ()))) {
                    continue;
                }
                WarthogBurrow.digWhole(level, site);
                return site;
            }
        }
        return null;
    }

    /** Whether a termite mound place lies within {@link #FROM_MOUNDS} blocks (by the mounds' own pattern, made yet or not). */
    public static boolean nearMound(WorldGenLevel level, int x, int z) {
        var structure = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .get(MoundPlaces.STRUCTURE);
        if (!(structure instanceof TermiteMoundStructure mounds)) {
            return false;
        }
        return !MoundPlaces.near(level.getSeed(), x, z, FROM_MOUNDS, mounds.numbers().places()).isEmpty();
    }

    /** One warthog on its stand, facing about the family's way, its home the family's. */
    private static WarthogEntity add(WorldGenLevel level, RandomSource random, BlockPos at, BlockPos home,
            @org.jetbrains.annotations.Nullable WarthogBurrow.Site burrow, float heading, boolean young, Sex sex, int age,
            @org.jetbrains.annotations.Nullable java.util.UUID mother) {
        WarthogEntity w = SavannaEntities.WARTHOG.get().create(level.getLevel());
        if (w == null) {
            return null;
        }
        float yaw = heading + (random.nextFloat() * 2.0F - 1.0F) * FACING_SPREAD;
        w.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0F);
        w.setYBodyRot(yaw);
        w.setYHeadRot(yaw);
        w.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.CHUNK_GENERATION, null);
        w.life().setUp(young, sex, random);
        if (age >= 0) {
            w.life().setAge(age);
        }
        w.life().apply();
        w.fitHealth();
        w.setHealth(w.getMaxHealth());
        w.setHome(home);
        w.setBurrow(burrow);
        w.setMother(mother);                                        // her litter knows her (step 3: a daughter never leads over her);
        level.addFreshEntity(w);                                    // before it is added: new land writes it down there and then
        return w;
    }

    /**
     * The feet cell over the ground at a column, or null when a warthog cannot stand there: the ground grass, soil, sand
     * or savanna mud (not water, not a mound, a log or leaves), and the cell, the one over it and their 8 neighbours
     * free of anything solid (a boar's body is 2 columns wide and as tall), with no water.
     */
    static BlockPos stand(WorldGenLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos feet = new BlockPos(x, y, z);
        BlockState ground = level.getBlockState(feet.below());
        if (!(ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(Blocks.GRASS_BLOCK)
                || ground.getBlock() instanceof SavannaMudBlock)) {
            return null;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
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

    private static double flat(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }
}
