package com.antcolonies.savanna.block.burrow;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.savanna.animal.SpiderDig;
import com.antcolonies.savanna.registry.SpiderBurrowBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The guard over a spider burrow's opening (the hunt plan's part A1), two blocks tall: invisible, nothing to bump into or
 * click (a click goes through to the mouth under it), light passing as through air, but a wall to Minecraft's route
 * planning, so insects and animals walk round the hole and never into it. It has to sit in the air over the mouth, and be
 * two blocks tall: a block whose route type is "blocked" makes the space over it look like ground to stand on (one block
 * tall, a cricket's route hopped onto it and would have dropped through the hole), and nothing walking jumps two. (The
 * one route type that is no ground, lava's, would make everything shy of the 8 silk blocks round the mouth.) Anything
 * put there takes its place; the mouth and the guard put it back whenever the air there is empty again.
 */
public class SpiderBurrowGuardBlock extends Block {
    public SpiderBurrowGuardBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos,
            boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        BlockState below = level.getBlockState(pos.below());
        if (neighborPos.equals(pos.above()) && (below.is(SpiderBurrowBlocks.SPIDER_BURROW_MOUTH.get()) || SpiderDig.digMouth(below))) {
            SpiderBurrow.guard(level, pos.below());
        }
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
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
