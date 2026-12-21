package com.antcolonies.savanna.tree;

import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.block.EagleStickBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The small dead sticks under the acacias (2026-11-30 night, {@code docs/plans/eagle-nest.md} step 4; my picks): termite
 * food and the martial eagles' nest sticks ({@link EagleStickBlock}). A grown umbrella or camel thorn has
 * {@link #LAID_FEWEST} to {@link #LAID_MOST} lying round it in new land, and drops one a day with a chance from
 * {@link #JUST_GROWN} to {@link #ANCIENT} (the days a tree lives, as its branches, {@link BranchShedding}), until
 * {@link #MOST_ROUND} lie round it. Real acacias shed twigs all the time and the wind carries them past the crown: they
 * lie out to a quarter past the crown's edge, and under open sky wherever a spot is found ({@link #OPEN_TRIES}), where an
 * eagle can drop down to take one (review R13-15: dropped anywhere, about six in ten lay under the crown out of the eagles'
 * reach, and once {@link #MOST_ROUND} lay there no more fell). As many lie and drop as before, and the termites find a stick
 * in the open and one under a crown alike ({@code FoodStore}), so their food is the same.
 * Balance (the eagle's stick reach is its range, 64 blocks: about 2 to 4 grown acacias, 12 to 24 sticks): a half-built
 * nest's sticks are found in about a day, a nest built again from nothing in two or three.
 */
public final class GroundSticks {
    /** Sticks round a grown acacia in new land. */
    static final int LAID_FEWEST = 3, LAID_MOST = 6;
    /** At most this many lie round one tree before no more drop. */
    public static final int MOST_ROUND = 6;
    /** The chance a day of a just-grown and of an ancient acacia dropping a stick. */
    static final double JUST_GROWN = 0.5, ANCIENT = 1.0;
    /** They lie from just off the trunk out to this much of the crown's reach (past its edge). */
    static final double OUT = 1.25;
    /**
     * Spots tried for one under open sky before a stick lies anywhere (measured over 48 grown trees: 34 to 43 percent of the
     * spots are open, 27 at the closest tree, so 1 stick in 2000 there finds none).
     */
    private static final int OPEN_TRIES = 24;
    /** How far above and below the foot sticks are counted (the ground may slope). */
    private static final int COUNT_DEPTH = 6;
    private static final long STICK_DICE = 0x3C6EF372FE94F82BL;

    private GroundSticks() {
    }

    /** Whether this kind of tree drops sticks: the acacias (umbrella and camel thorns). */
    public static boolean drops(String kind) {
        return kind.equals("umbrella_thorn_v2") || kind.equals("camel_thorn_v2");
    }

    /** The chance a day of a living acacia this old dropping a stick (none before it is grown). */
    public static double chance(double age) {
        if (age < TreeShapes.GROWN) {
            return 0;
        }
        return JUST_GROWN + (ANCIENT - JUST_GROWN) * TreeLife.old(age);
    }

    /** How far its sticks lie from its trunk at most: its crown's reach and a quarter. */
    static double reach(TreePlacer.Placed tree) {
        return OUT * Math.max(Math.max(-tree.minX(), tree.maxX()), Math.max(-tree.minZ(), tree.maxZ()));
    }

    /**
     * New land: the sticks round a grown living acacia, the part of them in the chunk being made ({@code box}), each on
     * the land as the world's shape makes it ({@code ground}), out from under its crown if it can; the same places from
     * every chunk (dice from its foot).
     */
    public static void lay(LevelAccessor level, String kind, double age, TreePlacer.Placed tree, BlockPos foot, BoundingBox box,
            TreePlacer.Ground ground, double trunk) {
        if (!drops(kind) || age < TreeShapes.GROWN) {
            return;
        }
        RandomSource dice = RandomSource.create(foot.asLong() ^ STICK_DICE);
        int count = LAID_FEWEST + dice.nextInt(LAID_MOST - LAID_FEWEST + 1);
        double out = reach(tree);
        // (read from the tree's shape, not the land, so every chunk picks the same spots)
        LongOpenHashSet covered = new LongOpenHashSet();
        for (int i = 0; i < tree.size(); i++) {
            if (tree.ys()[i] >= 0) {
                covered.add(ChunkPos.asLong(tree.xs()[i], tree.zs()[i]));
            }
        }
        for (int i = 0; i < count; i++) {
            int dx, dz, tries = 0;
            do {
                double a = dice.nextDouble() * Math.PI * 2.0, d = trunk + 1.0 + dice.nextDouble() * Math.max(1.0, out - trunk - 1.0);
                dx = (int) Math.round(Math.cos(a) * d);
                dz = (int) Math.round(Math.sin(a) * d);
            } while (++tries < OPEN_TRIES && covered.contains(ChunkPos.asLong(dx, dz)));
            int x = foot.getX() + dx, z = foot.getZ() + dz;
            var state = EagleStickBlock.dropped(SavannaBlocks.EAGLE_STICK.get(), dice);   // (rolled for every stick: the same dice from every chunk)
            if (!box.isInside(x, box.minY(), z)) {
                continue;
            }
            BlockPos at = new BlockPos(x, ground.freeY(x, z), z);
            if (box.isInside(at) && EagleStickBlock.fits(level, at)) {
                level.setBlock(at, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * A day's stick off the living acacia standing as {@code now} at {@code foot}: onto the ground at a spot out to its
     * reach, under open sky if one is found, else under its crown. True if one fell. Public for the tests.
     */
    public static boolean drop(ServerLevel level, BlockPos foot, TreePlacer.Placed now, java.util.Random dice, double trunk) {
        double out = reach(now);
        for (int tries = 0; tries < OPEN_TRIES + 6; tries++) {
            double a = dice.nextDouble() * Math.PI * 2.0, d = trunk + 1.0 + dice.nextDouble() * Math.max(1.0, out - trunk - 1.0);
            int x = foot.getX() + (int) Math.round(Math.cos(a) * d), z = foot.getZ() + (int) Math.round(Math.sin(a) * d);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, foot.getY() + now.maxY() + 1, z);
            if (!LandReady.at(level, p)) {
                continue;
            }
            // down from over the crown, through its leaves, twigs and the air, to the first cell on the ground under it
            int bottom = foot.getY() - COUNT_DEPTH - 8;
            while (p.getY() > bottom && !onGround(level, p)) {
                var s = level.getBlockState(p);
                if (!TreePlacer.isOpen(s) && !tree(s)) {
                    break;                                  // something solid in the way (its trunk, a limb, a rock)
                }
                p.move(net.minecraft.core.Direction.DOWN);
            }
            if (p.getY() > bottom && onGround(level, p) && (tries >= OPEN_TRIES || underOpenSky(level, p))) {
                level.setBlock(p, EagleStickBlock.dropped(SavannaBlocks.EAGLE_STICK.get(), RandomSource.create(dice.nextLong())), Block.UPDATE_ALL);
                return true;
            }
        }
        return false;
    }

    /** Whether a stick lying here is the top of its column, as an eagle looks for one ({@code animal/EagleMind}). */
    private static boolean underOpenSky(LevelAccessor level, BlockPos p) {
        return level.getHeight(Heightmap.Types.WORLD_SURFACE, p.getX(), p.getZ()) <= p.getY() + 1;
    }

    /** A cell a stick lies in: open, on solid ground that is not the tree (its leaves, twigs or wood). */
    private static boolean onGround(LevelAccessor level, BlockPos p) {
        return EagleStickBlock.fits(level, p) && !tree(level.getBlockState(p.below()));
    }

    /** A tree's leaves, thin branch or wood (a new acacia's limb blocks and hanging thorns too). */
    private static boolean tree(net.minecraft.world.level.block.state.BlockState s) {
        return s.is(com.antcolonies.savanna.registry.TreeBlocks.TREE_LEAVES) || s.is(com.antcolonies.savanna.registry.TreeBlocks.TREE_WOOD)
                || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.LOGS)
                || s.getBlock() instanceof com.antcolonies.savanna.block.TreeBranchBlock
                || s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock
                || s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaHangingBlock;
    }

    /** How many sticks lie round this tree (out to its reach). Public for the tests. */
    public static int lyingRound(ServerLevel level, BlockPos foot, TreePlacer.Placed now) {
        int r = (int) Math.ceil(reach(now));
        int count = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r || !LandReady.at(level, p.set(foot.getX() + dx, foot.getY(), foot.getZ() + dz))) {
                    continue;
                }
                for (int dy = -COUNT_DEPTH; dy <= COUNT_DEPTH; dy++) {
                    if (level.getBlockState(p.set(foot.getX() + dx, foot.getY() + dy, foot.getZ() + dz)).getBlock() instanceof EagleStickBlock) {
                        count++;
                    }
                }
            }
        }
        return count;
    }
}
