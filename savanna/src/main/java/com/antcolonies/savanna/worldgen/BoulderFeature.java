package com.antcolonies.savanna.worldgen;

import java.util.concurrent.atomic.AtomicInteger;

import com.antcolonies.savanna.block.ground.Turf;
import com.antcolonies.savanna.block.stone.BoulderBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.StoneBlocks;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * New land's boulders and loose stones in the dry savanna (Neon's kit; the user, 2026-12-13: "add neons rocks and boulders
 * to the drylands"), once for each chunk after the ground is laid and before the plants, so the grass grows round them:
 * <ul>
 * <li>one chunk in {@link #ONE_IN} tries for a boulder ({@link BoulderShape}), nearly half of them a smaller one beside it,
 * with a few loose cobbles round its foot;</li>
 * <li>one chunk in {@link #LOOSE_ONE_IN} gets one to three cobbles on their own.</li>
 * </ul>
 * A boulder takes the most open of the spots it finds (by a trail, at a bare opening: in deep grass a low rock is lost to the
 * eye), with a ragged ring of worn earth at its foot where the grass keeps back, as on the thin soil over real rock. It
 * stands on grass or bare earth no more than a block uneven, off the game trails, with nothing over it, clear of
 * the termites' mound places, the big trees' feet, water, mud and sand, and never in a chunk where a spider, a warthog
 * family or a wallow digs. The counts and sizes are my picks.
 */
public class BoulderFeature extends Feature<NoneFeatureConfiguration> {
    /** One chunk in this many is given a boulder (some find no fit spot: about one chunk in 13 has one); one in this many loose cobbles. */
    static final int ONE_IN = 9, LOOSE_ONE_IN = 5;
    /** The chance that a boulder has a smaller one beside it. */
    static final float PAIR = 0.45F;
    /** How big a boulder is, Neon's 1, and the smaller one beside it. */
    static final double SMALLEST = 0.85, BIGGEST = 1.25, SIDE_SMALLEST = 0.6, SIDE_BIGGEST = 0.8;
    /** How much more or less than Neon's it is sunk. */
    static final double SINK_GIVE = 0.04;
    private static final int TRIES = 16;
    /** The share of the columns round a rock's foot worn down to earth. */
    static final double WORN = 0.7;
    /** Counted as new land is made, for the checks. */
    public static final AtomicInteger CHUNKS = new AtomicInteger(), BOULDERS = new AtomicInteger(), COBBLES = new AtomicInteger();

    public BoulderFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        CHUNKS.incrementAndGet();
        boolean boulder = random.nextInt(ONE_IN) == 0, loose = random.nextInt(LOOSE_ONE_IN) == 0;
        int set = boulder && !dug(level, x0 >> 4, z0 >> 4) ? group(level, random, x0, z0, RaisinBushFeature.near(level, x0, z0).kept(), false) : 0;
        if (loose) {
            for (int i = 1 + random.nextInt(3); i > 0; i--) {
                set += cobbles(level, x0 + random.nextInt(16), z0 + random.nextInt(16), false);
            }
        }
        return set > 0;
    }

    /** Whether something is dug in this chunk after the boulders: a spider's burrow, a warthog family's, a wallow. */
    private static boolean dug(WorldGenLevel level, int cx, int cz) {
        var source = level.getLevel().getChunkSource();
        var biomes = source.getGenerator().getBiomeSource();
        var sampler = source.randomState().sampler();
        return SpiderBurrowFeature.site(biomes, sampler, level.getSeed(), cx, cz) || WarthogFamilyFeature.site(biomes, sampler, level.getSeed(), cx, cz)
                || MudSites.dry(biomes, sampler, level.getSeed(), cx, cz);
    }

    /**
     * A boulder in the chunk whose corner is {@code x0, z0}, a smaller one beside it at times, and cobbles round them; how
     * many pieces it set (0: no fit spot). {@code anyLand}: not only in the dry savanna (the command's and the tests' way in).
     */
    public static int group(WorldGenLevel level, RandomSource random, int x0, int z0, RaisinBushFeature.Area kept, boolean anyLand) {
        BoulderShape shape = any(random);
        BlockPos at = find(level, random, x0, z0, shape, kept, null, 0, anyLand);
        if (at == null) {
            return 0;
        }
        int set = lay(level, shape, at) + round(level, random, x0, z0, at, shape.reach(), 2 + random.nextInt(4), anyLand);
        if (random.nextFloat() < PAIR) {
            BoulderShape small = shape(random, random.nextBoolean() ? BoulderShape.Kind.DOME : BoulderShape.Kind.WHALEBACK,
                    Mth.nextDouble(random, SIDE_SMALLEST, SIDE_BIGGEST));
            BlockPos beside = find(level, random, x0, z0, small, kept, at, shape.reach() + small.reach(), anyLand);
            set += beside == null ? 0 : lay(level, small, beside);
        }
        return set;
    }

    /** A boulder as new land makes them: any of the three (the balancing rock the rarest), any way round, any size. */
    public static BoulderShape any(RandomSource random) {
        int roll = random.nextInt(20);
        return shape(random, roll < 8 ? BoulderShape.Kind.DOME : roll < 15 ? BoulderShape.Kind.WHALEBACK : BoulderShape.Kind.BALANCING,
                Mth.nextDouble(random, SMALLEST, BIGGEST));
    }

    private static BoulderShape shape(RandomSource random, BoulderShape.Kind kind, double scale) {
        return new BoulderShape(kind, random.nextInt(4), random.nextBoolean(), scale, kind.sink + Mth.nextDouble(random, -SINK_GIVE, SINK_GIVE));
    }

    /**
     * A spot for a rock wholly in the chunk, the one with the least grass round it of those tried: anywhere, or
     * ({@code by}) up to 2 blocks off another that its middle keeps {@code apart} from.
     */
    private static BlockPos find(WorldGenLevel level, RandomSource random, int x0, int z0, BoulderShape shape, RaisinBushFeature.Area kept,
            BlockPos by, int apart, boolean anyLand) {
        int r = shape.reach(), room = 17 - 2 * r, least = Integer.MAX_VALUE;
        double dry = anyLand ? 1 : Drylands.dryness(level.getLevel(), new BlockPos(x0 + 8, 0, z0 + 8));
        BlockPos best = null;
        for (int i = 0; i < TRIES; i++) {
            int x = x0 + r + random.nextInt(room), z = z0 + r + random.nextInt(room);
            if (by != null) {
                int dx = Math.abs(x - by.getX()), dz = Math.abs(z - by.getZ()), off = Math.max(dx, dz);
                if (off < apart || off > apart + 2) {
                    continue;
                }
            }
            BlockPos at = fits(level, shape, x, z, kept, anyLand);
            if (at != null) {
                int grass = 0;
                for (int dx = -r - 2; dx <= r + 2; dx += 2) {
                    for (int dz = -r - 2; dz <= r + 2; dz += 2) {
                        grass += GrassFields.plant(level.getSeed(), x + dx, z + dz, dry).ordinal(); // (a tall plant counts twice)
                    }
                }
                if (grass < least) {
                    least = grass;
                    best = at;
                }
            }
        }
        return best;
    }

    /**
     * Where a rock's middle lies at the column's corner {@code x, z} (the first free block over the ground there), or null:
     * every column it covers and those round it must be grass or bare earth within a block of the middle's height, those it
     * covers also off the trails and kept; nothing but air and grass where it goes and a block over it.
     */
    public static BlockPos fits(WorldGenLevel level, BoulderShape shape, int x, int z, RaisinBushFeature.Area kept, boolean anyLand) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int ground = DryGroundFeature.grassTop(level, at, x, z) + 1, r = shape.reach(), top = shape.top();
        if (ground == Integer.MIN_VALUE + 1 || !anyLand && !level.getBiome(at.set(x, ground, z)).is(Drylands.DRY_SAVANNA)) {
            return null;
        }
        for (int dx = -r - 1; dx <= r; dx++) {
            for (int dz = -r - 1; dz <= r; dz++) {
                int surface = DryGroundFeature.grassTop(level, at, x + dx, z + dz) + 1 - ground;
                if (surface < -1 || surface > 1) {
                    return null;
                }
                boolean covers = false;
                for (int y = surface; y < top; y++) {
                    if (shape.cells(dx, y, dz) != 0) {
                        covers = true;
                        if (!free(level.getBlockState(at.set(x + dx, ground + y, z + dz))) || !free(level.getBlockState(at.move(0, 1, 0)))) {
                            return null;
                        }
                    }
                }
                if (covers && (!kept.in(x + dx, z + dz) || !anyLand && GrassFields.fromTrail(level.getSeed(), x + dx, z + dz) < 0)) {
                    return null;
                }
            }
        }
        return new BlockPos(x, ground, z);
    }

    private static boolean free(BlockState state) {
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    /** Lays a rock whose middle is the corner of {@code at} (see {@link #fits}): the ground's blocks it fills of stone, the pieces over it. */
    public static int lay(WorldGenLevel level, BoulderShape shape, BlockPos at) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int r = shape.reach(), top = shape.top(), set = 0;
        for (int dx = -r - 1; dx <= r; dx++) {
            for (int dz = -r - 1; dz <= r; dz++) {
                int x = at.getX() + dx, z = at.getZ() + dz, y = DryGroundFeature.grassTop(level, pos, x, z);
                if (atFoot(shape, dx, dz) && DryGround.hash(level.getSeed(), x, z, 56) < WORN && Turf.is(level.getBlockState(pos.set(x, y, z)))) {
                    level.setBlock(pos, GroundBlocks.OCHRE_EARTH.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                    clear(level, pos.move(0, 1, 0));
                }
            }
        }
        for (int dx = -r - 1; dx <= r; dx++) {
            for (int dz = -r - 1; dz <= r; dz++) {
                int x = at.getX() + dx, z = at.getZ() + dz, surface = DryGroundFeature.grassTop(level, pos, x, z) + 1 - at.getY();
                for (int y = surface; y < top; y++) {
                    int cells = shape.cells(dx, y, dz);
                    if (cells == 0) {
                        continue;
                    }
                    level.setBlock(pos.set(x, at.getY() + y, z), BoulderBlock.with(StoneBlocks.SAVANNA_BOULDER.get().defaultBlockState(), cells)
                            .setValue(BoulderBlock.FOOT, y == surface), Block.UPDATE_CLIENTS);
                    set++;
                    clear(level, pos.move(0, 1, 0));
                }
                for (int y = surface - BoulderShape.DEEP; y < surface; y++) {
                    if (shape.stone(dx, y, dz, surface)) {
                        level.setBlock(pos.set(x, at.getY() + y, z), StoneBlocks.SAVANNA_STONE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                        set++;
                    }
                }
            }
        }
        BOULDERS.incrementAndGet();
        return set;
    }

    /** Takes away a plant standing here, and its upper half (in land already grown over). */
    private static void clear(WorldGenLevel level, BlockPos.MutableBlockPos pos) {
        for (int i = 0; i < 2; i++, pos.move(0, 1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !free(state)) {
                return;
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Whether a column is beside the rock's foot, or under the edge of its lowest layer. */
    private static boolean atFoot(BoulderShape shape, int dx, int dz) {
        for (int nx = -1; nx <= 1; nx++) {
            for (int nz = -1; nz <= 1; nz++) {
                if (shape.cells(dx + nx, 0, dz + nz) != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Cobbles round a rock's foot, within 3 blocks of it and in the chunk; how many lie there. */
    private static int round(WorldGenLevel level, RandomSource random, int x0, int z0, BlockPos rock, int reach, int count, boolean anyLand) {
        int set = 0;
        for (int i = 0; i < count * 4 && set < count; i++) {
            double way = random.nextDouble() * 2 * Math.PI, off = reach + random.nextDouble() * 3;
            int x = Mth.floor(rock.getX() + Math.cos(way) * off), z = Mth.floor(rock.getZ() + Math.sin(way) * off);
            if (x >= x0 && x < x0 + 16 && z >= z0 && z < z0 + 16) {
                set += cobbles(level, x, z, anyLand);
            }
        }
        return set;
    }

    /** Loose cobbles on a column's grass or bare earth, if nothing stands there and no trail runs there; 1 if they lie there now. */
    static int cobbles(WorldGenLevel level, int x, int z, boolean anyLand) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int y = DryGroundFeature.grassTop(level, at, x, z);
        if (y == Integer.MIN_VALUE || !level.getBlockState(at.set(x, y + 1, z)).isAir()
                || !anyLand && (!level.getBiome(at).is(Drylands.DRY_SAVANNA) || GrassFields.fromTrail(level.getSeed(), x, z) < 0)) {
            return 0;
        }
        BlockState stones = StoneBlocks.SAVANNA_COBBLES.get().defaultBlockState();
        if (!stones.canSurvive(level, at)) {
            return 0;
        }
        level.setBlock(at, stones, Block.UPDATE_CLIENTS);
        COBBLES.incrementAndGet();
        return 1;
    }
}
