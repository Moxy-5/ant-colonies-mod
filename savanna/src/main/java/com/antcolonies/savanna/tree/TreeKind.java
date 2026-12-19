package com.antcolonies.savanna.tree;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * One kind of giant savanna tree (M7.5), read from {@code data/antcolonies/tree_kind/<name>.json}, like the species
 * profiles: its sizes, crown and blocks, so a new tree kind later is a new file plus its textures. The numbers are the
 * mature tree's (an ancient one is a little bigger, see {@link TreeShapes}); my picks from the tree viewer, to confirm.
 *
 * @param form   which shape maker draws it: {@code baobab} ({@link TreeShapes}), or {@code umbrella_v2} and
 *               {@code camel_v2}, Neon's acacias ({@code tree/acacia})
 * @param salt   mixed into the seed so two kinds with the same seed differ
 * @param shapes the kind's two shapes, mixed by each tree's seed (the user's pick)
 * @param lifespan how many days a tree of this kind lives after it came up, from and to, each tree its own by its seed
 *                 (step 5, the user's decision: real ratios, one game day about one tree-year)
 */
public record TreeKind(String form, int salt, Trunk trunk, Crown crown, List<Shape> shapes, Blocks blocks, List<Integer> lifespan) {
    public static final Codec<TreeKind> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("form").forGetter(TreeKind::form),
            Codec.INT.fieldOf("salt").forGetter(TreeKind::salt),
            Trunk.CODEC.fieldOf("trunk").forGetter(TreeKind::trunk),
            Crown.CODEC.optionalFieldOf("crown", new Crown(List.of(0, 0), 0)).forGetter(TreeKind::crown),
            Shape.CODEC.listOf().fieldOf("shapes").forGetter(TreeKind::shapes),
            Blocks.CODEC.fieldOf("blocks").forGetter(TreeKind::blocks),
            Codec.INT.listOf().optionalFieldOf("lifespan", List.of(150, 250)).forGetter(TreeKind::lifespan)).apply(i, TreeKind::new));

    /**
     * The trunk: for a baobab its own height, the spread either way, its radius and the radius's spread (its branches and
     * crown come on top); for the new acacias only the radius (measured from their trunks, read by what stands round a
     * trunk: new land's footing, the lions' dens, the sticks; their shape is {@code tree/acacia}'s).
     */
    public record Trunk(double height, double heightSpread, double radius, double radiusSpread) {
        public static final Codec<Trunk> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.optionalFieldOf("height", 0.0).forGetter(Trunk::height),
                Codec.DOUBLE.optionalFieldOf("height_spread", 0.0).forGetter(Trunk::heightSpread),
                Codec.DOUBLE.fieldOf("radius").forGetter(Trunk::radius),
                Codec.DOUBLE.optionalFieldOf("radius_spread", 0.0).forGetter(Trunk::radiusSpread)).apply(i, Trunk::new));
    }

    /** The crown (a baobab's): how many stubby branches (from, to) and the share of leaf blocks filled. */
    public record Crown(List<Integer> limbs, double leafDensity) {
        public static final Codec<Crown> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.listOf().optionalFieldOf("limbs", List.of(0, 0)).forGetter(Crown::limbs),
                Codec.DOUBLE.optionalFieldOf("leaf_density", 0.0).forGetter(Crown::leafDensity)).apply(i, Crown::new));
    }

    /** One of the kind's two shapes: the new acacias' form, {@code A} or {@code B}; a baobab's trunk {@code profile}, {@code bottle} or {@code column}. */
    public record Shape(String name, String profile) {
        public static final Codec<Shape> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Shape::name),
                Codec.STRING.optionalFieldOf("profile", "").forGetter(Shape::profile)).apply(i, Shape::new));
    }

    /** The kind's own blocks (ids), for placing the tree (step 3). */
    public record Blocks(String log, String wood, String branch, String leaves, String seedling) {
        public static final Codec<Blocks> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("log").forGetter(Blocks::log),
                Codec.STRING.fieldOf("wood").forGetter(Blocks::wood),
                Codec.STRING.fieldOf("branch").forGetter(Blocks::branch),
                Codec.STRING.fieldOf("leaves").forGetter(Blocks::leaves),
                Codec.STRING.fieldOf("seedling").forGetter(Blocks::seedling)).apply(i, Blocks::new));
    }

    public boolean isBaobab() {
        return form.equals("baobab");
    }

    /**
     * Neon's new acacias (the remake V2, {@code docs/plans/acacia-remake.md}): drawn by {@code tree/acacia} from their own
     * blocks, form {@code umbrella_v2} or {@code camel_v2}, the shape's form A or B by the seed's {@link #shapeFor}. Since
     * the remake's step 8 (2026-12-01) the savanna's only acacias.
     */
    public boolean isAcaciaV2() {
        return form.endsWith("_v2");
    }

    /**
     * The dead leadwoods of the deadwood flats ({@code docs/plans/deadwood-flats.md}, step 2): drawn by {@code
     * tree/leadwood}, always dead, always standing as they are till an axe fells them ({@code Forest.Tree#stays}).
     */
    public boolean isLeadwood() {
        return form.equals("leadwood");
    }

    /**
     * The shepherd's tree of the gold grass plains ({@code docs/plans/dry-savanna.md}, "The shepherd's tree"): drawn by
     * {@code tree/shepherd}, growing up from a seedling; past its young look nothing but an axe ends it ({@code Forest.Tree#stays}).
     */
    public boolean isShepherd() {
        return form.equals("shepherd");
    }

    /**
     * A tree of cubes that grows up from a seedling (the shepherd's tree, the rocky steppe's corkwood and rock fig), or null:
     * past its young look nothing but an axe ends it ({@code Forest.Tree#stays}).
     */
    public @org.jetbrains.annotations.Nullable com.antcolonies.savanna.tree.cube.CubeKind cubes() {
        return CUBES.computeIfAbsent(form, f -> java.util.Optional.ofNullable(com.antcolonies.savanna.tree.cube.CubeKind.drawn(f))).orElse(null);
    }

    private static final java.util.Map<String, java.util.Optional<com.antcolonies.savanna.tree.cube.CubeKind>> CUBES = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The mopane of the red thornveld ({@code docs/plans/red-thornveld.md}, step 2): drawn by {@code tree/mopane} in whole
     * blocks, growing up from a seedling; past its young look nothing but an axe ends it, and its log lies for good.
     */
    public boolean isMopane() {
        return form.equals("mopane");
    }

    /** Whether it is made whole of quarter-block cubes ({@code tree/cube}). */
    public boolean isCubeWood() {
        return isLeadwood() || cubes() != null;
    }

    /** Whether a cut anywhere brings down what hung by it ({@code tree/cube/CubeChop}, {@code tree/mopane/MopaneChop}): the drylands' trees. */
    public boolean fallsByBoughs() {
        return isCubeWood() || isMopane();
    }

    /**
     * Whether termites and heart rot hollow its trunk: no kind today. A baobab hollows on its own; the new acacias'
     * hollows are off for now (the user's call, 2026-12-01, "lets just turn off the hollowing for now"), and today's
     * acacias, which had them, were taken out at the remake's step 8. The tree book's hollow marks wait on this.
     */
    public boolean hollowsOut() {
        return false;
    }

    /** Which of the two shapes a tree with this seed has (mixed by seed, about half each). */
    public Shape shapeFor(long seed) {
        return shapes.get(shapes.size() > 1 && new TreeRandom(seed * 31 + 17 + salt).next() >= 0.5 ? 1 : 0);
    }

    /**
     * Reads a kind from the mod's own files, once (kept by {@code TreePlacer.kind}). The game reads them here too: a
     * data pack cannot change a kind and {@code /reload} does not read it again (review R7-24); a number changed in the
     * file shows after the game is started again, on trees whose shapes are worked out from then on.
     */
    public static TreeKind load(String name) {
        String path = "/data/antcolonies/tree_kind/" + name + ".json";
        try (InputStream in = TreeKind.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalArgumentException("no tree kind file " + path);
            }
            return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
                    .getOrThrow(message -> new IllegalArgumentException(path + ": " + message));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
