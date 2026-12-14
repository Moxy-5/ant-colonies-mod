package com.antcolonies.savanna.client.dust;

import com.antcolonies.savanna.block.MopaneLeavesBlock;
import com.antcolonies.savanna.block.TreeLeavesBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.MopaneBlocks;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.plant.WoodlandBushBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The land round a player for {@link GroveAir} and the thornveld's sounds, read from its blocks a column at a time. A few columns are asked for in a tick and seldom the same one twice, so none is
 * kept. (Nothing of the drawing side of Minecraft in it, so that a game test can ask it about real blocks.)
 */
public final class LevelCanopy implements GroveAir.Canopy {
    /** A crown and the room under it are looked through this far down to the ground. */
    private static final int DOWN = 32;

    /** What a game test asks for: the crown's colour or null, how far its underside is over the ground, whether the ground is open clay, whether a living black thorn stands there. */
    public record Read(MopaneLeavesBlock.Coat crown, double room, boolean clay, boolean thorn) {
    }

    static final class Found extends GroveAir.Column {
        /** Whether living black thorn stands there. */
        boolean thorn;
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
        return new Read(c.crown, c.under - c.ground, c.clay, c.thorn);
    }

    @Override
    public Found at(int x, int z) {
        c.x = x;
        c.z = z;
        c.crown = null;
        c.clay = c.thorn = c.ours = false;
        c.under = c.ground = Double.NaN;
        LevelChunk chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (chunk == null) {
            return c;
        }
        int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15), lowest = Math.max(level.getMinBuildHeight(), top - DOWN);
        for (int y = top; y >= lowest; y--) {
            BlockState state = chunk.getBlockState(at.set(x, y, z));
            if (state.isAir()) {
                continue;
            }
            if (state.getBlock() instanceof MopaneLeavesBlock) {
                if (!state.getValue(TreeLeavesBlock.SCORCHED)) {
                    c.crown = state.getValue(MopaneLeavesBlock.COAT);
                    c.under = y;
                }
                continue;
            }
            if (!state.blocksMotion() && state.getFluidState().isEmpty()) {
                c.thorn |= thorn(state);
                continue;
            }
            if (MopaneBlocks.isWood(state)) { // (a trunk, or a bough: no room for a leaf there)
                c.crown = null;
                return c;
            }
            VoxelShape shape = state.getFluidState().isEmpty() ? state.getShape(level, at) : null;
            c.ground = y + (shape == null || shape.isEmpty() ? 1 : shape.max(Direction.Axis.Y));
            at.set(x, y + 1, z);
            c.light = level.getBrightness(LightLayer.SKY, at) << 20 | level.getBrightness(LightLayer.BLOCK, at) << 4;
            c.ours = GroundBlocks.redDusty(state);
            c.clay = c.crown == null && GroundBlocks.redClay(state) && level.getBrightness(LightLayer.SKY, at) == 15
                    && level.getBiome(at).value().getPrecipitationAt(at) == Biome.Precipitation.RAIN;
            return c;
        }
        return c;
    }

    /** A living black thorn, or the room one of its crowns takes up. */
    private static boolean thorn(BlockState state) {
        return state.getBlock() instanceof WoodlandBushBlock bush ? bush.plant() == WoodlandPlant.BLACK_THORN && bush.living(state)
                : state.getBlock() instanceof PlantGuardBlock && state.is(WoodlandPlantBlocks.of(WoodlandPlant.BLACK_THORN).guard().get());
    }
}
