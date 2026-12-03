package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.antcolonies.savanna.block.SavannaMudBlock;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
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
 * one way, their home the sow's (or boar's) spot (its burrow in the plan's step 2). Numbers my picks.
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
    /** Each faces the family's way give or take this much (degrees). */
    static final float FACING_SPREAD = 50.0F;

    private static final RiverSites SITES = new RiverSites(APART, 0x77617274686F67L, WarthogFamilyFeature::candidate);

    public WarthogFamilyFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    /** Whether the chunk {@code cx, cz} is a warthog site. */
    public static boolean site(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        return SITES.site(biomes, sampler, seed, cx, cz);
    }

    /** Whether a chunk may hold a site, by the noise alone: its middle savanna land in a big savanna, mud near, no pan beside. */
    static boolean candidate(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        int x = cx * 16 + 8, z = cz * 16 + 8;
        if (!land(biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), QuartPos.fromBlock(z), sampler))
                || !BigSavanna.livesAt(biomes, sampler, x, z)) {
            return false;
        }
        boolean mud = false;
        for (int dx = -MUD_CHUNKS; dx <= MUD_CHUNKS; dx++) {
            for (int dz = -MUD_CHUNKS; dz <= MUD_CHUNKS; dz++) {
                boolean pan = PanSites.site(biomes, sampler, seed, cx + dx, cz + dz);
                if (pan && Math.max(Math.abs(dx), Math.abs(dz)) <= PAN_CHUNKS) {
                    return false;
                }
                mud = mud || pan || MudSites.river(biomes, sampler, seed, cx + dx, cz + dz) || MudSites.dry(biomes, sampler, seed, cx + dx, cz + dz);
            }
        }
        return mud;
    }

    /** Savanna land a warthog lives on: open savanna or the floodplain, not the river. */
    public static boolean land(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_SAVANNA) && !biome.is(RiverZones.RIVER);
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
     * free stands it finds there; how many it laid (0 when the chunk has no stand). Also the game tests' way in.
     */
    public static int lay(WorldGenLevel level, RandomSource random, int x0, int z0) {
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
            return 0;
        }
        BlockPos home = stands.get(random.nextInt(stands.size()));
        float heading = random.nextFloat() * 360.0F;
        if (random.nextInt(BOAR_ONE_IN) == 0) {
            return add(level, random, home, home, heading, false, Sex.MALE, -1) != null ? 1 : 0;
        }
        WarthogEntity sow = add(level, random, home, home, heading, false, Sex.FEMALE, -1);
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
            WarthogEntity piglet = add(level, random, s, home, heading, true, null, age);
            if (piglet != null) {
                age = piglet.life().age();                          // one litter: every piglet the first one's age
                taken.add(s);
                laid++;
            }
        }
        return laid;
    }

    /** One warthog on its stand, facing about the family's way, its home the family's. */
    private static WarthogEntity add(WorldGenLevel level, RandomSource random, BlockPos at, BlockPos home, float heading,
            boolean young, Sex sex, int age) {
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
        level.addFreshEntity(w);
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
