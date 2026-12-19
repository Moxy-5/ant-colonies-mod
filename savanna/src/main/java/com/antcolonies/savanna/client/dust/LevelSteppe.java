package com.antcolonies.savanna.client.dust;

import java.util.Set;

import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.KopjeBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

/**
 * The rocky steppe round a player for {@link SteppeAir} and {@link SteppeVoices}, read from its blocks a column at a time, as {@link LevelCanopy}
 * reads the thornveld: a kopje's rock in the sun, its pools (a rock pool's water, a grotto's seep pool), the underside of a rock roof over open air,
 * a crown of leaves, and where the sun falls into a grotto (its sunbeams: {@link #beam}). Nothing kept; nothing of the drawing side of Minecraft in it, so a game test can ask it.
 */
public final class LevelSteppe implements SteppeAir.Land {
    /** A column is looked down this far. */
    private static final int DOWN = 40;
    /** A roof's floor is looked for this far under it. */
    private static final int UNDER = 16;

    /** The kopjes' rock as {@code worldgen/kopje/KopjePlacer} lays it: andesite, tuff, cobblestone and dripstone, cut or whole. */
    private static final Set<Block> ROCK = Set.of(Blocks.ANDESITE, Blocks.ANDESITE_SLAB, Blocks.ANDESITE_STAIRS, Blocks.ANDESITE_WALL,
            Blocks.TUFF, Blocks.TUFF_SLAB, Blocks.TUFF_STAIRS, Blocks.TUFF_WALL, Blocks.COBBLESTONE, Blocks.COBBLESTONE_SLAB, Blocks.COBBLESTONE_STAIRS,
            Blocks.COBBLESTONE_WALL, Blocks.DRIPSTONE_BLOCK);

    /** What a game test asks for. */
    public record Read(boolean hotRock, boolean pool, boolean beam, boolean roof, int underRoof, boolean ours, boolean crown, double ground, double beamTop) {
        /** Whether its roof drips even in dry weather: dark enough under it. */
        public boolean shaded() {
            return roof && underRoof <= SteppeAir.SHADED;
        }
    }

    static final class Found extends SteppeAir.Column {
        /** The underside of a crown of leaves over it, not a number where none. */
        double crown = Double.NaN;
        int x, z;
    }

    private final Found c = new Found();
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    private Level level;

    public void begin(Level level) {
        this.level = level;
    }

    public Read read(int x, int z) {
        at(x, z);
        return new Read(c.hotRock, c.pool, c.beamTop == c.beamTop, c.roof == c.roof, c.underRoof, c.ours, c.crown == c.crown, c.ground, c.beamTop);
    }

    /** Whether this is a kopje's or cavern's rock. */
    public static boolean rock(BlockState state) {
        return ROCK.contains(state.getBlock())
                || state.is(Blocks.CALCITE)
                || state.is(KopjeBlocks.TRAVERTINE_RIMSTONE.get())
                || state.is(KopjeBlocks.TRAVERTINE_RIMSTONE_SLAB.get())
                || state.is(KopjeBlocks.WET_TRAVERTINE.get());
    }

    @Override
    public Found at(int x, int z) {
        c.x = x;
        c.z = z;
        c.ground = c.top = c.beamTop = c.roof = c.crown = Double.NaN;
        c.hotRock = c.pool = c.ours = false;
        c.underRoof = 0;
        LevelChunk chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (chunk == null) {
            return c;
        }
        int high = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15), lowest = Math.max(level.getMinBuildHeight(), high - DOWN);
        for (int y = high; y >= lowest; y--) {
            BlockState state = chunk.getBlockState(at.set(x, y, z));
            if (state.isAir()) {
                continue;
            }
            if (state.is(BlockTags.LEAVES)) {
                c.crown = y;
                continue;
            }
            boolean water = state.getFluidState().is(Fluids.WATER);
            if (!state.blocksMotion() && !water) { // (plants, hanging leaves, the things on a grotto's floor)
                continue;
            }
            if (water) {
                BlockState under = chunk.getBlockState(at.set(x, y - 1, z));
                c.ground = c.top = y + 0.88;
                c.pool = under.is(GroundBlocks.ROCK_POOL.get()) || under.is(Blocks.TUFF) || under.is(KopjeBlocks.WET_TRAVERTINE.get()); // (a grotto's or cavern's seep pool)
                c.ours |= c.pool;
                if (c.pool && !under.is(Blocks.TUFF)) { // (a rain pool up on a kopje may lie on a grotto's roof)
                    roof(chunk, x, y - 1, z, lowest);
                }
                if (c.crown != c.crown) {
                    beam(x, y, z);
                }
                return c;
            }
            c.top = y + 1;
            c.ground = c.top;
            c.ours = ours(state);
            if (rock(state)) {
                c.hotRock = level.getBrightness(LightLayer.SKY, at.set(x, y + 1, z)) >= 15 && c.crown != c.crown;
            }
            roof(chunk, x, y, z, lowest); // (a roof may have grit, a pool or a tree's wood on top)
            if (c.crown != c.crown && c.roof != c.roof) {
                beam(x, y, z);
            }
            return c;
        }
        return c;
    }

    /** A sunbeam is followed up at most this far, and must be at least so deep. */
    private static final int TALLEST = 24, SHALLOWEST = 2;
    /**
     * So many of a sunbeam's four sides at its floor must lie in a kopje's shade: the light falls into a roofed space, as down a grotto's skylight
     * (shade all round), never beside an overhang out in the open, where a shaft of light would not show in the full day round it (my pick, from the
     * grotto test's beams: 2 let four stand on the open turf by a promontory's nose).
     */
    private static final int SHADED_SIDES = 3;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /**
     * Where the sun falls into a grotto (the user's yes, 2026-12-16; {@link Sunbeam}): the floor in block {@code y} lies under the open sky, and beside
     * it at least {@link #SHADED_SIDES} sides are air in a kopje's shade, rock over them (a skylight, a patch of a grotto's floor open to the sky, the sunlit edge of its
     * mouth as seen from inside). The beam stands as high as the shade still stands beside it and rock or shade on two sides: from the floor up to where
     * the light comes out of the rock into the shade (Neon's: from the roof's crack, not from the kopje's top down the shaft), never up a kopje's face
     * outside. (The first way, telling a skylight from the blocks, failed twice in the game test: a grotto's floor is open to the sky in more places.)
     */
    private void beam(int x, int y, int z) {
        int h = y + 1, shaded = 0;
        for (int[] w : SIDES) {
            shaded += side(x + w[0], h, z + w[1]) == 2 ? 1 : 0;
        }
        if (shaded < SHADED_SIDES) {
            return;
        }
        int top = h;
        while (top < h + TALLEST && enclosed(x, top + 1, z)) { // (two sides of rock or shade, one of them shade)
            top++;
        }
        if (top + 1 - h >= SHALLOWEST) {
            c.beamTop = top + 1;
            c.ours = true;
        }
    }

    /** Whether at least two sides of a column are rock or a kopje's shade at a height, and one of them shade. */
    private boolean enclosed(int x, int y, int z) {
        int n = 0, shade = 0;
        for (int[] w : SIDES) {
            int s = side(x + w[0], y, z + w[1]);
            n += s > 0 ? 1 : 0;
            shade += s == 2 ? 1 : 0;
        }
        return n >= 2 && shade >= 1;
    }

    /** What stands beside a sunbeam at a height: 2 air (or a walk-through thing) with a kopje's rock over it, 1 the kopje's rock, 0 anything else. */
    private int side(int x, int y, int z) {
        BlockState s = level.getBlockState(at.set(x, y, z));
        if (s.blocksMotion()) {
            return roofRock(s) ? 1 : 0;
        }
        if (!s.getFluidState().isEmpty()) {
            return 0;
        }
        int high = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        for (int u = y + 1; u < Math.min(high, y + UNDER); u++) {
            BlockState over = level.getBlockState(at.set(x, u, z));
            if (over.blocksMotion()) {
                return roofRock(over) ? 2 : 0; // (a tree's crown is no rock: no sunbeam under trees)
            }
        }
        return 0;
    }

    /** The steppe's own ground: no other land has these blocks. */
    private static boolean ours(BlockState state) {
        return state.is(GroundBlocks.STEPPE_GRIT.get())
                || state.is(GroundBlocks.BEDROCK_PAVEMENT.get())
                || state.is(GroundBlocks.ROCK_POOL.get())
                || state.is(KopjeBlocks.TRAVERTINE_RIMSTONE.get())
                || state.is(KopjeBlocks.WET_TRAVERTINE.get());
    }

    /** What a roof is made of: the kopje's rock, and the floor of a rain pool worn into it. */
    private static boolean roofRock(BlockState state) {
        return rock(state) || state.is(GroundBlocks.ROCK_POOL.get());
    }

    /** Under the solid blocks from {@code y} down: open air with a floor under it makes their run a roof, if it holds a kopje's rock. */
    private void roof(LevelChunk chunk, int x, int y, int z, int lowest) {
        int under = y;
        boolean rock = roofRock(chunk.getBlockState(at.set(x, y, z)));
        for (BlockState s; under > lowest && (s = chunk.getBlockState(at.set(x, under - 1, z))).blocksMotion(); under--) {
            rock |= roofRock(s);
            if (!rock && y - under >= 3) {
                return; // (plain ground: what lies on a roof is thin)
            }
        }
        BlockState below = chunk.getBlockState(at.set(x, under - 1, z));
        if (!rock || below.blocksMotion() || !below.getFluidState().isEmpty()) { // (only the kopjes' rock roofs over open air: salt crust, roots or ferns hanging in it are no floor)
            return;
        }
        for (int f = under - 2; f >= Math.max(lowest, under - UNDER); f--) {
            BlockState floor = chunk.getBlockState(at.set(x, f, z));
            if (floor.blocksMotion() || floor.getFluidState().is(Fluids.WATER)) {
                c.roof = under;
                c.underRoof = level.getBrightness(LightLayer.SKY, at.set(x, under - 1, z));
                c.ground = f + 1;
                c.ours |= ours(floor) || floor.is(Blocks.PACKED_MUD);
                return;
            }
        }
    }
}
