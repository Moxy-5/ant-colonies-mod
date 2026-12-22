package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.block.ground.Turf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.SavannaMudBlock;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.bush.RaisinBushYoungBlock;
import com.antcolonies.savanna.block.bush.RaisinStage;
import com.antcolonies.savanna.block.bush.RaisinBushShape;
import com.antcolonies.savanna.registry.RaisinBushBlocks;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.mojang.serialization.Codec;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * New land's raisin bushes (the raisin bush plan's step 3, {@code docs/plans/raisin-bush.md}, "Where it grows"): loose
 * clumps of {@link #FEWEST} to {@link #MOST} bushes, about one clump to every square 32 blocks on a side of open
 * savanna (one chunk in {@link #OPEN_ONE_IN}), more round termite mounds (a ring {@link #MOUND_FROM} to {@link #MOUND_TO}
 * blocks from a mound's middle, at its foot, never on it) and at the edges of big trees' crowns; never on the
 * floodplain or the river, on mud, sand or in water, nor in a chunk where new land digs a spider's or a warthog's burrow
 * or lays a dry wallow (their own steps come after this one). Grown bushes mostly, each at its own stage of its round
 * (weighted by the days each lasts, so a clump shows several), a few young bushes and sprouts. Every bush stands whole
 * inside its chunk (its root a block in from the chunk's sides), on level ground (its 9 columns at one height), with
 * all its 18 blocks free ({@link RaisinBushBlock#unfit}). Plants: they grow in a quiet savanna too (the user's call for
 * the acacias, 2026-12-02). Numbers my picks.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class RaisinBushFeature extends Feature<NoneFeatureConfiguration> {
    /** One chunk of open savanna in this many has a clump: about one clump to a square 32 blocks on a side. */
    public static final int OPEN_ONE_IN = 4;
    /** A clump's bushes. */
    static final int FEWEST = 2, MOST = 5;
    /** A clump's bushes stand within this of one of the clump's others (root to root, blocks): crowns touching to 2 apart. */
    static final double CLUMP_NEAR = 5.0;
    /** An open clump lies within this of its middle (blocks). */
    static final int CLUMP_REACH = 6;
    /** The ring round a termite mound (blocks from its middle): past a full mound's foot (about 12) and washed soil (13). */
    static final int MOUND_FROM = 14, MOUND_TO = 20;
    /** A chunk the mound ring crosses has a group of 1 to 3 bushes in it this often. */
    static final float MOUND_CHANCE = 0.5F;
    /** A chunk a big tree's crown edge crosses has a group of 1 or 2 bushes there this often. */
    static final float TREE_CHANCE = 0.5F;
    /** No bush root this near a tree's foot (blocks): its trunk and root steps keep their room as it grows. */
    public static final int TREE_FOOT_CLEAR = 5;
    /** Of new land's bushes, young and sprouts. */
    static final float YOUNG = 0.15F, SPROUT = 0.07F;
    /** Spots tried for a group at most (spots kept off by the group's own rules are not tries). */
    static final int TRIES = 24;

    /** What new land has laid since the server started, written to the log when it stops (the balance check's count). */
    static final AtomicInteger CHUNKS = new AtomicInteger(), CLUMPS = new AtomicInteger(), MOUND_GROUPS = new AtomicInteger(),
            TREE_GROUPS = new AtomicInteger(), GROWN = new AtomicInteger(), YOUNG_ONES = new AtomicInteger(),
            SPROUTS = new AtomicInteger(), BY_MOUNDS = new AtomicInteger(), BY_TREES = new AtomicInteger();

    public RaisinBushFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        if (!MudSites.grassLand(level.getBiome(new BlockPos(x0 + 8, level.getSeaLevel(), z0 + 8)))) {
            return false;
        }
        var source = level.getLevel().getChunkSource();
        var biomes = source.getGenerator().getBiomeSource();
        var sampler = source.randomState().sampler();
        long seed = level.getSeed();
        int cx = x0 >> 4, cz = z0 >> 4;
        if (SpiderBurrowFeature.site(biomes, sampler, seed, cx, cz) || WarthogFamilyFeature.site(biomes, sampler, seed, cx, cz)
                || MudSites.dry(biomes, sampler, seed, cx, cz)) {
            return false;                               // their burrows and wallows are laid after the plants
        }
        CHUNKS.incrementAndGet();
        return lay(level, context.random(), x0, z0, false) > 0;
    }

    /** A rule a group's bushes keep to: the columns they may stand in. */
    @FunctionalInterface
    public interface Area {
        boolean in(int x, int z);
    }

    /** A tree of new land near the chunk: its foot, and for a big standing tree its crown's reach (else 0). */
    public record Tree(BlockPos foot, double crown, String kind) {
    }

    /**
     * The bushes of the chunk whose corner is {@code x0, z0}: an open clump (one chunk in {@link #OPEN_ONE_IN}), a group
     * in each mound ring and each big tree's crown edge crossing it (each by its chance). {@code anyLand}: every column
     * counts as open savanna (the {@code field} command's flat test land). How many bushes it put; also the tests' and
     * the command's way in.
     */
    public static int lay(WorldGenLevel level, RandomSource random, int x0, int z0, boolean anyLand) {
        Near near = near(level, x0, z0);
        List<int[]> mounds = near.mounds();
        List<Tree> trees = near.trees();
        Area kept = near.kept();
        List<BlockPos> all = new ArrayList<>();
        int laid = 0;
        if (random.nextInt(OPEN_ONE_IN) == 0) {
            laid += openClump(level, random, x0, z0, near, anyLand);
        }
        for (int[] m : mounds) {
            if (m[2] == 0 || !crosses(x0, z0, m[0], m[1], MOUND_FROM, MOUND_TO) || random.nextFloat() >= MOUND_CHANCE) {
                continue;
            }
            int n = group(level, random, x0, z0, (x, z) -> {
                int d = sq(x - m[0], z - m[1]);
                return d >= MOUND_FROM * MOUND_FROM && d <= MOUND_TO * MOUND_TO && kept.in(x, z);
            }, 1 + random.nextInt(3), anyLand, all);
            if (n > 0) {
                MOUND_GROUPS.incrementAndGet();
                BY_MOUNDS.addAndGet(n);
                laid += n;
            }
        }
        for (Tree t : trees) {
            if (t.crown() <= 0) {
                continue;
            }
            double from = t.crown() - 1, to = t.crown() + 2;
            if (!crosses(x0, z0, t.foot().getX(), t.foot().getZ(), from, to) || random.nextFloat() >= TREE_CHANCE) {
                continue;
            }
            int n = group(level, random, x0, z0, (x, z) -> {
                int d = sq(x - t.foot().getX(), z - t.foot().getZ());
                return d >= from * from && d <= to * to && kept.in(x, z);
            }, 1 + random.nextInt(2), anyLand, all);
            if (n > 0) {
                TREE_GROUPS.incrementAndGet();
                BY_TREES.addAndGet(n);
                laid += n;
            }
        }
        return laid;
    }

    /**
     * What keeps bushes off round the chunk: the mound places near (x, z, 1 if it holds a mound), new land's trees near,
     * and the columns kept (not within {@link #MOUND_FROM} of a mound place, made yet or not, nor {@link #TREE_FOOT_CLEAR}
     * of a tree's foot).
     */
    public record Near(List<int[]> mounds, List<Tree> trees, Area kept) {
    }

    public static Near near(WorldGenLevel level, int x0, int z0) {
        List<int[]> mounds = new ArrayList<>();
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(MoundPlaces.STRUCTURE);
        if (structure instanceof TermiteMoundStructure moundStructure) {
            MoundPlaces.Numbers numbers = moundStructure.numbers().places();
            MoundPlaces.Land land = MoundPlaces.Land.of(level.getLevel(), moundStructure.biomes());
            for (MoundPlaces.Place place : MoundPlaces.near(level.getSeed(), x0 + 8, z0 + 8, MOUND_TO + 12, numbers)) {
                boolean holds = MoundPlaces.holds(land, place, numbers) != null;
                mounds.add(new int[] {place.middle().getX(), place.middle().getZ(), holds ? 1 : 0});
            }
        }
        List<Tree> trees = trees(level, x0, z0);
        Area kept = (x, z) -> {
            for (int[] m : mounds) {
                if (sq(x - m[0], z - m[1]) < MOUND_FROM * MOUND_FROM) {
                    return false;
                }
            }
            for (Tree t : trees) {
                if (sq(x - t.foot().getX(), z - t.foot().getZ()) < TREE_FOOT_CLEAR * TREE_FOOT_CLEAR) {
                    return false;
                }
            }
            return true;
        };
        return new Near(mounds, trees, kept);
    }

    /**
     * An open clump in the chunk whose corner is {@code x0, z0}: {@link #FEWEST} to {@link #MOST} bushes within
     * {@link #CLUMP_REACH} of a middle a few blocks in from its sides; how many it put (the tests' way in, without the dice
     * for whether the chunk has one).
     */
    public static int clump(WorldGenLevel level, RandomSource random, int x0, int z0, boolean anyLand) {
        return openClump(level, random, x0, z0, near(level, x0, z0), anyLand);
    }

    private static int openClump(WorldGenLevel level, RandomSource random, int x0, int z0, Near near, boolean anyLand) {
        int mx = x0 + 4 + random.nextInt(8), mz = z0 + 4 + random.nextInt(8);
        int n = group(level, random, x0, z0, (x, z) -> sq(x - mx, z - mz) <= CLUMP_REACH * CLUMP_REACH && near.kept().in(x, z),
                FEWEST + random.nextInt(MOST - FEWEST + 1), anyLand, new ArrayList<>());
        if (n > 0) {
            CLUMPS.incrementAndGet();
        }
        return n;
    }

    private static int sq(int dx, int dz) {
        return dx * dx + dz * dz;
    }

    /** Whether a ring from {@code from} to {@code to} blocks round (cx, cz) crosses the chunk's roots (a block in from its sides). */
    static boolean crosses(int x0, int z0, int cx, int cz, double from, double to) {
        double near = 0, far = 0;
        for (int k = 0; k < 2; k++) {
            int lo = (k == 0 ? x0 : z0) + 1, hi = lo + 13, c = k == 0 ? cx : cz;
            double gap = c < lo ? lo - c : c > hi ? c - hi : 0;
            double out = Math.max(Math.abs(c - lo), Math.abs(c - hi));
            near += gap * gap;
            far += out * out;
        }
        return near <= to * to && far >= from * from;
    }

    /**
     * Puts up to {@code count} bushes in the chunk in the area, the first anywhere in it, each after within
     * {@link #CLUMP_NEAR} of one before it; how many it put ({@code all} gets them).
     */
    static int group(WorldGenLevel level, RandomSource random, int x0, int z0, Area area, int count, boolean anyLand,
            List<BlockPos> all) {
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
            if (!mine.isEmpty() && !near(mine, s[0], s[1])) {
                continue;
            }
            tries++;
            BlockPos feet = spot(level, s[0], s[1], anyLand);
            if (feet == null) {
                continue;
            }
            put(level, random, feet);
            mine.add(feet);
            all.add(feet);
        }
        return mine.size();
    }

    private static boolean near(List<BlockPos> bushes, int x, int z) {
        for (BlockPos b : bushes) {
            if (sq(x - b.getX(), z - b.getZ()) <= CLUMP_NEAR * CLUMP_NEAR) {
                return true;
            }
        }
        return false;
    }

    /**
     * The root block of a bush at the column, if one may stand there: grass, coarse dirt or dirt under its 9 columns, all
     * at one height (no slope under its sprays); no water, mud or sand in the 25 columns round it; dry savanna (not the
     * floodplain, not the river); its 18 blocks free. Else null.
     */
    static BlockPos spot(WorldGenLevel level, int x, int z, boolean anyLand) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos feet = new BlockPos(x, y, z);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
                BlockPos ground = new BlockPos(x + dx, h - 1, z + dz);
                BlockState g = level.getBlockState(ground);
                if (!level.getFluidState(ground).isEmpty() || !level.getFluidState(ground.above()).isEmpty()
                        || g.is(Blocks.MUD) || g.getBlock() instanceof SavannaMudBlock || g.is(BlockTags.SAND)) {
                    return null;
                }
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1
                        && (h != y || !(Turf.is(g) || g.is(Blocks.COARSE_DIRT) || g.is(Blocks.DIRT)))) {
                    return null;
                }
            }
        }
        if (!anyLand && !MudSites.grassLand(level.getBiome(feet))) {
            return null;
        }
        return RaisinBushBlock.unfit(level, feet) == null ? feet : null;
    }

    /** A bush at feet: grown (at a stage of its round weighted by its days), young or a sprout; any shape and turn. */
    static void put(WorldGenLevel level, RandomSource random, BlockPos feet) {
        int shape = random.nextInt(RaisinBushShape.SHAPES);
        Direction facing = Direction.from2DDataValue(random.nextInt(4));
        float kind = random.nextFloat();
        if (kind < SPROUT + YOUNG) {
            Block block = kind < SPROUT ? RaisinBushBlocks.RAISIN_BUSH_SPROUT.get() : RaisinBushBlocks.RAISIN_BUSH_YOUNG.get();
            level.setBlock(feet, block.defaultBlockState().setValue(RaisinBushYoungBlock.SHAPE, shape)
                    .setValue(RaisinBushYoungBlock.FACING, facing), Block.UPDATE_CLIENTS);
            WoodlandPlantFeature.clearHalves(level, feet);
            (kind < SPROUT ? SPROUTS : YOUNG_ONES).incrementAndGet();
            return;
        }
        RaisinStage stage = roundStage(random);
        RaisinBushBlock.plant(level, feet, RaisinBushBlocks.RAISIN_BUSH.get().defaultBlockState()
                .setValue(RaisinBushBlock.SHAPE, shape).setValue(RaisinBushBlock.FACING, facing)
                .setValue(RaisinBushBlock.STAGE, stage).setValue(RaisinBushBlock.BITES, stage.fruiting() ? RaisinStage.FULL : 0),
                Block.UPDATE_CLIENTS);
        WoodlandPlantFeature.clearHalves(level, feet);
        GROWN.incrementAndGet();
    }

    /** A stage of the round, each as likely as the share of the round it lasts (a bush met at a random time). */
    static RaisinStage roundStage(RandomSource random) {
        float total = 0;
        for (RaisinStage s : RaisinStage.values()) {
            total += s == RaisinStage.BURNED ? 0 : s.days;
        }
        float pick = random.nextFloat() * total;
        for (RaisinStage s : RaisinStage.values()) {
            if (s == RaisinStage.BURNED) {
                continue;
            }
            pick -= s.days;
            if (pick < 0) {
                return s;
            }
        }
        return RaisinStage.LEAFY;
    }

    /**
     * New land's trees whose pieces reach the chunk or the chunks round it (as {@link BuffaloHerds#treeReach}): each
     * tree's foot, and for a big standing tree the reach of its crown from its foot (the tree's own box without its dead
     * wood, the mean of its four sides).
     */
    static List<Tree> trees(WorldGenLevel level, int x0, int z0) {
        List<Tree> out = new ArrayList<>();
        pieces(level, x0, z0, piece -> {
            if (piece instanceof GiantTreePiece tree) {
                out.add(new Tree(tree.foot(), crown(tree), tree.pick().kind()));
            }
        });
        return out;
    }

    /**
     * The pieces of every structure new land has planned in the 3 by 3 chunks round this one, whether they are put up yet or
     * not. Always in the same order (BUGS 696): a chunk's own table of structures changes its order from launch to launch, and
     * the bushes, laid tree after tree with one set of dice, came out otherwise in the same world.
     */
    static void pieces(WorldGenLevel level, int x0, int z0, java.util.function.Consumer<StructurePiece> each) {
        int midX = x0 >> 4, midZ = z0 >> 4;
        Map<Structure, LongSet> seen = new HashMap<>();
        var kinds = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (int cx = midX - 1; cx <= midX + 1; cx++) {
            for (int cz = midZ - 1; cz <= midZ + 1; cz++) {
                ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.STRUCTURE_REFERENCES);
                List<Map.Entry<Structure, LongSet>> ordered = new ArrayList<>(chunk.getAllReferences().entrySet());
                ordered.sort(java.util.Comparator.comparingInt(refs -> kinds.getId(refs.getKey())));
                for (Map.Entry<Structure, LongSet> refs : ordered) {
                    long[] places = refs.getValue().toLongArray();
                    java.util.Arrays.sort(places);
                    for (long at : places) {
                        ChunkPos from = new ChunkPos(at);
                        if (Math.max(Math.abs(from.x - midX), Math.abs(from.z - midZ)) > BuffaloHerds.START_LOOK
                                || !seen.computeIfAbsent(refs.getKey(), k -> new LongOpenHashSet()).add(at)) {
                            continue;
                        }
                        StructureStart start = level.getChunk(from.x, from.z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(refs.getKey());
                        if (start == null || !start.isValid()) {
                            continue;
                        }
                        start.getPieces().forEach(each);
                    }
                }
            }
        }
    }

    /** A big standing tree's crown reach from its foot (blocks), or 0 for a young, fallen or heaped one. */
    private static double crown(GiantTreePiece piece) {
        GiantTreeStructure.Pick pick = piece.pick();
        TreeStage s = pick.stage();
        if (pick.age() < TreeLife.YOUNG_END || !(s == TreeStage.LIVING || s == TreeStage.SNAG || s == TreeStage.MUD || s == TreeStage.SHED)) {
            return 0;
        }
        TreePlacer.Placed tree = TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
        if (tree == null || tree.lying() != null) {
            return 0;
        }
        BoundingBox box = tree.box(piece.foot());
        BlockPos f = piece.foot();
        return ((f.getX() - box.minX()) + (box.maxX() - f.getX()) + (f.getZ() - box.minZ()) + (box.maxZ() - f.getZ())) / 4.0;
    }

    /** The count of what new land laid this sitting, in the log once the server stops (the balance check reads it). */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        if (CHUNKS.get() == 0) {
            return;
        }
        SavannaMod.LOGGER.info("[raisin bushes] new land this sitting: {} chunks of open savanna looked at, {} open clumps "
                + "({} in 100 chunks), {} groups round mounds ({} bushes), {} at big trees' crown edges ({} bushes); "
                + "{} bushes in all: {} grown, {} young, {} sprouts",
                CHUNKS.get(), CLUMPS.get(), Math.round(CLUMPS.get() * 100.0 / CHUNKS.get()), MOUND_GROUPS.get(), BY_MOUNDS.get(),
                TREE_GROUPS.get(), BY_TREES.get(), GROWN.get() + YOUNG_ONES.get() + SPROUTS.get(), GROWN.get(), YOUNG_ONES.get(),
                SPROUTS.get());
        for (AtomicInteger n : new AtomicInteger[] {CHUNKS, CLUMPS, MOUND_GROUPS, TREE_GROUPS, GROWN, YOUNG_ONES, SPROUTS, BY_MOUNDS, BY_TREES}) {
            n.set(0);
        }
    }
}
