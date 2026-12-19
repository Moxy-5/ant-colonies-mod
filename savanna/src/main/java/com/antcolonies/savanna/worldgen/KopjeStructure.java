package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.debug.Perf;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.worldgen.kopje.Kopje;
import com.antcolonies.savanna.worldgen.kopje.KopjePlacer;
import com.antcolonies.savanna.worldgen.kopje.KopjeShape;
import com.antcolonies.savanna.worldgen.kopje.KopjeTrees;
import com.antcolonies.savanna.worldgen.kopje.Kopjes;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * The rocky steppe's kopjes in new land ({@link Kopjes} says which and where; {@code data/antcolonies/worldgen/structure_set/kopjes.json} is the grid):
 * each one of a group stands if the land takes it, by itself. Its foot lies at the lowest ground round it, so nowhere is it seen to hang.
 */
public class KopjeStructure extends Structure {
    public static final MapCodec<KopjeStructure> CODEC = simpleCodec(KopjeStructure::new);
    /** The most the ground may rise under a hero, and under a tor (which would be half buried). My pick. */
    static final int UNEVEN_HERO = 4, UNEVEN_TOR = 3;
    /** The share whose rain pools hold water when the land is made. My pick. */
    static final double WET = 0.5;

    public KopjeStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SavannaStructures.KOPJE.get();
    }

    /** How far a kopje moves aside for a river of the highland, at most (docs/plans/highland.md: one that would stand by the river moves aside; the distance is my pick). */
    static final int ASIDE = 48;
    /** Groups kept a world before all are let go. */
    private static final int GROUPS = 4096;

    /** The group of a chunk of the grid, each where it stands: one in a river's way as near as it can beside it (one with no room stays, and is left out). */
    public static List<Kopjes.Place> group(long seed, ChunkPos chunk, RandomState random) {
        HighlandRivers rivers = Highland.rivers(random);
        List<Kopjes.Place> kept = rivers == null ? null : rivers.kopjes.get(chunk.toLong());
        if (kept != null) {
            return kept;
        }
        List<Kopjes.Place> out = new ArrayList<>(group(seed, chunk));
        for (int i = 0; i < out.size(); i++) {
            if (byRiver(out.get(i), random)) {
                out.set(i, aside(out, i, random));
            }
        }
        out = List.copyOf(out);
        if (rivers != null) {
            if (rivers.kopjes.size() > GROUPS) {
                rivers.kopjes.clear();
            }
            rivers.kopjes.put(chunk.toLong(), out);
        }
        return out;
    }

    private static Kopjes.Place aside(List<Kopjes.Place> all, int which, RandomState random) {
        Kopjes.Place place = all.get(which);
        for (int far = 4; far <= ASIDE; far += 4) {
            for (int i = 0; i < 16; i++) {
                double way = i * Math.PI / 8;
                Kopjes.Place moved = new Kopjes.Place(place.pick(), place.x() + (int) Math.round(far * Math.cos(way)), place.z() + (int) Math.round(far * Math.sin(way)));
                boolean room = true;
                for (int k = 0; k < all.size() && room; k++) {
                    room = k == which || Math.hypot(all.get(k).x() - moved.x(), all.get(k).z() - moved.z())
                            >= (place.pick().kind().hero || all.get(k).pick().kind().hero ? Kopjes.FROM_HERO : Kopjes.FROM_TOR);
                }
                if (room && !byRiver(moved, random)) {
                    return moved;
                }
            }
        }
        return place;
    }

    /** The group of a chunk of the grid as its dice fall, no river looked at. */
    static List<Kopjes.Place> group(long seed, ChunkPos chunk) {
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(seed, chunk.x, chunk.z);
        return Kopjes.group(random, seed, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
    }

    /** The kopjes whose places lie within so many blocks of a spot (a square), whether or not the land takes each. */
    static List<Kopjes.Place> near(net.minecraft.core.RegistryAccess registries, long seed, RandomState random, int x, int z, int within) {
        List<Kopjes.Place> out = new ArrayList<>();
        var set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "kopjes"));
        if (set != null && set.placement() instanceof RandomSpreadStructurePlacement grid) {
            int wide = 16 * grid.spacing(), far = within + Kopjes.FARTHEST + ASIDE;
            for (int gx = Math.floorDiv(x - far, wide); gx <= Math.floorDiv(x + far, wide); gx++) {
                for (int gz = Math.floorDiv(z - far, wide); gz <= Math.floorDiv(z + far, wide); gz++) {
                    for (Kopjes.Place place : group(seed, grid.getPotentialStructureChunk(seed, gx * grid.spacing(), gz * grid.spacing()), random)) {
                        if (Math.abs(place.x() - x) <= within && Math.abs(place.z() - z) <= within) {
                            out.add(place);
                        }
                    }
                }
            }
        }
        return out;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        long start = System.nanoTime();
        try {
            ChunkPos chunk = context.chunkPos();
            if (Drylands.intoSteppe(context.randomState().sampler(), chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()) < Kopjes.INSIDE - Kopjes.FARTHEST) {
                return Optional.empty();
            }
            List<StructurePiece> pieces = new ArrayList<>(), trees = new ArrayList<>();
            BlockPos first = null;
            for (Kopjes.Place place : group(context.seed(), chunk, context.randomState())) {
                BlockPos foot = foot(place, context.biomeSource(), context.chunkGenerator(), context.heightAccessor(), context.randomState(), context.seed());
                if (foot != null) {
                    pieces.add(new KopjePiece(place.pick(), foot, wet(place)));
                    KopjeSpring.Spring spring = spring(place, chunk, context);
                    if (spring != null) {
                        pieces.add(new KopjeSpringPiece(spring));
                    }
                    trees.addAll(trees(place, foot, spring, context));
                    first = first == null ? foot : first;
                }
            }
            pieces.addAll(trees); // (after the rock they stand on)
            return first == null ? Optional.empty() : Optional.of(new GenerationStub(first, builder -> pieces.forEach(builder::addPiece)));
        } finally {
            Perf.newLand(Perf.NewLand.PLANNING, System.nanoTime() - start);
        }
    }

    /** A kopje's trees in new land ({@link KopjeTrees}): its figs on its ledges, its corkwoods where the land round it is level enough. */
    private static List<GiantTreePiece> trees(Kopjes.Place place, BlockPos foot, KopjeSpring.@Nullable Spring spring, GenerationContext context) {
        List<GiantTreePiece> out = new ArrayList<>();
        TreePlacer.Ground ground = GroundHeights.ground(context.chunkGenerator(), context.heightAccessor(), context.randomState());
        for (KopjeTrees.Planted tree : Kopje.of(place.pick()).trees()) {
            BlockPos at = treeFoot(tree, foot, ground);
            if (at != null && (tree.fig() || spring == null || !by(spring, at))) {
                BoundingBox box = TreePlacer.placed(tree.pick().kind(), tree.pick().seed(), tree.pick().age(), tree.pick().stage()).box(at);
                TreePlacer.Placed litter = GiantTreePiece.newLandLitter(tree.pick(), at, ground);
                out.add(new GiantTreePiece(tree.pick(), at, litter.size() > 0 ? box.encapsulate(litter.box(at)) : box));
            }
        }
        return out;
    }

    /** Whether a corkwood would stand in a spring or its stream, or at its edge. */
    private static boolean by(KopjeSpring.Spring spring, BlockPos tree) {
        int[] c = spring.columns();
        for (int i = 0; i < c.length; i += KopjeSpring.EACH) {
            if (Math.abs(c[i] - tree.getX()) <= 2 && Math.abs(c[i + 1] - tree.getZ()) <= 2) {
                return true;
            }
        }
        return false;
    }

    /** The streams of new land born at the kopjes round a spot, worked out once a world. */
    static List<KopjeSpring.Spring> springs(net.minecraft.core.RegistryAccess registries, BiomeSource biomes, ChunkGenerator generator, LevelHeightAccessor heights, RandomState random, long seed, int x, int z) {
        HighlandRivers rivers = Highland.rivers(random);
        List<KopjeSpring.Spring> out = new ArrayList<>();
        for (ChunkPos chunk : rivers == null ? List.<ChunkPos>of() : grid(registries, seed, "kopjes", x, z, KopjeSpring.FAR + Kopjes.FARTHEST + ASIDE)) {
            List<KopjeSpring.Spring> kept = rivers.springs.get(chunk.toLong());
            if (kept == null) {
                kept = new ArrayList<>();
                for (Kopjes.Place place : group(seed, chunk, random)) {
                    KopjeSpring.Spring spring = KopjeSpring.maybe(rivers, place.x(), place.z(), Kopje.of(place.pick()).reach)
                            && foot(place, biomes, generator, heights, random, seed) != null ? spring(place, chunk, registries, biomes, generator, heights, random, seed) : null;
                    if (spring != null) {
                        kept.add(spring);
                    }
                }
                rivers.springs.put(chunk.toLong(), kept);
            }
            out.addAll(kept);
        }
        return out;
    }

    /** The river born at a kopje that stands ({@link KopjeSpring}), or null: none near, or another kopje has it. */
    private static @Nullable KopjeSpring.Spring spring(Kopjes.Place place, ChunkPos chunk, GenerationContext context) {
        return spring(place, chunk, context.registryAccess(), context.biomeSource(), context.chunkGenerator(), context.heightAccessor(), context.randomState(), context.seed());
    }

    /** The same, also for the survey. */
    public static @Nullable KopjeSpring.Spring spring(Kopjes.Place place, ChunkPos chunk, net.minecraft.core.RegistryAccess registries, BiomeSource biomes, ChunkGenerator generator,
            LevelHeightAccessor heights, RandomState random, long seed) {
        HighlandRivers rivers = Highland.rivers(random);
        if (rivers == null) {
            return null;
        }
        double reach = Kopje.of(place.pick()).reach;
        if (!KopjeSpring.maybe(rivers, place.x(), place.z(), reach)) {
            return null; // (most kopjes: no neighbour need be asked about)
        }
        int window = (int) Math.ceil(2 * (KopjeSpring.FAR + reach));
        List<Kopjes.Place> others = new ArrayList<>(near(registries, seed, random, place.x(), place.z(), window));
        others.removeIf(o -> o.x() == place.x() && o.z() == place.z());
        List<KopjeSpring.Rock> rocks = new ArrayList<>();
        for (Kopjes.Place other : others) {
            rocks.add(new KopjeSpring.Rock(other.x(), other.z(), () -> Kopje.of(other.pick()).reach + 3));
        }
        for (ChunkPos cavern : grid(registries, seed, "kopje_caverns", place.x(), place.z(), window)) {
            rocks.add(new KopjeSpring.Rock(cavern.getMiddleBlockX(), cavern.getMiddleBlockZ(), () -> CAVERN));
        }
        java.util.Map<Kopjes.Place, Boolean> stands = new java.util.HashMap<>();
        return KopjeSpring.of(rivers, place.x(), place.z(), reach, place.pick().seed(), (xs, zs, from, to, far) -> {
            for (Kopjes.Place other : others) {
                for (int q = from; q < to; q += 4) {
                    if (Math.hypot(other.x() - xs[q], other.z() - zs[q]) < far) {
                        if (stands.computeIfAbsent(other, o -> foot(o, biomes, generator, heights, random, seed) != null)) {
                            return true;
                        }
                        break;
                    }
                }
            }
            return false;
        }, rocks, at -> Math.abs((at[0] >> 4) - chunk.x) < CHUNKS && Math.abs((at[1] >> 4) - chunk.z) < CHUNKS
                && !HighlandCaveStructure.under(registries, biomes, random, seed, at[0], at[1], 3, OVER_CAVE));
    }

    /** How much land a stream leaves over a cave's roof, its own bed cut (at most 4 deep). */
    private static final int OVER_CAVE = 7;
    /** How far a stream keeps off a cavern's middle; how many chunks from its start Minecraft still lays a structure's pieces. */
    private static final int CAVERN = 24, CHUNKS = 7;

    /** The chunks of a structure set's grid within so many blocks of a spot, whether or not anything stands at each. */
    private static List<ChunkPos> grid(net.minecraft.core.RegistryAccess registries, long seed, String name, int x, int z, int within) {
        List<ChunkPos> out = new ArrayList<>();
        var set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, name));
        if (set != null && set.placement() instanceof RandomSpreadStructurePlacement grid) {
            int wide = 16 * grid.spacing();
            for (int gx = Math.floorDiv(x - within, wide); gx <= Math.floorDiv(x + within, wide); gx++) {
                for (int gz = Math.floorDiv(z - within, wide); gz <= Math.floorDiv(z + within, wide); gz++) {
                    out.add(grid.getPotentialStructureChunk(seed, gx * grid.spacing(), gz * grid.spacing()));
                }
            }
        }
        return out;
    }

    /** Where a kopje's tree stands, or null: the land beside the rock is too uneven for a corkwood. */
    private static @Nullable BlockPos treeFoot(KopjeTrees.Planted tree, BlockPos foot, TreePlacer.Ground ground) {
        int x = foot.getX() + tree.x(), z = foot.getZ() + tree.z();
        if (tree.fig()) {
            return new BlockPos(x, foot.getY() + tree.y(), z);
        }
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        int[] xs = {x, x + 1, x - 1, x, x}, zs = {z, z, z, z + 1, z - 1};
        ground.warm(xs, zs);
        for (int i = 0; i < xs.length; i++) {
            int free = ground.freeY(xs[i], zs[i]);
            low = Math.min(low, free);
            high = Math.max(high, free);
        }
        return high - low > 1 ? null : new BlockPos(x, low, z);
    }

    private static boolean wet(Kopjes.Place place) {
        return DryGround.hash(place.pick().seed(), place.x(), place.z(), 811) < WET;
    }

    /** Why a place of new land takes no kopje, its height left out; null: it does. (A wallow and a burrow come after, and look at the ground that is there.) */
    private static @Nullable String land(Kopjes.Place place, BiomeSource biomes, Climate.Sampler sampler, long seed) {
        for (int i = 8; i >= 0; i--) {
            double way = i * Math.PI / 4, out = i == 8 ? 0 : Kopjes.INSIDE;
            if (!SiteBiomes.at(biomes, sampler, (int) Math.round(place.x() + out * Math.cos(way)), (int) Math.round(place.z() + out * Math.sin(way))).is(Drylands.ROCKY_STEPPE)) {
                return i == 8 ? "outside" : "edge";
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (PanSites.site(biomes, sampler, seed, (place.x() >> 4) + dx, (place.z() >> 4) + dz)) {
                    return "pan";
                }
            }
        }
        return null;
    }

    /** Whether a river of the highland runs too near: Neon's card keeps them 28 blocks apart, so a kopje stands over the stream and never in it. */
    private static boolean byRiver(Kopjes.Place place, RandomState random) {
        return Highland.riverWithin(random, (int) Math.round(place.x()), (int) Math.round(place.z()), 28 + (place.pick().kind().hero ? 12 : 7));
    }

    /** Where a kopje's foot lies in new land, or null where the land does not take it. */
    public static @Nullable BlockPos foot(Kopjes.Place place, BiomeSource biomes, ChunkGenerator generator, LevelHeightAccessor heights, RandomState random, long seed) {
        return land(place, biomes, random.sampler(), seed) != null || byRiver(place, random) ? null : level(place, generator, heights, random);
    }

    private static @Nullable BlockPos level(Kopjes.Place place, ChunkGenerator generator, LevelHeightAccessor heights, RandomState random) {
        int[] xs = new int[17], zs = new int[17]; // its middle, half way out and round its foot
        double out = place.pick().kind().hero ? 12 : 7;
        for (int i = 0; i < xs.length; i++) {
            double way = i * Math.PI / 4, far = i == 16 ? 0 : i < 8 ? out : out / 2;
            xs[i] = (int) Math.round(place.x() + far * Math.cos(way));
            zs[i] = (int) Math.round(place.z() + far * Math.sin(way));
        }
        GroundHeights.warm(generator, heights, random, xs, zs);
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int i = 0; i < xs.length; i++) {
            int free = GroundHeights.at(generator, xs[i], zs[i], Heightmap.Types.WORLD_SURFACE_WG, heights, random);
            if (free != GroundHeights.at(generator, xs[i], zs[i], Heightmap.Types.OCEAN_FLOOR_WG, heights, random)) {
                return null; // water
            }
            low = Math.min(low, free);
            high = Math.max(high, free);
        }
        return high - low > (place.pick().kind().hero ? UNEVEN_HERO : UNEVEN_TOR) ? null : new BlockPos(place.x(), low, place.z());
    }

    /** For the survey: what becomes of a place, "stands" or why not. */
    public static String fate(Kopjes.Place place, BiomeSource biomes, ChunkGenerator generator, LevelHeightAccessor heights, RandomState random, long seed) {
        String why = land(place, biomes, random.sampler(), seed);
        return why != null ? why : byRiver(place, random) ? "by a river" : level(place, generator, heights, random) == null ? "uneven or wet" : "stands";
    }

    // ---------------------------------------------------------------- the commands' way in

    /** Stands the kopjes of the grid within {@code reach} blocks of a middle (a square) on the ground that is there, as new land would; how many. */
    public static int byCommand(ServerLevel level, BlockPos middle, int reach, Drylands.Corners.Into into) {
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "kopjes"));
        if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement grid)) {
            return 0;
        }
        int stood = 0, cells = reach / (16 * grid.spacing()) + 1;
        for (int i = -cells; i <= cells; i++) {
            for (int k = -cells; k <= cells; k++) {
                for (Kopjes.Place place : group(level.getSeed(), grid.getPotentialStructureChunk(level.getSeed(), (middle.getX() >> 4) + i * grid.spacing(),
                        (middle.getZ() >> 4) + k * grid.spacing()), level.getChunkSource().randomState())) {
                    if (into.at(place.x(), place.z()) >= Kopjes.INSIDE) {
                        put(level, place, middle.getY(), wet(place));
                        stood++;
                    }
                }
            }
        }
        return stood;
    }

    /** Puts a kopje into a world that is there, near the height given: its foot at the lowest ground round it (the same again where it stands already). */
    public static BlockPos put(ServerLevel level, Kopjes.Place place, int about, boolean wet) {
        Kopje kopje = Kopje.of(place.pick());
        TreePlacer.Ground ground = (x, z) -> {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int y = about + 3; y >= about - 12; y--) {
                BlockState state = level.getBlockState(at.set(x, y, z));
                if (state.is(BlockTags.DIRT) || GroundBlocks.ranked().contains(state.getBlock())) {
                    return y + 1;
                }
            }
            return about;
        };
        int low = Integer.MAX_VALUE, out = kopje.half - 1;
        for (int i = 0; i < 16; i++) { // (round the outside, where a kopje standing there already has no rock)
            double way = i * Math.PI / 8;
            low = Math.min(low, ground.freeY((int) Math.round(place.x() + out * Math.cos(way)), (int) Math.round(place.z() + out * Math.sin(way))));
        }
        BlockPos foot = new BlockPos(place.x(), low, place.z());
        KopjePlacer.put(level, kopje, foot, BoundingBox.infinite(), ground, wet, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        for (KopjeTrees.Planted tree : kopje.trees()) {
            BlockPos at = treeFoot(tree, foot, ground);
            if (at != null && Forest.get(level).near(at, 3).isEmpty()) {
                GiantTreePiece.put(level, tree.pick(), at);
            }
        }
        return foot;
    }

    /** A kopje of a shape by its number. */
    public static Kopje.Pick numbered(KopjeShape.Kind kind, int number) {
        return new Kopje.Pick(kind, number, number & 3, (number >> 2 & 1) == 1);
    }
}
