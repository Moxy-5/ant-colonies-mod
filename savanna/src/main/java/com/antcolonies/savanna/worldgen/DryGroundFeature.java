package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.block.LeafLitterBlock;
import com.antcolonies.savanna.block.ground.DustDriftBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * New land's dry ground (the drylands, step 2, {@code docs/plans/dry-savanna.md}): once for each chunk of savanna, after
 * everything that shapes the ground (pans, banks, mounds, the big trees) and before the plants, every grass block on
 * top of the ground is given what {@link DryGround} says for its place: straw turf, a bare earth, or left as it is.
 * Only Minecraft's grass block is ever changed (never sand, mud, a mound or a bed under water), and only in savanna
 * land; a floodplain keeps its green. Then this chunk's part of the deadwood flats' dried pans is dug into it ({@link DriedPan}).
 *
 * <p>The dryness number, and how far inside the deadwood flats the land lies, are read at the chunk's four corners and
 * slid between them ({@link Drylands.Corners}); so is how far inside the red thornveld, whose hollows get their rims of kicked-up
 * dust here too, and inside the rocky steppe. Where those three are is the biome's to say. A small plant already standing on a spot that turns bare (grass a neighbouring chunk laid) is taken away.
 */
public class DryGroundFeature extends Feature<NoneFeatureConfiguration> {
    /** How far down from the top of a column the ground is looked for (under a big tree's crown). */
    static final int DOWN = 48;
    /** How far down under flat granite the soil is rock too (the savanna's soil is 3 to 4 deep). */
    private static final int ROCK_DEEP = 5;

    public DryGroundFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        Climate.Sampler sampler = level.getLevel().getChunkSource().randomState().sampler();
        Drylands.Corners intoFlats = Drylands.Corners.intoFlats(sampler, x0, z0);
        int laid = lay(level, x0, z0, level.getSeed(), Drylands.Corners.dryness(sampler, x0, z0), intoFlats, Drylands.Corners.intoThornveld(sampler, x0, z0),
                Drylands.Corners.intoSteppe(sampler, x0, z0), false);
        return laid + (intoFlats.most() > 0 ? DriedPan.layNear(level, x0, z0) : 0) > 0;
    }

    /**
     * Lays the dry ground on the 16 by 16 columns from {@code x0, z0}, its dryness number and how far it lies inside the
     * flats given; how many blocks it changed. {@code anyLand}: whatever the biome (the game tests' and the command's way
     * in, whose land has no savanna).
     */
    public static int lay(WorldGenLevel level, int x0, int z0, long seed, Drylands.Corners dryness, Drylands.Corners intoFlats, boolean anyLand) {
        return lay(level, x0, z0, seed, dryness, intoFlats, Drylands.Corners.all(0), Drylands.Corners.all(-Drylands.DEEP), anyLand);
    }

    /** The same, and how far the chunk lies inside the red thornveld. */
    public static int lay(WorldGenLevel level, int x0, int z0, long seed, Drylands.Corners dryness, Drylands.Corners intoFlats, Drylands.Corners intoThornveld,
            boolean anyLand) {
        return lay(level, x0, z0, seed, dryness, intoFlats, intoThornveld, Drylands.Corners.all(-Drylands.DEEP), anyLand);
    }

    /** The same, and how far the chunk lies inside a rocky steppe (its fringe of gravel and flat rock reaches a little way out of it, into any dry land). */
    public static int lay(WorldGenLevel level, int x0, int z0, long seed, Drylands.Corners dryness, Drylands.Corners intoFlats, Drylands.Corners intoThornveld,
            Drylands.Corners intoSteppe, boolean anyLand) {
        if (dryness.most() <= DryGround.STRAW_FROM) {
            return 0; // woodland: nothing to do
        }
        HighlandRivers rivers = anyLand ? null : Highland.rivers(level.getLevel().getChunkSource().randomState());
        HighlandRivers.Square river = rivers == null ? null : rivers.chunk(x0 >> 4, z0 >> 4);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int laid = 0;
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = x0 + dx, z = z0 + dz, y = grassTop(level, at, x, z);
                if (y == Integer.MIN_VALUE) {
                    continue;
                }
                double dry = dryness.at(dx, dz);
                Holder<Biome> land = level.getBiome(at.set(x, y, z));
                if (dry <= DryGround.STRAW_FROM || !anyLand && !land.is(BiomeTags.IS_SAVANNA)) {
                    continue;
                }
                if (!anyLand && GroundBlocks.openRed(level.getBlockState(at.set(x, y, z)))) {
                    continue; // worn bare already: the ring at a shepherd's tree's foot, a baobab's apron
                }
                double red = anyLand || land.is(Drylands.RED_THORNVELD) ? intoThornveld.at(dx, dz) : 0;
                double stony = intoSteppe.at(dx, dz);
                boolean inside = stony > 0 && (anyLand || land.is(Drylands.ROCKY_STEPPE));
                if (!anyLand && inside && !level.getBlockState(at.set(x, y, z)).is(Blocks.GRASS_BLOCK)) {
                    continue; // a kopje's own ground, laid with it (its granite, small stones and turf; the grit on its ledges)
                }
                if (river != null && river.river(x, z)) {
                    continue; // the river's own banks and gorge, laid with it
                }
                DryGround.Kind kind = inside || !anyLand && stony > -DryGround.STEPPE_FRINGE ? DryGround.steppe(seed, x, z, dry, stony, inside ? slope(level, x, y, z) : 0) : DryGround.Kind.TURF;
                if (inside && kind == DryGround.Kind.TURF) {
                    level.setBlock(at.set(x, y, z), GroundBlocks.STEPPE_TURF.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                    laid++;
                    continue;
                }
                if (kind == DryGround.Kind.TURF) { // none of a steppe's ground here: the land's own
                    kind = red > 0 ? DryGround.thornveld(seed, x, z, dry, red)
                            : DryGround.kind(seed, x, z, dry, anyLand || land.is(Drylands.DEADWOOD_FLATS) ? intoFlats.at(dx, dz) : 0);
                }
                at.set(x, y, z);
                int drift = red > 0 && kind != DryGround.Kind.RED_DUST && kind != DryGround.Kind.TRACKS ? DryGround.redDrift(seed, x, z, red) : 0;
                if (kind == DryGround.Kind.TURF) {
                    if (DryGround.straw(seed, x, z, dry)) {
                        level.setBlock(at, GroundBlocks.STRAW_TURF.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                        laid++;
                    }
                    pile(level, at.set(x, y + 1, z), drift);
                    continue;
                }
                if (kind == DryGround.Kind.ROCK) {
                    ledge(level, at, seed);
                } else if (kind == DryGround.Kind.PAVEMENT) {
                    pave(level, at);
                } else {
                    level.setBlock(at, earth(kind), Block.UPDATE_CLIENTS);
                }
                laid++;
                BlockState over = level.getBlockState(at.set(x, y + 1, z));
                boolean leaves = over.getBlock() instanceof LeafLitterBlock && kind != DryGround.Kind.RED_DUST && kind != DryGround.Kind.TRACKS; // (a dust bath is kicked clear)
                if (!leaves) {
                    clear(level, at, x, y + 1, z);
                }
                pile(level, at.set(x, y + 1, z), drift);
            }
        }
        if (intoSteppe.most() > 0) {
            RockPools.lay(level, x0, z0, seed);
        }
        return laid;
    }

    /** How many blocks the ground at a spot stands over the lowest ground beside it: over 0 on the edge of a step. */
    private static int slope(WorldGenLevel level, int x, int y, int z) {
        int low = y;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX(), nz = z + side.getStepZ();
            low = level.getBlockState(new BlockPos(nx, y, nz)).isAir() ? Math.min(low, level.getBlockState(new BlockPos(nx, y - 1, nz)).isAir() ? y - 2 : y - 1) : low;
        }
        return y - low;
    }

    /** A small plant on ground that has turned bare is taken away, both halves of a tall one. */
    private static void clear(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int y, int z) {
        BlockState over = level.getBlockState(at.set(x, y, z));
        if (!over.isAir() && over.canBeReplaced() && over.getFluidState().isEmpty()) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (level.getBlockState(at.set(x, y + 1, z)).is(over.getBlock())) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** One of the highland's granite ledges at its lip: the kopjes' own rock in level bands, as granite splits, down through the soil its face cuts. */
    private static void ledge(WorldGenLevel level, BlockPos.MutableBlockPos at, long seed) {
        int x = at.getX(), y = at.getY(), z = at.getZ();
        for (int down = 0; down <= ROCK_DEEP && (down == 0 || level.getBlockState(at.setY(y - down)).is(BlockTags.DIRT)); down++) {
            double band = DryGround.hash(seed, Math.floorDiv(y - down, 2), Math.floorDiv(x + z, 9), 721);
            level.setBlock(at.setY(y - down), (band > 0.62 ? Blocks.ANDESITE : band > 0.24 ? Blocks.DRIPSTONE_BLOCK : Blocks.TUFF).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        at.setY(y);
    }

    /** Flat granite at a spot, and under it in place of the soil there: it is the top of the land's rock, not a slab on earth. No lichen on the ground (Neon's card for the highland). */
    public static void pave(WorldGenLevel level, BlockPos.MutableBlockPos at) {
        BlockState rock = GroundBlocks.BEDROCK_PAVEMENT.get().defaultBlockState();
        int y = at.getY();
        level.setBlock(at, rock, Block.UPDATE_CLIENTS);
        for (int down = 1; down <= ROCK_DEEP && level.getBlockState(at.setY(y - down)).is(BlockTags.DIRT); down++) {
            level.setBlock(at, rock, Block.UPDATE_CLIENTS);
        }
        at.setY(y);
    }

    /** A hollow's kicked-up dust, so many layers deep, where nothing stands. */
    private static void pile(WorldGenLevel level, BlockPos at, int layers) {
        if (layers > 0 && level.getBlockState(at).isAir()) {
            level.setBlock(at, GroundBlocks.RED_DUST_DRIFT.get().defaultBlockState().setValue(DustDriftBlock.LAYERS, layers), Block.UPDATE_CLIENTS);
        }
    }

    /** The bare ground's block (any kind but the turf). */
    public static BlockState earth(DryGround.Kind kind) {
        return (switch (kind) {
            case RED -> GroundBlocks.RED_EARTH;
            case PEBBLE -> GroundBlocks.RED_EARTH_PEBBLE;
            case RED_DUST -> GroundBlocks.RED_DUST_EARTH;
            case TRACKS -> GroundBlocks.RED_DUST_TRACKS;
            case DUST -> GroundBlocks.DUST_EARTH;
            case HARDPAN -> GroundBlocks.HARDPAN_FLAT;
            case CRACKED -> GroundBlocks.HARDPAN_CRACKED;
            case GRIT -> GroundBlocks.PEBBLE_GRIT;
            case STEPPE -> GroundBlocks.STEPPE_GRIT;
            case PAVEMENT -> GroundBlocks.BEDROCK_PAVEMENT;
            case ROCK -> GroundBlocks.STEPPE_GRIT; // (asked for as soil: its rock is laid by ledge)
            default -> GroundBlocks.OCHRE_EARTH;
        }).get().defaultBlockState();
    }

    /**
     * The height of the grass block (or a dry ground laid already) on top of the ground in a column: the first one met going down from the column's top
     * through air, leaves and plants (a crown may hang over it); none ({@link Integer#MIN_VALUE}) if soil, stone, water or
     * anything else solid comes first.
     */
    static int grassTop(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
        for (int y = top; y > top - DOWN; y--) {
            BlockState state = level.getBlockState(at.set(x, y, z));
            if (state.is(Blocks.GRASS_BLOCK) || laid(state)) {
                return y; // laid already (a bank's turf)
            }
            if (state.isAir() || state.is(BlockTags.LEAVES) || state.canBeReplaced() && state.getFluidState().isEmpty()) {
                continue;
            }
            if (!state.getFluidState().isEmpty() || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                    || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(GroundBlocks.ROCK_POOL.get())) {
                break;
            }
            // wood, a mound, a nest: on down, the ground may lie under it (a limb over open grass)
        }
        return Integer.MIN_VALUE;
    }

    /** Whether this is one of the dry grounds (straw turf or a bare earth; stony earth lies in land made before 2026-12-13). */
    private static boolean laid(BlockState state) {
        return GroundBlocks.ranked().contains(state.getBlock()) || state.is(GroundBlocks.STEPPE_TURF.get());
    }
}
