package com.antcolonies.savanna.worldgen;

import javax.annotation.Nullable;

import com.antcolonies.savanna.animal.NestLane;
import com.antcolonies.savanna.block.EagleNestBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.TreeStage;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * New land's martial eagle nests (2026-11-30, {@code docs/plans/eagle-nest.md}): an eagle tree ({@link EagleHomes}) that
 * stands living gets a nest in its main fork, worked out from the tree's own blocks ({@link #site}) so every chunk the
 * tree crosses finds the same place; the chunk holding it puts it in, and each chunk clears the leaves in its part of
 * the bowl. One in four is half built (its pair building it); of the rest two in three are lined nests, one in three an
 * old one built up over the years (my picks).
 */
public final class EagleNests {
    /** One nest in this many is an old one (built to {@link EagleNestBlock#OLD}). */
    static final int OLD_ONE_IN = 3;
    /**
     * One nest in this many is half built, between these steps (2026-11-30 night, my picks), so a player can find a pair
     * building (otherwise building is seen only where a nest was broken).
     */
    static final int BUILDING_ONE_IN = 4, BUILDING_FROM = 4, BUILDING_TO = 24;
    /** The trunk is followed this far round its middle (blocks), and needs this many full wood blocks in a layer. */
    static final double TRUNK_REACH = 4.5;
    static final int TRUNK_LEAST = 2;
    private static final long NEST_DICE = 0x6A09E667F3BCC909L;

    private EagleNests() {
    }

    /**
     * Where its nest goes, from the foot (null: none): up the trunk from its foot, following its full wood round its
     * middle, to the last layer before it splits or ends (its fork); there, the lowest open cell (air or leaves) within a
     * block of its middle with wood under it, no wood in the two cells over it, and a way in from the side
     * ({@link NestLane}, the rule its eagle flies by); of those the one with the nearest mouth. What has no collision (a
     * new acacia's hanging thorns and wisps) is not in its way, as in the world (its eagle's {@code NestLane.Land}).
     */
    @Nullable
    public static BlockPos site(TreePlacer.Placed tree) {
        Long2ObjectOpenHashMap<BlockState> at = new Long2ObjectOpenHashMap<>(tree.size());
        int top = Integer.MIN_VALUE;
        for (int i = 0; i < tree.size(); i++) {
            if (tree.states()[i].getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) {
                continue;                                   // flown through
            }
            at.put(BlockPos.asLong(tree.xs()[i], tree.ys()[i], tree.zs()[i]), tree.states()[i]);
            top = Math.max(top, tree.ys()[i]);
        }
        double cx = 0, cz = 0;
        int fork = -1;
        for (int y = 1; y <= top; y++) {
            java.util.List<int[]> layer = new java.util.ArrayList<>();
            for (int x = (int) Math.floor(cx - TRUNK_REACH); x <= Math.ceil(cx + TRUNK_REACH); x++) {
                for (int z = (int) Math.floor(cz - TRUNK_REACH); z <= Math.ceil(cz + TRUNK_REACH); z++) {
                    if ((x - cx) * (x - cx) + (z - cz) * (z - cz) <= TRUNK_REACH * TRUNK_REACH && fullWood(at.get(BlockPos.asLong(x, y, z)))) {
                        layer.add(new int[] {x, z});
                    }
                }
            }
            if (layer.size() < TRUNK_LEAST || pieces(layer) > 1) {
                break;                                      // the trunk ends or splits here: its fork is the layer under
            }
            double sx = 0, sz = 0;
            for (int[] b : layer) {
                sx += b[0];
                sz += b[1];
            }
            cx = sx / layer.size();
            cz = sz / layer.size();
            fork = y;
        }
        if (fork < 4) {
            return null;                                    // no trunk worth the name
        }
        BlockPos best = null;
        double bestLane = Double.MAX_VALUE;
        final int treeTop = top;
        for (int y = fork + 1; y <= fork + 3 && best == null; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int x = (int) Math.round(cx) + dx, z = (int) Math.round(cz) + dz;
                    BlockState here = at.get(BlockPos.asLong(x, y, z)), under = at.get(BlockPos.asLong(x, y - 1, z));
                    if (wood(here) || !wood(under) || wood(at.get(BlockPos.asLong(x, y + 1, z))) || wood(at.get(BlockPos.asLong(x, y + 2, z)))) {
                        continue;
                    }
                    NestLane.Lane lane = NestLane.find(land(at, treeTop, x, y, z), x, y, z);
                    if (lane != null && lane.mouth() < bestLane) {
                        bestLane = lane.mouth();
                        best = new BlockPos(x, y, z);
                    }
                }
            }
        }
        return best;
    }

    /**
     * The tree as the way-in rule sees it round a nest at x0, y0, z0: any of its blocks is in the way, but for the leaves
     * of the nest's bowl (cleared when the nest goes in, {@link #put}); open sky is nothing of the tree from there up.
     */
    private static NestLane.Land land(Long2ObjectOpenHashMap<BlockState> at, int top, int x0, int y0, int z0) {
        return new NestLane.Land() {
            @Override
            public boolean solid(int x, int y, int z) {
                BlockState s = at.get(BlockPos.asLong(x, y, z));
                return s != null && (wood(s) || Math.abs(x - x0) > 1 || Math.abs(z - z0) > 1 || y < y0 || y > y0 + 2);
            }

            @Override
            public boolean skyOver(int x, int y, int z) {
                for (int up = y; up <= top; up++) {
                    if (at.containsKey(BlockPos.asLong(x, up, z))) {
                        return false;
                    }
                }
                return true;
            }
        };
    }

    /** How many separate pieces a layer's cells make (side by side counts as one piece). */
    private static int pieces(java.util.List<int[]> cells) {
        java.util.Set<Long> left = new java.util.HashSet<>();
        for (int[] c : cells) {
            left.add(BlockPos.asLong(c[0], 0, c[1]));
        }
        int pieces = 0;
        java.util.ArrayDeque<Long> todo = new java.util.ArrayDeque<>();
        while (!left.isEmpty()) {
            pieces++;
            Long first = left.iterator().next();
            left.remove(first);
            todo.add(first);
            while (!todo.isEmpty()) {
                long k = todo.poll();
                int x = BlockPos.getX(k), z = BlockPos.getZ(k);
                for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    long n = BlockPos.asLong(x + d[0], 0, z + d[1]);
                    if (left.remove(n)) {
                        todo.add(n);
                    }
                }
            }
        }
        return pieces;
    }

    /**
     * A tree's wood a block thick all round (its trunk, a big limb; not a branch pipe): told by its block's kind as well
     * as its tags (a tree's shape is worked out before the world's tags are there, and in unit tests).
     */
    public static boolean fullWood(@Nullable BlockState s) {
        return s != null && (s.getBlock() instanceof RotatedPillarBlock || s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaTrunkBlock
                || s.is(TreeBlocks.TREE_WOOD) || s.is(BlockTags.LOGS))
                && !(s.getBlock() instanceof PipeBlock) && !(s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock);
    }

    /** Any of a tree's wood (a branch pipe and a new acacia's limb block too). */
    public static boolean wood(@Nullable BlockState s) {
        return s != null && (fullWood(s) || s.getBlock() instanceof PipeBlock || s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock);
    }

    /** What new land's nest holds (my picks, a third each, so nests found are at every point of their year). */
    enum Holds { EGG, CHICK, NOTHING }

    static Holds holds(BlockPos foot) {
        if (build(foot) < EagleNestBlock.LINED) {
            return Holds.NOTHING;                           // (a half-built nest: no egg yet)
        }
        return Holds.values()[RandomSource.create(foot.asLong() ^ NEST_DICE ^ 0x5DEECE66DL).nextInt(3)];
    }

    /**
     * New land's nest holds an egg laid up to 3 days ago, a chick of any age, or nothing yet ({@link #holds}); the pair
     * ({@link EagleHomes}) is laid knowing which.
     */
    private static void fill(WorldGenLevel level, BlockPos nest, BlockPos foot) {
        RandomSource dice = RandomSource.create(foot.asLong() ^ NEST_DICE ^ 0x2545F4914F6CDD1DL);
        var kind = com.antcolonies.savanna.registry.SavannaEntities.MARTIAL_EAGLE.get();
        switch (holds(foot)) {
            case EGG -> {
                BlockState n = level.getBlockState(nest);
                BlockPos at = nest.above();
                level.setBlock(at, SavannaBlocks.EAGLE_EGG.get().defaultBlockState()
                        .setValue(com.antcolonies.savanna.block.EagleEggBlock.LOW, EagleNestBlock.lowCup(n)), Block.UPDATE_CLIENTS);
                if (level.getBlockEntity(at) instanceof com.antcolonies.animal.EggClutchBlockEntity clutch) {
                    long hatch = com.antcolonies.animal.AnimalLives.get(kind).hatchTicks();
                    clutch.lay(kind, 1, level.getLevel().getGameTime() - (long) (dice.nextDouble() * 0.75 * hatch));
                }
            }
            case CHICK -> {
                var numbers = com.antcolonies.animal.AnimalLives.get(com.antcolonies.savanna.registry.SavannaEntities.MARTIAL_EAGLE_CHICK.get());
                com.antcolonies.savanna.animal.MartialEagleChickEntity.setDown(level, nest, (int) (dice.nextDouble() * 0.9 * numbers.grownAge()), dice);
            }
            case NOTHING -> {
            }
        }
    }

    /** How far this giant tree's nest is built: half built, an old one or a lined one. */
    static int build(BlockPos foot) {
        RandomSource dice = RandomSource.create(foot.asLong() ^ NEST_DICE);
        boolean old = dice.nextInt(OLD_ONE_IN) == 0;
        if (dice.nextInt(BUILDING_ONE_IN) == 0) {
            return BUILDING_FROM + dice.nextInt(BUILDING_TO - BUILDING_FROM + 1);
        }
        return old ? EagleNestBlock.OLD : EagleNestBlock.LINED;
    }

    /**
     * Puts in its part of this eagle tree's nest (the chunk being made, {@code box}): the nest where its cell is in it,
     * and the leaves of the bowl (the 3 x 3 cells round the nest and the two layers over them) where they are in it.
     * Returns the nest's place in the world (whichever chunk holds it), or null if the tree has none.
     */
    @Nullable
    static BlockPos lay(WorldGenLevel level, GiantTreeStructure.Pick pick, TreePlacer.Placed tree, BlockPos foot, BoundingBox box) {
        if (pick.stage() != TreeStage.LIVING || tree.lying() != null || !EagleHomes.hasEagle(foot)) {
            return null;
        }
        BlockPos site = site(tree);
        if (site == null) {
            return null;
        }
        BlockPos nest = foot.offset(site);
        if (put(level, nest, box, build(foot))) {
            fill(level, nest, foot);
        }
        return nest;
    }

    /**
     * The nest's own part (the chunk being made, {@code box}): the leaves of its bowl cleared (the 3 x 3 cells round it
     * and the two layers over them), the nest built this far put in if its cell is in the box. Whether it put the nest.
     */
    private static boolean put(LevelAccessor level, BlockPos nest, BoundingBox box, int build) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    p.setWithOffset(nest, dx, dy, dz);
                    if (box.isInside(p) && level.getBlockState(p).is(TreeBlocks.TREE_LEAVES)) {
                        level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        if (!box.isInside(nest)) {
            return false;
        }
        BlockState there = level.getBlockState(nest);
        if (!(there.isAir() || there.is(TreeBlocks.TREE_LEAVES) || there.canBeReplaced())) {
            return false;
        }
        level.setBlock(nest, SavannaBlocks.EAGLE_EYRIE.get().defaultBlockState().setValue(EagleNestBlock.BUILD, build), Block.UPDATE_CLIENTS);
        return true;
    }

    /**
     * Whether this cell is in an eagle nest's bowl (the 3 x 3 cells round a nest, its own row and the two over it), where
     * the tree's leaves never grow back once the nest is there (TreePlacer#grow).
     */
    public static boolean inBowl(LevelAccessor level, BlockPos pos) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (level.getBlockState(p.setWithOffset(pos, dx, -dy, dz)).getBlock() instanceof EagleNestBlock) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * A placed tree's nest put in whole, empty, built this far (game tests and films; the tree already put in at
     * {@code foot}). Its place, or null if the tree has none.
     */
    @Nullable
    public static BlockPos putEmpty(LevelAccessor level, TreePlacer.Placed tree, BlockPos foot, int build) {
        BlockPos site = site(tree);
        if (site == null) {
            return null;
        }
        BlockPos nest = foot.offset(site);
        return put(level, nest, BoundingBox.fromCorners(nest.offset(-1, 0, -1), nest.offset(1, 2, 1)), build) ? nest : null;
    }
}
