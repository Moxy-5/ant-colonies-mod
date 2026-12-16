package com.antcolonies.savanna.client.dust;

import java.util.Set;

import com.antcolonies.savanna.registry.GroundBlocks;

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
 * a crown of leaves. The sunbeams in a grotto are not read yet (held, 2026-12-16: a skylight cannot be told from the blocks alone, as parts of a
 * grotto's floor lie open to the sky too; a new way waits for the user), so {@link SteppeAir}'s specks never come up in the game. Nothing kept; nothing of the drawing side of Minecraft in it, so a game test can ask it.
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
    public record Read(boolean hotRock, boolean pool, boolean beam, boolean roof, int underRoof, boolean ours, boolean crown) {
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
        return new Read(c.hotRock, c.pool, c.beamTop == c.beamTop, c.roof == c.roof, c.underRoof, c.ours, c.crown == c.crown);
    }

    /** Whether this is a kopje's rock. */
    public static boolean rock(BlockState state) {
        return ROCK.contains(state.getBlock());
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
                c.pool = under.is(GroundBlocks.ROCK_POOL.get()) || under.is(Blocks.TUFF); // (a grotto's seep pool lies on tuff)
                c.ours |= c.pool;
                if (c.pool && !under.is(Blocks.TUFF)) { // (a rain pool up on a kopje may lie on a grotto's roof)
                    roof(chunk, x, y - 1, z, lowest);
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
            return c;
        }
        return c;
    }

    /** The steppe's own ground: no other land has these blocks. */
    private static boolean ours(BlockState state) {
        return state.is(GroundBlocks.STEPPE_GRIT.get()) || state.is(GroundBlocks.BEDROCK_PAVEMENT.get()) || state.is(GroundBlocks.ROCK_POOL.get());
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
