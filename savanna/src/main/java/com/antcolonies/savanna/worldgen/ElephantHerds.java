package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.animal.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.AfricanElephantEntity;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * New land's elephants (2026-12-21, {@code docs/plans/african-elephant.md}): laid with the land and kept for good, as the
 * impala are ({@link ImpalaHerds}), never from the world's spawner. A site is a chunk of the woodland or the open woodland in a
 * big savanna, no two nearer than {@link #APART} blocks, with water within {@link #WATER_CHUNKS} chunks, and not on another
 * home (a pan, a warthog family's, a spider's or a dry wallow's chunk; an impala herd's it may share). One site in {@link #LONE_ONE_IN} holds a
 * bull alone (one such in {@link #OLD_ONE_IN} an old tusker), the others a herd: its matriarch, 2 or 3 more cows, 1 or 2
 * calves, and a bull. Numbers my picks.
 */
public class ElephantHerds extends Feature<NoneFeatureConfiguration> {
    public static final int APART = 384, WATER_CHUNKS = 4, LONE_ONE_IN = 3, OLD_ONE_IN = 4;
    /** They stand this far apart at least, within this far of the chunk's middle (blocks); a stand is flat and open this far round it. */
    public static final double APART_IN_HERD = 3.6, REACH = 7.5;
    static final int ROOM = 1, TALL = 5;

    private static final RiverSites SITES = new RiverSites(APART, 0x656C657068616EL, ElephantHerds::candidate);

    public ElephantHerds(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    /** The lands elephants live in, by the lands' table (the woodland and the open woodland). */
    public static boolean land(Holder<Biome> biome) {
        return LandShares.lives(SavannaEntities.AFRICAN_ELEPHANT.get(), biome);
    }

    /** Whether the chunk {@code cx, cz} is an elephant site. */
    public static boolean site(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        return SITES.site(biomes, sampler, seed, cx, cz) && LandShares.lays(SavannaEntities.AFRICAN_ELEPHANT.get(),
                SavannaLands.at(biomes, sampler, cx * 16 + 8, cz * 16 + 8), seed, cx, cz);
    }

    static boolean candidate(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        int x = cx * 16 + 8, z = cz * 16 + 8;
        if (!land(SiteBiomes.at(biomes, sampler, x, z)) || !BigSavanna.livesAt(biomes, sampler, x, z)
                || SpiderBurrowFeature.site(biomes, sampler, seed, cx, cz) || MudSites.dry(biomes, sampler, seed, cx, cz)
                || PanSites.wet(biomes, sampler, seed, cx, cz) || WarthogFamilyFeature.site(biomes, sampler, seed, cx, cz)) {
            return false;
        }
        return waterNear(biomes, sampler, seed, cx, cz);
    }

    /** Water within {@link #WATER_CHUNKS} chunks: a river, an oxbow or a pan. */
    public static boolean waterNear(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        for (int dx = -WATER_CHUNKS; dx <= WATER_CHUNKS; dx++) {
            for (int dz = -WATER_CHUNKS; dz <= WATER_CHUNKS; dz++) {
                if (MudSites.riverAt(biomes, sampler, (cx + dx) * 16 + 8, (cz + dz) * 16 + 8)
                        || OxbowSites.site(biomes, sampler, seed, cx + dx, cz + dz) || PanSites.wet(biomes, sampler, seed, cx + dx, cz + dz)) {
                    return true;
                }
            }
        }
        return false;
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
        List<AfricanElephantEntity> laid = lay(level, context.random(), x0, z0);
        SavannaMod.LOGGER.info("[world animals] elephant site at {} {}: {}", x0 + 8, z0 + 8, laid.isEmpty() ? "no room" : words(laid));
        return !laid.isEmpty();
    }

    /** Lays a site's elephants round the middle of the chunk whose corner is {@code x0, z0}; those laid (none when it has no stand). Also the game tests' way in. */
    public static List<AfricanElephantEntity> lay(WorldGenLevel level, RandomSource random, int x0, int z0) {
        List<BlockPos> stands = new ArrayList<>();
        for (int x = x0 - 2; x <= x0 + 17; x++) {
            for (int z = z0 - 2; z <= z0 + 17; z++) {
                BlockPos s = flat(x, z, x0 + 7.5, z0 + 7.5) > REACH ? null : stand(level, x, z);
                if (s != null) {
                    stands.add(s);
                }
            }
        }
        if (stands.isEmpty()) {
            return List.of();
        }
        BlockPos middle = stands.stream().min(Comparator.comparingDouble(s -> flat(s.getX(), s.getZ(), x0 + 8, z0 + 8))).orElseThrow();
        boolean lone = random.nextInt(LONE_ONE_IN) == 0;
        int cows = lone ? 0 : 3 + random.nextInt(2), calves = lone ? 0 : 1 + random.nextInt(2);
        List<BlockPos> taken = new ArrayList<>(List.of(middle));
        for (int i = stands.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            stands.set(i, stands.set(j, stands.get(i)));
        }
        for (BlockPos s : stands) {
            if (taken.size() < (lone ? 1 : cows + calves + 1) && Math.abs(s.getY() - middle.getY()) <= 2
                    && taken.stream().allMatch(t -> flat(s.getX(), s.getZ(), t.getX(), t.getZ()) >= APART_IN_HERD)) {
                taken.add(s);
            }
        }
        List<AfricanElephantEntity> laid = new ArrayList<>();
        float heading = random.nextFloat() * 360.0F;
        AfricanElephantEntity matriarch = null;
        for (int k = 0; k < taken.size(); k++) {
            // the matriarch first, a calf second, then cows, the other calf, the bull last: a herd short of room is still one
            boolean calf = !lone && (k == 1 || calves == 2 && k == cows + 1);
            boolean bull = lone || k == cows + calves;
            AfricanElephantEntity e = add(level, random, taken.get(k), middle, heading, calf, bull ? Sex.MALE : calf ? null : Sex.FEMALE,
                    lone && random.nextInt(OLD_ONE_IN) == 0, matriarch);
            if (e != null) {
                laid.add(e);
                if (k == 0 && !lone) {
                    matriarch = e;
                }
            }
        }
        return laid;
    }

    @Nullable
    private static AfricanElephantEntity add(WorldGenLevel level, RandomSource random, BlockPos at, BlockPos home, float heading,
            boolean calf, @Nullable Sex sex, boolean old, @Nullable AfricanElephantEntity mother) {
        AfricanElephantEntity e = SavannaEntities.AFRICAN_ELEPHANT.get().create(level.getLevel());
        if (e == null) {
            return null;
        }
        float yaw = heading + (random.nextFloat() - 0.5F) * 80.0F;
        e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0F);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
        e.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.CHUNK_GENERATION, null);
        e.become(calf, sex, random);
        if (old) {
            e.setTusker(true);
        }
        e.setHome(home);
        if (calf && mother != null) {
            e.bornOf(mother);
        }
        level.addFreshEntity(e);
        return e;
    }

    /** The feet cell over the ground at a column where a grown one can stand (soil under it, 3 by 3 columns open 5 blocks up but for leaves, dry), or null. */
    @Nullable
    static BlockPos stand(WorldGenLevel level, int x, int z) {
        BlockPos feet = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        BlockState ground = level.getBlockState(feet.below());
        if (!ground.is(BlockTags.DIRT) || ground.is(Blocks.MUD)) {
            return null;
        }
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-ROOM, 0, -ROOM), feet.offset(ROOM, TALL - 1, ROOM))) {
            BlockState s = level.getBlockState(p);
            if (!s.getFluidState().isEmpty() || !s.getCollisionShape(level, p).isEmpty() && !AfricanElephantEntity.brushesThrough(s)) {
                return null;
            }
        }
        return feet.immutable();
    }

    static String words(List<AfricanElephantEntity> herd) {
        long bulls = herd.stream().filter(e -> !e.isCalf() && e.life().isMale()).count(), calves = herd.stream().filter(AfricanElephantEntity::isCalf).count();
        return herd.size() == 1 && bulls == 1 ? herd.get(0).tusker() ? "an old tusker alone" : "a bull alone"
                : "a herd of " + (herd.size() - bulls - calves) + " cows, " + calves + " calves and " + bulls + " bull";
    }

    private static double flat(double ax, double az, double bx, double bz) {
        return Math.hypot(ax - bx, az - bz);
    }
}
