package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.block.DryGrassBlock;
import com.antcolonies.savanna.block.RosePlumeGrassBlock;
import com.antcolonies.savanna.block.TallDryGrassBlock;
import com.antcolonies.savanna.block.TallRosePlumeGrassBlock;
import com.antcolonies.savanna.block.WineGrassBlock;
import com.antcolonies.savanna.block.steppe.SilverBushmanGrassBlock;
import com.antcolonies.savanna.registry.SteppeFloraBlocks;
import com.antcolonies.savanna.block.ground.Turf;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.tree.cube.CubeKind;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * New land's grass in the dry savanna (the drylands, step 2): once for each chunk, first of the plants, every block of
 * turf with air over it is given what {@link GrassFields} says for its place: nothing, a tuft of dry grass or a tall
 * plant, green, drying or gold. It looks at the ground as it lies, so bare earth, sand, mud, a pan, a mound or a burrow
 * stays clear, and only at its own 256 columns, so nothing reaches over a chunk's edge. The bushes and branches laid
 * after it take the place of the grass they stand in.
 *
 * <p>In the red thornveld the pink plume grass stands on the bare earth along the trails too ({@link GrassFields#thornveld}).
 *
 * <p>On the deadwood flats the last tufts are tucked in round what stands there ({@link Cover}), so there a chunk looks
 * {@link GrassFields#SHELTER} blocks past its edge, and gives a neighbour made before it the tufts its own rocks and
 * steps shelter there (one not made yet still has plain grass for ground and is left for its own turn): the same
 * grass whichever chunk is first.
 */
public class GrassFieldsFeature extends Feature<NoneFeatureConfiguration> {
    /** A spot lies in a tree's shade when wood or leaves hang this many blocks or more over the ground. */
    static final int CROWN = 3;
    /** The share of the grass left under a shepherd's tree's crown, browsed and trampled by what rests in its shade (Neon's card). */
    static final double UNDER_SHEPHERD = 0.35;

    public GrassFieldsFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        Climate.Sampler sampler = level.getLevel().getChunkSource().randomState().sampler();
        return lay(level, x0, z0, level.getSeed(), Drylands.Corners.dryness(sampler, x0, z0), Drylands.Corners.intoFlats(sampler, x0, z0),
                Drylands.Corners.intoThornveld(sampler, x0, z0), Drylands.Corners.intoSteppe(sampler, x0, z0), false) > 0;
    }

    /**
     * Grows the grass on the 16 by 16 columns from {@code x0, z0}, its dryness number and how far it lies inside the
     * flats given (as {@link DryGroundFeature#lay}); how many plants it set. {@code anyLand}: not only in the dry lands
     * (the game tests' and the command's way in).
     */
    public static int lay(WorldGenLevel level, int x0, int z0, long seed, Drylands.Corners dryness, Drylands.Corners intoFlats, boolean anyLand) {
        return lay(level, x0, z0, seed, dryness, intoFlats, Drylands.Corners.all(0), anyLand);
    }

    /** The same, and how far the chunk lies inside the red thornveld. */
    public static int lay(WorldGenLevel level, int x0, int z0, long seed, Drylands.Corners dryness, Drylands.Corners intoFlats, Drylands.Corners intoThornveld,
            boolean anyLand) {
        return lay(level, x0, z0, seed, dryness, intoFlats, intoThornveld, Drylands.Corners.all(0), anyLand);
    }

    /** The same, and how far the chunk lies inside the rocky steppe, whose gravel and granite stay bare (its grass is on the turf that is left). */
    public static int lay(WorldGenLevel level, int x0, int z0, long seed, Drylands.Corners dryness, Drylands.Corners intoFlats, Drylands.Corners intoThornveld,
            Drylands.Corners intoSteppe, boolean anyLand) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int round = GrassFields.SHELTER;
        Cover cover = intoFlats.most() > 0 ? Cover.read(level, x0, z0, 2 * round) : null;
        int set = cover == null ? 0 : overTheEdge(level, x0, z0, seed, cover, anyLand);
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = x0 + dx, z = z0 + dz, y = DryGroundFeature.grassTop(level, at, x, z);
                if (y == Integer.MIN_VALUE) {
                    continue;
                }
                BlockState ground = level.getBlockState(at.set(x, y, z));
                double red = intoThornveld.at(dx, dz);
                boolean turf = Turf.is(ground), openRed = red > 0 && GroundBlocks.openRed(ground);
                if (!turf && !openRed && !GroundBlocks.onFlats(ground) || !level.getBlockState(at.set(x, y + 1, z)).isAir()) {
                    continue;
                }
                Holder<Biome> land = level.getBiome(at);
                if (!anyLand && !land.is(Drylands.DRYLANDS)) {
                    continue;
                }
                double into = anyLand || land.is(Drylands.DEADWOOD_FLATS) ? intoFlats.at(dx, dz) : 0;
                boolean thorns = red > 0 && (anyLand || land.is(Drylands.RED_THORNVELD));
                double stony = anyLand || land.is(Drylands.ROCKY_STEPPE) ? intoSteppe.at(dx, dz) : 0;
                if (openRed && !thorns || stony > 0 && !turf) {
                    continue;
                }
                GrassFields.Plant plant = thorns ? GrassFields.thornveld(seed, x, z, dryness.at(dx, dz), red, turf)
                        : stony > 0 ? GrassFields.steppe(seed, x, z, dryness.at(dx, dz), stony) : turf ? GrassFields.plant(seed, x, z, dryness.at(dx, dz), into)
                        : cover != null && GrassFields.tucked(seed, x, z, cover.offShelter(seed, x, z, round), cover.offStep(x, z, round)) ? GrassFields.Plant.CLIPPED
                        : GrassFields.stubble(seed, x, z, into);
                if (plant == GrassFields.Plant.NONE) {
                    continue;
                }
                int over = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
                boolean shade = over >= y + CROWN;
                if (shade && DryGround.hash(seed, x, z, 91) >= UNDER_SHEPHERD && CubeKind.of(level.getBlockState(at.set(x, over, z))) != null) {
                    continue;
                }
                if (plant == GrassFields.Plant.WINE) {
                    level.setBlock(at.set(x, y + 1, z), SavannaBlocks.WINE_GRASS.get().defaultBlockState()
                            .setValue(WineGrassBlock.VARIANT, (int) (4 * DryGround.hash(seed, x, z, 427))), Block.UPDATE_CLIENTS);
                    set++;
                    continue;
                }
                if (plant == GrassFields.Plant.SILVER_TALL || plant == GrassFields.Plant.SILVER_SHORT) {
                    level.setBlock(at.set(x, y + 1, z), SteppeFloraBlocks.SILVER_BUSHMAN_GRASS.get().defaultBlockState().setValue(SilverBushmanGrassBlock.FORM,
                            plant == GrassFields.Plant.SILVER_TALL ? SilverBushmanGrassBlock.Form.TALL : SilverBushmanGrassBlock.Form.SHORT), Block.UPDATE_CLIENTS);
                    set++;
                    continue;
                }
                if (plant.plume()) {
                    set += shade ? 0 : plume(level, at, x, y + 1, z, seed, plant); // (it lives in the sun)
                    continue;
                }
                // (the gold grass plains' lasting green patches, the grazers' food there: not the flats', the thornveld's or the steppe's)
                DryGrassBlock.Growth growth = plant == GrassFields.Plant.CLIPPED ? DryGrassBlock.Growth.CLIPPED
                        : (anyLand || land.is(Drylands.DRY_SAVANNA)) && !thorns && GrassFields.lasting(seed, x, z, shade) ? DryGrassBlock.Growth.LUSH
                        : DryGrassBlock.Growth.values()[GrassFields.dried(seed, x, z, shade)];
                if (plant == GrassFields.Plant.TALL && level.getBlockState(at.set(x, y + 2, z)).isAir()) {
                    BlockState tall = SavannaBlocks.TALL_DRY_GRASS.get().defaultBlockState().setValue(DryGrassBlock.GROWTH, growth);
                    level.setBlock(at.set(x, y + 1, z), tall.setValue(TallDryGrassBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
                    level.setBlock(at.set(x, y + 2, z), tall.setValue(TallDryGrassBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
                } else {
                    level.setBlock(at.set(x, y + 1, z), SavannaBlocks.DRY_GRASS.get().defaultBlockState().setValue(DryGrassBlock.GROWTH, growth),
                            Block.UPDATE_CLIENTS);
                }
                set++;
            }
        }
        return set;
    }

    /** Rose plume grass in a column, tall where there is room for it. */
    private static int plume(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int y, int z, long seed, GrassFields.Plant plant) {
        RosePlumeGrassBlock.Stage stage = RosePlumeGrassBlock.Stage.values()[GrassFields.plumeStage(seed, x, z)];
        if (plant == GrassFields.Plant.TALL_PLUME && level.getBlockState(at.set(x, y + 1, z)).isAir()) {
            BlockState tall = SavannaBlocks.TALL_ROSE_PLUME_GRASS.get().defaultBlockState().setValue(RosePlumeGrassBlock.STAGE, stage)
                    .setValue(TallRosePlumeGrassBlock.VARIANT, (int) (2 * DryGround.hash(seed, x, z, 424)));
            level.setBlock(at.set(x, y, z), tall.setValue(TallRosePlumeGrassBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
            level.setBlock(at.set(x, y + 1, z), tall.setValue(TallRosePlumeGrassBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        } else {
            level.setBlock(at.set(x, y, z), SavannaBlocks.ROSE_PLUME_GRASS.get().defaultBlockState().setValue(RosePlumeGrassBlock.STAGE, stage)
                    .setValue(RosePlumeGrassBlock.VARIANT, (int) (3 * DryGround.hash(seed, x, z, 424))), Block.UPDATE_CLIENTS);
        }
        return 1;
    }

    /** The tufts tucked in on the {@link GrassFields#SHELTER} blocks round the chunk, where that land is laid already. */
    private static int overTheEdge(WorldGenLevel level, int x0, int z0, long seed, Cover cover, boolean anyLand) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int round = GrassFields.SHELTER, set = 0;
        for (int x = x0 - round; x < x0 + 16 + round; x++) {
            for (int z = z0 - round; z < z0 + 16 + round; z++) {
                if (x >> 4 == x0 >> 4 && z >> 4 == z0 >> 4 || !GrassFields.tucked(seed, x, z, cover.offShelter(seed, x, z, round), cover.offStep(x, z, round))) {
                    continue;
                }
                int y = DryGroundFeature.grassTop(level, at, x, z);
                if (y != Integer.MIN_VALUE && GroundBlocks.onFlats(level.getBlockState(at.set(x, y, z))) && (anyLand || level.getBiome(at).is(Drylands.DEADWOOD_FLATS))
                        && level.getBlockState(at.set(x, y + 1, z)).isAir()) {
                    level.setBlock(at, SavannaBlocks.DRY_GRASS.get().defaultBlockState().setValue(DryGrassBlock.GROWTH, DryGrassBlock.Growth.CLIPPED), Block.UPDATE_CLIENTS);
                    set++;
                }
            }
        }
        return set;
    }
}
