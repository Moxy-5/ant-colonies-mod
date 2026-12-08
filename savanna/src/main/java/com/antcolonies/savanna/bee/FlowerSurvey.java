package com.antcolonies.savanna.bee;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import com.antcolonies.savanna.block.plant.Blooming;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * A hive's look round its land for flowers (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 2): the flower
 * points of every plant in flower within its reach ({@link Blooming}: the woodland's flowers and bushes, the lilies, the
 * lotus, the horned melon, the raisin bush; and Minecraft's own flowers, a point a flower, so a player can feed a hive by
 * planting some), and the nearest of them for the bees seen flying (stage 3). Only loaded land is looked at; a chunk's
 * parts whose block list holds no flower are passed over without a look at their blocks.
 *
 * <p>The reach (my pick, the plan's): 48 blocks across the land, so a woodland hive is fed (about 52 points) and one on
 * bare grass is hungry; and 32 up or down, so flowers in a cave under the hive or on a far hilltop do not count.
 */
public final class FlowerSurvey {
    /** How far the foragers fly (blocks across the land), and up or down. */
    public static final int REACH = 48, UP_DOWN = 32;
    /** How many of the nearest plants in flower a hive remembers. */
    public static final int SPOTS = 16;

    private static final Predicate<BlockState> MAYBE = s -> s.getBlock() instanceof Blooming || s.is(BlockTags.SMALL_FLOWERS)
            || s.is(BlockTags.TALL_FLOWERS);

    private FlowerSurvey() {
    }

    /** A block's flower points: a plant's own answer, a Minecraft flower 1 (a tall one once, at its foot). */
    public static int points(BlockState s) {
        if (s.getBlock() instanceof Blooming plant) {
            return plant.blooms(s);
        }
        if (s.is(BlockTags.SMALL_FLOWERS)) {
            return 1;
        }
        if (s.is(BlockTags.TALL_FLOWERS)) {
            return !s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                    || s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? 1 : 0;
        }
        return 0;
    }

    /** A look under way round one place: the chunks still to look at, the points so far, the plants found. */
    public static final class Look {
        final BlockPos middle;
        final int reach;
        final long[] chunks;
        int next;
        int points;
        final List<BlockPos> found = new ArrayList<>();

        Look(BlockPos middle, int reach) {
            this.middle = middle.immutable();
            this.reach = reach;
            int c0x = SectionPos.blockToSectionCoord(middle.getX() - reach), c1x = SectionPos.blockToSectionCoord(middle.getX() + reach);
            int c0z = SectionPos.blockToSectionCoord(middle.getZ() - reach), c1z = SectionPos.blockToSectionCoord(middle.getZ() + reach);
            chunks = new long[(c1x - c0x + 1) * (c1z - c0z + 1)];
            int i = 0;
            for (int cx = c0x; cx <= c1x; cx++) {
                for (int cz = c0z; cz <= c1z; cz++) {
                    chunks[i++] = net.minecraft.world.level.ChunkPos.asLong(cx, cz);
                }
            }
        }

        public boolean done() {
            return next >= chunks.length;
        }

        public int points() {
            return points;
        }

        /** The nearest plants in flower, nearest first, at most {@link #SPOTS}. */
        public List<BlockPos> spots() {
            List<BlockPos> out = new ArrayList<>(found);
            out.sort(Comparator.comparingDouble(p -> p.distSqr(middle)));
            return out.subList(0, Math.min(SPOTS, out.size()));
        }
    }

    public static Look start(BlockPos middle, int reach) {
        return new Look(middle, reach);
    }

    /** Looks at up to {@code chunks} more chunks; true when the look is done. */
    public static boolean step(ServerLevel level, Look look, int chunks) {
        for (int n = 0; n < chunks && !look.done(); n++) {
            long c = look.chunks[look.next++];
            LevelChunk chunk = level.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(c),
                    net.minecraft.world.level.ChunkPos.getZ(c));
            if (chunk != null) {
                chunk(chunk, look);
            }
        }
        return look.done();
    }

    /** A whole look at once (the command and the tests). */
    public static Look all(ServerLevel level, BlockPos middle, int reach) {
        Look look = start(middle, reach);
        step(level, look, Integer.MAX_VALUE);
        return look;
    }

    private static void chunk(LevelChunk chunk, Look look) {
        int y0 = look.middle.getY() - UP_DOWN, y1 = look.middle.getY() + UP_DOWN;
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        long reach2 = (long) look.reach * look.reach;
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            int sy = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            if (sy + 15 < y0 || sy > y1 || section.hasOnlyAir() || !section.maybeHas(MAYBE)) {
                continue;
            }
            for (int y = Math.max(0, y0 - sy); y <= Math.min(15, y1 - sy); y++) {
                for (int x = 0; x < 16; x++) {
                    long dx = x0 + x - look.middle.getX();
                    for (int z = 0; z < 16; z++) {
                        long dz = z0 + z - look.middle.getZ();
                        if (dx * dx + dz * dz > reach2) {
                            continue;
                        }
                        int p = points(section.getBlockState(x, y, z));
                        if (p > 0) {
                            look.points += p;
                            look.found.add(new BlockPos(x0 + x, sy + y, z0 + z));
                        }
                    }
                }
            }
        }
    }
}
