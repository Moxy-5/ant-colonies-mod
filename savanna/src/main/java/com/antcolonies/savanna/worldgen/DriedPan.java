package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.ground.PanTracksBlock;
import com.antcolonies.savanna.registry.GroundBlocks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntBinaryOperator;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;

/**
 * The deadwood flats' dried pans ({@code docs/plans/deadwood-flats.md}, step 3): where the other savannas' pans hold water
 * ({@link PanFeature}), three in four here ({@link PanSites#dry}) are a shallow bowl of pale, cracked clay with nothing
 * growing in it. The hoofprints of the last herds run down to the middle, where the last water stood, baked hard; in most
 * lies what is left of a buffalo that came too late. Between them lie small ones, saucers ({@link #saucer}), one to about
 * every hundred blocks, so a pale pan is in sight from most of the flats (the user, 2026-12-13).
 *
 * <p>A pan is worked out whole from the seed and its site alone ({@link #plan}), and each chunk lays its own part of it
 * ({@link DryGroundFeature}, straight after the chunk's bare ground): the same pan whichever chunk is made first, and no
 * chunk writes into another. Its shape is the wet pans' own ({@link PanFeature#bowls}).
 *
 * <p>Nothing is ever filled, only dug: the old shore's clay lies flush with the land, the floor a block under the lowest
 * ground round it, the bigger ones two in the middle, and where the ground is higher its side steps down a block at a time,
 * so every animal walks in and out. Numbers my picks.
 */
public final class DriedPan {
    /** Across at the widest bowl (Neon's card said 6 to 10: too small to be seen from the flats' edge, or to tell from a patch of pan). */
    public static final int ACROSS_MIN = 10, ACROSS_MAX = 22;
    /** A saucer's, the small dried pans between the big ones. */
    public static final int SAUCER_MIN = 8, SAUCER_MAX = 14;
    /** One saucer to a square of so many chunks (96 blocks), never in its rim of chunks, so no two touch; none with a pan's site, wet or dry, this many chunks off. */
    static final int SAUCER_CELL = 6, SAUCER_CLEAR = 2;
    /** No dead tree stands nearer a saucer's middle than this. */
    static final int SAUCER_OPEN = 14;
    /** A pan's middle lies so many blocks inside the flats, as the whole dead trees: all of it past their border, the last gold grass by its side at most. */
    static final double FIRST = DeadGroves.WHOLE;
    /** This many blocks in from the edge the bowls at least {@link #DEEP_ACROSS} across go down a second block. */
    static final double DEEP_IN = 4.5;
    static final int DEEP_ACROSS = 16;
    /** The pan's own cracked hardpan this far round it, broken. */
    static final double RING = 2.2;
    /** How many of the pans hold a whole skeleton; of the others, how many a lone skull. */
    static final float SKELETON = 0.55F, SKULL = 0.65F;
    /** A saucer holds no whole skeleton (there is hardly room), a lone skull this often. */
    static final float SAUCER_SKULL = 0.18F;

    /** What lies in a pan: a piece of old bone and the way its head end points. */
    public record Bone(int x, int z, BonesFeature.Piece piece, Direction head) {
    }

    /**
     * A pan worked out: its middle (at the lowest ground round it), its floor's columns with how far in from the edge each
     * lies, the deeper middle's of them, the broken ring round it, the prints (the way each animal went) and its bones.
     */
    public record Plan(BlockPos middle, int across, boolean saucer, boolean twoBowls, Map<Long, Double> floor, Set<Long> deep, Set<Long> ring, Map<Long, Direction> hooves,
            Map<Long, Direction> paws, List<Bone> bones) {
        /** The height the clay of a column of the floor lies at, where the ground's top is at {@code ground}. */
        public int top(int ground, long column) {
            int floor = middle.getY() - (deep.contains(column) ? 2 : 1);
            return ground <= floor ? ground : Math.max(floor, ground - (int) (double) this.floor.get(column));
        }

        /** Whether a whole skeleton lies in it. */
        public boolean skeleton() {
            return bones.stream().anyMatch(b -> b.piece() == BonesFeature.Piece.FRONT);
        }

        /** In a few words, for the log and the command. */
        public String words() {
            return (saucer ? "a saucer " : "") + across + " across" + (twoBowls ? " (two bowls)" : "") + ", " + hooves.size() + " hoofprints, " + (paws.isEmpty() ? "" : paws.size() + " lion's prints, ")
                    + (skeleton() ? "a whole skeleton" : bones.isEmpty() ? "no bones" : bones.size() + " bones");
        }
    }

    private DriedPan() {
    }

    /** New land's way in: this chunk's part of every dried pan that reaches it; how many blocks it laid. */
    static int layNear(WorldGenLevel level, int x0, int z0) {
        var source = level.getLevel().getChunkSource();
        int laid = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Plan plan = site(source.getGenerator(), source.randomState(), level.getLevel(), level.getSeed(), (x0 >> 4) + dx, (z0 >> 4) + dz);
                if (plan != null) {
                    laid += lay(level, plan, x0, z0);
                    if (dx == 0 && dz == 0) {
                        SavannaMod.LOGGER.info("[world pans] dried {} at {}: {}", plan.saucer() ? "saucer" : "pan", plan.middle().toShortString(), plan.words());
                    }
                }
            }
        }
        return laid;
    }

    /** The dried pan or saucer whose site is this chunk, by the seed and the land's noise alone; null if it has none. */
    public static @Nullable Plan site(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights, long seed, int cx, int cz) {
        IntBinaryOperator free = (x, z) -> GroundHeights.at(generator, x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, random);
        if (saucer(generator.getBiomeSource(), random.sampler(), seed, cx, cz)) {
            return saucer(new XoroshiroRandomSource(seed ^ cx * 0x9E3779B97F4A7C15L ^ cz * 0xC2B2AE3D27D4EB4FL ^ 0x736175636572L),
                    saucerX(seed, cx, cz), saucerZ(seed, cx, cz), free);
        }
        if (!PanSites.dry(generator.getBiomeSource(), random.sampler(), seed, cx, cz)) {
            return null;
        }
        RandomSource dice = new XoroshiroRandomSource(seed ^ cx * 0x9E3779B97F4A7C15L ^ cz * 0xC2B2AE3D27D4EB4FL ^ 0x64726965647061L);
        int mx = (cx << 4) + 4 + dice.nextInt(9), mz = (cz << 4) + 4 + dice.nextInt(9);
        if (Drylands.intoFlats(random.sampler(), mx, mz) < FIRST) {
            return null;
        }
        return plan(dice, mx, mz, free);
    }

    /**
     * Whether this chunk is a saucer's site: the one chunk its square of {@link #SAUCER_CELL} by {@link #SAUCER_CELL} picks by
     * the seed, its middle as deep in the flats as a pan's and no pan near.
     */
    static boolean saucer(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        if (!picked(seed, cx, cz)) {
            return false;
        }
        int x = saucerX(seed, cx, cz), z = saucerZ(seed, cx, cz);
        if (Drylands.intoFlats(sampler, x, z) < FIRST || !SiteBiomes.at(biomes, sampler, x, z).is(Drylands.DEADWOOD_FLATS)) {
            return false;
        }
        for (int dx = -SAUCER_CLEAR; dx <= SAUCER_CLEAR; dx++) {
            for (int dz = -SAUCER_CLEAR; dz <= SAUCER_CLEAR; dz++) {
                if (PanSites.site(biomes, sampler, seed, cx + dx, cz + dz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whether this chunk is the one its square picks, whatever the land. */
    private static boolean picked(long seed, int cx, int cz) {
        return cx == picked(seed, cx, cz, 530) && cz == picked(seed, cz, cx, 531);
    }

    /** Along one way, the chunk the square holding {@code c} (and {@code other} the other way) picks: one of its inner ones. */
    private static int picked(long seed, int c, int other, int salt) {
        int cell = Math.floorDiv(c, SAUCER_CELL);
        return cell * SAUCER_CELL + 1 + (int) (DryGround.hash(seed, cell, Math.floorDiv(other, SAUCER_CELL), salt) * (SAUCER_CELL - 2));
    }

    private static int saucerX(long seed, int cx, int cz) {
        return (cx << 4) + 4 + (int) (DryGround.hash(seed, cx, cz, 532) * 9);
    }

    private static int saucerZ(long seed, int cx, int cz) {
        return (cz << 4) + 4 + (int) (DryGround.hash(seed, cx, cz, 533) * 9);
    }

    /** Whether a saucer's middle lies within {@link #SAUCER_OPEN} blocks of a column (new land's trees keep off it); {@code site}: whether a chunk is a saucer's. */
    static boolean saucerNear(long seed, int x, int z, java.util.function.BiPredicate<Integer, Integer> site) {
        for (int cx = x - SAUCER_OPEN >> 4; cx <= x + SAUCER_OPEN >> 4; cx++) {
            for (int cz = z - SAUCER_OPEN >> 4; cz <= z + SAUCER_OPEN >> 4; cz++) {
                // (the distance first: it costs nothing, the rest reads the land)
                if (Math.hypot(saucerX(seed, cx, cz) - x, saucerZ(seed, cx, cz) - z) <= SAUCER_OPEN && site.test(cx, cz)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether the command's flats have a saucer in this chunk: where new land on this seed might, with nothing known of the land but how far inside them it lies. */
    static boolean saucerByCommand(long seed, int cx, int cz, Drylands.Corners.Into into) {
        return picked(seed, cx, cz) && into.at(saucerX(seed, cx, cz), saucerZ(seed, cx, cz)) >= FIRST;
    }

    /** The command's way in: digs this chunk's saucer whole, if it is to have one; how many blocks it laid (0 where it is dug already). */
    public static int byCommand(ServerLevel level, int cx, int cz, Drylands.Corners.Into into) {
        long seed = level.getSeed();
        int x = saucerX(seed, cx, cz), z = saucerZ(seed, cx, cz), laid = 0;
        BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        if (!saucerByCommand(seed, cx, cz, into) || GroundBlocks.driedPan(level.getBlockState(at)) || GroundBlocks.driedPan(level.getBlockState(at.below()))) {
            return 0;
        }
        Plan plan = saucer(RandomSource.create(BlockPos.asLong(x, 0, z) ^ seed), x, z, TreePlacer.ground(level, at)::freeY);
        for (int i = 0; plan != null && i < 9; i++) {
            laid += lay(level, plan, (cx + i % 3 - 1) << 4, (cz + i / 3 - 1) << 4);
        }
        return laid;
    }

    /** A saucer round {@code mx, mz} ({@link #plan}): one or two animals' prints, at most a skull and a few loose bones. */
    public static @Nullable Plan saucer(RandomSource random, int mx, int mz, IntBinaryOperator free) {
        return plan(random, mx, mz, free, SAUCER_MIN, SAUCER_MAX);
    }

    /**
     * A dried pan round {@code mx, mz}; {@code free}: the first free height over the ground of a column. Never past the 3
     * by 3 chunks round its middle's (too big, it shrinks). Null where the ground is too uneven.
     */
    public static @Nullable Plan plan(RandomSource random, int mx, int mz, IntBinaryOperator free) {
        return plan(random, mx, mz, free, ACROSS_MIN, ACROSS_MAX);
    }

    private static @Nullable Plan plan(RandomSource random, int mx, int mz, IntBinaryOperator free, int least, int most) {
        boolean saucer = most == SAUCER_MAX;
        int across = least + random.nextInt(most - least + 1);
        List<PanFeature.Lobe> bowls = PanFeature.bowls(random);
        Map<Long, Double> floor = new HashMap<>();
        Set<Long> ring = new HashSet<>();
        int x0 = (mx & ~15) - 16, z0 = (mz & ~15) - 16;
        for (boolean fits = false; !fits; across -= fits ? 0 : 2) {
            fits = true;
            floor.clear();
            ring.clear();
            for (int x = x0; x < x0 + 48; x++) {
                for (int z = z0; z < z0 + 48; z++) {
                    double out = PanFeature.out(bowls, across / 2.0, x + 0.5 - mx, z + 0.5 - mz);
                    if (out < 0) {
                        floor.put(BlockPos.asLong(x, 0, z), -out);
                        fits &= x > x0 && x < x0 + 47 && z > z0 && z < z0 + 47;
                    } else if (out < RING && random(x, z) > 0.3 * out) {
                        ring.add(BlockPos.asLong(x, 0, z));
                    }
                }
            }
        }
        int[] ground = ground(floor, mx, mz, free);
        int low = ground[0], uneven = ground[1] - low;
        if (uneven > (saucer ? 1 : PanFeature.UNEVEN)) { // (a saucer only where the land is nearly level: it is no deeper than one step of it)
            return null;
        }
        Set<Long> deep = new HashSet<>();
        if (across >= DEEP_ACROSS) {
            floor.forEach((column, in) -> {
                if (in >= DEEP_IN) {
                    deep.add(column);
                }
            });
        }
        Plan plan = new Plan(new BlockPos(mx, low, mz), across, saucer, bowls.size() > 1, floor, deep.isEmpty() ? deep : OxbowFeature.biggestPatch(deep), ring, new HashMap<>(), new HashMap<>(), new ArrayList<>());
        int trails = 1 + random.nextInt(saucer ? 2 : 3);
        double first = random.nextDouble() * 2 * Math.PI;
        for (int i = 0; i < trails; i++) {
            double a = first + (i + 0.5 * random.nextDouble()) * 2 * Math.PI / trails;
            trail(plan.hooves(), floor, random, mx + 24 * Math.cos(a), mz + 24 * Math.sin(a), mx + 3 * random.nextDouble() - 1.5, mz + 3 * random.nextDouble() - 1.5);
        }
        for (int i = saucer ? across / 5 : 2 + across / 4; i > 0; i--) { // milling round the last of the water
            long at = BlockPos.asLong(mx + random.nextInt(5) - 2, 0, mz + random.nextInt(5) - 2);
            if (floor.containsKey(at)) {
                plan.hooves().put(at, Direction.from2DDataValue(random.nextInt(4)));
            }
        }
        bones(plan, random, uneven);
        return plan;
    }

    /** The lowest and the highest ground in the pan's middle and at its edge in eight directions. */
    private static int[] ground(Map<Long, Double> floor, int mx, int mz, IntBinaryOperator free) {
        int low = free.applyAsInt(mx, mz), high = low;
        for (int k = 0; k < 8; k++) {
            double c = Math.cos(k * Math.PI / 4), s = Math.sin(k * Math.PI / 4);
            int r = 1;
            while (r < 24 && floor.containsKey(BlockPos.asLong(Mth.floor(mx + (r + 1) * c), 0, Mth.floor(mz + (r + 1) * s)))) {
                r++;
            }
            int y = free.applyAsInt(Mth.floor(mx + r * c), Mth.floor(mz + r * s));
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        return new int[] {low - 1, high - 1};
    }

    /** One animal's prints over the floor from a spot to another, wandering a little, a print missing here and there. */
    private static void trail(Map<Long, Direction> prints, Map<Long, Double> floor, RandomSource random, double x, double z, double toX, double toZ) {
        double off = 0;
        long last = Long.MIN_VALUE;
        for (int i = 0; i < 120 && Math.hypot(toX - x, toZ - z) > 1.2; i++) {
            off = Mth.clamp(off + (random.nextDouble() - 0.5) * 0.5, -0.7, 0.7);
            double way = Math.atan2(toZ - z, toX - x) + off, dx = Math.cos(way), dz = Math.sin(way);
            x += 0.5 * dx;
            z += 0.5 * dz;
            long at = BlockPos.asLong(Mth.floor(x), 0, Mth.floor(z));
            if (at != last && floor.containsKey(at) && random.nextInt(4) > 0) {
                prints.put(at, Direction.getNearest(dx, 0, dz));
            }
            last = at;
        }
    }

    private static void bones(Plan plan, RandomSource random, int uneven) {
        List<Long> columns = new ArrayList<>(plan.floor().keySet());
        java.util.Collections.sort(columns); // (the map keeps no order of its own)
        float roll = random.nextFloat();
        if (!plan.saucer() && roll < SKELETON && skeleton(plan, random, columns, uneven)) {
            Bone ribs = plan.bones().get(0);
            if (random.nextBoolean()) { // a lion came by afterwards, from the carcass off over the edge
                Direction side = random.nextBoolean() ? ribs.head().getClockWise() : ribs.head().getCounterClockWise();
                double a = Math.atan2(side.getStepZ(), side.getStepX()) + random.nextDouble() - 0.5;
                trail(plan.paws(), plan.floor(), random, ribs.x() + 0.5 + side.getStepX(), ribs.z() + 0.5 + side.getStepZ(), ribs.x() + 30 * Math.cos(a), ribs.z() + 30 * Math.sin(a));
                plan.hooves().keySet().removeAll(plan.paws().keySet());
            }
        } else if (random.nextFloat() < (plan.saucer() ? SAUCER_SKULL : SKULL)) {
            put(plan, columns.get(random.nextInt(columns.size())), random.nextInt(3) == 0 ? BonesFeature.Piece.SKULL_AND_JAW : BonesFeature.Piece.SKULL, random);
        }
        for (int i = plan.saucer() ? random.nextInt(4) / 3 : random.nextInt(3); i > 0; i--) {
            put(plan, columns.get(random.nextInt(columns.size())), BonesFeature.Piece.LOOSE, random);
        }
    }

    private static void put(Plan plan, long at, BonesFeature.Piece piece, RandomSource random) {
        int x = BlockPos.getX(at), z = BlockPos.getZ(at);
        if (plan.bones().stream().noneMatch(b -> b.x() == x && b.z() == z)) {
            plan.bones().add(new Bone(x, z, piece, Direction.from2DDataValue(random.nextInt(4))));
        }
    }

    /**
     * A whole buffalo ({@link BonesFeature#carcass}) lying where the floor is level. Off the trodden middle where the pan has room for it, and on
     * the higher shelf (two blocks down it is hidden until one stands over it).
     */
    private static boolean skeleton(Plan plan, RandomSource random, List<Long> columns, int uneven) {
        double least = Math.min(1 + uneven, plan.across() / 5.0); // in from the edge, past its steps
        for (int t = 0; t < 200; t++) {
            long at = columns.get(random.nextInt(columns.size()));
            int x = BlockPos.getX(at), z = BlockPos.getZ(at);
            if (t < 120 && (plan.deep().contains(at) || Math.hypot(x - plan.middle().getX(), z - plan.middle().getZ()) < 3.5)) {
                continue;
            }
            List<Bone> lies = BonesFeature.carcass(random, x, z);
            long front = BlockPos.asLong(lies.get(2).x(), 0, lies.get(2).z()), back = BlockPos.asLong(lies.get(1).x(), 0, lies.get(1).z());
            if (Math.min(plan.floor().get(at), Math.min(plan.floor().getOrDefault(front, 0.0), plan.floor().getOrDefault(back, 0.0))) < least
                    || plan.deep().contains(at) != plan.deep().contains(front) || plan.deep().contains(at) != plan.deep().contains(back)) {
                continue;
            }
            plan.bones().addAll(lies);
            return true;
        }
        return false;
    }

    /**
     * Lays the part of a pan that lies in the 16 by 16 columns from {@code x0, z0}, on ground {@link DryGroundFeature} has
     * laid (or grass); how many blocks it laid. A column with something standing on it (a mound, dead wood) is left out.
     */
    public static int lay(WorldGenLevel level, Plan plan, int x0, int z0) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        BlockState clay = GroundBlocks.ALKALI_PAN_CLAY.get().defaultBlockState(), hoof = GroundBlocks.ALKALI_PAN_TRACKS_HOOF.get().defaultBlockState(),
                paw = GroundBlocks.ALKALI_PAN_TRACKS_PAW.get().defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        Map<Long, Integer> tops = new HashMap<>();
        int laid = 0;
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                long key = BlockPos.asLong(x, 0, z);
                Double in = plan.floor().get(key);
                if (in == null && !plan.ring().contains(key)) {
                    continue;
                }
                int ground = DryGroundFeature.grassTop(level, at, x, z);
                if (ground == Integer.MIN_VALUE) {
                    continue;
                }
                if (in == null) {
                    BlockState bare = level.getBlockState(at.set(x, ground, z));
                    if (GroundBlocks.onFlats(bare) && !bare.is(GroundBlocks.HARDPAN_CRACKED.get())) {
                        level.setBlock(at, GroundBlocks.HARDPAN_CRACKED.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                        laid++;
                    }
                    continue;
                }
                if (!open(level.getBlockState(at.set(x, ground + 1, z))) || !open(level.getBlockState(at.set(x, ground + 2, z)))) {
                    continue;
                }
                int top = plan.top(ground, key);
                for (int y = ground + 2; y > top; y--) {
                    if (!level.getBlockState(at.set(x, y, z)).isAir()) {
                        level.setBlock(at, air, Block.UPDATE_CLIENTS);
                    }
                }
                Direction went = plan.paws().get(key), trod = plan.hooves().get(key);
                level.setBlock(at.set(x, top, z), went != null ? paw.setValue(PanTracksBlock.FACING, went) : trod != null ? hoof.setValue(PanTracksBlock.FACING, trod) : clay,
                        Block.UPDATE_CLIENTS);
                tops.put(key, top);
                laid++;
                for (int y = top - 1; y >= plan.middle().getY() - 1; y--) { // its sides clay to their foot, where the land steps up
                    if (level.getBlockState(at.set(x, y, z)).is(BlockTags.DIRT)) {
                        level.setBlock(at, clay, Block.UPDATE_CLIENTS);
                        laid++;
                    }
                }
            }
        }
        for (Bone b : plan.bones()) {
            Integer top = tops.get(BlockPos.asLong(b.x(), 0, b.z()));
            if (top != null) {
                level.setBlock(at.set(b.x(), top + 1, b.z()), BonesFeature.state(b.piece(), b.head()), Block.UPDATE_CLIENTS);
                laid++;
            }
        }
        return laid;
    }

    /** Nothing but air or a small plant. */
    static boolean open(BlockState state) {
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    private static double random(int x, int z) {
        return RiverBankFeature.hash(x, z + 9);
    }
}
