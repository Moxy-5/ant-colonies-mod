package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.LeadwoodLimbBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.tree.leadwood.LeadwoodPlacer;
import com.antcolonies.savanna.tree.leadwood.LeadwoodShape;
import com.antcolonies.savanna.tree.leadwood.LeadwoodShape.Form;
import com.mojang.serialization.Codec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * The dead forest of the deadwood flats put into the world ({@link DeadForest} says which trees stand where), once for each
 * chunk after its ground, dried pans and boulders and before the bones, the stumps, the dust and the last grass, which all lie by
 * what stands. None on a pan or close by it, in an old river's bed, on a termite mound's place, or where the ground
 * steps more than a block under the trunk or has a cave's mouth in it.
 *
 * <p>The trees are in no tree book: nothing ever happens to them, and the book is written whole at every save. The lowest block
 * of a standing one's trunk keeps the tree's seed ({@link AcaciaLimbBlockEntity#treeHere}); the first chop (or blast) at any of its
 * wood writes it into the book ({@link #wake}), and from then on it loses its boughs and falls as any other. A trunk that lies goes into none.
 */
public class DeadForestFeature extends Feature<NoneFeatureConfiguration> {
    /** Trees keep this far off a dried pan's floor, and their feet so far off a termite mound's middle. */
    private static final int OFF_PAN = 2, OFF_MOUND = TermiteMoundStructure.CLEAR + 5;
    /** No wood of a tree lies farther than this from its foot, sideways (an old giant's longest bough). */
    public static final int FARTHEST = 12;
    /** Curls of shed bark round a tree's foot, at most, and how far off; one tree in so many has an old stump by it, so far off (my picks). */
    private static final int CURLS = 2, STUMP_ONE_IN = 8;
    /** The most broken boughs under a tree, and how far out they lie. */
    private static final int BOUGHS = 2;
    private static final double BOUGH_FROM = 2, BOUGH_TO = 4.5;
    /** How much of a lying trunk the ground must hold: the rest of it may hang over ground one block lower. */
    private static final double HELD = 0.6;

    public DeadForestFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int cx = context.origin().getX() >> 4, cz = context.origin().getZ() >> 4;
        Drylands.Corners into = Drylands.Corners.intoFlats(level.getLevel().getChunkSource().randomState().sampler(), cx << 4, cz << 4);
        if (into.most() < DeadForest.FIRST) {
            return false;
        }
        long start = System.nanoTime();
        int trees = DeadForest.plant(level.getSeed(), cx, cz, new Stands(level, newLand(level, cx, cz, into)));
        com.antcolonies.debug.Perf.newLand(com.antcolonies.debug.Perf.NewLand.PLACING, System.nanoTime() - start);
        return trees > 0;
    }

    /** New land: how far inside the flats a column of this chunk lies, 0 where the land is kept open. Asked of the world's noise alone, since the chunks round this one may not be made yet. */
    private static Drylands.Corners.Into newLand(WorldGenLevel level, int cx, int cz, Drylands.Corners into) {
        var source = level.getLevel().getChunkSource();
        var biomes = source.getGenerator().getBiomeSource();
        var sampler = source.randomState().sampler();
        List<DriedPan.Plan> pans = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (PanSites.wet(biomes, sampler, level.getSeed(), cx + dx, cz + dz)) {
                    return (x, z) -> 0; // (its water may come after this chunk)
                }
                DriedPan.Plan pan = DriedPan.site(source.getGenerator(), source.randomState(), level.getLevel(), level.getSeed(), cx + dx, cz + dz);
                if (pan != null) {
                    pans.add(pan);
                }
            }
        }
        var river = RiverBends.weirdness(sampler);
        List<int[]> mounds = into.least() < DryGround.FADE + OFF_MOUND ? RaisinBushFeature.near(level, cx << 4, cz << 4).mounds() : List.of(); // (none deeper in, MoundPlaces)
        return (x, z) -> {
            double here = into.at(x - (cx << 4), z - (cz << 4));
            if (here < DeadForest.FIRST || !SiteBiomes.at(biomes, sampler, x, z).is(Drylands.DEADWOOD_FLATS)
                    || Math.abs(RiverBends.read(river, x, z, 16).offset()) < DeadForest.BED
                    || mounds.stream().anyMatch(m -> m[2] != 0 && Math.hypot(m[0] - x, m[1] - z) < OFF_MOUND)) {
                return 0;
            }
            for (DriedPan.Plan pan : pans) {
                for (int dx = -OFF_PAN; dx <= OFF_PAN; dx++) {
                    for (int dz = -OFF_PAN; dz <= OFF_PAN; dz++) {
                        if (pan.floor().containsKey(BlockPos.asLong(x + dx, 0, z + dz))) {
                            return 0;
                        }
                    }
                }
            }
            return here;
        };
    }

    /** The command's and the tests' way in: plants a chunk's trees as new land has them, on ground that is there, its dried pans dug; how many. {@code into} says how far inside the flats a column lies, 0 where none may stand. */
    public static int byCommand(WorldGenLevel level, int cx, int cz, Drylands.Corners.Into into) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        return DeadForest.plant(level.getSeed(), cx, cz, new Stands(level, (x, z) -> {
            for (int dx = -OFF_PAN; dx <= OFF_PAN; dx++) {
                for (int dz = -OFF_PAN; dz <= OFF_PAN; dz++) {
                    int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x + dx, z + dz) - 1; // (the floor, or a bone on it)
                    if (GroundBlocks.driedPan(level.getBlockState(at.set(x + dx, top, z + dz))) || GroundBlocks.driedPan(level.getBlockState(at.move(0, -1, 0)))) {
                        return 0;
                    }
                }
            }
            return into.at(x, z);
        }));
    }

    /** The trees as they are put down one by one on a land's ground. */
    private record Stands(WorldGenLevel level, Drylands.Corners.Into into) implements DeadForest.Site {
        @Override
        public double into(int x, int z) {
            return into.at(x, z);
        }

        @Override
        public boolean stand(long tree, int x, int z) {
            return DeadForestFeature.stand(level, tree, x, z) != null;
        }
    }

    // ---------------------------------------------------------------- one tree

    /** Stands (or lays) a leadwood with its foot at a column, what lies round it too; its foot, or null where the ground will not have it. */
    public static @Nullable BlockPos stand(WorldGenLevel level, long tree, int x, int z) {
        boolean lies = LeadwoodShape.form(tree) == Form.TRUNK;
        TreePlacer.Placed shape = shape(tree);
        BlockPos foot = lies ? lies(level, shape, x, z) : stands(level, shape, LeadwoodShape.form(tree) == Form.GIANT ? 2 : 1, x, z);
        if (foot != null) {
            put(level, tree, shape, foot);
            strew(level, tree, foot);
        }
        return foot;
    }

    /** The tree of a seed as the forest has it: standing (its shape kept a while: a blast asks for it once a block), or the trunk lying. */
    public static TreePlacer.Placed shape(long tree) {
        return LeadwoodShape.form(tree) == Form.TRUNK ? LeadwoodPlacer.trunk(tree) : TreePlacer.placed(LeadwoodPlacer.KIND, tree, 1, TreeStage.SHED);
    }

    /** The foot of a standing tree at a column, on the lowest ground round its trunk; null where that steps more than a block within {@code round}, or something is in the way low down. */
    private static @Nullable BlockPos stands(WorldGenLevel level, TreePlacer.Placed shape, int round, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int dx = -round; dx <= round; dx++) {
            for (int dz = -round; dz <= round; dz++) {
                if (dx * dx + dz * dz > round * round) {
                    continue;
                }
                int ground = DryGroundFeature.grassTop(level, at, x + dx, z + dz);
                if (ground == Integer.MIN_VALUE || !TreePlacer.isOpen(level.getBlockState(at.set(x + dx, ground + 1, z + dz)))) {
                    return null;
                }
                low = Math.min(low, ground);
                high = Math.max(high, ground);
            }
        }
        BlockPos foot = new BlockPos(x, low + 1, z);
        return high - low <= 1 && clear(level, shape, foot, high, true) ? foot : null;
    }

    /**
     * Where a lying trunk rests with its middle over a column: it stays one straight beam on the highest ground under it, held
     * along {@link #HELD} of its length or more, so that with the rest an end of it hangs over a step a block down, or its middle over
     * a dip. Null where no ground holds it so.
     */
    private static @Nullable BlockPos lies(WorldGenLevel level, TreePlacer.Placed trunk, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int high = Integer.MIN_VALUE, low = Integer.MAX_VALUE, held = 0, under = 0;
        for (int i = 0; i < trunk.size(); i++) {
            if (trunk.ys()[i] != 0) {
                continue;
            }
            int ground = DryGroundFeature.grassTop(level, at, x + trunk.xs()[i], z + trunk.zs()[i]);
            held = ground > high ? 1 : ground == high ? held + 1 : held;
            high = Math.max(high, ground);
            low = Math.min(low, ground);
            under++;
        }
        BlockPos foot = new BlockPos(x, high + 1, z);
        return low != Integer.MIN_VALUE && high - low <= 1 && held >= HELD * under && clear(level, trunk, foot, high, false) ? foot : null;
    }

    /** Whether nothing is in the way of a tree's wood up to two blocks over its foot: only plants, the ground on its uphill side, and ({@code across}) another dead tree's boughs, which grow through it. */
    private static boolean clear(WorldGenLevel level, TreePlacer.Placed shape, BlockPos foot, int high, boolean across) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < shape.size(); i++) {
            if (shape.ys()[i] > 2) {
                continue;
            }
            at.setWithOffset(foot, shape.xs()[i], shape.ys()[i], shape.zs()[i]);
            BlockState there = level.getBlockState(at);
            if (!TreePlacer.isOpen(there) && !(across && there.getBlock() instanceof LeadwoodLimbBlock) && !(at.getY() <= high && TreePlacer.isSoil(there))) {
                return false;
            }
        }
        return true;
    }

    /** Puts a tree's blocks down, a block two trees share with the wood of both; a standing one's lowest trunk block keeps its seed. */
    private static void put(WorldGenLevel level, long tree, TreePlacer.Placed shape, BlockPos foot) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int keeps = Integer.MAX_VALUE;
        for (int i = 0; i < shape.size(); i++) {
            at.setWithOffset(foot, shape.xs()[i], shape.ys()[i], shape.zs()[i]);
            BlockState there = level.getBlockState(at);
            LimbCubes cubes = shape.cubesAt(i);
            if (there.getBlock() instanceof LeadwoodLimbBlock) {
                cubes = level.getBlockEntity(at) instanceof AcaciaLimbBlockEntity be ? be.cubes().with(cubes) : cubes;
            } else if (!TreePlacer.isOpen(there)) {
                continue;
            } else if (there.getBlock() instanceof DoublePlantBlock) { // (its other half with it)
                level.setBlock(there.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER ? at.above() : at.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(at, shape.states()[i], Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(at) instanceof AcaciaLimbBlockEntity be) {
                be.setCubes(cubes);
            }
            if (shape.xs()[i] == 0 && shape.zs()[i] == 0) {
                keeps = Math.min(keeps, shape.ys()[i]);
            }
        }
        if (LeadwoodShape.form(tree) != Form.TRUNK && keeps < Integer.MAX_VALUE && level.getBlockEntity(foot.above(keeps)) instanceof AcaciaLimbBlockEntity be) {
            be.keepTree(tree, keeps);
        }
    }

    /** The bark shed round a tree's foot, boughs broken off it, at times the stump of one long gone; none round a slim pole. */
    private static void strew(WorldGenLevel level, long tree, BlockPos foot) {
        if (LeadwoodShape.form(tree) == Form.POLE) {
            return;
        }
        RandomSource random = RandomSource.create(tree * 0x9E3779B97F4A7C15L);
        for (int i = random.nextInt(CURLS + 1); i > 0; i--) {
            drop(level, random, foot, 1.5, 3, LeadwoodBlocks.BARK_CURLS.get().defaultBlockState());
        }
        if (random.nextInt(STUMP_ONE_IN) == 0) {
            drop(level, random, foot, 4, 8, LeadwoodBlocks.DEAD_STUMP.get().defaultBlockState());
        }
        for (int i = random.nextInt(BOUGHS + 1); i > 0; i--) {
            drop(level, random, foot, BOUGH_FROM, BOUGH_TO, LeadwoodBlocks.BROKEN_BOUGH.get().defaultBlockState());
        }
    }

    private static void drop(WorldGenLevel level, RandomSource random, BlockPos foot, double from, double to, BlockState what) {
        double way = random.nextDouble() * 2 * Math.PI, off = Mth.nextDouble(random, from, to);
        int x = foot.getX() + (int) Math.round(Math.cos(way) * off), z = foot.getZ() + (int) Math.round(Math.sin(way) * off), ground = BonesFeature.bare(level, x, z);
        if (ground != Integer.MIN_VALUE) {
            level.setBlock(new BlockPos(x, ground + 1, z), what, Block.UPDATE_CLIENTS);
        }
    }

    // ---------------------------------------------------------------- the axe

    /** Every standing tree of the forest that is in no tree book yet, its foot within so many blocks of a place (sideways, loaded land): its foot and the block that keeps its seed. */
    private static void round(ServerLevel level, BlockPos pos, int far, BiConsumer<BlockPos, AcaciaLimbBlockEntity> each) {
        for (int cx = pos.getX() - far >> 4; cx <= pos.getX() + far >> 4; cx++) {
            for (int cz = pos.getZ() - far >> 4; cz <= pos.getZ() + far >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
                    BlockPos foot = be instanceof AcaciaLimbBlockEntity limb ? limb.treeHere() : null;
                    if (foot != null && Math.abs(foot.getX() - pos.getX()) <= far && Math.abs(foot.getZ() - pos.getZ()) <= far) {
                        each.accept(foot, (AcaciaLimbBlockEntity) be);
                    }
                }
            }
        }
    }

    /** A block of dead wood is about to be broken: the forest's tree it belongs to (two, where their boughs cross in it) goes into the tree book. */
    public static void wake(ServerLevel level, BlockPos pos) {
        round(level, pos, FARTHEST, (foot, keeper) -> {
            TreePlacer.Placed shape = shape(keeper.treeSeed());
            int dx = pos.getX() - foot.getX(), dy = pos.getY() - foot.getY(), dz = pos.getZ() - foot.getZ();
            for (int i = 0; i < shape.size(); i++) {
                if (shape.xs()[i] == dx && shape.ys()[i] == dy && shape.zs()[i] == dz) {
                    enter(level, foot, keeper);
                    return;
                }
            }
        });
    }

    /** The command's and the tests': the forest's tree nearest a place goes into the tree book. */
    public static void wakeNearest(ServerLevel level, BlockPos pos, int far) {
        BlockPos[] nearest = {null};
        AcaciaLimbBlockEntity[] its = {null};
        round(level, pos, far, (foot, keeper) -> {
            if (nearest[0] == null || foot.distSqr(pos) < nearest[0].distSqr(pos)) {
                nearest[0] = foot;
                its[0] = keeper;
            }
        });
        if (nearest[0] != null) {
            enter(level, nearest[0], its[0]);
        }
    }

    /** Into the tree book as a big dead tree of new land, its shape the one that stands there; the block keeps its seed no more (what is left of it later is no new tree). */
    private static void enter(ServerLevel level, BlockPos foot, AcaciaLimbBlockEntity keeper) {
        Forest.get(level).add(new Forest.Tree(LeadwoodPlacer.KIND, foot, keeper.treeSeed(), 1, TreeStage.SHED, TreeLife.shapeAge(1), Forest.today(level)));
        keeper.keepTree(0, 0);
    }

    /** Whether any dead wood stands or lies within so many blocks of a place (sideways). */
    public static boolean woodNear(ServerLevel level, BlockPos pos, int far) {
        for (int cx = pos.getX() - far >> 4; cx <= pos.getX() + far >> 4; cx++) {
            for (int cz = pos.getZ() - far >> 4; cz <= pos.getZ() + far >> 4; cz++) {
                if (level.getChunk(cx, cz).getBlockEntities().values().stream().anyMatch(be -> be.getBlockState().getBlock() instanceof LeadwoodLimbBlock)) {
                    return true;
                }
            }
        }
        return false;
    }
}
