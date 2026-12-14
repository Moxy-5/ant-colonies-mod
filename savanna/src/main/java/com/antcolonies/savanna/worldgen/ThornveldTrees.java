package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.ground.Turf;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.tree.Forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * The red thornveld's lone giants ({@code docs/plans/red-thornveld.md}, step 4; Neon's card: camel thorns scattered singly, towering over the
 * scrub, and a rare baobab on its apron of bare red earth): which tree stands where, worked out from the world's seed and the place alone. So
 * new land's structure ({@link GiantTreeStructure}, size {@code thornveld}) stands it, and the mopane groves round it, planned each on its
 * own, know to leave it room ({@link #outOfTheWay}).
 *
 * <p>One to every 96 by 96 blocks ({@code structure_set/thornveld_trees.json}), off the trails and the dust hollows, well inside the land. They are
 * what an eagle nests in, wild bees hang their comb from and a tree hole rots into: a mopane is too small for any of it. The
 * numbers are my picks.
 */
public final class ThornveldTrees {
    static final ResourceKey<StructureSet> SET = ResourceKey.create(Registries.STRUCTURE_SET,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "thornveld_trees"));
    /** The structure's size name. */
    static final String SIZE = "thornveld";
    /** How deep in the thornveld (blocks, {@link Drylands#intoThornveld}) the first stand: where the land round them is red all the way. */
    public static final int DEEP = 40;
    /** How far off a trail's edge a trunk stands (its crown may hang over the trail, high overhead), and off a dust hollow's middle in hollows' half widths. */
    private static final double OFF_TRAIL = 3.5, OFF_HOLLOW = 3.2, BAOBAB_OFF_TRAIL = 7;
    private static final int SPOTS = 12;
    /** How near their feet a mopane's foot may be (a mopane is at most 7 tall, a camel thorn's lowest boughs past its trunk 9 up: they may meet under its crown). */
    private static final int ROOM = 10, BAOBAB_ROOM = 15;
    /** The bare red apron under a baobab, trodden by all that comes for its shade and its fruit: how far it reaches on the whole (its trunk and roots take up to 8 of it), and how far its edge wanders. */
    public static final double APRON = 11.5, WANDERS = 1.6;
    /** The most the apron reaches out, in blocks. */
    static final int APRON_REACH = 14;

    private ThornveldTrees() {
    }

    /** A tree that will stand, if the ground at its place takes a trunk. */
    public record Giant(GiantTreeStructure.Pick pick, int x, int z) {
        private boolean near(int x, int z) {
            double room = baobab(pick.kind()) ? BAOBAB_ROOM : ROOM;
            return (x - this.x) * (x - this.x) + (z - this.z) * (z - this.z) < room * room;
        }
    }

    private static boolean baobab(String kind) {
        return TreePlacer.kind(kind).isBaobab();
    }

    /** The tree of one chunk of the grid, the land being {@code into} blocks inside the thornveld; null where none may stand. */
    static @Nullable Giant at(long seed, ChunkPos from, Drylands.Corners.Into into) {
        if (into.at(from.getMiddleBlockX(), from.getMiddleBlockZ()) < DEEP - 12) {
            return null;
        }
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(seed, from.x, from.z);
        GiantTreeStructure.Pick pick = GiantTreeStructure.pick(SIZE, random);
        for (int spot = 0; spot < SPOTS; spot++) {
            int x = from.getMinBlockX() + random.nextInt(16), z = from.getMinBlockZ() + random.nextInt(16);
            if (GrassFields.fromTrail(seed, x, z, 1) >= (baobab(pick.kind()) ? BAOBAB_OFF_TRAIL : OFF_TRAIL) && DryGround.hollow(seed, x, z) >= OFF_HOLLOW
                    && into.at(x, z) >= DEEP) {
                return new Giant(pick, x, z);
            }
        }
        return null;
    }

    /** The trees whose places lie within so many blocks of a spot (a square). */
    static List<Giant> near(RegistryAccess registries, long seed, int x, int z, int within, Drylands.Corners.Into into) {
        List<Giant> out = new ArrayList<>();
        if (registries.registryOrThrow(Registries.STRUCTURE_SET).get(SET) instanceof StructureSet set && set.placement() instanceof RandomSpreadStructurePlacement grid) {
            int wide = 16 * grid.spacing();
            for (int gx = Math.floorDiv(x - within, wide); gx <= Math.floorDiv(x + within, wide); gx++) {
                for (int gz = Math.floorDiv(z - within, wide); gz <= Math.floorDiv(z + within, wide); gz++) {
                    ChunkPos from = grid.getPotentialStructureChunk(seed, gx * grid.spacing(), gz * grid.spacing());
                    Giant tree = Math.abs(from.getMiddleBlockX() - x) <= within + 8 && Math.abs(from.getMiddleBlockZ() - z) <= within + 8 ? at(seed, from, into) : null;
                    if (tree != null && Math.abs(tree.x - x) <= within && Math.abs(tree.z - z) <= within) {
                        out.add(tree);
                    }
                }
            }
        }
        return out;
    }

    /** The land as the mopanes see it: closed to them round each of these trees. */
    static Drylands.Corners.Into outOfTheWay(List<Giant> giants, Drylands.Corners.Into into) {
        return giants.isEmpty() ? into : (x, z) -> giants.stream().anyMatch(g -> g.near(x, z)) ? 0 : into.at(x, z);
    }

    /** How far off a tree's foot the thorn bushes and the small finds keep: clear of a baobab's apron, else of the trunk. */
    public static int bare(String kind) {
        return baobab(kind) ? (int) Math.ceil(APRON + WANDERS / 2) + 2 : RaisinBushFeature.TREE_FOOT_CLEAR;
    }

    /**
     * Wears the turf round a baobab of the red thornveld down to its apron of red earth, the part of it inside {@code box}; no other tree has
     * one. Each column asks its own land (the foot's may lie in a chunk of new land that is not made yet); {@code anyLand}: none does.
     */
    static void apron(LevelAccessor level, String kind, BlockPos foot, BoundingBox box, boolean anyLand, int flags) {
        if (!baobab(kind)) {
            return;
        }
        for (int dx = -APRON_REACH; dx <= APRON_REACH; dx++) {
            for (int dz = -APRON_REACH; dz <= APRON_REACH; dz++) {
                int x = foot.getX() + dx, z = foot.getZ() + dz;
                double edge = APRON + WANDERS * (2 * DryGround.noise(foot.asLong(), x, z, 3.2, 640) - 1) + 0.8 * (DryGround.hash(foot.asLong(), x, z, 641) - 0.5);
                BlockPos at = new BlockPos(x, foot.getY(), z);
                if (Math.hypot(dx, dz) < edge && box.isInside(at) && (anyLand || level.getBiome(at).is(Drylands.RED_THORNVELD))) {
                    Turf.wear(level, at, GiantTreeStructure.MAX_UNEVEN,
                            (DryGround.hash(foot.asLong(), x, z, 642) < DryGround.PEBBLES ? GroundBlocks.RED_EARTH_PEBBLE : GroundBlocks.RED_EARTH).get().defaultBlockState(), flags);
                }
            }
        }
    }

    /**
     * The command's way in: stands the trees of the grid within {@code reach} blocks of a middle, as new land would on ground that is there; how many.
     */
    public static int byCommand(ServerLevel level, BlockPos middle, int reach, Drylands.Corners.Into into) {
        int stood = 0;
        for (Giant g : near(level.registryAccess(), level.getSeed(), middle.getX(), middle.getZ(), reach, into)) {
            stood += stand(level, g.pick, new BlockPos(g.x, middle.getY(), g.z)) != null ? 1 : 0;
        }
        return stood;
    }

    /** Any of them, or one of a kind, for the command and the tests. */
    public static GiantTreeStructure.Pick pick(RandomSource random, @Nullable String kind) {
        GiantTreeStructure.Pick pick;
        do {
            pick = GiantTreeStructure.pick(SIZE, random);
        } while (kind != null && !pick.kind().equals(kind));
        return pick;
    }

    /** Stands a tree in a column of a world that is there, its foot on the lowest ground round its trunk; null in water, or where a tree of the tree book stands in the way. */
    public static @Nullable BlockPos stand(ServerLevel level, GiantTreeStructure.Pick pick, BlockPos column) {
        TreePlacer.Ground ground = TreePlacer.ground(level, column);
        int round = (int) Math.ceil(TreePlacer.kind(pick.kind()).trunk().radius()), y = Integer.MAX_VALUE;
        for (int[] o : new int[][] {{0, 0}, {round, 0}, {-round, 0}, {0, round}, {0, -round}}) {
            int free = ground.freeY(column.getX() + o[0], column.getZ() + o[1]);
            if (!level.getFluidState(new BlockPos(column.getX() + o[0], free - 1, column.getZ() + o[1])).isEmpty()) {
                return null;
            }
            y = Math.min(y, free);
        }
        BlockPos foot = column.atY(y);
        if (Forest.get(level).near(foot, ROOM).stream().anyMatch(t -> Math.hypot(t.foot.getX() - foot.getX(), t.foot.getZ() - foot.getZ()) < ROOM)) {
            return null;
        }
        GiantTreePiece.put(level, pick, foot);
        return foot;
    }

    /** The command's: the aprons of the baobabs standing within {@code reach} blocks of a middle, worn after the ground is laid. */
    public static void aprons(ServerLevel level, BlockPos middle, int reach) {
        Forest.get(level).near(middle, reach).forEach(t -> apron(level, t.kind, t.foot, BoundingBox.infinite(), true, Block.UPDATE_CLIENTS));
    }
}
