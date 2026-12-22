package com.antcolonies.savanna.worldgen;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.savanna.block.ground.Turf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.SavannaMudBlock;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.bush.RaisinBushYoungBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.ImpalaLilyBlock;
import com.antcolonies.savanna.block.lily.ImpalaLilyStage;
import com.antcolonies.savanna.block.lily.LilyRoom;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;
import com.antcolonies.savanna.block.lily.RiverLilyBlock;
import com.antcolonies.savanna.block.lily.RiverLilyStage;
import com.antcolonies.savanna.block.plant.BlueNileLotusBlock;
import com.antcolonies.savanna.block.plant.HornedMelonBlock;
import com.antcolonies.savanna.block.plant.WoodlandBushBlock;
import com.antcolonies.savanna.block.plant.WoodlandFlowerBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.registry.LilyBlocks;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;
import com.antcolonies.savanna.tree.TreeLands;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * New land's woodland plants ({@code docs/plans/woodland-color.md}, step 3) and savanna lilies ({@code
 * docs/plans/lilies-and-moth.md}, step 3), one feature a chunk, laid after the raisin bushes' clumps, the trees and the
 * mounds (my picks for every number; plants are fun first, inspired by real life):
 * <ul>
 * <li><b>Thickets</b> (woodland only, {@link TreeLands#woodland}): clumps of {@link #THICKET_FEWEST} to
 * {@link #THICKET_MOST} touching bushes, mixed half woodland bush, a fifth natal plum, the rest kei apple and popcorn
 * cassia (Neon's card), in about one chunk in {@link #THICKET_ONE_IN}, more in the ring round termite mounds and at big
 * trees' crown edges (the raisin bush's places, {@link RaisinBushFeature#near}). Every bush on level grass or dirt (its 9
 * columns at one height), {@link #GAP} free blocks from water, mud, sand and every other bush not of its clump, so herds and
 * the player always get past a clump.</li>
 * <li><b>Flower drifts</b> (woodland only): {@link #DRIFT_FEWEST} to {@link #DRIFT_MOST} of one kind close together,
 * never an even sprinkle: an open drift in most chunks (sodom apple, sun daisy or lion's ear), lion's ear in the mound
 * rings, African lily in the shade under big trees' crowns and on the damp ground near water; each by a wall takes its
 * leaning form ({@link LilyRoom}).</li>
 * <li><b>River lily patches</b> (any savanna land, the floodplain and river banks too): {@link #RIVER_FEWEST} to
 * {@link #RIVER_MOST} on the grass right by still or slow water (within the corm's reach, {@link
 * RiverLilyBlock#WATER_REACH}), the one-sided form leaning over it; never on a pan's bare ring (dirt), mud or sand.</li>
 * <li><b>Blue Nile lotuses</b> (step 4, any savanna land): clusters of {@link #LOTUS_FEWEST} to {@link #LOTUS_MOST} on
 * the still water of pans and oxbows, never a river's channel; <b>horned melons</b> (woodland): a vine or two on sunny
 * open grass near water.</li>
 * <li><b>Impala lilies</b> (open savanna): alone or in twos in about one chunk in {@link #IMPALA_ONE_IN}, on level
 * ground at least {@link #IMPALA_DRY} blocks from water, never on a mound place.</li>
 * </ul>
 * Grown plants each at their own stage of their round (weighted by its days, so a drift shows several), a few young ones
 * and sprouts. Nothing in a chunk where new land digs a spider's or a warthog's burrow or lays a dry wallow (laid after the
 * plants). Every plant whole inside its chunk (its root a block in from the chunk's sides).
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class WoodlandPlantFeature extends Feature<NoneFeatureConfiguration> {
    /** One chunk of woodland in this many has an open thicket. */
    static final int THICKET_ONE_IN = 3;
    /** A thicket's bushes. */
    static final int THICKET_FEWEST = 3, THICKET_MOST = 6;
    /** A thicket's bushes stand within this of one of its others (root to root): crowns touching or a block apart. */
    static final double TOUCHING = 4.3;
    /** An open thicket lies within this of its middle. */
    static final int THICKET_REACH = 6;
    /** Free blocks kept between a bush and water, mud, sand or a bush of another clump. */
    static final int GAP = 3;
    /** A mound ring or a crown edge crossing the chunk has a thicket this often. */
    static final float MOUND_THICKET = 0.5F, CROWN_THICKET = 0.4F;
    /** The bushes' mix (Neon's card): woodland bush, natal plum, kei apple, popcorn cassia. */
    private static final WoodlandPlant[] BUSHES = {WoodlandPlant.WOODLAND_BUSH, WoodlandPlant.NATAL_PLUM, WoodlandPlant.KEI_APPLE,
        WoodlandPlant.POPCORN_CASSIA};
    private static final float[] BUSH_SHARES = {0.5F, 0.2F, 0.15F, 0.15F};

    /** A chunk of woodland has an open drift this often. */
    static final float OPEN_DRIFT = 0.8F;
    /** A drift's flowers, close together. */
    static final int DRIFT_FEWEST = 2, DRIFT_MOST = 5;
    static final double DRIFT_NEAR = 2.9;
    static final int DRIFT_REACH = 4;
    /** The open drifts' kinds: sodom apple, sun daisy, lion's ear. */
    private static final WoodlandPlant[] OPEN_FLOWERS = {WoodlandPlant.SODOM_APPLE, WoodlandPlant.SUN_DAISY, WoodlandPlant.LIONS_EAR};
    private static final float[] OPEN_SHARES = {0.3F, 0.4F, 0.3F};
    /** A mound ring crossing the chunk has a drift of lion's ear this often; a big tree's shade one of African lily. */
    static final float MOUND_DRIFT = 0.5F, SHADE_DRIFT = 0.6F;
    /** A chunk with water near has a drift of African lily on the damp ground (from {@link #DAMP_FROM} to {@link #DAMP_TO} blocks out) this often. */
    static final float DAMP_DRIFT = 0.4F;
    static final int DAMP_FROM = 2, DAMP_TO = 8;

    /** A chunk with grass by water has a river lily patch this often (one in). */
    static final int RIVER_ONE_IN = 4;
    static final int RIVER_FEWEST = 4, RIVER_MOST = 12;
    /** A patch's lilies stand within this of one of its others. */
    static final double RIVER_NEAR = 2.3;
    /** One chunk of open savanna in this many has an impala lily (two one time in {@link #IMPALA_TWO}). */
    static final int IMPALA_ONE_IN = 5, IMPALA_TWO = 3;
    /** An impala lily stands at least this far from water. */
    static final int IMPALA_DRY = 8;

    /** A chunk with pan or oxbow water (not a river's) has a cluster of blue Nile lotuses this often (step 4). */
    static final float LOTUS_CLUSTER = 0.5F;
    static final int LOTUS_FEWEST = 2, LOTUS_MOST = 5;
    static final double LOTUS_NEAR = 3.2;
    /** A lotus floats on water at most this deep (its rhizome in the mud under it). */
    static final int LOTUS_DEEPEST = 2;
    /** A woodland chunk with water near has a patch of horned melons (1 or 2 vines) this often, {@link #MELON_FROM} to {@link #MELON_TO} from the water. */
    static final float MELON_PATCH = 0.35F;
    static final int MELON_FROM = 3, MELON_TO = 12;

    /** New land's young plants and sprouts, of all it lays. */
    static final float YOUNG = 0.12F, SPROUT = 0.06F;
    /** Spots tried for a group at most. */
    static final int TRIES = 30;

    /** What new land laid since the server started (written to the log when it stops). */
    static final AtomicInteger CHUNKS = new AtomicInteger(), THICKETS = new AtomicInteger(), BUSHES_LAID = new AtomicInteger(),
            DRIFTS = new AtomicInteger(), FLOWERS = new AtomicInteger(), RIVER_PATCHES = new AtomicInteger(),
            RIVER_LILIES = new AtomicInteger(), IMPALA_LILIES = new AtomicInteger(), LOTUSES = new AtomicInteger(),
            MELONS = new AtomicInteger();

    public WoodlandPlantFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        if (!level.getBiome(new BlockPos(x0 + 8, level.getSeaLevel(), z0 + 8)).is(BiomeTags.IS_SAVANNA)) {
            return false;
        }
        if (BoulderFeature.dug(level, x0 >> 4, z0 >> 4)) {
            return false;                               // (those are laid after the plants)
        }
        CHUNKS.incrementAndGet();
        return lay(level, context.random(), x0, z0, false) > 0;
    }

    /**
     * Everything this feature lays in the chunk whose corner is {@code x0, z0}; how many plants. {@code anyLand}: every
     * column counts as woodland and open savanna (the {@code field} command's and the tests' flat land).
     */
    public static int lay(WorldGenLevel level, RandomSource random, int x0, int z0, boolean anyLand) {
        RaisinBushFeature.Near near = RaisinBushFeature.near(level, x0, z0);
        Wet wet = Wet.read(level, x0, z0);
        BlockPos mid = new BlockPos(x0 + 8, level.getSeaLevel(), z0 + 8);
        boolean woodland = anyLand || TreeLands.woodland(level.getBiome(mid));
        boolean open = anyLand || MudSites.grassLand(level.getBiome(mid));
        RaisinBushFeature.Area kept = near.kept();
        int laid = 0;
        if (woodland) {
            if (random.nextInt(THICKET_ONE_IN) == 0) {
                int mx = x0 + 4 + random.nextInt(8), mz = z0 + 4 + random.nextInt(8);
                laid += thicket(level, random, x0, z0, (x, z) -> sq(x - mx, z - mz) <= THICKET_REACH * THICKET_REACH && kept.in(x, z),
                        THICKET_FEWEST + random.nextInt(THICKET_MOST - THICKET_FEWEST + 1), wet, anyLand);
            }
            for (int[] m : near.mounds()) {
                if (m[2] != 0 && RaisinBushFeature.crosses(x0, z0, m[0], m[1], RaisinBushFeature.MOUND_FROM, RaisinBushFeature.MOUND_TO)
                        && random.nextFloat() < MOUND_THICKET) {
                    laid += thicket(level, random, x0, z0, ring(m[0], m[1], RaisinBushFeature.MOUND_FROM, RaisinBushFeature.MOUND_TO, kept),
                            2 + random.nextInt(3), wet, anyLand);
                }
            }
            for (RaisinBushFeature.Tree t : near.trees()) {
                if (t.crown() > 0 && RaisinBushFeature.crosses(x0, z0, t.foot().getX(), t.foot().getZ(), t.crown() - 1, t.crown() + 2)
                        && random.nextFloat() < CROWN_THICKET) {
                    laid += thicket(level, random, x0, z0, ring(t.foot().getX(), t.foot().getZ(), t.crown() - 1, t.crown() + 2, kept),
                            1 + random.nextInt(3), wet, anyLand);
                }
            }
        }
        if (random.nextInt(RIVER_ONE_IN) == 0 && wet.anyWater()) {
            laid += riverPatch(level, random, x0, z0, wet, kept);
        }
        if (open && random.nextInt(IMPALA_ONE_IN) == 0) {
            laid += impalaLilies(level, random, x0, z0, kept, wet, anyLand);
        }
        if (wet.anyWater() && random.nextFloat() < LOTUS_CLUSTER) {
            laid += lotuses(level, random, x0, z0, wet, anyLand);
        }
        if (woodland && wet.anyWater() && random.nextFloat() < MELON_PATCH) {
            laid += melons(level, random, x0, z0, wet, kept, anyLand);
        }
        if (woodland) {
            if (random.nextFloat() < OPEN_DRIFT) {
                int mx = x0 + 3 + random.nextInt(10), mz = z0 + 3 + random.nextInt(10);
                WoodlandPlant kind = OPEN_FLOWERS[pick(random, OPEN_SHARES)];
                laid += drift(level, random, x0, z0, kind, (x, z) -> sq(x - mx, z - mz) <= DRIFT_REACH * DRIFT_REACH && kept.in(x, z),
                        wet, anyLand);
            }
            for (int[] m : near.mounds()) {
                if (m[2] != 0 && RaisinBushFeature.crosses(x0, z0, m[0], m[1], RaisinBushFeature.MOUND_FROM, RaisinBushFeature.MOUND_TO)
                        && random.nextFloat() < MOUND_DRIFT) {
                    laid += drift(level, random, x0, z0, WoodlandPlant.LIONS_EAR,
                            ring(m[0], m[1], RaisinBushFeature.MOUND_FROM, RaisinBushFeature.MOUND_TO, kept), wet, anyLand);
                }
            }
            for (RaisinBushFeature.Tree t : near.trees()) {
                if (t.crown() > RaisinBushFeature.TREE_FOOT_CLEAR + 1
                        && RaisinBushFeature.crosses(x0, z0, t.foot().getX(), t.foot().getZ(), 0, t.crown() - 1)
                        && random.nextFloat() < SHADE_DRIFT) {
                    laid += drift(level, random, x0, z0, WoodlandPlant.AFRICAN_LILY,
                            ring(t.foot().getX(), t.foot().getZ(), 0, t.crown() - 1, kept), wet, anyLand);
                }
            }
            if (wet.anyWater() && random.nextFloat() < DAMP_DRIFT) {
                laid += drift(level, random, x0, z0, WoodlandPlant.AFRICAN_LILY,
                        (x, z) -> !wet.water(x, z, DAMP_FROM) && wet.water(x, z, DAMP_TO) && kept.in(x, z), wet, anyLand);
            }
        }
        return laid;
    }

    private static RaisinBushFeature.Area ring(int cx, int cz, double from, double to, RaisinBushFeature.Area kept) {
        return (x, z) -> {
            int d = sq(x - cx, z - cz);
            return d >= from * from && d <= to * to && kept.in(x, z);
        };
    }

    private static int sq(int dx, int dz) {
        return dx * dx + dz * dz;
    }

    private static int pick(RandomSource random, float[] shares) {
        float r = random.nextFloat();
        for (int i = 0; i < shares.length - 1; i++) {
            r -= shares[i];
            if (r < 0) {
                return i;
            }
        }
        return shares.length - 1;
    }

    // ---- a group ----

    /** Puts a plant at a column if one fits there (given the group's plants so far); where, or null. */
    @FunctionalInterface
    interface Putter {
        @Nullable BlockPos put(int x, int z, List<BlockPos> mine);
    }

    /** Puts up to {@code count} plants in the chunk's area, the first anywhere in it, each after within {@code near} of one before. */
    static List<BlockPos> group(RandomSource random, int x0, int z0, RaisinBushFeature.Area area, int count, double near, Putter putter) {
        List<int[]> spots = new ArrayList<>();
        for (int x = x0 + 1; x <= x0 + 14; x++) {
            for (int z = z0 + 1; z <= z0 + 14; z++) {
                if (area.in(x, z)) {
                    spots.add(new int[] {x, z});
                }
            }
        }
        Collections.shuffle(spots, new java.util.Random(random.nextLong()));
        List<BlockPos> mine = new ArrayList<>();
        int tries = 0;
        for (int[] s : spots) {
            if (mine.size() >= count || tries >= TRIES) {
                break;
            }
            if (!mine.isEmpty() && !within(mine, s[0], s[1], near)) {
                continue;
            }
            tries++;
            BlockPos at = putter.put(s[0], s[1], mine);
            if (at != null) {
                mine.add(at);
            }
        }
        return mine;
    }

    private static boolean within(List<BlockPos> plants, int x, int z, double d) {
        for (BlockPos b : plants) {
            if (sq(x - b.getX(), z - b.getZ()) <= d * d) {
                return true;
            }
        }
        return false;
    }

    /** The block over the ground at the column (the surface), and the ground block itself. */
    static BlockPos feet(WorldGenLevel level, int x, int z) {
        return new BlockPos(x, GroundTop.y(level, x, z), z);
    }

    static boolean plainSoil(BlockState ground) {
        return Turf.is(ground) || ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.DIRT);
    }

    /** Whether the 9 columns round (x, z) stand at feet's height on ground it grows in. */
    static boolean flat(WorldGenLevel level, BlockPos feet, Predicate<BlockState> soil) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int h = GroundTop.y(level, feet.getX() + dx, feet.getZ() + dz);
                BlockState g = level.getBlockState(new BlockPos(feet.getX() + dx, h - 1, feet.getZ() + dz));
                if (h != feet.getY() || !soil.test(g)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** A grown stage of the plant's round, each as likely as the share of the round it lasts. */
    static String roundStage(WoodlandPlant plant, RandomSource random) {
        float total = 0;
        for (String s : plant.round()) {
            total += plant.daysOf(s);
        }
        float r = random.nextFloat() * total;
        for (String s : plant.round()) {
            r -= plant.daysOf(s);
            if (r < 0) {
                return s;
            }
        }
        return plant.first();
    }

    /**
     * Puts the plant of {@code grown} at feet in this form and turn: a sprout or young one now and then, else grown in
     * {@code grownState}; only where the grown one would fit (a young one grows into it). Whether it did.
     */
    static boolean put(WorldGenLevel level, RandomSource random, BlockPos feet, GrownLilyBlock grown, BlockState grownState) {
        if (!RaisinBushBlock.free(level.getBlockState(feet)) || grown.unfit(level, feet, grownState) != null) {
            return false;                               // (only on open ground: not over a young plant already there)
        }
        float kind = random.nextFloat();
        if (kind < SPROUT + YOUNG) {
            LilyYoungBlock small = (LilyYoungBlock) (kind < SPROUT ? grown.smallBlock() : grown.youngBlock());
            level.setBlock(feet, small.defaultBlockState().setValue(small.shapeProperty(), grownState.getValue(grown.shapeProperty()))
                    .setValue(LilyYoungBlock.FACING, grownState.getValue(GrownLilyBlock.FACING)), Block.UPDATE_CLIENTS);
        } else {
            grown.plant(level, feet, grownState, Block.UPDATE_CLIENTS);
        }
        clearHalves(level, feet);
        return true;
    }

    /**
     * Takes away what is left of the tall grass a plant just put at feet stands in: in new land no block tells its neighbours of a
     * change, so a half whose other half the plant took would hang there.
     */
    static void clearHalves(WorldGenLevel level, BlockPos feet) {
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 2, 1))) {
            BlockState s = level.getBlockState(p);
            if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                boolean upper = s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
                if (!level.getBlockState(upper ? p.below() : p.above()).is(s.getBlock())) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    // ---- the thickets ----

    private static int thicket(WorldGenLevel level, RandomSource random, int x0, int z0, RaisinBushFeature.Area area, int count, Wet wet,
            boolean anyLand) {
        List<BlockPos> laid = group(random, x0, z0, area, count, TOUCHING, (x, z, mine) -> bush(level, random, x, z, mine, wet, anyLand));
        if (!laid.isEmpty()) {
            THICKETS.incrementAndGet();
            BUSHES_LAID.addAndGet(laid.size());
        }
        return laid.size();
    }

    /** A bush of the mix at the column, if one may stand there: level plain soil, {@link #GAP} blocks clear of the wet and of other clumps' bushes. */
    private static @Nullable BlockPos bush(WorldGenLevel level, RandomSource random, int x, int z, List<BlockPos> mine, Wet wet, boolean anyLand) {
        if (wet.wet(x, z, 1 + GAP)) {
            return null;
        }
        BlockPos feet = feet(level, x, z);
        if (!flat(level, feet, WoodlandPlantFeature::plainSoil) || !anyLand && !TreeLands.woodland(level.getBiome(feet))
                || otherBushNear(level, feet, (bx, bz) -> mine.stream().anyMatch(b -> b.getX() == bx && b.getZ() == bz))) {
            return null;
        }
        WoodlandPlant plant = BUSHES[pick(random, BUSH_SHARES)];
        WoodlandBushBlock grown = (WoodlandBushBlock) WoodlandPlantBlocks.of(plant).grown().get();
        BlockState state = grown.at(grown.defaultBlockState().setValue(WoodlandBushBlock.SHAPE3, random.nextInt(3))
                .setValue(GrownLilyBlock.FACING, Direction.from2DDataValue(random.nextInt(4))), roundStage(plant, random));
        return put(level, random, feet, grown, state) ? feet : null;
    }

    /**
     * Whether a bush not of this clump (a root in {@code mine}) stands within {@link #GAP} free blocks of a bush at feet: the root of
     * a raisin bush or a woodland bush, grown, young or a sprout (a young one's guards are not there yet, but it grows into
     * the same 3 by 3), {@code 2 + GAP} columns or less from feet.
     */
    static boolean otherBushNear(WorldGenLevel level, BlockPos feet, RaisinBushFeature.Area mine) {
        int r = 2 + GAP;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    BlockPos p = feet.offset(dx, dy, dz);
                    Block b = level.getBlockState(p).getBlock();
                    boolean bush = b instanceof RaisinBushBlock || b instanceof RaisinBushYoungBlock || b instanceof WoodlandBushBlock
                            || b instanceof LilyYoungBlock young && young.grown() instanceof WoodlandBushBlock;
                    if (bush && !mine.in(p.getX(), p.getZ())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // ---- the flower drifts ----

    private static int drift(WorldGenLevel level, RandomSource random, int x0, int z0, WoodlandPlant kind, RaisinBushFeature.Area area,
            Wet wet, boolean anyLand) {
        List<BlockPos> laid = group(random, x0, z0, area, DRIFT_FEWEST + random.nextInt(DRIFT_MOST - DRIFT_FEWEST + 1), DRIFT_NEAR,
                (x, z, mine) -> flower(level, random, kind, x, z, wet, anyLand));
        if (!laid.isEmpty()) {
            DRIFTS.incrementAndGet();
            FLOWERS.addAndGet(laid.size());
        }
        return laid.size();
    }

    private static @Nullable BlockPos flower(WorldGenLevel level, RandomSource random, WoodlandPlant kind, int x, int z, Wet wet, boolean anyLand) {
        if (wet.wet(x, z, 1)) {
            return null;
        }
        BlockPos feet = feet(level, x, z);
        if (!plainSoil(level.getBlockState(feet.below())) || !anyLand && !TreeLands.woodland(level.getBiome(feet))) {
            return null;
        }
        WoodlandFlowerBlock grown = (WoodlandFlowerBlock) WoodlandPlantBlocks.of(kind).grown().get();
        BlockState state = grown.at(LilyRoom.apply(grown.defaultBlockState(), LilyRoom.chooseNew(level, feet, grown, random)),
                roundStage(kind, random));
        return put(level, random, feet, grown, state) ? feet : null;
    }

    // ---- the lilies ----

    /** A river lily patch in the chunk whose corner is {@code x0, z0}, without the dice for whether it has one (the tests' way in); how many lilies. */
    public static int riverPatch(WorldGenLevel level, RandomSource random, int x0, int z0) {
        return riverPatch(level, random, x0, z0, Wet.read(level, x0, z0), RaisinBushFeature.near(level, x0, z0).kept());
    }

    /** A river lily patch on the grass by the water; how many lilies. */
    private static int riverPatch(WorldGenLevel level, RandomSource random, int x0, int z0, Wet wet, RaisinBushFeature.Area kept) {
        RiverLilyBlock grown = LilyBlocks.RIVER_LILY.get();
        List<BlockPos> laid = group(random, x0, z0, (x, z) -> wet.water(x, z, RiverLilyBlock.WATER_REACH) && !wet.water(x, z, 0) && kept.in(x, z),
                RIVER_FEWEST + random.nextInt(RIVER_MOST - RIVER_FEWEST + 1), RIVER_NEAR, (x, z, mine) -> {
                    BlockPos feet = feet(level, x, z);
                    if (!Turf.is(level.getBlockState(feet.below())) || RiverLilyBlock.waterNear(level, feet) == null) {
                        return null;
                    }
                    RiverLilyStage stage = riverStage(random);
                    BlockState state = LilyRoom.apply(grown.defaultBlockState(), LilyRoom.chooseNew(level, feet, grown, random))
                            .setValue(RiverLilyBlock.STAGE, stage).setValue(RiverLilyBlock.NECTAR, stage.open() ? RiverLilyBlock.FULL : 0);
                    return put(level, random, feet, grown, state) ? feet : null;
                });
        if (!laid.isEmpty()) {
            RIVER_PATCHES.incrementAndGet();
            RIVER_LILIES.addAndGet(laid.size());
        }
        return laid.size();
    }

    private static RiverLilyStage riverStage(RandomSource random) {
        float total = 0;
        for (RiverLilyStage s : RiverLilyStage.values()) {
            total += s.days;
        }
        float r = random.nextFloat() * total;
        for (RiverLilyStage s : RiverLilyStage.values()) {
            r -= s.days;
            if (r < 0) {
                return s;
            }
        }
        return RiverLilyStage.LEAFY;
    }

    /** One impala lily, or two near each other, on level dry ground; how many. */
    private static int impalaLilies(WorldGenLevel level, RandomSource random, int x0, int z0, RaisinBushFeature.Area kept, Wet wet,
            boolean anyLand) {
        List<BlockPos> laid = group(random, x0, z0, (x, z) -> kept.in(x, z) && !wet.water(x, z, IMPALA_DRY),
                random.nextInt(IMPALA_TWO) == 0 ? 2 : 1, 4.5, (x, z, mine) -> (anyLand || MudSites.grassLand(level.getBiome(feet(level, x, z))))
                        && impalaLily(level, random, x, z, g -> plainSoil(g) || g.is(BlockTags.SAND)) ? feet(level, x, z) : null);
        IMPALA_LILIES.addAndGet(laid.size());
        return laid.size();
    }

    /** An impala lily at any stage of its round on this column, if it is level ground of this soil with room (the rocky steppe's too, {@link SteppeFloraFeature}). */
    static boolean impalaLily(WorldGenLevel level, RandomSource random, int x, int z, Predicate<BlockState> soil) {
        ImpalaLilyBlock grown = LilyBlocks.IMPALA_LILY.get();
        BlockPos feet = feet(level, x, z);
        if (!flat(level, feet, soil)) {
            return false;
        }
        ImpalaLilyStage[] stages = ImpalaLilyStage.values();
        float total = 0;
        for (ImpalaLilyStage s : stages) {
            total += s.days;
        }
        float r = random.nextFloat() * total;
        ImpalaLilyStage stage = stages[0];
        for (ImpalaLilyStage s : stages) {
            r -= s.days;
            if (r < 0) {
                stage = s;
                break;
            }
        }
        BlockState state = LilyRoom.apply(grown.defaultBlockState(), LilyRoom.chooseNew(level, feet, grown, random)).setValue(ImpalaLilyBlock.STAGE, stage);
        return put(level, random, feet, grown, state);
    }

    // ---- the lotus and the melon (step 4) ----

    /**
     * A cluster of blue Nile lotuses on the still water of a pan or oxbow in the chunk (never a river's channel: a column
     * of the river's own biome), on water {@link #LOTUS_DEEPEST} deep at most, every pad on water; how many. A flower in
     * bud or open looks at the clock at once and opens or shuts by it.
     */
    /** A lotus cluster in the chunk whose corner is {@code x0, z0}, without the dice for whether it has one (the tests' way in). */
    public static int lotusCluster(WorldGenLevel level, RandomSource random, int x0, int z0) {
        return lotuses(level, random, x0, z0, Wet.read(level, x0, z0), true);
    }

    static int lotuses(WorldGenLevel level, RandomSource random, int x0, int z0, Wet wet, boolean anyLand) {
        BlueNileLotusBlock lotus = WoodlandPlantBlocks.LOTUS.get();
        List<BlockPos> laid = group(random, x0, z0, (x, z) -> wet.water(x, z, 0),
                LOTUS_FEWEST + random.nextInt(LOTUS_MOST - LOTUS_FEWEST + 1), LOTUS_NEAR, (x, z, mine) -> {
                    BlockPos feet = feet(level, x, z);
                    int deep = 0;
                    while (deep <= LOTUS_DEEPEST && level.getFluidState(feet.below(deep + 1)).is(FluidTags.WATER)) {
                        deep++;
                    }
                    if (deep == 0 || deep > LOTUS_DEEPEST || !anyLand && level.getBiome(feet).is(RIVER)) {
                        return null;
                    }
                    BlockState state = lotus.defaultBlockState().setValue(BlueNileLotusBlock.SHAPE3, random.nextInt(3))
                            .setValue(GrownLilyBlock.FACING, Direction.from2DDataValue(random.nextInt(4)));
                    float flower = BlueNileLotusBlock.FLOWER_DAYS / (BlueNileLotusBlock.FLOWER_DAYS + BlueNileLotusBlock.PAD_DAYS);
                    state = lotus.at(state, random.nextFloat() < flower ? "bud" : "pad");
                    if (!RaisinBushBlock.free(level.getBlockState(feet)) || lotus.unfit(level, feet, state) != null) {
                        return null;
                    }
                    lotus.plant(level, feet, state, Block.UPDATE_CLIENTS);
                    if (BlueNileLotusBlock.flowering(state)) {
                        level.scheduleTick(feet, lotus, 1 + random.nextInt(20));
                    }
                    return feet;
                });
        LOTUSES.addAndGet(laid.size());
        return laid.size();
    }

    /** The savanna's river biome (a lotus keeps off its channel). */
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> RIVER = net.minecraft.resources.ResourceKey
            .create(net.minecraft.core.registries.Registries.BIOME,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "savanna_river"));

    /**
     * One or two horned melon vines on sunny open grass near water (no leaves over them, {@link #MELON_FROM} to
     * {@link #MELON_TO} from it), where the grown vine fits; how many. Each at a stage of its round weighted by its days.
     */
    static int melons(WorldGenLevel level, RandomSource random, int x0, int z0, Wet wet, RaisinBushFeature.Area kept, boolean anyLand) {
        HornedMelonBlock melon = WoodlandPlantBlocks.MELON.get();
        List<BlockPos> laid = group(random, x0, z0, (x, z) -> !wet.wet(x, z, MELON_FROM - 1) && wet.water(x, z, MELON_TO) && kept.in(x, z),
                1 + random.nextInt(2), 4.5, (x, z, mine) -> {
                    BlockPos feet = feet(level, x, z);
                    if (!Turf.is(level.getBlockState(feet.below()))
                            || level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) != feet.getY()
                            || !anyLand && !TreeLands.woodland(level.getBiome(feet)) || !RaisinBushBlock.free(level.getBlockState(feet))) {
                        return null;
                    }
                    BlockState state = melon.at(melon.defaultBlockState().setValue(HornedMelonBlock.SHAPE3, random.nextInt(3))
                            .setValue(GrownLilyBlock.FACING, Direction.from2DDataValue(random.nextInt(4))), melonStage(random));
                    if (melon.unfit(level, feet, state) != null) {
                        return null;
                    }
                    melon.plant(level, feet, state, Block.UPDATE_CLIENTS);
                    return feet;
                });
        MELONS.addAndGet(laid.size());
        return laid.size();
    }

    private static String melonStage(RandomSource random) {
        float total = 0;
        for (String s : HornedMelonBlock.STAGE.names()) {
            total += HornedMelonBlock.DAYS.get(s);
        }
        float r = random.nextFloat() * total;
        for (String s : HornedMelonBlock.STAGE.names()) {
            r -= HornedMelonBlock.DAYS.get(s);
            if (r < 0) {
                return s;
            }
        }
        return "vine";
    }

    // ---- the water and wet ground round the chunk ----

    /**
     * The chunk's columns and {@link #MARGIN} round it read once: which have water at the surface, and which are wet
     * ground (water, mud, the savanna's mud or sand).
     */
    record Wet(int x0, int z0, boolean[] water, boolean[] wet, boolean anyWater) {
        static final int MARGIN = 8, SIDE = 16 + 2 * MARGIN;

        static Wet read(WorldGenLevel level, int x0, int z0) {
            boolean[] water = new boolean[SIDE * SIDE], wet = new boolean[SIDE * SIDE];
            boolean any = false;
            for (int i = 0; i < SIDE; i++) {
                for (int k = 0; k < SIDE; k++) {
                    int x = x0 - MARGIN + i, z = z0 - MARGIN + k;
                    int h = GroundTop.y(level, x, z);   // (under a crown too: its plants keep the same distance from the wet)
                    BlockPos top = new BlockPos(x, h - 1, z);
                    boolean w = level.getFluidState(top).is(FluidTags.WATER);
                    BlockState g = level.getBlockState(top);
                    water[i * SIDE + k] = w;
                    wet[i * SIDE + k] = w || g.is(Blocks.MUD) || g.getBlock() instanceof SavannaMudBlock || g.is(BlockTags.SAND);
                    any |= w && Math.abs(x - (x0 + 8)) <= 8 + RiverLilyBlock.WATER_REACH && Math.abs(z - (z0 + 8)) <= 8 + RiverLilyBlock.WATER_REACH;
                }
            }
            return new Wet(x0, z0, water, wet, any);
        }

        /** Whether water stands within r columns (a square) of (x, z). */
        boolean water(int x, int z, int r) {
            return any(water, x, z, r);
        }

        /** Whether water, mud or sand lies within r columns (a square) of (x, z). */
        boolean wet(int x, int z, int r) {
            return any(wet, x, z, r);
        }

        private boolean any(boolean[] grid, int x, int z, int r) {
            int i0 = x - r - x0 + MARGIN, k0 = z - r - z0 + MARGIN;
            for (int i = Math.max(0, i0); i <= Math.min(SIDE - 1, i0 + 2 * r); i++) {
                for (int k = Math.max(0, k0); k <= Math.min(SIDE - 1, k0 + 2 * r); k++) {
                    if (grid[i * SIDE + k]) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    /** The count of what new land laid this sitting, in the log once the server stops (the balance check reads it). */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        if (CHUNKS.get() == 0) {
            return;
        }
        SavannaMod.LOGGER.info("[woodland plants] new land this sitting: {} savanna chunks; {} thickets ({} bushes), {} flower drifts "
                + "({} flowers), {} river lily patches ({} lilies), {} impala lilies, {} blue Nile lotuses, {} horned melons", CHUNKS.get(),
                THICKETS.get(), BUSHES_LAID.get(), DRIFTS.get(), FLOWERS.get(), RIVER_PATCHES.get(), RIVER_LILIES.get(), IMPALA_LILIES.get(),
                LOTUSES.get(), MELONS.get());
        for (AtomicInteger n : new AtomicInteger[] {CHUNKS, THICKETS, BUSHES_LAID, DRIFTS, FLOWERS, RIVER_PATCHES, RIVER_LILIES, IMPALA_LILIES,
            LOTUSES, MELONS}) {
            n.set(0);
        }
    }
}
