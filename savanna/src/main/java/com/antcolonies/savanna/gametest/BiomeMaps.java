package com.antcolonies.savanna.gametest;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

import javax.imageio.ImageIO;

import com.antcolonies.savanna.worldgen.MinecraftZones;
import com.antcolonies.savanna.worldgen.SavannaRegion;
import com.antcolonies.savanna.worldgen.SavannaSpawn;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

import terrablender.api.RegionType;
import terrablender.worldgen.IExtendedParameterList;
import terrablender.worldgen.noise.Area;
import terrablender.worldgen.noise.LayeredNoiseUtil;

/**
 * The biome maps of big savannas (2026-11-06): the overworld's biomes for a seed read straight from the noise (no
 * chunks), on a grid, measured (how much is savanna, how big each savanna is, how far apart the big ones lie) and drawn
 * as pictures. Used by {@code SavannaWorldTests} to pick and guard {@link SavannaRegion}'s numbers.
 */
public final class BiomeMaps {
    /** Half the side of a map and its grid, in blocks: 16,384 blocks square, a cell every 32. */
    public static final int HALF = 8192, STEP = 32, SIDE = 2 * HALF / STEP;

    /** Kinds of ground on a map. */
    static final byte OCEAN = 0, RIVER = 1, LAND = 2, SAVANNA = 3, DESERT = 4, FOREST = 5, JUNGLE = 6, COLD = 7, HILLS = 8, BADLANDS = 9, PLAINS = 10;
    /**
     * How many river cells across a river may be and still join the land on its two banks into one patch (rivers widen
     * toward the sea, 2026-11-16: a river 60 to 100 blocks wide is 2 or 3 cells of the map, and one savanna with a wide
     * river through it is still one savanna).
     */
    static final int RIVER_CELLS = 3;

    /** Is a cell of this kind reached from this river cell along a row or column, through river cells only? */
    static boolean riverBeside(byte[] map, int c, byte kindOf) {
        int i = c / SIDE, j = c % SIDE;
        for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            for (int k = 1; k <= RIVER_CELLS; k++) {
                int a = i + d[0] * k, b = j + d[1] * k;
                if (a < 0 || b < 0 || a >= SIDE || b >= SIDE) {
                    break;
                }
                byte there = map[a * SIDE + b];
                if (there == kindOf) {
                    return true;
                }
                if (there != RIVER) {
                    break;
                }
            }
        }
        return false;
    }

    /** Only on a drawn map: savanna too small to live in (the gate, {@code worldgen/BigSavanna}). */
    static final byte QUIET = 11;

    private BiomeMaps() {
    }

    /** Minecraft's overworld biome source for a seed with TerraBlender's regions (ours among them) laid out for that seed. */
    public static MultiNoiseBiomeSource bigSavannaSource(RegistryAccess registries, long seed) {
        Climate.ParameterList<Holder<Biome>> preset = registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD).value().parameters();
        Climate.ParameterList<Holder<Biome>> copy = new Climate.ParameterList<>(preset.values());
        @SuppressWarnings("unchecked")
        IExtendedParameterList<Holder<Biome>> extended = (IExtendedParameterList<Holder<Biome>>) copy;
        extended.initializeForTerraBlender(registries, RegionType.OVERWORLD, seed);
        return MultiNoiseBiomeSource.createFromList(copy);
    }

    /** The ground of a seed read straight from the noise (no chunks): the height of the solid ground, water ignored. */
    public record Ground(NoiseBasedChunkGenerator generator, RandomState random, LevelHeightAccessor level) {
        public int height(int x, int z) {
            return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
        }

        /**
         * How many blocks under the ground the first air (a noise cave, a pit) lies at this spot, looking down at most
         * {@code depth} blocks; -1 if none. Only the noise's caves: carvers (ravines, carved caves) come later, in real chunks.
         */
        public int airUnder(int x, int z, int depth) {
            int top = height(x, z);
            var column = generator.getBaseColumn(x, z, level, random);
            for (int d = 1; d <= depth; d++) {
                if (column.getBlock(top - d).isAir()) {
                    return d;
                }
            }
            return -1;
        }
    }

    public static Ground ground(RegistryAccess registries, net.minecraft.world.level.biome.BiomeSource source, long seed, LevelHeightAccessor level) {
        Holder<NoiseGeneratorSettings> settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        RandomState random = RandomState.create(settings.value(), registries.lookupOrThrow(Registries.NOISE), seed);
        return new Ground(new NoiseBasedChunkGenerator(source, settings), random, level);
    }

    public static Climate.Sampler sampler(RegistryAccess registries, long seed) {
        var settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        return RandomState.create(settings.value(), registries.lookupOrThrow(Registries.NOISE), seed).sampler();
    }

    /** The climate at every cell of a map (worked out once per seed; the slow part). */
    public static Climate.TargetPoint[] climates(Climate.Sampler sampler) {
        Climate.TargetPoint[] out = new Climate.TargetPoint[SIDE * SIDE];
        int qy = QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y);
        for (int i = 0; i < SIDE; i++) {
            for (int j = 0; j < SIDE; j++) {
                out[i * SIDE + j] = sampler.sample(QuartPos.fromBlock(-HALF + i * STEP), qy, QuartPos.fromBlock(-HALF + j * STEP));
            }
        }
        return out;
    }

    /** The map of a real biome source (TerraBlender's own layout). */
    public static byte[] map(MultiNoiseBiomeSource source, Climate.Sampler sampler) {
        int qy = QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y);
        byte[] out = new byte[SIDE * SIDE];
        for (int i = 0; i < SIDE; i++) {
            for (int j = 0; j < SIDE; j++) {
                out[i * SIDE + j] = kind(source.getNoiseBiome(QuartPos.fromBlock(-HALF + i * STEP), qy, QuartPos.fromBlock(-HALF + j * STEP), sampler));
            }
        }
        return out;
    }

    /**
     * A pretend layout for tuning: vanilla's table where TerraBlender's zones (made by its own zooming, our share of them
     * {@code share}) are not ours, the stretched table where they are.
     */
    public static byte[] pretendMap(RegistryAccess registries, long seed, Climate.TargetPoint[] climates, double share, SavannaRegion.Shape shape) {
        return pretendMap(registries, seed, climates, share, shape, false);
    }

    /**
     * The same, the other zones Minecraft's table without savannas ({@link MinecraftZones}) if {@code noSmallSavannas},
     * Minecraft's own table if not (how the world was before 2026-11-16).
     */
    public static byte[] pretendMap(RegistryAccess registries, long seed, Climate.TargetPoint[] climates, double share, SavannaRegion.Shape shape,
            boolean noSmallSavannas) {
        var biomes = registries.registryOrThrow(Registries.BIOME);
        Climate.ParameterList<Holder<Biome>> vanilla = noSmallSavannas
                ? new Climate.ParameterList<>(MinecraftZones.table().stream().map(p -> p.mapSecond(key -> (Holder<Biome>) biomes.getHolderOrThrow(key))).toList())
                : registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                        .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD).value().parameters();
        Climate.ParameterList<Holder<Biome>> ours = new Climate.ParameterList<>(SavannaRegion.table(shape).stream()
                .map(p -> p.mapSecond(key -> (Holder<Biome>) biomes.getHolderOrThrow(key))).toList());
        int scale = 1000;
        int mine = (int) Math.round(share * scale);
        Area zones = LayeredNoiseUtil.createZoomedArea(seed, 3, (context, x, y) -> context.nextRandom(scale) < mine ? 1 : 0);
        byte[] out = new byte[SIDE * SIDE];
        for (int i = 0; i < SIDE; i++) {
            for (int j = 0; j < SIDE; j++) {
                Climate.TargetPoint t = climates[i * SIDE + j];
                boolean isOurs = zones.get(QuartPos.fromBlock(-HALF + i * STEP), QuartPos.fromBlock(-HALF + j * STEP)) == 1;
                // (findValue is Minecraft's own search: TerraBlender changes only the positional one)
                out[i * SIDE + j] = kind((isOurs ? ours : vanilla).findValue(t));
            }
        }
        return out;
    }

    static byte kind(Holder<Biome> biome) {
        if (biome.is(BiomeTags.IS_SAVANNA)) {
            return SAVANNA;
        }
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN)) {
            return OCEAN;
        }
        if (biome.is(BiomeTags.IS_RIVER)) {
            return RIVER;
        }
        if (biome.is(Biomes.DESERT)) {
            return DESERT;
        }
        if (biome.is(BiomeTags.IS_BADLANDS)) {
            return BADLANDS;
        }
        if (biome.is(BiomeTags.IS_JUNGLE)) {
            return JUNGLE;
        }
        if (biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL)) {
            return HILLS;
        }
        if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA)) {
            return biome.value().coldEnoughToSnow(net.minecraft.core.BlockPos.ZERO.above(64)) ? COLD : FOREST;
        }
        if (biome.value().coldEnoughToSnow(net.minecraft.core.BlockPos.ZERO.above(64))) {
            return COLD;
        }
        ResourceKey<Biome> key = biome.unwrapKey().orElse(null);
        if (key == Biomes.PLAINS || key == Biomes.SUNFLOWER_PLAINS || key == Biomes.MEADOW) {
            return PLAINS;
        }
        return LAND;
    }

    /**
     * Under this many blocks across a savanna counts as small (no small savannas, 2026-11-16; my pick: an ecosystem of
     * mounds about 60 blocks apart, Matabele scouting 96 out and river life wants at least this much room).
     */
    public static final int SMALL = 1000;

    /**
     * What a map holds of one kind of ground. {@code small}: patches under {@link #SMALL} across that do not touch the
     * map's edge (a patch cut by the edge has an unknown size); {@code smallShare}: their share of the kind's area;
     * {@code smallSizes}: their sizes, biggest first.
     */
    public record Patches(double coverage, int typical, int biggest, int bigOnes, int spacing, List<Integer> sizes, int small,
            double smallShare, List<Integer> smallSizes, int lonely, double lonelyShare, List<Integer> lonelySizes) {
        @Override
        public String toString() {
            return String.format("%.1f%% of land, typical %d blocks across, biggest %d, %d of 1000+ (one per %d blocks square), "
                    + "%d small (%.2f%% of its area), %d of them lonely (%.2f%%)", 100 * coverage, typical, biggest, bigOnes, spacing,
                    small, 100 * smallShare, lonely, 100 * lonelyShare);
        }
    }

    /**
     * A small patch closer than this to a big one (in map cells of {@link #STEP} blocks, 4 = 128 blocks) is a stray bit at a
     * big savanna's ragged edge, not a savanna of its own: its animals and ants live in the big one beside it. Only the
     * others count as lonely (my pick).
     */
    public static final int NEAR_BIG = 4;

    /**
     * The patches of one kind on a map: each patch's size as the width of a circle of its area ("blocks across"),
     * rivers inside a patch counted as joining it (not as its area). Typical: the size of the patch a random spot of that
     * kind lies in (the middle of them, by area). Spacing: the side of the square of land holding one patch of 1,000 or
     * more blocks across.
     */
    public static Patches patches(byte[] map, byte kindOf) {
        boolean[] seen = new boolean[map.length];
        int[] hops = new int[map.length];
        int[] patchOf = new int[map.length];
        java.util.Arrays.fill(patchOf, -1);
        List<Integer> areas = new ArrayList<>();
        List<Integer> insideIds = new ArrayList<>();
        List<Integer> inside = new ArrayList<>(); // areas of patches not touching the map's edge
        int land = 0, total = 0;
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int c = 0; c < map.length; c++) {
            if (map[c] != OCEAN) {
                land++;
            }
            if (map[c] != kindOf || seen[c]) {
                continue;
            }
            int area = 0;
            boolean edge = false;
            seen[c] = true;
            queue.add(c);
            while (!queue.isEmpty()) {
                int at = queue.poll();
                patchOf[at] = areas.size();
                if (map[at] == kindOf) {
                    area++;
                }
                int i = at / SIDE, j = at % SIDE;
                edge |= i == 0 || j == 0 || i == SIDE - 1 || j == SIDE - 1;
                int[][] next = {{i + 1, j}, {i - 1, j}, {i, j + 1}, {i, j - 1}};
                for (int[] n : next) {
                    if (n[0] < 0 || n[1] < 0 || n[0] >= SIDE || n[1] >= SIDE) {
                        continue;
                    }
                    int k = n[0] * SIDE + n[1];
                    if (!seen[k] && (map[k] == kindOf || (map[k] == RIVER && (map[at] == kindOf || hops[at] < RIVER_CELLS)))) {
                        seen[k] = true;
                        hops[k] = map[k] == kindOf ? 0 : hops[at] + 1;
                        queue.add(k);
                    }
                }
            }
            if (!edge) {
                inside.add(area);
                insideIds.add(areas.size());
            }
            areas.add(area);
            total += area;
        }
        IntFunction<Integer> across = cells -> (int) Math.round(2 * Math.sqrt(cells * (double) STEP * STEP / Math.PI));
        List<Integer> sizes = areas.stream().sorted((a, b) -> b - a).map(across::apply).toList();
        int typical = 0;
        int half = total / 2, run = 0;
        for (int a : areas.stream().sorted((a, b) -> b - a).toList()) {
            run += a;
            if (run >= half) {
                typical = across.apply(a);
                break;
            }
        }
        int big = (int) sizes.stream().filter(s -> s >= 1000).count();
        double landArea = land * (double) STEP * STEP;
        List<Integer> smallAreas = inside.stream().filter(a -> across.apply(a) < SMALL).sorted((a, b) -> b - a).toList();
        int smallArea = smallAreas.stream().mapToInt(Integer::intValue).sum();
        // lonely: a small patch with no big patch's cell within NEAR_BIG cells
        boolean[] lonelyPatch = new boolean[areas.size()];
        for (int id : insideIds) {
            lonelyPatch[id] = across.apply(areas.get(id)) < SMALL;
        }
        for (int c = 0; c < map.length; c++) {
            int id = patchOf[c];
            if (id < 0 || !lonelyPatch[id]) {
                continue;
            }
            int i = c / SIDE, j = c % SIDE;
            search:
            for (int di = -NEAR_BIG; di <= NEAR_BIG; di++) {
                for (int dj = -NEAR_BIG; dj <= NEAR_BIG; dj++) {
                    int a = i + di, b = j + dj;
                    if (a < 0 || b < 0 || a >= SIDE || b >= SIDE) {
                        continue;
                    }
                    int other = patchOf[a * SIDE + b];
                    if (other >= 0 && other != id && across.apply(areas.get(other)) >= SMALL) {
                        lonelyPatch[id] = false;
                        break search;
                    }
                }
            }
        }
        List<Integer> lonelyAreas = new ArrayList<>();
        for (int id = 0; id < areas.size(); id++) {
            if (lonelyPatch[id]) {
                lonelyAreas.add(areas.get(id));
            }
        }
        lonelyAreas.sort((a, b) -> b - a);
        int lonelyArea = lonelyAreas.stream().mapToInt(Integer::intValue).sum();
        return new Patches(land == 0 ? 0 : total / (double) land, typical, sizes.isEmpty() ? 0 : sizes.get(0), big,
                big == 0 ? -1 : (int) Math.sqrt(landArea / big), sizes, smallAreas.size(), total == 0 ? 0 : smallArea / (double) total,
                smallAreas.stream().map(across::apply).toList(), lonelyAreas.size(), total == 0 ? 0 : lonelyArea / (double) total,
                lonelyAreas.stream().map(across::apply).toList());
    }

    private static final int[] COLOURS = {
            0x2f5fa8, // ocean
            0x6fa8e8, // river
            0x7ea35a, // other land
            0xd8b13a, // savanna
            0xf2e3a6, // desert
            0x2f7a35, // forest
            0x1f5a1a, // jungle
            0xe8eef0, // cold
            0x8a8a80, // hills and mountains
            0xc8642c, // badlands
            0x9cc56a, // plains
            0xd03030, // quiet savanna (the gate)
    };

    /**
     * For every cell of a kind, the size ("blocks across") of the patch it lies in, rivers joining a patch as in
     * {@link #patches}; 0 for other cells.
     */
    public static int[] acrossOfCells(byte[] map, byte kindOf) {
        int[] out = new int[map.length];
        int[] hops = new int[map.length];
        boolean[] seen = new boolean[map.length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        List<Integer> cells = new ArrayList<>();
        for (int c = 0; c < map.length; c++) {
            if (map[c] != kindOf || seen[c]) {
                continue;
            }
            cells.clear();
            seen[c] = true;
            queue.add(c);
            while (!queue.isEmpty()) {
                int at = queue.poll();
                if (map[at] == kindOf) {
                    cells.add(at);
                }
                int i = at / SIDE, j = at % SIDE;
                int[][] next = {{i + 1, j}, {i - 1, j}, {i, j + 1}, {i, j - 1}};
                for (int[] n : next) {
                    if (n[0] < 0 || n[1] < 0 || n[0] >= SIDE || n[1] >= SIDE) {
                        continue;
                    }
                    int k = n[0] * SIDE + n[1];
                    if (!seen[k] && (map[k] == kindOf || (map[k] == RIVER && (map[at] == kindOf || hops[at] < RIVER_CELLS)))) {
                        seen[k] = true;
                        hops[k] = map[k] == kindOf ? 0 : hops[at] + 1;
                        queue.add(k);
                    }
                }
            }
            int across = (int) Math.round(2 * Math.sqrt(cells.size() * (double) STEP * STEP / Math.PI));
            for (int cell : cells) {
                out[cell] = across;
            }
        }
        return out;
    }

    /** Draws maps side by side (one pixel a cell, a 16-pixel gap) into a picture. */
    public static void draw(Path file, byte[]... maps) throws java.io.IOException {
        int gap = 16;
        BufferedImage image = new BufferedImage(maps.length * SIDE + (maps.length - 1) * gap, SIDE, BufferedImage.TYPE_INT_RGB);
        for (int m = 0; m < maps.length; m++) {
            for (int x = 0; x < SIDE; x++) {
                for (int y = 0; y < SIDE; y++) {
                    image.setRGB(m * (SIDE + gap) + x, y, COLOURS[maps[m][x * SIDE + y]]);
                }
            }
            for (int x = 0; x < SIDE; x++) { // a 1,000-block scale bar at the bottom left
                if (x >= 8 && x < 8 + 1000 / STEP) {
                    image.setRGB(m * (SIDE + gap) + x, SIDE - 8, 0x000000);
                    image.setRGB(m * (SIDE + gap) + x, SIDE - 9, 0x000000);
                }
            }
        }
        for (int m = 1; m < maps.length; m++) {
            for (int x = 0; x < gap; x++) {
                for (int y = 0; y < SIDE; y++) {
                    image.setRGB(m * (SIDE + gap) - gap + x, y, 0xffffff);
                }
            }
        }
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "png", file.toFile());
    }
}
