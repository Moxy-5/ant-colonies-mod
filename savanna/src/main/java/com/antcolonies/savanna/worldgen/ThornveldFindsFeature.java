package com.antcolonies.savanna.worldgen;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.ground.Turf;
import com.antcolonies.savanna.block.thornveld.CreepingPlant;
import com.antcolonies.savanna.block.thornveld.TruffleBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.ThornveldFindBlocks;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The red thornveld's small finds in new land ({@code docs/plans/red-thornveld.md}, step 4), once for each chunk, after the thickets, on the
 * bare red and ochre earth between them: tsamma melons in the sun, one to three vines together; a devil's claw alone; and the cracked earth over a
 * truffle, only a few blocks off a mopane's foot or a patch of melons, whose roots it lives on. Things to come upon on the way, not a field of them: a patch
 * of melons about every {@link #MELONS_ONE_IN} chunks, a truffle by about one grove in two. The numbers are my picks.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class ThornveldFindsFeature extends Feature<NoneFeatureConfiguration> {
    /** How deep in the thornveld the first lie: where the ground is red all over. */
    static final int FROM = 26;
    /** One chunk in so many has a patch of melons, one in so many a devil's claw, and one in so many of those by mopanes the truffles. */
    static final int MELONS_ONE_IN = 10, CLAW_ONE_IN = 14, TRUFFLE_ONE_IN = 7;
    /** A patch's vines, and how far from its first the others lie, along x and along z. */
    private static final int VINES = 3, PATCH = 5;
    /** The share of the patches with a truffle beside them. */
    private static final double BY_MELONS = 0.2;
    /** How far from a mopane's foot (or a melon vine) a truffle comes up: from, to. */
    private static final double ROOTS_FROM = 2.5, ROOTS_TO = 6.5;
    private static final int TRIES = 12;

    /** What new land laid since the server started, and the time it took (written to the log when it stops). */
    private static final AtomicInteger CHUNKS = new AtomicInteger(), MELONS = new AtomicInteger(), CLAWS = new AtomicInteger(), TRUFFLES = new AtomicInteger();
    private static final AtomicLong TOOK = new AtomicLong();

    public ThornveldFindsFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    /** What was laid in a chunk. */
    public record Laid(int melons, int claws, int truffles) {
        public int total() {
            return melons + claws + truffles;
        }
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        var sampler = level.getLevel().getChunkSource().randomState().sampler();
        if (Drylands.Corners.intoThornveld(sampler, x0, z0).most() <= FROM || BoulderFeature.dug(level, x0 >> 4, z0 >> 4)) {
            return false;
        }
        long from = System.nanoTime();
        RaisinBushFeature.Near near = RaisinBushFeature.near(level, x0, z0);
        Laid laid = lay(level, context.random(), level.getSeed(), x0, z0, (x, z) -> Drylands.intoThornveld(sampler, x, z), ThornThicketFeature.offTheTrees(near),
                near.trees().stream().filter(t -> TreePlacer.kind(t.kind()).isMopane()).map(RaisinBushFeature.Tree::foot).toList(), false);
        CHUNKS.incrementAndGet();
        MELONS.addAndGet(laid.melons);
        CLAWS.addAndGet(laid.claws);
        TRUFFLES.addAndGet(laid.truffles);
        TOOK.addAndGet(System.nanoTime() - from);
        return laid.total() > 0;
    }

    /** The command's way in: the finds of a chunk on ground that is there, the same ones each time, round the mopanes of the tree book. */
    public static Laid byCommand(net.minecraft.server.level.ServerLevel level, int cx, int cz, Drylands.Corners.Into into, RaisinBushFeature.Area kept) {
        List<BlockPos> mopanes = com.antcolonies.savanna.tree.Forest.get(level).near(new BlockPos((cx << 4) + 8, 0, (cz << 4) + 8), 8 + (int) ROOTS_TO).stream()
                .filter(t -> TreePlacer.kind(t.kind).isMopane()).map(t -> t.foot).toList();
        return lay(level, RandomSource.create(level.getSeed() ^ ChunkPos.asLong(cx, cz) * 0x66696E64L), level.getSeed(), cx << 4, cz << 4, into, kept, mopanes, true);
    }

    /** The finds of a chunk of land all thornveld, round these mopanes, for the tests. */
    public static Laid forTests(WorldGenLevel level, RandomSource random, long seed, int x0, int z0, List<BlockPos> mopanes) {
        return lay(level, random, seed, x0, z0, (x, z) -> Drylands.DEEP, (x, z) -> true, mopanes, true);
    }

    /**
     * The finds of the chunk whose corner is {@code x0, z0}, {@code into} blocks inside the thornveld, on the columns {@code kept}, round the {@code
     * mopanes}. {@code anyLand}: not only in the thornveld's own biome.
     */
    static Laid lay(WorldGenLevel level, RandomSource random, long seed, int x0, int z0, Drylands.Corners.Into into, RaisinBushFeature.Area kept, List<BlockPos> mopanes, boolean anyLand) {
        int melons = 0, claws = 0, truffles = 0;
        RaisinBushFeature.Area open = (x, z) -> x >> 4 == x0 >> 4 && z >> 4 == z0 >> 4 && kept.in(x, z) && into.at(x, z) >= FROM
                && GrassFields.fromTrail(seed, x, z, 1) > 0.6 && DryGround.hollow(seed, x, z) > 1.8;
        if (random.nextInt(MELONS_ONE_IN) == 0) {
            BlockPos first = null;
            for (int vines = 1 + random.nextInt(VINES), tries = 0; melons < vines && tries < TRIES * VINES; tries++) {
                int x = first == null ? x0 + random.nextInt(16) : first.getX() + random.nextInt(2 * PATCH + 1) - PATCH;
                int z = first == null ? z0 + random.nextInt(16) : first.getZ() + random.nextInt(2 * PATCH + 1) - PATCH;
                BlockPos feet = spot(level, x, z, open, true, anyLand);
                if (feet != null && grow(level, random, feet, CreepingPlant.TSAMMA_MELON)) {
                    melons++;
                    first = first == null ? feet : first;
                }
            }
            truffles += first != null && random.nextDouble() < BY_MELONS && truffle(level, random, List.of(first), open, anyLand) ? 1 : 0;
        }
        if (random.nextInt(CLAW_ONE_IN) == 0) {
            for (int tries = 0; tries < TRIES && claws == 0; tries++) {
                BlockPos feet = spot(level, x0 + random.nextInt(16), z0 + random.nextInt(16), open, true, anyLand);
                claws += feet != null && grow(level, random, feet, CreepingPlant.DEVILS_CLAW) ? 1 : 0;
            }
        }
        if (!mopanes.isEmpty() && random.nextInt(TRUFFLE_ONE_IN) == 0) {
            truffles += truffle(level, random, mopanes, open, anyLand) ? 1 : 0;
        }
        return new Laid(melons, claws, truffles);
    }

    private static boolean grow(WorldGenLevel level, RandomSource random, BlockPos feet, CreepingPlant plant) {
        return level.setBlock(feet, ThornveldFindBlocks.of(plant).get().at(plant.anyStage(random)), Block.UPDATE_CLIENTS);
    }

    /** A truffle among the roots of one of these, most of them still under their cracks. */
    private static boolean truffle(WorldGenLevel level, RandomSource random, List<BlockPos> roots, RaisinBushFeature.Area open, boolean anyLand) {
        for (int tries = 0; tries < 2 * TRIES; tries++) {
            BlockPos by = roots.get(random.nextInt(roots.size()));
            double way = random.nextDouble() * 2 * Math.PI, off = ROOTS_FROM + random.nextDouble() * (ROOTS_TO - ROOTS_FROM);
            BlockPos feet = spot(level, by.getX() + (int) Math.round(off * Math.cos(way)), by.getZ() + (int) Math.round(off * Math.sin(way)), open, false, anyLand);
            if (feet != null) {
                double roll = random.nextDouble();
                TruffleBlock.Stage stage = roll < 0.6 ? TruffleBlock.Stage.BLISTER : roll < 0.85 ? TruffleBlock.Stage.PEEKING : TruffleBlock.Stage.EXPOSED;
                return level.setBlock(feet, ThornveldFindBlocks.TRUFFLE.get().defaultBlockState().setValue(TruffleBlock.STAGE, stage), Block.UPDATE_CLIENTS);
            }
        }
        return false;
    }

    /**
     * Where a find lies in a column: on bare red or ochre earth, level with the ground at its four sides and nothing standing there (they lie out over
     * it a little); {@code sun}: under no crown. Null where it may not.
     */
    private static @org.jetbrains.annotations.Nullable BlockPos spot(WorldGenLevel level, int x, int z, RaisinBushFeature.Area open, boolean sun, boolean anyLand) {
        if (!open.in(x, z)) {
            return null;
        }
        BlockPos feet = WoodlandPlantFeature.feet(level, x, z);
        if (!level.getBlockState(feet).isAir() && !fallenLeaves(level.getBlockState(feet)) || !GroundBlocks.openRed(level.getBlockState(feet.below()))
                || sun && level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) > feet.getY() || !anyLand && !level.getBiome(feet).is(Drylands.RED_THORNVELD)) {
            return null;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos by = feet.relative(side);
            BlockState under = level.getBlockState(by.below()), on = level.getBlockState(by);
            if (!GroundBlocks.openRed(under) && !Turf.is(under) || !on.isAir() && !on.canBeReplaced()) {
                return null;
            }
        }
        return feet;
    }

    /** The mopanes' carpet of leaves: a truffle's earth cracks up through it. */
    private static boolean fallenLeaves(BlockState state) {
        return state.getBlock() instanceof com.antcolonies.savanna.block.LeafLitterBlock;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        if (CHUNKS.get() > 0) {
            SavannaMod.LOGGER.info("[thornveld finds] new land this sitting: {} chunks of red thornveld; {} tsamma melon vines, {} devil's claws, {} truffle spots; {} ms a chunk",
                    CHUNKS.get(), MELONS.get(), CLAWS.get(), TRUFFLES.get(), String.format("%.2f", TOOK.get() / 1e6 / CHUNKS.get()));
        }
        for (AtomicInteger n : new AtomicInteger[] {CHUNKS, MELONS, CLAWS, TRUFFLES}) {
            n.set(0);
        }
        TOOK.set(0);
    }
}
