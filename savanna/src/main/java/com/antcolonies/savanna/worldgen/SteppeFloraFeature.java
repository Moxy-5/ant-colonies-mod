package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.flats.FlatsPlant;
import com.antcolonies.savanna.block.flats.FlatsPlantBlock;
import com.antcolonies.savanna.block.steppe.GraniteLichenBlock;
import com.antcolonies.savanna.block.steppe.SilverBushmanGrassBlock;
import com.antcolonies.savanna.registry.FlatsFloraBlocks;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaTags;
import com.antcolonies.savanna.registry.SteppeFloraBlocks;
import com.antcolonies.savanna.worldgen.kopje.Kopje;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The rocky steppe's plants and the skin of its rock in new land ({@code docs/plans/rocky-steppe.md}, step 3), each where Neon's card puts it, sun and
 * shade by {@link RockShade}:
 * <ul>
 * <li><b>Aloes</b> in clumps of 2 to 4 on sunny ledges, at their lips and in their gravel pockets, at most one of a clump in flower.</li>
 * <li><b>Sansevieria</b> in ones to threes in the shade against the rock and in its clefts.</li>
 * <li><b>Silver Bushman grass</b> in the gravel pockets, and in drifts on the open gravel.</li>
 * <li><b>Rock-berry shrubs</b> in thickets round a kopje's foot; <b>fireball lilies</b>, asleep, where the rain runs off it.</li>
 * <li><b>Resurrection bushes</b>, dry, in the cracks of the rock and of the flat granite.</li>
 * <li><b>Impala lilies</b> here and there on the open gravel.</li>
 * <li><b>Lichen</b> in patches on sunny tops and on the faces that look east and south.</li>
 * </ul>
 * The kopjes are read from the blocks, as any rock would be. All shares are my picks.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class SteppeFloraFeature extends Feature<NoneFeatureConfiguration> {
    /** Plants begin so far inside the steppe, in blocks. */
    private static final double FIRST = 4;
    /**
     * One clump of aloes to so many sunny spots of rock, one of sansevieria to so many shaded ones (4, was 12, with whole steppes,
     * 2026-12-17: the land round a kopje is silver turf now where it was gravel, so a kopje has only 5 or 6 shaded spots by a wall
     * and half the kopjes had none; my pick).
     */
    private static final double ALOE_PER = 9, SANSEVIERIA_PER = 4;
    /** How far out from a kopje's rock its foot reaches: the shrubs, and the gravel the rain runs over. */
    private static final int SHRUBS = 2, RUNOFF = 7;
    private static final double SHRUB_THICKETS = 0.42, SHRUB = 0.4, LILY = 0.035;
    private static final double POCKET_GRASS = 0.4, FOOT_GRASS = 0.07, DRIFTS = 0.1, DRIFT_GRASS = 0.3;
    private static final double ROCK_BUSH = 0.03, PAVEMENT_PATCHES = 0.3, PAVEMENT_BUSH = 0.1;
    private static final int IMPALA_ONE_IN = 6;
    private static final double LICHEN_PATCHES = 0.38, LICHEN = 0.55;
    /** How deep under a kopje's top its ledges and dens are looked for. */
    private static final int DEEP = 34;

    private static final AtomicInteger CHUNKS = new AtomicInteger(), PLANTS = new AtomicInteger(), LICHENS = new AtomicInteger();
    private static final AtomicLong TOOK = new AtomicLong();

    public SteppeFloraFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        long from = System.nanoTime();
        Laid laid = lay(level, context.random(), x0, z0, Drylands.Corners.intoSteppe(level.getLevel().getChunkSource().randomState().sampler(), x0, z0));
        CHUNKS.incrementAndGet();
        PLANTS.addAndGet(laid.total() - laid.lichen());
        LICHENS.addAndGet(laid.lichen());
        TOOK.addAndGet(System.nanoTime() - from);
        return laid.total() > 0;
    }

    /** What a chunk was given. */
    public record Laid(int aloes, int sansevieria, int grass, int shrubs, int rainLilies, int bushes, int impalaLilies, int lichen) {
        static final Laid NONE = new Laid(0, 0, 0, 0, 0, 0, 0, 0);

        public int total() {
            return aloes + sansevieria + grass + shrubs + rainLilies + bushes + impalaLilies + lichen;
        }

        public Laid and(Laid o) {
            return new Laid(aloes + o.aloes, sansevieria + o.sansevieria, grass + o.grass, shrubs + o.shrubs, rainLilies + o.rainLilies, bushes + o.bushes,
                    impalaLilies + o.impalaLilies, lichen + o.lichen);
        }
    }

    /** The command's way in: the same each time for a chunk. */
    public static Laid byCommand(WorldGenLevel level, int cx, int cz, Drylands.Corners intoSteppe) {
        return lay(level, RandomSource.create(level.getSeed() ^ cx * 341873128712L ^ cz * 132897987541L ^ 0x73746570L), cx << 4, cz << 4, intoSteppe);
    }

    /** Whether this is one of the plants laid here (the command takes the old ones away). */
    public static boolean its(BlockState state) {
        return state.is(FlatsFloraBlocks.of(FlatsPlant.SAVANNA_ALOE).get()) || state.is(FlatsFloraBlocks.of(FlatsPlant.SANSEVIERIA).get())
                || state.is(SteppeFloraBlocks.RESURRECTION_BUSH.get()) || state.is(SteppeFloraBlocks.RAIN_LILY.get()) || state.is(SteppeFloraBlocks.BERRY_SHRUB.get())
                || state.is(SteppeFloraBlocks.SILVER_BUSHMAN_GRASS.get()) || state.is(SteppeFloraBlocks.GRANITE_LICHEN.get());
    }

    /**
     * An empty spot with ground for a plant.
     *
     * @param rock on a kopje's own stone or in a pocket of its gravel, not on the land's ground
     * @param soil gravel or earth, not bare stone
     * @param foot for the land's ground: how many columns off the nearest kopje's rock lies ({@link #RUNOFF} + 1: none so near)
     * @param lip  a step down beside it
     * @param wall rock beside it
     */
    private record Spot(BlockPos at, boolean rock, boolean soil, boolean sunny, int foot, boolean lip, boolean wall) {
    }

    /** Lays one chunk's plants, then the lichen on what rock is left bare (the command's and the tests' way in too). */
    public static Laid lay(WorldGenLevel level, RandomSource random, int x0, int z0, Drylands.Corners intoSteppe) {
        boolean impala = random.nextInt(IMPALA_ONE_IN) == 0;
        if (intoSteppe.most() < FIRST) {
            return Laid.NONE;
        }
        long seed = level.getSeed();
        boolean[] rocky = rocky(level, x0, z0);
        List<Spot> spots = new ArrayList<>();
        for (int i = 0; i < 256; i++) {
            int dx = i & 15, dz = i >> 4;
            if (intoSteppe.at(dx, dz) >= FIRST) {
                spots(level, x0 + dx, z0 + dz, foot(rocky, dx, dz), spots);
            }
        }
        FlatsPlantBlock aloe = FlatsFloraBlocks.of(FlatsPlant.SAVANNA_ALOE).get(), sansevieria = FlatsFloraBlocks.of(FlatsPlant.SANSEVIERIA).get();
        int aloes = clumps(level, random, spots.stream().filter(s -> s.rock() && s.sunny() && (s.lip() || s.soil())).toList(), ALOE_PER, 2, 4, (at, nth) -> {
            int roll = random.nextInt(100);
            return nth == 0 ? aloe.grownAt(level, at, roll < 65 ? "flowering" : roll < 82 ? "buds" : "spent", random)
                    : roll < 25 ? aloe.sprout().setValue(FlatsPlant.SAVANNA_ALOE.stage(), FlatsPlant.YOUNG) : aloe.grownAt(level, at, "rosette", random);
        });
        int fans = clumps(level, random, spots.stream().filter(s -> !s.sunny() && s.wall()).toList(), SANSEVIERIA_PER, 1, 3, (at, nth) ->
                random.nextInt(5) == 0 ? sansevieria.sprout().setValue(FlatsPlant.SANSEVIERIA.stage(), FlatsPlant.YOUNG) : sansevieria.grownAt(level, at, "grown", random));
        int shrubs = 0, grass = 0, lilies = 0, bushes = 0;
        for (Spot s : spots) {
            int x = s.at().getX(), z = s.at().getZ();
            if (!level.getBlockState(s.at()).isAir()) {
                continue;
            }
            double roll = random.nextDouble();
            if (!s.rock() && s.foot() <= SHRUBS && DryGround.hash(seed, x >> 2, z >> 2, 820) < SHRUB_THICKETS && roll < SHRUB) {
                shrubs += put(level, s.at(), SteppeFloraBlocks.BERRY_SHRUB.get().any(random));
            } else if (s.soil() && roll < (s.rock() ? POCKET_GRASS : Math.max(s.foot() <= RUNOFF ? FOOT_GRASS : 0, DryGround.hash(seed, x >> 2, z >> 2, 821) < DRIFTS ? DRIFT_GRASS : 0))) {
                grass += put(level, s.at(), SteppeFloraBlocks.SILVER_BUSHMAN_GRASS.get().defaultBlockState()
                        .setValue(SilverBushmanGrassBlock.FORM, random.nextInt(3) == 0 ? SilverBushmanGrassBlock.Form.SHORT : SilverBushmanGrassBlock.Form.TALL));
            } else if (!s.rock() && s.foot() > SHRUBS && s.foot() <= RUNOFF && random.nextDouble() < LILY) {
                lilies += put(level, s.at(), SteppeFloraBlocks.RAIN_LILY.get().defaultBlockState());
            } else if (!s.soil() && random.nextDouble() < (s.rock() ? ROCK_BUSH : DryGround.hash(seed, x >> 2, z >> 2, 822) < PAVEMENT_PATCHES ? PAVEMENT_BUSH : 0)) {
                bushes += put(level, s.at(), SteppeFloraBlocks.RESURRECTION_BUSH.get().defaultBlockState());
            }
        }
        int impalas = 0;
        List<Spot> open = impala ? spots.stream().filter(s -> !s.rock() && s.soil() && s.sunny() && s.foot() > SHRUBS).toList() : List.of();
        for (int tries = 0; tries < 12 && impalas == 0 && !open.isEmpty(); tries++) {
            BlockPos at = open.get(random.nextInt(open.size())).at();
            impalas = WoodlandPlantFeature.impalaLily(level, random, at.getX(), at.getZ(), g -> g.is(BlockTags.DIRT)) ? 1 : 0;
        }
        int lichen = 0;
        for (int i = 0; i < 256; i++) {
            int dx = i & 15, dz = i >> 4;
            if (foot(rocky, dx, dz) <= 1) {
                lichen += lichen(level, seed, x0 + dx, z0 + dz);
            }
        }
        return new Laid(aloes, fans, grass, shrubs, lilies, bushes, impalas, lichen);
    }

    private static int put(WorldGenLevel level, BlockPos at, BlockState state) {
        level.setBlock(at, state, Block.UPDATE_CLIENTS);
        return 1;
    }

    private interface Nth {
        BlockState of(BlockPos at, int nth);
    }

    /** Clumps on these spots, one to {@code per} of them by chance, each {@code least} to {@code most} plants within two blocks of its first; how many plants. */
    private static int clumps(WorldGenLevel level, RandomSource random, List<Spot> spots, double per, int least, int most, Nth what) {
        int set = 0;
        for (double left = spots.size() / per; left > random.nextDouble(); left--) {
            BlockPos first = spots.get(random.nextInt(spots.size())).at();
            int want = random.nextIntBetweenInclusive(least, most), nth = 0;
            List<Spot> near = new ArrayList<>(spots.stream().filter(s -> Math.abs(s.at().getX() - first.getX()) <= 2 && Math.abs(s.at().getZ() - first.getZ()) <= 2
                    && Math.abs(s.at().getY() - first.getY()) <= 1 && !s.at().equals(first)).toList());
            if (near.stream().anyMatch(s -> !level.getBlockState(s.at()).isAir()) || !level.getBlockState(first).isAir()) {
                continue; // (another clump grows there)
            }
            set += put(level, first, what.of(first, nth++));
            while (nth < want && !near.isEmpty()) {
                BlockPos at = near.remove(random.nextInt(near.size())).at();
                set += put(level, at, what.of(at, nth++));
            }
        }
        return set;
    }

    // ---------------------------------------------------------------- reading the land

    private static final int WIDE = 16 + 2 * RUNOFF;

    /** Stone of a kopje: what plants root in, but for the land's own flat granite; its cut pieces too. */
    private static boolean stone(BlockState state) {
        return state.is(SavannaTags.PLANTS_ROOT_IN_ROCK) && !state.is(GroundBlocks.BEDROCK_PAVEMENT.get()) || state.is(GroundBlocks.ROCK_POOL.get())
                || state.getBlock() instanceof SlabBlock || state.getBlock() instanceof StairBlock || state.getBlock() instanceof WallBlock;
    }

    /** Which columns of the chunk and {@link #RUNOFF} round it have a kopje's rock on them, or will have (next door it may not stand yet). */
    private static boolean[] rocky(WorldGenLevel level, int x0, int z0) {
        boolean[] out = new boolean[WIDE * WIDE];
        List<KopjePiece> kopjes = new ArrayList<>();
        RaisinBushFeature.pieces(level, x0, z0, piece -> {
            if (piece instanceof KopjePiece kopje) {
                kopjes.add(kopje);
            }
        });
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < out.length; i++) {
            int x = x0 - RUNOFF + i % WIDE, z = z0 - RUNOFF + i / WIDE, top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            BlockState on = level.getBlockState(at.set(x, top, z));
            // (a pool of the flat granite is no kopje; a pocket of gravel on one is: rock under it)
            out[i] = !on.is(GroundBlocks.ROCK_POOL.get()) && (stone(on) || on.is(BlockTags.DIRT) && stone(level.getBlockState(at.set(x, top - 1, z))))
                    || kopjes.stream().anyMatch(k -> Kopje.of(k.pick()).top(x - k.foot().getX(), z - k.foot().getZ()) >= 0);
        }
        return out;
    }

    /** How many columns off the nearest rocky one lies: 0 on one, {@link #RUNOFF} + 1 with none near. */
    private static int foot(boolean[] rocky, int dx, int dz) {
        int least = RUNOFF + 1;
        for (int ox = -RUNOFF; ox <= RUNOFF; ox++) {
            for (int oz = -RUNOFF; oz <= RUNOFF; oz++) {
                if (rocky[(dz + RUNOFF + oz) * WIDE + dx + RUNOFF + ox]) {
                    least = Math.min(least, Math.max(Math.abs(ox), Math.abs(oz)));
                }
            }
        }
        return least;
    }

    /** The empty spots of a column with ground under them: one on open land; on a kopje's column its top, its ledges and the floors of its dens. */
    private static void spots(WorldGenLevel level, int x, int z, int foot, List<Spot> out) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), solid = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = top; y > (foot == 0 ? top - DEEP : top - 1) && solid < 4; y--) {
            BlockState here = level.getBlockState(at.set(x, y, z)), under = level.getBlockState(at.set(x, y - 1, z));
            solid = here.isAir() ? 0 : solid + 1;
            boolean soil = under.is(GroundBlocks.STEPPE_GRIT.get()) || under.is(GroundBlocks.PEBBLE_GRIT.get()), flat = under.is(GroundBlocks.BEDROCK_PAVEMENT.get());
            if (!here.isAir() || !soil && !flat && !under.is(SavannaTags.PLANTS_ROOT_IN_ROCK)) {
                if (here.isAir() && under.is(BlockTags.DIRT)) {
                    for (Direction way : Direction.Plane.HORIZONTAL) { // the land's turf, the grass's own; but right against rock it is a spot for what grows at a rock's foot
                        if (stone(level.getBlockState(at.set(x + way.getStepX(), y, z + way.getStepZ())))) {
                            BlockPos spot = new BlockPos(x, y, z);
                            out.add(new Spot(spot, false, true, RockShade.sunny(level, spot), Math.max(1, foot), false, true));
                            break;
                        }
                    }
                    return;
                }
                continue;
            }
            boolean rock = !flat && (!soil || stone(level.getBlockState(at.set(x, y - 2, z)))), lip = false, wall = false;
            for (Direction way : Direction.Plane.HORIZONTAL) {
                wall |= stone(level.getBlockState(at.set(x + way.getStepX(), y, z + way.getStepZ())));
                lip |= level.getBlockState(at.set(x + way.getStepX(), y - 1, z + way.getStepZ())).isAir();
            }
            BlockPos spot = new BlockPos(x, y, z);
            out.add(new Spot(spot, rock, soil, RockShade.sunny(level, spot), rock ? 0 : Math.max(1, foot), lip, wall));
            if (!rock) {
                return; // the land's own ground
            }
        }
    }

    /** The lichen of a column's air, on rock under it and on the east and south faces beside it, in the sun; how many blocks of it. */
    private static int lichen(WorldGenLevel level, long seed, int x, int z) {
        Predicate<BlockPos> rock = p -> {
            BlockState state = level.getBlockState(p);
            return stone(state) && !state.is(GroundBlocks.ROCK_POOL.get()) && state.isCollisionShapeFullBlock(level, p);
        };
        int own = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), from = Math.max(own, Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING, x - 1, z),
                level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z - 1))), set = 0;
        for (int y = from; y >= own; y--) { // (under its own top it has no sky, so no sun)
            BlockPos at = new BlockPos(x, y, z);
            double patch = DryGround.hash(seed, x >> 1, z >> 1, 830 + (y >> 1));
            if (patch >= LICHEN_PATCHES || DryGround.hash(seed, x, z, 900 + y) >= LICHEN || !level.getBlockState(at).isAir() || !RockShade.sunny(level, at)) {
                continue;
            }
            EnumSet<Direction> sides = EnumSet.noneOf(Direction.class);
            for (Direction side : new Direction[] {Direction.DOWN, Direction.WEST, Direction.NORTH}) { // (a face that looks east is on the rock to the west)
                if (rock.test(at.relative(side))) {
                    sides.add(side);
                }
            }
            if (!sides.isEmpty()) {
                GraniteLichenBlock.Tone[] tones = GraniteLichenBlock.Tone.values();
                set += put(level, at, SteppeFloraBlocks.GRANITE_LICHEN.get().on(tones[(int) (patch / LICHEN_PATCHES * tones.length)], sides));
            }
        }
        return set;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        if (CHUNKS.get() > 0) {
            SavannaMod.LOGGER.info("[steppe flora] new land this sitting: {} chunks of rocky steppe; {} plants, {} lichens; {} ms a chunk", CHUNKS.get(), PLANTS.get(), LICHENS.get(),
                    String.format("%.2f", TOOK.get() / 1e6 / CHUNKS.get()));
        }
        for (AtomicInteger n : new AtomicInteger[] {CHUNKS, PLANTS, LICHENS}) {
            n.set(0);
        }
        TOOK.set(0);
    }
}
