package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.mopane.MopanePlacer;
import com.antcolonies.savanna.tree.mopane.MopaneShape;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Which mopanes stand where in the red thornveld ({@code docs/plans/red-thornveld.md}, step 2), asked of any land: new land as the
 * world's shape makes it ({@link MopaneGroveStructure}) or the ground round a player ({@code /antcolonies land mopane grove}, {@code
 * land thornveld}). One place for a grove in each square of the structure set's grid, nine in ten of them held: three to seven trees, each a
 * few blocks from another, their crowns just touching, their coats mixed; here and there a dead one or a little one growing up. They stand off
 * the trails and the dust hollows, so a trail winds past a grove or through it in the shade. Where a hollow lies near, the grove's first tree stands
 * right beside it, its trunk rubbed red by what bathes there. The numbers are my picks, the shares Neon's.
 */
public final class MopaneGroves {
    /** A grove's trees: from, to (fewer come to stand where the land has no room). */
    public static final int FEWEST = 3, MOST = 7;
    private static final double HELD = 0.9;
    /** No tree stands farther than this from its grove's middle; and it stands this much nearer that middle than any other grove's, so two groves' trees are at least as far apart. */
    public static final int SPREAD = 14, BETWEEN = 7;
    /** How far from another of its grove a tree stands: from, to; and no nearer than this to any (the browsed low ones: a block nearer). */
    private static final double NEXT_FROM = 5.5, NEXT_TO = 8.5, APART = 5.5;
    /** How deep in the thornveld (blocks, {@link Drylands#intoThornveld}) the first stand, browsed low ones only, and from where on all of them (Neon's edge). */
    public static final int FIRST = 14, WHOLE = 26;
    /** How far off a trail's edge a foot is: a crown may hang over the trail, high enough to walk under; a low one's leaves would shut it. */
    private static final double OFF_TRAIL = 1.5, LOW_OFF_TRAIL = 3.2;
    /** How far from a grove's middle a dust hollow draws its first tree, and how far off the hollow's middle that stands. */
    private static final int HOLLOW_NEAR = 12;
    private static final double BESIDE_FROM = 4.0, BESIDE_TO = 5.6;
    /** Of the trees this share is still growing up. */
    private static final double LITTLE = 0.1;
    private static final int TRIES = 14;

    private MopaneGroves() {
    }

    /** The grid's place from a chunk: its middle, how many trees it wants (0: none), and the dice that go on. */
    public record Place(ChunkPos from, int x, int z, int trees, RandomSource random) {
        private double to(int x, int z) {
            return Math.hypot(x - this.x, z - this.z);
        }
    }

    /** The place from a chunk of the grid, by its dice alone. */
    public static Place place(RandomSource random, ChunkPos from) {
        int x = from.getMinBlockX() + random.nextInt(16), z = from.getMinBlockZ() + random.nextInt(16);
        return new Place(from, x, z, random.nextDouble() < HELD ? FEWEST + random.nextInt(MOST - FEWEST + 1) : 0, random);
    }

    /** Of the places round this one, those with a grove that could have a tree in the way of one of this one's. */
    static List<Place> others(Place place, List<Place> round) {
        return round.stream().filter(o -> !o.from().equals(place.from()) && o.trees() > 0 && o.to(place.x(), place.z()) < 2 * SPREAD + BETWEEN).toList();
    }

    /** The trees of one grove; {@code others}: the groves round it ({@link #others}); {@code seed}: the world's, whose trails and hollows these are. */
    public static List<DeadGroves.Planned> plan(Place place, long seed, DeadGroves.Land land, List<Place> others) {
        RandomSource random = place.random();
        List<DeadGroves.Planned> out = new ArrayList<>();
        int[] hollow = DryGround.hollowNear(seed, place.x(), place.z(), HOLLOW_NEAR);
        for (int i = 0; i < place.trees(); i++) {
            for (int tries = 0; tries < TRIES; tries++) {
                boolean rubbed = i == 0 && hollow != null && tries < TRIES / 2;
                double way = random.nextDouble() * 2 * Math.PI, off = random.nextDouble();
                int x, z;
                if (rubbed) {
                    off = BESIDE_FROM + off * (BESIDE_TO - BESIDE_FROM);
                    x = hollow[0];
                    z = hollow[1];
                } else if (out.isEmpty()) { // (the first of them, or of those the land had room for)
                    off *= 0.7 * tries;
                    x = place.x();
                    z = place.z();
                } else {
                    off = NEXT_FROM + off * (NEXT_TO - NEXT_FROM);
                    BlockPos by = out.get(random.nextInt(out.size())).foot();
                    x = by.getX();
                    z = by.getZ();
                }
                DeadGroves.Planned tree = tree(random, seed, x + (int) Math.round(off * Math.cos(way)), z + (int) Math.round(off * Math.sin(way)), rubbed, land, place, others, out);
                if (tree != null) {
                    out.add(tree);
                    break;
                }
            }
        }
        return out.stream().map(MopaneGroves::withLitter).toList();
    }

    /** A mopane by the dice with its foot at a column, or null where it may not stand. */
    private static DeadGroves.@Nullable Planned tree(RandomSource random, long world, int x, int z, boolean rubbed, DeadGroves.Land land, Place place, List<Place> others,
            List<DeadGroves.Planned> standing) {
        if (place.to(x, z) > SPREAD || others.stream().anyMatch(o -> o.to(x, z) - place.to(x, z) < BETWEEN)) {
            return null;
        }
        double into = land.into(x, z);
        if (into < (rubbed ? WHOLE + 8 : FIRST)) { // (no hollow lies where the land is not red yet)
            return null;
        }
        long seed = random.nextLong() & 0xFFFFFFFFL;
        while (into < WHOLE && MopaneShape.form(seed) != MopaneShape.Form.SCRUB || rubbed && (MopaneShape.dead(seed) || MopaneShape.form(seed) == MopaneShape.Form.SCRUB)) {
            seed = random.nextLong() & 0xFFFFFFFFL;
        }
        boolean little = !rubbed && into >= WHOLE && random.nextDouble() < LITTLE, low = little || MopaneShape.form(seed) == MopaneShape.Form.SCRUB;
        for (DeadGroves.Planned o : standing) {
            if (Math.hypot(o.foot().getX() - x, o.foot().getZ() - z) < APART - (low ? 1 : 0)) {
                return null;
            }
        }
        double hollow = DryGround.hollow(world, x, z);
        if (GrassFields.fromTrail(world, x, z, DryGround.fade(world, x, z, into)) < (low ? LOW_OFF_TRAIL : OFF_TRAIL) || hollow < (rubbed ? 1.15 : low ? 2.2 : 1.7)) {
            return null;
        }
        BlockPos foot = foot(land, x, z);
        if (foot == null) {
            return null;
        }
        GiantTreeStructure.Pick pick = little ? new GiantTreeStructure.Pick(MopanePlacer.KIND, MopaneShape.growing(seed), Math.round(100 * (0.08 + 0.6 * random.nextDouble())) / 100.0, TreeStage.LIVING)
                : new GiantTreeStructure.Pick(MopanePlacer.KIND, rubbed ? MopaneShape.rubbed(seed) : seed, TreeShapes.GROWN, MopanePlacer.stands(seed));
        DeadGroves.Planned out = standing(pick, foot);
        return land.open(out.box()) ? out : null;
    }

    /** Where a mopane's foot stands over a column: on ground nearly level as far as its boughs reach, in no water; null elsewhere. */
    public static @Nullable BlockPos foot(DeadGroves.Land land, int x, int z) {
        int[] xs = {x, x + 2, x - 2, x, x}, zs = {z, z, z, z + 2, z - 2};
        land.ground().warm(xs, zs);
        int level = land.free(x, z);
        for (int i = 0; i < xs.length; i++) {
            int free = land.free(xs[i], zs[i]);
            if (free == Integer.MIN_VALUE || Math.abs(free - level) > 1) {
                return null;
            }
        }
        return new BlockPos(x, level, z);
    }

    /** A tree standing at a foot. */
    public static DeadGroves.Planned standing(GiantTreeStructure.Pick pick, BlockPos foot) {
        TreePlacer.Placed tree = TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
        BoundingBox box = tree.box(foot);
        return new DeadGroves.Planned(pick, foot, box, Math.max(Math.max(-tree.minX(), tree.maxX()), Math.max(-tree.minZ(), tree.maxZ())));
    }

    /** A tree that will stand, its box taking in its fallen leaves ({@link TreePlacer#madeGround} finds their ground once there is one). */
    private static DeadGroves.Planned withLitter(DeadGroves.Planned tree) {
        BoundingBox box = tree.box();
        int round = MopanePlacer.LITTER_TO;
        return new DeadGroves.Planned(tree.pick(), tree.foot(), box.encapsulate(new BoundingBox(tree.foot()).inflatedBy(round)), tree.reach());
    }
}
