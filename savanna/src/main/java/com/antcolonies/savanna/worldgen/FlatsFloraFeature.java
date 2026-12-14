package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.block.flats.DesertRoseBlock;
import com.antcolonies.savanna.block.flats.FlatsPlant;
import com.antcolonies.savanna.block.flats.FlatsPlantBlock;
import com.antcolonies.savanna.block.flats.MudCrustBlock;
import com.antcolonies.savanna.block.flats.SaltLickBlock;
import com.antcolonies.savanna.block.ground.DustDriftBlock;
import com.antcolonies.savanna.registry.FlatsFloraBlocks;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * The deadwood flats' plants and pan finds in new land (Neon's pack, {@code docs/handoff/deadwood_flats_flora_and_logs.md};
 * {@code docs/plans/deadwood-flats.md}, "The flats' plants and pan finds"), each where Neon's card puts it:
 * <ul>
 * <li><b>Samphire</b> in a broken ring along a dried pan's side: on the floor's outermost clay and the two blocks of ground round
 * it, in runs with gaps between, its colour in patches. Never out on the open flats.</li>
 * <li><b>Curled mud plates</b> scattered thin over a pan's clay; a <b>salt lick</b> well inside the floor of some.</li>
 * <li>A <b>desert rose</b>, rare, by a pan's side or beside piled dust.</li>
 * <li>The <b>carrion starfish flower</b> tucked against a boulder, a dead trunk, a hollow log or old bones.</li>
 * <li>The <b>balloon milkweed</b>, one or two, on the flats' grit and cracked ground, away from the pans.</li>
 * </ul>
 * It reads and writes its own chunk only, after all it goes by is laid (its biome modifier's place), and puts a thing only on
 * bare ground with nothing on it, so no grass, bone or print is lost. Numbers my picks: the flats stay bare, these are finds.
 */
public class FlatsFloraFeature extends Feature<NoneFeatureConfiguration> {
    /** One chunk in so many gets a try at each. */
    static final int STARFISH_ONE_IN = 4, MILKWEED_ONE_IN = 5, ROSE_ONE_IN = 6;
    /** Of a pan's clay columns, the share with curled mud on it; of those well inside (3 from its side), the share with a salt lick: about one or two in a big pan. */
    static final double PLATES = 0.07, LICK = 1.0 / 45;
    /** Of a ring's columns inside one of its runs, the share with samphire: on the clay's edge, a block out, two out. */
    static final double[] SAMPHIRE = {0.4, 0.5, 0.22};
    /** The share of the ring that is run, not gap. */
    static final double RUN = 0.55;

    private static final byte NONE = 0, BARE = 1, CLAY = 2, PRINTS = 3;

    public FlatsFloraFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        return lay(level, context.random(), x0, z0, Drylands.Corners.intoFlats(level.getLevel().getChunkSource().randomState().sampler(), x0, z0)).total() > 0;
    }

    /** What a chunk was given. */
    public record Laid(int samphire, int plates, int licks, int roses, int starfish, int milkweed) {
        public int total() {
            return samphire + plates + licks + roses + starfish + milkweed;
        }
    }

    /** The command's way in: the same each time for a chunk. */
    public static Laid byCommand(WorldGenLevel level, int cx, int cz, Drylands.Corners intoFlats) {
        return lay(level, RandomSource.create(level.getSeed() ^ cx * 341873128712L ^ cz * 132897987541L ^ 0x666C6F7261L), cx << 4, cz << 4, intoFlats);
    }

    /** Lays one chunk's plants and finds (the command's and the tests' way in too). */
    public static Laid lay(WorldGenLevel level, RandomSource random, int x0, int z0, Drylands.Corners intoFlats) {
        boolean starfish = random.nextInt(STARFISH_ONE_IN) == 0, milkweed = random.nextInt(MILKWEED_ONE_IN) == 0, rose = random.nextInt(ROSE_ONE_IN) == 0;
        if (intoFlats.most() < DeadForest.FIRST) {
            return new Laid(0, 0, 0, 0, 0, 0);
        }
        long seed = level.getSeed();
        int[] top = new int[256];
        byte[] kind = new byte[256];
        boolean[] taken = new boolean[256]; // something lies or stands on it
        boolean pan = false;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 256; i++) {
            kind[i] = read(level, at, x0 + (i & 15), z0 + (i >> 4), top, taken, i);
            pan |= kind[i] == CLAY || kind[i] == PRINTS;
        }
        int samphire = 0, plates = 0, licks = 0, roses = 0, stars = 0, weeds = 0;
        FlatsPlantBlock samphireBlock = FlatsFloraBlocks.of(FlatsPlant.ALKALI_SAMPHIRE).get();
        for (int i = 0; pan && i < 256; i++) {
            int x = x0 + (i & 15), z = z0 + (i >> 4);
            if (taken[i] || kind[i] != BARE && kind[i] != CLAY) {
                continue;
            }
            // how far from the pan's side: a clay column counts in to the nearest ground, a bare one out to the nearest clay
            int off = off(kind, i, kind[i] == CLAY, 3);
            BlockPos on = new BlockPos(x, top[i] + 1, z);
            double roll = DryGround.hash(seed, x, z, 540);
            if (off <= (kind[i] == CLAY ? 1 : 2) && DryGround.hash(seed, x >> 2, z >> 2, 541) < RUN && roll < SAMPHIRE[kind[i] == CLAY ? 0 : off]) {
                double patch = DryGround.hash(seed, x >> 3, z >> 3, 542), small = DryGround.hash(seed, x, z, 543);
                String stage = small < 0.15 ? FlatsPlant.YOUNG : patch < 0.35 ? "sage" : patch < 0.7 ? "blushed" : "crimson";
                level.setBlock(on, small < 0.15 ? samphireBlock.sprout().setValue(FlatsPlant.ALKALI_SAMPHIRE.stage(), stage) : samphireBlock.grownAt(level, on, stage, random),
                        Block.UPDATE_CLIENTS);
                taken[i] = true;
                samphire++;
            } else if (kind[i] == CLAY && off > 3 && licks == 0 && DryGround.hash(seed, x, z, 544) < LICK) {
                double wear = DryGround.hash(seed, x, z, 545);
                level.setBlock(on, FlatsFloraBlocks.ALKALI_SALT_LICK.get().defaultBlockState()
                        .setValue(SaltLickBlock.STAGE, wear < 0.4 ? SaltLickBlock.Wear.FRESH : wear < 0.8 ? SaltLickBlock.Wear.LICKED : SaltLickBlock.Wear.WORN)
                        .setValue(SaltLickBlock.FACING, Direction.from2DDataValue(random.nextInt(4))), Block.UPDATE_CLIENTS);
                taken[i] = true;
                licks++;
            } else if (kind[i] == CLAY && DryGround.hash(seed, x, z, 546) < PLATES) {
                level.setBlock(on, FlatsFloraBlocks.MUD_CRUST_PLATES.get().defaultBlockState().setValue(MudCrustBlock.VARIANT, random.nextInt(3)), Block.UPDATE_CLIENTS);
                taken[i] = true;
                plates++;
            }
        }
        if (!starfish && !milkweed && !rose) {
            return new Laid(samphire, plates, licks, 0, 0, 0);
        }
        // the rarer ones: each looks over the chunk's bare columns for the places it goes by
        List<Integer> byWall = new ArrayList<>(), byPanOrDust = new ArrayList<>(), open = new ArrayList<>();
        for (int i = 0; i < 256; i++) {
            int dx = i & 15, dz = i >> 4;
            if (taken[i] || kind[i] != BARE || intoFlats.at(dx, dz) < DeadForest.FIRST) {
                continue;
            }
            int toPan = pan ? off(kind, i, false, 2) : 3;
            boolean wall = false, dust = false;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockState side = level.getBlockState(at.set(x0 + dx + d.getStepX(), top[i] + 1, z0 + dz + d.getStepZ()));
                dust |= side.getBlock() instanceof DustDriftBlock;
                wall |= !side.isAir() && !side.getCollisionShape(level, at).isEmpty();
            }
            if (wall) {
                byWall.add(i);
            }
            if (toPan <= 2 || dust) {
                byPanOrDust.add(i);
            }
            BlockState ground = level.getBlockState(at.set(x0 + dx, top[i], z0 + dz));
            if (!wall && toPan > 2 && (ground.is(GroundBlocks.PEBBLE_GRIT.get()) || ground.is(GroundBlocks.HARDPAN_CRACKED.get()))) {
                open.add(i);
            }
        }
        if (rose && !byPanOrDust.isEmpty()) {
            int i = byPanOrDust.get(random.nextInt(byPanOrDust.size()));
            int size = random.nextInt(100); // Neon's shares: half buds, 38 clusters, 12 giants
            level.setBlock(new BlockPos(x0 + (i & 15), top[i] + 1, z0 + (i >> 4)), FlatsFloraBlocks.DESERT_ROSE.get().defaultBlockState()
                    .setValue(DesertRoseBlock.SIZE, size < 50 ? DesertRoseBlock.Size.BUD : size < 88 ? DesertRoseBlock.Size.CLUSTER : DesertRoseBlock.Size.GIANT), Block.UPDATE_CLIENTS);
            taken[i] = true;
            roses++;
        }
        stars = starfish ? plant(level, random, FlatsPlant.CARRION_STARFISH, byWall, taken, top, x0, z0, 1 + random.nextInt(2), 16) : 0;
        weeds = milkweed ? plant(level, random, FlatsPlant.BALLOON_MILKWEED, open, taken, top, x0, z0, 1 + random.nextInt(2), 3) : 0;
        return new Laid(samphire, plates, licks, roses, stars, weeds);
    }

    /** Up to {@code count} of a plant on columns of the list, the later ones within {@code near} blocks of the first; how many. Mostly grown, any stage of its round. */
    private static int plant(WorldGenLevel level, RandomSource random, FlatsPlant plant, List<Integer> columns, boolean[] taken, int[] top, int x0, int z0, int count, int near) {
        FlatsPlantBlock block = FlatsFloraBlocks.of(plant).get();
        int set = 0, first = -1;
        for (int tries = 0; tries < 12 && set < count && !columns.isEmpty(); tries++) {
            int i = columns.get(random.nextInt(columns.size()));
            if (taken[i] || first >= 0 && Math.max(Math.abs((i & 15) - (first & 15)), Math.abs((i >> 4) - (first >> 4))) > near) {
                continue;
            }
            BlockPos on = new BlockPos(x0 + (i & 15), top[i] + 1, z0 + (i >> 4));
            List<String> round = plant.round();
            level.setBlock(on, random.nextInt(6) == 0 ? block.sprout().setValue(plant.stage(), FlatsPlant.YOUNG) : block.grownAt(level, on, round.get(random.nextInt(round.size())), random),
                    Block.UPDATE_CLIENTS);
            taken[i] = true;
            first = first < 0 ? i : first;
            set++;
        }
        return set;
    }

    /**
     * What a column's ground is, its height into {@code top}: the flats' bare ground or a dried pan's clay (or its prints) with
     * looked for down through what hangs over it (a dead bough); {@code taken} if something lies or stands on it.
     */
    private static byte read(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z, int[] top, boolean[] taken, int i) {
        int from = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        for (int y = from; y > from - 24; y--) {
            BlockState state = level.getBlockState(at.set(x, y, z));
            boolean clay = GroundBlocks.driedPan(state);
            if (clay || GroundBlocks.onFlats(state)) {
                top[i] = y;
                taken[i] = !level.getBlockState(at.set(x, y + 1, z)).isAir();
                return !clay ? BARE : state.is(GroundBlocks.ALKALI_PAN_CLAY.get()) ? CLAY : PRINTS;
            }
            if (!state.getFluidState().isEmpty() || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)) {
                break;
            }
        }
        return NONE;
    }

    /**
     * How many columns off the nearest one across the pan's side is, in this chunk ({@code far + 1}: none so near): for a column
     * of the floor ({@code inPan}) the nearest that is not floor, for one outside the nearest floor. Past the chunk's edge nothing is
     * known, so it counts as more of the same.
     */
    private static int off(byte[] kind, int i, boolean inPan, int far) {
        int x = i & 15, z = i >> 4, least = far + 1;
        for (int dx = -far; dx <= far; dx++) {
            for (int dz = -far; dz <= far; dz++) {
                int off = Math.max(Math.abs(dx), Math.abs(dz)), nx = x + dx, nz = z + dz;
                if (off == 0 || off >= least || nx < 0 || nz < 0 || nx > 15 || nz > 15) {
                    continue;
                }
                byte k = kind[nz * 16 + nx];
                if (inPan ? k == BARE || k == NONE : k == CLAY || k == PRINTS) {
                    least = off;
                }
            }
        }
        return least;
    }
}
