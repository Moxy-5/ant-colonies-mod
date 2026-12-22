package com.antcolonies.savanna.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Phase 6 trial chimney whose rim fits in its own cell. Use a separate block because the doorway's foot placement
 * is a property of the block type, not of its age or neighbouring shape. Keep the old mouth and all its states intact.
 * The existing vertical channel, insect exclusions and neighbour-driven shoulder still apply.
 */
public final class CompactTermiteMouthBlock extends TermiteMouthBlock {
    private static final int SHOULDER_WIDTH = 8;
    private static final int RIM_WIDTH = 4;
    private static final double FLUSH_BASE_HEIGHT = 4.0 / 16;
    private static final VoxelShape NARROW = tapered(SHOULDER_WIDTH, RIM_WIDTH, 0, LAYERS);
    private static final VoxelShape FLUSH = Shapes.or(NARROW, box(0, 0, 0, 16, 4, 16)).optimize();

    public CompactTermiteMouthBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape shape(BlockState state) {
        return state.getValue(SLIM) ? NARROW : FLUSH;
    }

    @Override
    public double widthAt(BlockState state, double y) {
        if (!state.getValue(SLIM) && y < FLUSH_BASE_HEIGHT) return 1.0;
        int layer = Math.clamp((int) Math.floor(y * LAYERS), 0, LAYERS - 1);
        return taper(SHOULDER_WIDTH, RIM_WIDTH, layer, LAYERS) / 16.0;
    }

    @Override
    public double mouthHeight() {
        return 1.0;
    }

    @Override
    public double mouthRadius() {
        return RIM_WIDTH / 32.0;
    }
}
