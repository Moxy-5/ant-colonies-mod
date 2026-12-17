package com.antcolonies.savanna.worldgen;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.ground.Turf;
import com.antcolonies.savanna.block.river.CreviceFernBlock;
import com.antcolonies.savanna.block.river.QuiverAloeBlock;
import com.antcolonies.savanna.block.river.RestioReedBlock;
import com.antcolonies.savanna.block.river.SpearTorchBlock;
import com.antcolonies.savanna.registry.RiverPlantBlocks;
import com.antcolonies.savanna.registry.SavannaTags;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import org.jetbrains.annotations.Nullable;

/**
 * The small plants along the highland's rivers in new land ({@code docs/plans/highland.md}, step 7), where our page "Sculpt the highland" puts them:
 * <ul>
 * <li><b>Crevice ferns</b> on the walls within 12 blocks of the water, thick in the spray of a fall.</li>
 * <li><b>Restio reeds</b> along the banks, low by the water.</li>
 * <li><b>Spear torches</b> and, rarer, <b>quiver aloes</b> on the open grit and granite of the rims, up on the highland.</li>
 * </ul>
 * All by the river's own numbers ({@link HighlandRivers}) and the world's seed, so a chunk gets the same whichever is made first.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class HighlandPlantFeature extends Feature<NoneFeatureConfiguration> {
    /** How far from the water's edge each grows, in blocks (the page's). */
    private static final double FERNS = 12, REEDS = 3, RIM = 5, RIM_END = 46;
    /** The share of the columns each takes where it grows (the page's). */
    private static final double FERN = 0.09, FERN_IN_SPRAY = 0.45, REED = 0.10, QUIVER = 0.0018, QUIVER_OR_TORCH = 0.006;
    /** How high over its river a reed stands at most, how far up a wall a fern roots, how high a wall is at least. */
    private static final int REED_UP = 2, FERN_UP = 5, WALL = 2;
    /** The ground the aloes and torches begin at: a quarter of the way up the highland. */
    private static final int HIGH = 78;
    /** Of the quiver aloes, so many are young, so many young or grown; the rest old. */
    private static final double YOUNG = 0.2, GROWN = 0.6;

    private static final AtomicInteger CHUNKS = new AtomicInteger(), PLANTS = new AtomicInteger();
    private static final AtomicLong TOOK = new AtomicLong();

    public HighlandPlantFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        long from = System.nanoTime();
        Laid laid = inWorld(context.level(), context.origin().getX() >> 4, context.origin().getZ() >> 4);
        if (laid.total() > 0) {
            CHUNKS.incrementAndGet();
            PLANTS.addAndGet(laid.total());
            TOOK.addAndGet(System.nanoTime() - from);
        }
        return laid.total() > 0;
    }

    /** What a chunk was given. */
    public record Laid(int ferns, int reeds, int torches, int quivers) {
        public static final Laid NONE = new Laid(0, 0, 0, 0);

        public int total() {
            return ferns + reeds + torches + quivers;
        }

        public Laid and(Laid o) {
            return new Laid(ferns + o.ferns, reeds + o.reeds, torches + o.torches, quivers + o.quivers);
        }
    }

    /** Whether the spray of a fall reaches a column. */
    public interface Spray {
        boolean at(int x, int z);
    }

    /** One chunk of a world, by its own rivers (the command's way in too: it lays what new land would have). */
    public static Laid inWorld(WorldGenLevel level, int cx, int cz) {
        HighlandRivers rivers = Highland.rivers(level.getLevel().getChunkSource().randomState());
        HighlandRivers.Square square = rivers == null ? null : rivers.chunk(cx, cz);
        return square == null ? Laid.NONE : lay(level, square, new RiverGroves(rivers, level.getSeed())::sprayed, cx << 4, cz << 4, HIGH);
    }

    /** Lays one chunk's plants (the tests' way in). {@code high}: the ground the aloes and torches begin at. */
    public static Laid lay(WorldGenLevel level, HighlandRivers.Square square, Spray spray, int x0, int z0, int high) {
        long seed = level.getSeed();
        int ferns = 0, reeds = 0, torches = 0, quivers = 0;
        for (int i = 0; i < 256; i++) {
            int x = x0 + (i & 15), z = z0 + (i >> 4), k = square.at(x, z);
            double away = square.away()[k], dice = roll(seed, x, z, 0), more = roll(seed, x, z, 1);
            if (square.water()[k] > 0 || away <= 0 || away >= RIM_END || dice >= (away < FERNS ? FERN_IN_SPRAY : QUIVER_OR_TORCH)) {
                continue;
            }
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (Math.abs(at.getY() - 1 - square.ground()[k]) > 2) {
                continue; // (a kopje, or a log)
            }
            Direction wall = away < FERNS ? wall(level, at) : null;
            if (wall != null && dice < (spray.at(x, z) ? FERN_IN_SPRAY : FERN)) {
                ferns += fern(level, at, wall, more);
                continue;
            }
            BlockState under = level.getBlockState(at.below());
            if (!level.getBlockState(at).isAir() || !under.is(SavannaTags.RIVER_PLANTS_ROOT_IN)) {
                continue;
            }
            boolean rim = away > RIM && at.getY() > high && !Turf.is(under);
            if (away < REEDS && dice < REED && at.getY() - 1 - square.level()[k] <= REED_UP) {
                level.setBlock(at, RiverPlantBlocks.RESTIO_REED.get().defaultBlockState().setValue(RestioReedBlock.VARIANT, (int) (more * 3)), Block.UPDATE_CLIENTS);
                reeds++;
            } else if (rim && dice < QUIVER) {
                quivers += quiver(level, at, more, roll(seed, x, z, 2));
            } else if (rim && dice < QUIVER_OR_TORCH && level.getBlockState(at.above()).isAir()) {
                DoublePlantBlock.placeAt(level, RiverPlantBlocks.SPEAR_TORCH.get().defaultBlockState().setValue(SpearTorchBlock.VARIANT, (int) (more * 2)), at, Block.UPDATE_CLIENTS);
                torches++;
            }
        }
        return new Laid(ferns, reeds, torches, quivers);
    }

    private static double roll(long seed, int x, int z, int salt) {
        return DryGround.hash(seed, x, z, 5600 + salt);
    }

    /** The way to a wall beside the ground here, at least {@link #WALL} high; null: none. */
    private static @Nullable Direction wall(WorldGenLevel level, BlockPos at) {
        for (Direction way : Direction.Plane.HORIZONTAL) {
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX() + way.getStepX(), at.getZ() + way.getStepZ()) >= at.getY() + WALL) {
                return way;
            }
        }
        return null;
    }

    /** A fern on the wall, half of them at its foot and the rest up to {@link #FERN_UP} over it. */
    private static int fern(WorldGenLevel level, BlockPos foot, Direction wall, double roll) {
        BlockPos at = foot.above(roll < 0.5 ? 0 : (int) ((roll - 0.5) * 2 * (FERN_UP + 1)));
        BlockState fern = RiverPlantBlocks.CREVICE_FERN.get().defaultBlockState().setValue(CreviceFernBlock.FACING, wall.getOpposite())
                .setValue(CreviceFernBlock.VARIANT, (int) (roll * 64) & 1);
        if (!level.getBlockState(at).isAir() || !level.getBlockState(at.relative(wall)).is(SavannaTags.RIVER_PLANTS_ROOT_IN) || !fern.canSurvive(level, at)) {
            return 0;
        }
        level.setBlock(at, fern, Block.UPDATE_CLIENTS);
        return 1;
    }

    /** A quiver aloe of some size, or the biggest smaller one there is room for (its heads clear of a tree's crown). */
    private static int quiver(WorldGenLevel level, BlockPos at, double size, double turn) {
        QuiverAloeBlock aloe = RiverPlantBlocks.QUIVER_ALOE.get();
        for (int s = size < YOUNG ? 0 : size < GROWN ? 1 : 2; s >= 0; s--) {
            QuiverAloeBlock.Size is = QuiverAloeBlock.Size.values()[s];
            if (aloe.fits(level, at, is) && (s == 0 || clear(level, at.above(is.blocks - 2)))) {
                aloe.stand(level, at, is, Direction.from2DDataValue((int) (turn * 4)));
                return 1;
            }
        }
        return 0;
    }

    /** Nothing round the heads, as far as this chunk goes (what stands next door may not be there yet). */
    private static boolean clear(WorldGenLevel level, BlockPos heads) {
        for (BlockPos p : BlockPos.betweenClosed(heads.offset(-2, 0, -2), heads.offset(2, 1, 2))) {
            if (p.getX() >> 4 == heads.getX() >> 4 && p.getZ() >> 4 == heads.getZ() >> 4 && !level.getBlockState(p).isAir()) {
                return false;
            }
        }
        return true;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        if (CHUNKS.get() > 0) {
            SavannaMod.LOGGER.info("[highland plants] new land this sitting: {} plants on {} chunks by the highland's rivers; {} ms a chunk", PLANTS.get(), CHUNKS.get(),
                    String.format("%.2f", TOOK.get() / 1e6 / CHUNKS.get()));
        }
        CHUNKS.set(0);
        PLANTS.set(0);
        TOOK.set(0);
    }
}
