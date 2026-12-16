package com.antcolonies.savanna.block.kopje;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Old paintings on a kopje's rock ({@code docs/plans/rocky-steppe.md}, step 5; Neon's pictures): red ochre and white clay, an eland, an
 * elephant, a giraffe or a spiral, as the San painted them on the dry sheltered walls of the Matobo and Moru kopjes. A picture on the wall
 * behind it ({@link #FACING} is the way it faces); nothing to walk into, nothing to take away (it drops nothing), gone if its wall goes.
 * New land paints them by {@code worldgen/kopje/KopjeThings}.
 */
public class RockArtBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<RockArtBlock> CODEC = simpleCodec(RockArtBlock::new);

    public enum Motif implements StringRepresentable {
        ELAND("eland"), ELEPHANT("elephant"), GIRAFFE("giraffe"), SPIRAL("spiral");

        private final String name;

        Motif(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Motif> MOTIF = EnumProperty.create("motif", Motif.class);
    private static final VoxelShape SOUTH = Block.box(0, 0, 0, 16, 16, 0.5), NORTH = Block.box(0, 0, 15.5, 16, 16, 16),
            EAST = Block.box(0, 0, 0, 0.5, 16, 16), WEST = Block.box(15.5, 0, 0, 16, 16, 16);

    public RockArtBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(MOTIF, Motif.ELAND));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MOTIF);
    }

    /** It painted facing this way with this picture. */
    public BlockState painted(Direction facing, Motif motif) {
        return defaultBlockState().setValue(FACING, facing).setValue(MOTIF, motif);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> SOUTH;
        };
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return direction == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis().isVertical()) {
            return null;
        }
        BlockState state = painted(face, Motif.values()[context.getLevel().getRandom().nextInt(Motif.values().length)]);
        return canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }
}
