package com.antcolonies.savanna.worldgen;

import java.util.Optional;
import java.util.function.IntBinaryOperator;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.tree.Litter;
import com.antcolonies.savanna.tree.TreeKind;
import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.shepherd.ShepherdPlacer;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * A giant savanna tree in new land (M7.5 step 3): one tree, which may span several chunks (too big for Minecraft's
 * normal tree features). Two of these are placed in savannas (data/antcolonies/worldgen/structure/): the <b>big</b>
 * trees, grown, ancient and dead giants, spaced like the scattered big trees of a real savanna, their crowns rarely
 * touching; and the <b>young</b> ones, seedlings and young thorny trees, many more, kept out from under the giants. A
 * real savanna's trees by age: many young, fewer grown, a few ancient giants, and dead ones among them (a dead acacia
 * stands, sheds and lies for years; a dead baobab slumps into fibre within months, so it is mostly found as a heap).
 * The numbers are my picks, to confirm.
 *
 * <p>Neither stands on the drylands ({@link com.antcolonies.savanna.tree.TreeLands}). The gold grass plains have the third
 * size, the <b>lone</b> trees: one grown or ancient tree standing by itself about every 256 blocks (the user, 2026-12-13:
 * "rare in the golden grass plains so 1 really sticks out in a big field"), most of them camel thorns, the tree of real
 * dry country. Its spacing is its structure set's ({@code lone_savanna_trees.json}). Between them, far more often, stand the
 * <b>shepherd</b>'s trees, the plains' shade (the user, 2026-12-13; {@code docs/plans/dry-savanna.md}, "The shepherd's
 * tree"): all grown, green or here and there a dead snag, on level ground, kept off the lone giants by their set ({@code shepherds_trees.json}).
 *
 * @param size {@code big}, {@code young}, {@code lone} or {@code shepherd}
 */
public class GiantTreeStructure extends Structure {
    public static final MapCodec<GiantTreeStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("size").forGetter(GiantTreeStructure::size)).apply(i, GiantTreeStructure::new));

    /**
     * Kinds by how common they are (my picks): umbrella thorn the common one, camel thorn, a rare baobab. The acacias are
     * Neon's new ones since the remake's step 8 (2026-12-01, {@code docs/plans/acacia-remake.md}): new land makes no other.
     */
    static final String[] KINDS = {"umbrella_thorn_v2", "camel_thorn_v2", "baobab"};
    static final int[] KIND_WEIGHTS = {6, 3, 1};
    /** The same of the plains' lone trees: the camel thorn leads out there, a baobab is the rare landmark (Neon's approved table of trees by land; the numbers my picks). */
    public static final int[] LONE_WEIGHTS = {3, 5, 2};
    /** The same of the red thornveld's lone giants ({@link ThornveldTrees}): camel thorns, and a baobab about one in ten. */
    static final int[] THORNVELD_WEIGHTS = {0, 9, 1};
    /** The rocky steppe has baobabs only ({@link SteppeBaobabs}). */
    private static final int[] STEPPE_WEIGHTS = {0, 0, 1};
    /** Of the lone trees (the plains' and the thornveld's): how many are ancient giants, and how many of its thorns stand dead (my picks; none lies fallen: it would not be seen over the grass). */
    static final double LONE_ANCIENT = 0.35, LONE_DEAD = 0.12;
    /** Of the big trees: how many are dead (my pick). */
    static final double DEAD_SHARE = 0.28;
    /** Of the living big trees: how many are ancient giants (my pick). */
    static final double ANCIENT_SHARE = 0.15;
    /** The steepest a foot may be (blocks up and down under the trunk) before no tree stands there. */
    static final int MAX_UNEVEN = 6;
    /**
     * A tree lying fallen in new land lies on fairly flat ground (the user's wish 2026-10-19, a home for the insects): the
     * land under its log may be at most this far above or below its foot, or another fallen tree is tried (my pick).
     */
    static final int FALLEN_UNEVEN = 3;
    /** How many fallen trees are tried before a standing dead one takes the place. */
    static final int FALLEN_TRIES = 4;
    /**
     * A tree whose place a termite mound has (its crown or its wood would reach within {@link TermiteMoundStructure#CLEAR}
     * of the mound) tries this many places in all, the others up to {@link #MOVE} blocks from its chunk's middle, before
     * it gives up (the user's report, 2026-10-24: far fewer trees since the mounds came; most were simply dropped).
     */
    static final int SPOTS = 8;
    static final int MOVE = 24;
    /** The same for a shepherd's tree: its places lie three chunks apart at the least, and two crowns never meet. */
    static final int SHEPHERD_MOVE = 12;

    private final String size;

    public GiantTreeStructure(StructureSettings settings, String size) {
        super(settings);
        this.size = size;
    }

    public String size() {
        return size;
    }

    @Override
    public StructureType<?> type() {
        return SavannaStructures.GIANT_TREE.get();
    }

    /**
     * Of the green shepherd's trees of new land, how many have a little one of theirs standing near (a seedling or a young
     * tree, no older than {@link #LITTLE_OLDEST}), and how far from its foot, clear of its shade (my picks).
     */
    static final double LITTLE_SHARE = 0.4, LITTLE_OLDEST = 0.7;
    static final int LITTLE_FROM = 12, LITTLE_TO = 20;
    /** How many places round it are tried for the little one. */
    private static final int LITTLE_TRIES = 4;

    /** One tree: its kind, its own seed, its age and its stage. */
    public record Pick(String kind, long seed, double age, TreeStage stage) {
    }

    /** What tree stands at a new place, by the dice: the real spread of ages and stages (my picks). */
    public static Pick pick(String size, RandomSource random) {
        if (size.equals("shepherd")) {
            long number = random.nextLong() & 0xFFFFFFFFL;
            return new Pick(ShepherdPlacer.KIND, number, 1, ShepherdPlacer.stands(number));
        }
        boolean thornveld = size.equals(ThornveldTrees.SIZE), steppe = size.equals(SteppeBaobabs.SIZE), lone = size.equals("lone") || thornveld || steppe;
        int[] weights = steppe ? STEPPE_WEIGHTS : thornveld ? THORNVELD_WEIGHTS : lone ? LONE_WEIGHTS : KIND_WEIGHTS;
        int roll = random.nextInt(weights[0] + weights[1] + weights[2]);
        String kind = roll < weights[0] ? KINDS[0] : roll < weights[0] + weights[1] ? KINDS[1] : KINDS[2];
        long seed = random.nextLong() & 0xFFFFFFFFL;
        boolean baobab = kind.equals("baobab");
        if (size.equals("young")) {
            // Many more small ones than big: seedlings and young trees, most of them small (a reverse-J spread).
            double u = random.nextDouble();
            if (!baobab && random.nextDouble() < Litter.FALLEN_YOUNG_SHARE) {
                // Step 6c: a dead young acacia knocked over in the grass (a young baobab's soft wood rots away in months).
                return new Pick(kind, seed, round(0.2 + 0.25 * u), TreeStage.FALLEN);
            }
            return new Pick(kind, seed, round(0.03 + 0.42 * u * u), TreeStage.LIVING);
        }
        if (lone) {
            if (!baobab && random.nextDouble() < LONE_DEAD) {
                return new Pick(kind, seed, round(0.8 + random.nextDouble() * 0.4), random.nextBoolean() ? TreeStage.SNAG : TreeStage.SHED);
            }
            return new Pick(kind, seed, round(random.nextDouble() < LONE_ANCIENT ? 1 + random.nextDouble() * (TreeShapes.ANCIENT - 1) : 0.8 + random.nextDouble() * 0.2), TreeStage.LIVING);
        }
        if (random.nextDouble() < DEAD_SHARE) {
            double age = round(0.6 + random.nextDouble() * (TreeShapes.ANCIENT - 0.6));
            double r = random.nextDouble();
            TreeStage stage = baobab ? (r < 0.2 ? TreeStage.SLUMP : r < 0.65 ? TreeStage.HEAP : TreeStage.HEAP_DRY)
                    : r < 0.25 ? TreeStage.SNAG : r < 0.5 ? TreeStage.MUD : r < 0.75 ? TreeStage.SHED : TreeStage.FALLEN;
            return new Pick(kind, seed, age, stage);
        }
        double age = random.nextDouble() < ANCIENT_SHARE ? 1 + random.nextDouble() * (TreeShapes.ANCIENT - 1) : 0.6 + random.nextDouble() * 0.4;
        return new Pick(kind, seed, round(age), TreeStage.LIVING);
    }

    /** Ages to the hundredth: a tree is the same tree for every chunk, and few different ones are worked out. */
    private static double round(double age) {
        return Math.round(age * 100) / 100.0;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        long start = System.nanoTime();
        try {
            return plan(context);
        } finally {
            com.antcolonies.debug.Perf.newLand(com.antcolonies.debug.Perf.NewLand.PLANNING, System.nanoTime() - start);
        }
    }

    private Optional<GenerationStub> plan(GenerationContext context) {
        RandomSource random = context.random();
        boolean thornveld = size.equals(ThornveldTrees.SIZE);
        ThornveldTrees.Giant giant = thornveld ? ThornveldTrees.at(context.seed(), context.chunkPos(),
                MopaneGroveStructure.into(context.biomeSource(), context.randomState().sampler(), context.seed())) : null;
        if (thornveld && giant == null) {
            return Optional.empty();
        }
        SteppeBaobabs.Place baobab = size.equals(SteppeBaobabs.SIZE) ? SteppeBaobabs.at(context.seed(), context.chunkPos(),
                SteppeBaobabs.into(context.biomeSource(), context.randomState().sampler(), context.seed()),
                KopjeStructure.near(context.registryAccess(), context.seed(), context.randomState(), context.chunkPos().getMiddleBlockX(), context.chunkPos().getMiddleBlockZ(), SteppeBaobabs.KOPJES_WITHIN)) : null;
        if (size.equals(SteppeBaobabs.SIZE)) {
            return baobab == null || Highland.riverWithin(context.randomState(), baobab.x(), baobab.z(), 12)
                    || HighlandCaveStructure.under(context.registryAccess(), context.biomeSource(), context.randomState(), context.seed(), baobab.x(), baobab.z(), 6, 12)
                    || KopjeCavernStructure.under(context, baobab.x(), baobab.z()) ? Optional.empty() : stand(context, random, baobab.pick(), baobab.x(), baobab.z(), 1);
        }
        int x = thornveld ? giant.x() : context.chunkPos().getMinBlockX() + random.nextInt(16), z = thornveld ? giant.z() : context.chunkPos().getMinBlockZ() + random.nextInt(16);
        // (the thornveld's rule has picked the one place the groves leave open)
        return stand(context, random, thornveld ? giant.pick() : pick(size, random), x, z, thornveld ? 1 : SPOTS);
    }

    /** A tree at a place, or at one of so many near it, if the land takes it. */
    private Optional<GenerationStub> stand(GenerationContext context, RandomSource random, Pick pick, int x, int z, int spots) {
        boolean thornveld = size.equals(ThornveldTrees.SIZE);
        TreeKind kind = TreePlacer.kind(pick.kind());
        // No gate here (the user, 2026-12-02): a savanna too small to live in (BigSavanna) grows the same trees as a big one;
        // only its animals and colonies stay out (its eagles: GiantTreePiece.putDown).
        // Its foot: the lowest ground round the trunk (so the trunk sits in the ground, not over it); never in water.
        int reach = pick.age() < 0.45 ? 0 : (int) Math.ceil(kind.trunk().radius() * (kind.isBaobab() ? 1 : 1.5));
        for (int spot = 0; spot < spots; spot++) {
            if (spot > 0) {
                int move = kind.isShepherd() ? SHEPHERD_MOVE : MOVE;
                x = context.chunkPos().getMiddleBlockX() + random.nextInt(2 * move + 1) - move;
                z = context.chunkPos().getMiddleBlockZ() + random.nextInt(2 * move + 1) - move;
            }
            // Its land first, its ground after (BUGS 685): a spot outside the tree's own land is no place, as water is none,
            // and its ground is never worked out (a shepherd's tree tried 8 spots of 25 columns in every land of the world).
            BlockPos ground = !itsLand(context, pick.kind(), x, z) ? null : kind.isShepherd() ? levelFoot(context, x, z) : foot(context, x, z, reach);
            // the floodplain: no dry tree there (floodplain trees step 2), and none moved to its edge; the drylands: a lone
            // tree only on the gold grass plains, the others only off them
            BlockPos foot = ground != null && mayStand(pick.kind(), context.biomeSource().getNoiseBiome(
                    QuartPos.fromBlock(x), QuartPos.fromBlock(ground.getY()), QuartPos.fromBlock(z), context.randomState().sampler())) ? ground : null;
            if (foot == null) {
                if (spot == 0 && !kind.isShepherd()) {
                    return Optional.empty(); // water or a steep slope where it was meant to be: no tree, as before the mounds
                }
                continue;
            }
            Pick chosen = pick.stage() == TreeStage.FALLEN && !GiantTreePiece.fallenYoung(pick) ? flatFall(context, foot, pick, random) : pick;
            TreePlacer.Placed tree = GiantTreePiece.fallenYoung(chosen) ? null : TreePlacer.placed(chosen.kind(), chosen.seed(), chosen.age(), chosen.stage());
            // M8 step 1b: a termite mound has this place (trees on old humps are put there on purpose). The tree alone is
            // checked first, before its dead wood is fitted to the land (the slow part, docs/plans/savanna-loading.md).
            if (tree != null && TermiteMoundStructure.crowds(context, tree.box(foot))) {
                continue;
            }
            // Step 6c: the dead wood lying round it (on the land as the world's shape makes it) widens the piece to take it in.
            TreePlacer.Placed litter = GiantTreePiece.newLandLitter(chosen, foot, GroundHeights.ground(context.chunkGenerator(), context.heightAccessor(), context.randomState()));
            net.minecraft.world.level.levelgen.structure.BoundingBox box = tree != null ? tree.box(foot) : litter.box(foot);
            boolean wider = tree == null;
            if (tree != null && litter.size() > 0) {
                net.minecraft.world.level.levelgen.structure.BoundingBox l = litter.box(foot);
                wider = l.minX() < box.minX() || l.minZ() < box.minZ() || l.maxX() > box.maxX() || l.maxZ() > box.maxZ();
                box = box.encapsulate(l);
            }
            if (wider && TermiteMoundStructure.crowds(context, box)) {
                continue; // (the dead wood reaches farther than the tree: checked again with it)
            }
            if (kind.isShepherd()) { // (the bare ring at its foot)
                box = box.encapsulate(new net.minecraft.world.level.levelgen.structure.BoundingBox(foot).inflatedBy(ShepherdPlacer.RING_REACH));
            }
            if (thornveld && kind.isBaobab()) { // (its apron)
                box = box.encapsulate(new net.minecraft.world.level.levelgen.structure.BoundingBox(foot).inflatedBy(ThornveldTrees.APRON_REACH));
            }
            net.minecraft.world.level.levelgen.structure.BoundingBox pieceBox = box;
            GiantTreePiece little = kind.isShepherd() ? little(context, foot, chosen) : null;
            return Optional.of(new GenerationStub(foot, builder -> {
                builder.addPiece(new GiantTreePiece(chosen, foot, pieceBox));
                if (little != null) {
                    builder.addPiece(little);
                }
            }));
        }
        return Optional.empty();
    }

    /**
     * The little one near a green shepherd's tree, if it has one ({@link #LITTLE_SHARE}): on the level and with room for the
     * grown tree it will be, as big as any age up to {@link #LITTLE_OLDEST}, the small ones more; null if not.
     */
    private @Nullable GiantTreePiece little(GenerationContext context, BlockPos by, Pick parent) {
        RandomSource random = RandomSource.create(parent.seed() * 31 + by.asLong());
        if (parent.stage() != TreeStage.LIVING || random.nextDouble() >= LITTLE_SHARE) {
            return null;
        }
        double u = random.nextDouble();
        Pick pick = new Pick(parent.kind(), com.antcolonies.savanna.tree.shepherd.ShepherdShape.growing(random.nextLong() & 0xFFFFFFFFL),
                round(0.03 + (LITTLE_OLDEST - 0.03) * u * Math.sqrt(u)), TreeStage.LIVING);
        for (int i = 0; i < LITTLE_TRIES; i++) {
            double way = random.nextDouble() * 2 * Math.PI, off = LITTLE_FROM + random.nextDouble() * (LITTLE_TO - LITTLE_FROM);
            int lx = by.getX() + (int) Math.round(Math.cos(way) * off), lz = by.getZ() + (int) Math.round(Math.sin(way) * off);
            BlockPos foot = !itsLand(context, pick.kind(), lx, lz) ? null : levelFoot(context, lx, lz);
            if (foot != null && mayStand(pick.kind(), context.biomeSource().getNoiseBiome(QuartPos.fromBlock(foot.getX()), QuartPos.fromBlock(foot.getY()),
                    QuartPos.fromBlock(foot.getZ()), context.randomState().sampler()))
                    && !TermiteMoundStructure.crowds(context, TreePlacer.placed(pick.kind(), pick.seed(), TreeShapes.GROWN, pick.stage()).box(foot))) {
                return new GiantTreePiece(pick, foot, TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage()).box(foot));
            }
        }
        return null;
    }

    /**
     * Whether the land at (x, z) is this tree's at all: the biomes its structure is for and the lands its kind may stand in,
     * read overhead ({@link SiteBiomes#overhead}) before any ground is worked out.
     */
    private boolean itsLand(GenerationContext context, String kind, int x, int z) {
        net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> land = SiteBiomes.overhead(context.biomeSource(), context.randomState().sampler(), context.heightAccessor(), x, z);
        return land == null || context.validBiome().test(land) && mayStand(kind, land); // (null: not known from up there, its ground says)
    }

    private boolean mayStand(String kind, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome) {
        return size.equals(SteppeBaobabs.SIZE) ? com.antcolonies.savanna.tree.TreeLands.overTheSteppe(kind, biome) : size.equals(ThornveldTrees.SIZE) ? com.antcolonies.savanna.tree.TreeLands.overTheThornveld(kind, biome) : size.equals("lone") || size.equals("shepherd") ? com.antcolonies.savanna.tree.TreeLands.alone(biome) : com.antcolonies.savanna.tree.TreeLands.mayStand(kind, biome);
    }

    /** How far off the foot's level the land under a shepherd's tree's crown may be (blocks), and how far out that is looked at. */
    static final int LEVEL = 2, UNDER_CROWN = 5;

    /** How many of a shepherd's tree's columns must be level: the five by five round its foot but the corners, as far as an old one's roots reach. */
    private static final int FOOT_COLUMNS = 21;

    /** The columns a shepherd's tree's place is judged by: those its trunk and roots stand on, then four under its crown. */
    private static int[][] levelColumns(int x, int z) {
        int[] xs = new int[FOOT_COLUMNS + 4], zs = new int[FOOT_COLUMNS + 4];
        int n = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) + Math.abs(dz) < 4) {
                    xs[n] = x + dx;
                    zs[n++] = z + dz;
                }
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            xs[n] = x + side.getStepX() * UNDER_CROWN;
            zs[n++] = z + side.getStepZ() * UNDER_CROWN;
        }
        return new int[][] {xs, zs};
    }

    /**
     * A shepherd's tree's foot at (x, z), on the level: its trunk and its roots all on ground of one height, dry, and the
     * land under its crown nearly so; null elsewhere. {@code dryTop}: a column's first free block over its ground,
     * {@link Integer#MIN_VALUE} in water (also asked by {@code /antcolonies land shepherd}).
     */
    public static @Nullable BlockPos levelFoot(IntBinaryOperator dryTop, int x, int z) {
        int[][] columns = levelColumns(x, z);
        int level = dryTop.applyAsInt(x, z);
        for (int i = 0; i < columns[0].length; i++) {
            int top = dryTop.applyAsInt(columns[0][i], columns[1][i]);
            if (top == Integer.MIN_VALUE || Math.abs(top - level) > (i < FOOT_COLUMNS ? 0 : LEVEL)) {
                return null;
            }
        }
        return new BlockPos(x, level, z);
    }

    private static @Nullable BlockPos levelFoot(GenerationContext context, int x, int z) {
        int[][] columns = levelColumns(x, z);
        GroundHeights.warm(context.chunkGenerator(), context.heightAccessor(), context.randomState(), columns[0], columns[1]);
        return levelFoot((cx, cz) -> {
            int surface = height(context, cx, cz, Heightmap.Types.WORLD_SURFACE_WG);
            return surface == height(context, cx, cz, Heightmap.Types.OCEAN_FLOOR_WG) ? surface : Integer.MIN_VALUE;
        }, x, z);
    }

    /** A tree's foot at (x, z): the lowest ground round the trunk (so the trunk sits in the ground, not over it); null in water or on a steep slope. */
    private static BlockPos foot(GenerationContext context, int x, int z, int reach) {
        int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        int[][] around = {{0, 0}, {reach, 0}, {-reach, 0}, {0, reach}, {0, -reach}};
        if (reach > 0) { // the five columns worked out side by side first (the same answers, sooner)
            GroundHeights.warm(context.chunkGenerator(), context.heightAccessor(), context.randomState(),
                    new int[] {x, x + reach, x - reach, x, x}, new int[] {z, z, z, z + reach, z - reach});
        }
        for (int[] o : around) {
            int surface = height(context, x + o[0], z + o[1], Heightmap.Types.WORLD_SURFACE_WG);
            int floor = height(context, x + o[0], z + o[1], Heightmap.Types.OCEAN_FLOOR_WG);
            if (surface != floor) {
                return null;
            }
            lowest = Math.min(lowest, surface);
            highest = Math.max(highest, surface);
        }
        return highest - lowest > MAX_UNEVEN ? null : new BlockPos(x, lowest, z);
    }

    /**
     * A fallen tree whose log lies on fairly flat ground: its own, or another of the same kind and age (another fall's
     * way), or, if none of {@link #FALLEN_TRIES} is, the tree still standing, shed of its limbs.
     */
    private static Pick flatFall(GenerationContext context, BlockPos foot, Pick pick, RandomSource random) {
        for (int i = 0; i < FALLEN_TRIES; i++) {
            Pick p = i == 0 ? pick : new Pick(pick.kind(), random.nextLong() & 0xFFFFFFFFL, pick.age(), TreeStage.FALLEN);
            TreePlacer.Placed tree = TreePlacer.placed(p.kind(), p.seed(), p.age(), p.stage());
            if (flatUnder(context, foot, tree)) {
                return p;
            }
        }
        return new Pick(pick.kind(), pick.seed(), pick.age(), TreeStage.SHED);
    }

    /** Whether the land under a fallen tree's log (every second column of it) is within {@link #FALLEN_UNEVEN} of its foot. */
    private static boolean flatUnder(GenerationContext context, BlockPos foot, TreePlacer.Placed tree) {
        if (tree.lying() == null) {
            return true;
        }
        // the columns under the log, worked out side by side first (the same answers, sooner)
        it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet under = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
        for (int i = 0; i < tree.size(); i++) {
            if (tree.lying().slice()[i] >= 0 && ((tree.xs()[i] + tree.zs()[i]) & 1) == 0) {
                under.add(BlockPos.asLong(foot.getX() + tree.xs()[i], 0, foot.getZ() + tree.zs()[i]));
            }
        }
        int[] xs = new int[under.size()], zs = new int[under.size()];
        int n = 0;
        for (long c : under) {
            xs[n] = BlockPos.getX(c);
            zs[n++] = BlockPos.getZ(c);
        }
        GroundHeights.warm(context.chunkGenerator(), context.heightAccessor(), context.randomState(), xs, zs);
        it.unimi.dsi.fastutil.longs.LongOpenHashSet seen = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        for (int i = 0; i < tree.size(); i++) {
            int x = tree.xs()[i], z = tree.zs()[i];
            if (tree.lying().slice()[i] < 0 || ((x + z) & 1) != 0 || !seen.add(BlockPos.asLong(x, 0, z))) {
                continue;
            }
            int h = height(context, foot.getX() + x, foot.getZ() + z, Heightmap.Types.WORLD_SURFACE_WG);
            if (Math.abs(h - foot.getY()) > FALLEN_UNEVEN) {
                return false;
            }
        }
        return true;
    }

    private static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
        return GroundHeights.at(context.chunkGenerator(), x, z, type, context.heightAccessor(), context.randomState());
    }
}
