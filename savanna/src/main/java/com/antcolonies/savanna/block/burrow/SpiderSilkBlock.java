package com.antcolonies.savanna.block.burrow;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The silk threads round a spider burrow's mouth (the hunt plan's part A1, as the approved page draws them): flat on the
 * ground of a block beside the mouth or at its corner, thick by the rim and thinning out in half a block. Nothing to bump
 * into (no collision); a thin slab of shape so a player can hit it (the tap that brings the spider out, part A3); it gives
 * way to anything put there, needs ground under it, and breaks to nothing.
 * <p>
 * {@link #FACING} is the mouth's way from it; at a corner ({@link #CORNER}) the mouth lies that way and the next way round
 * counter-clockwise (north: north and west). The models turn with it a quarter clockwise each way from north
 * ({@code tools/spider_burrow_blocks.py}, {@code SILK_TURN}).
 */
public class SpiderSilkBlock extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty CORNER = BooleanProperty.create("corner");
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

    public SpiderSilkBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CORNER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CORNER);
    }

    /** The silk for the block at dx, dz from the mouth (each -1, 0 or 1, not both 0). */
    public BlockState round(int dx, int dz) {
        boolean corner = dx != 0 && dz != 0;
        Direction facing = SpiderBurrowRing.silkFacing(dx, dz);
        return defaultBlockState().setValue(FACING, facing).setValue(CORNER, corner);
    }

    /**
     * Hit by a player (a tap on the threads, the grass stem's way): the spider of the burrow they ring strikes out at
     * them (the hunt plan's A3, {@code SpiderDen#tapped}).
     */
    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (level.isClientSide) {
            return;
        }
        for (com.antcolonies.savanna.animal.KingBaboonSpiderEntity s : level.getEntitiesOfClass(
                com.antcolonies.savanna.animal.KingBaboonSpiderEntity.class, new AABB(pos).inflate(2.0, 3.0, 2.0))) {
            var site = s.den().site();
            if (site != null && Math.abs(site.guardAt().getX() - pos.getX()) <= 1 && Math.abs(site.guardAt().getZ() - pos.getZ()) <= 1
                    && site.guardAt().getY() == pos.getY()) {
                s.den().tapped(player);
            }
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
