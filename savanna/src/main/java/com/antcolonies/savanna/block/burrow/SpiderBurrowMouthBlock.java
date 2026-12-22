package com.antcolonies.savanna.block.burrow;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.animal.SpiderBurrow;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The spider burrow's mouth (the hunt plan's part A1): the grass layer's block with the opening through it, the ring of
 * earth round it ({@link SpiderBurrowRing}), its top grass under the silk rim and its walls lined with silk, as the
 * approved page. A player (0.6 wide) stands on the ring over the 0.5-block opening. Light comes in as through the
 * warthogs' shadow air ({@link BurrowAirBlock#LIGHT_BLOCK} levels a block), so the spider in it is lit as the page
 * shows (12 in the mouth by day) and not drawn black as an animal inside a solid block is. It keeps the invisible guard
 * over its opening ({@link SpiderBurrowGuardBlock}: put back whenever the air over it is empty), and broken, it ends the
 * burrow ({@link SpiderBurrow#end}). Breaks to dirt.
 */
public class SpiderBurrowMouthBlock extends Block {
    public SpiderBurrowMouthBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SpiderBurrowRing.mouth();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        SpiderBurrow.guard(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos,
            boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (neighborPos.equals(pos.above())) {
            SpiderBurrow.guard(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            SpiderBurrow.end(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return BurrowAirBlock.LIGHT_BLOCK;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.BLOCKED;
    }
}
