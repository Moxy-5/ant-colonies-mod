package com.antcolonies.savanna.client.dust;

import com.antcolonies.savanna.block.CubeWoodBlock;
import com.antcolonies.savanna.block.HollowLogBlock;
import com.antcolonies.savanna.block.ground.DustDriftBlock;
import com.antcolonies.savanna.block.stone.BoulderBlock;
import com.antcolonies.savanna.registry.GroundBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The ground round a player for the blowing dust, read from the loaded land and kept a few seconds a column, so that a thousand
 * grains cost a lookup each. It asks blocks, never the biome, so the flats laid by command have their dust too. (Nothing of the drawing side of
 * Minecraft in it, so that a game test can ask it about real blocks.)
 */
public final class LevelDustGround implements DustGround {
    /** Columns kept, each way (a power of two, wider than the dust reaches both ways). */
    private static final int WIDE = 128;
    /** How long a column is taken to stay as it was read, in ticks (and up to as much again, so that not all are read at once). */
    private static final int KEEP = 40;
    /** Boughs and plants are looked through this far down to the ground. */
    private static final int DOWN = 24;

    private static final class Kept extends Column {
        int x = Integer.MIN_VALUE, z;
        long until;
    }

    private final Kept[] kept = new Kept[WIDE * WIDE];
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    private Level level;
    private long now;

    /** Before a tick's questions. */
    public void begin(Level level, long now) {
        if (level != this.level || now < this.now) {
            this.level = level;
            java.util.Arrays.fill(kept, null);
        }
        this.now = now;
    }

    public void clear() {
        level = null;
        java.util.Arrays.fill(kept, null);
    }

    @Override
    public Column at(int x, int z) {
        int i = (x & WIDE - 1) * WIDE + (z & WIDE - 1);
        Kept c = kept[i];
        if (c == null) {
            c = kept[i] = new Kept();
        }
        if (c.x != x || c.z != z || now >= c.until) {
            c.x = x;
            c.z = z;
            c.until = now + KEEP + (x * 31 + z * 17 & KEEP - 1);
            read(c, x, z);
        }
        return c;
    }

    private void read(Kept c, int x, int z) {
        c.top = Double.NaN;
        c.dusty = c.open = c.red = false;
        c.stands = Stands.NOTHING;
        c.pile = 0;
        LevelChunk chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (chunk == null) {
            return;
        }
        int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15), lowest = Math.max(level.getMinBuildHeight(), y - DOWN), boughs = 0;
        BlockState above = null;
        for (; y >= lowest; y--) {
            BlockState state = chunk.getBlockState(at.set(x, y, z));
            if (state.getBlock() instanceof BoulderBlock) {
                c.stands = Stands.ROCK;
                c.top = y + state.getShape(level, at).max(Direction.Axis.Y);
                break;
            }
            if (state.getBlock() instanceof CubeWoodBlock || state.getBlock() instanceof HollowLogBlock) {
                boughs++;
            } else if (state.blocksMotion() || !state.getFluidState().isEmpty()) {
                ground(c, x, y, z, state, above, boughs);
                break;
            } else {
                boughs = 0;
            }
            above = state;
        }
        if (c.known()) {
            at.set(x, (int) Math.floor(c.top + 0.4), z);
            c.light = level.getBrightness(LightLayer.SKY, at) << 20 | level.getBrightness(LightLayer.BLOCK, at) << 4;
        }
    }

    /**
     * Whether the rocky steppe's grit gives dust here ({@code docs/plans/rocky-steppe.md}, step 6): one block in {@link #GRIT_DUSTY}, in patches. Real gravel
     * plains have lost their fine soil to the wind long ago, so far less blows off them than off a pan (my pick).
     */
    static boolean gritty(int x, int z) {
        long h = (long) (x >> 1) * 0x9E3779B97F4A7C15L ^ (long) (z >> 1) * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 31;
        return Math.floorMod(h * 0x165667B19E3779F9L >>> 33, GRIT_DUSTY) == 0;
    }

    /** One block of the steppe's grit in so many gives dust (in 2 by 2 patches). */
    static final int GRIT_DUSTY = 3;

    /** The ground in block {@code y}, what lies on it, and how many blocks of dead wood stand on it one over the other. */
    private void ground(Kept c, int x, int y, int z, BlockState state, BlockState above, int boughs) {
        VoxelShape shape = state.getShape(level, at);
        double top = state.getFluidState().isEmpty() && !shape.isEmpty() ? shape.max(Direction.Axis.Y, 0.5, 0.5) : 1;
        c.top = y + (top > 0 && top <= 1 ? top : 1);
        if (boughs > 0) {
            c.stands = boughs <= 2 ? Stands.WOOD : Stands.NOTHING; // (a standing trunk stops the wind; it has no top to blow off)
            VoxelShape wood = level.getBlockState(at.set(x, y + boughs, z)).getShape(level, at);
            c.top = y + boughs + (wood.isEmpty() ? 1 : wood.max(Direction.Axis.Y));
            return;
        }
        c.red = GroundBlocks.redDusty(state) || above != null && above.is(GroundBlocks.RED_DUST_DRIFT.get());
        c.open = c.red || GroundBlocks.openRed(state);
        if (!c.red && !GroundBlocks.onFlats(state) && !GroundBlocks.driedPan(state) && !(state.is(GroundBlocks.STEPPE_GRIT.get()) && gritty(x, z))) {
            return;
        }
        c.dusty = true;
        c.pile = above == null ? 0 : DustDriftBlock.layers(above);
        c.top += c.pile * DustDriftBlock.THICK / 16.0;
    }
}
