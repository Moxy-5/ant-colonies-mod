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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A hive's look round its land for flowers (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 2): the flower
 * points of every plant in flower within its reach ({@link Blooming}: the woodland's flowers and bushes, the lilies, the
 * lotus, the horned melon, the raisin bush; and Minecraft's own flowers, a point a flower, so a player can feed a hive by
 * planting some), and the nearest of them for the bees seen flying (stage 3); and the nearest open water with a bank (a
 * water carrier's, stage 3: the top of each column, by the chunk's own height map). Only loaded land is looked at; a
 * chunk's parts whose block list holds no flower are passed over without a look at their blocks.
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
        /** How many of its chunks were not loaded as it came to them. */
        int missed;
        final List<BlockPos> found = new ArrayList<>();
        BlockPos water;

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

        /** The flower points of its land; the land not loaded is taken to be as rich as what was seen. */
        public int points() {
            return missed == 0 ? points : Math.round((float) points * chunks.length / Math.max(1, chunks.length - missed));
        }

        /** Whether it saw enough of its land to go by: at least three quarters (a player's view may never take in all of it). */
        public boolean enough() {
            return missed * 4 <= chunks.length;
        }

        /** The nearest open water with a bank (null: none in reach). */
        public BlockPos water() {
            return water;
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
            } else {
                look.missed++;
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

    /** The open water in this chunk nearest the hive with a bank beside it (the top of each column within reach). */
    private static void water(LevelChunk chunk, Look look, int y0, int y1, long reach2) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                long dx = x0 + x - look.middle.getX(), dz = z0 + z - look.middle.getZ();
                if (dx * dx + dz * dz > reach2) {
                    continue;
                }
                int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);   // (a chunk's own: its top block, not the one over it)
                if (y < y0 || y > y1 || !chunk.getBlockState(at.set(x0 + x, y, z0 + z)).is(Blocks.WATER)) {
                    continue;
                }
                if ((look.water == null || at.distSqr(look.middle) < look.water.distSqr(look.middle)) && bank(chunk, at) != null) {
                    look.water = at.immutable();
                }
            }
        }
    }

    /**
     * A bank beside this water a bee can stand on to drink (a solid top level with the water, air over it), or null: in
     * the same chunk only (a look reads one chunk at a time).
     */
    public static BlockPos bank(net.minecraft.world.level.BlockGetter level, BlockPos water) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos b = water.relative(d);
            if (level instanceof LevelChunk chunk && !new net.minecraft.world.level.ChunkPos(b).equals(chunk.getPos())) {
                continue;
            }
            BlockState s = level.getBlockState(b);
            if (s.isFaceSturdy(level, b, net.minecraft.core.Direction.UP) && level.getBlockState(b.above()).getCollisionShape(level, b.above()).isEmpty()
                    && level.getFluidState(b.above()).isEmpty()) {
                return b;
            }
        }
        return null;
    }

    private static void chunk(LevelChunk chunk, Look look) {
        int y0 = look.middle.getY() - UP_DOWN, y1 = look.middle.getY() + UP_DOWN;
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        long reach2 = (long) look.reach * look.reach;
        water(chunk, look, y0, y1, reach2);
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
