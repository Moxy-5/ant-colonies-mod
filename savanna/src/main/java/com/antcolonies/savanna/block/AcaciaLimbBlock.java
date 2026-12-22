package com.antcolonies.savanna.block;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block of a new acacia's limbs (Neon's V2, the remake's step 4): its quarter-block cubes are kept in its block entity
 * ({@link AcaciaLimbBlockEntity}, one 64-bit mask per bark tile) and drawn from there ({@code client/AcaciaLimbModel}),
 * since a tree holds hundreds of different ones (96 grown trees: 13,439). A limb passing through a leaf cell keeps the
 * leaf ({@link #LEAF}) and draws it round the wood. It is not whole wood: the eagle's nest finder walks only the trunk.
 */
public class AcaciaLimbBlock extends Block implements EntityBlock {
    public static final MapCodec<AcaciaLimbBlock> CODEC = simpleCodec(AcaciaLimbBlock::new);

    /**
     * The leaf sharing the cell, if any: a whole leaf in one of its tones, or the umbrella thorn's rim; dried brown
     * ({@code DRY}, {@code DRY_RIM}) the day the tree dies (the remake's step 6).
     */
    public enum Leaf implements StringRepresentable {
        NONE("none"), TOP("top"), MID("mid"), SHADE("shade"), RIM("rim"), DRY("dry"), DRY_RIM("dry_rim");

        private final String name;

        Leaf(String name) {
            this.name = name;
        }

        /** Whether it is the rim, a plate on the cell's upper half (green or dry). */
        public boolean rim() {
            return this == RIM || this == DRY_RIM;
        }

        /** The same leaf dried brown. */
        public Leaf dried() {
            return this == NONE ? NONE : rim() ? DRY_RIM : DRY;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Leaf> LEAF = EnumProperty.create("leaf", Leaf.class);
    private static final VoxelShape FALLBACK = box(6, 6, 6, 10, 10, 10), RIM = box(0, 8, 0, 16, 16, 16);

    public AcaciaLimbBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LEAF, Leaf.NONE).setValue(AcaciaTrunkBlock.CHARRED, false)
                .setValue(TreeLeavesBlock.SCORCHED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEAF, AcaciaTrunkBlock.CHARRED, TreeLeavesBlock.SCORCHED);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AcaciaLimbBlockEntity(pos, state);
    }

    /** The cubes, joined with the leaf's cell (a whole leaf fills it; a rim fills its upper half). */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Leaf leaf = state.getValue(LEAF);
        if (leaf != Leaf.NONE && !leaf.rim()) {
            return Shapes.block();
        }
        VoxelShape wood = level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be && !be.cubes().isEmpty() ? be.shape()
                : FALLBACK;
        return leaf.rim() ? Shapes.or(wood, RIM) : wood;
    }

    /** A scorched leaf on the limb greens again as a leaf block's does ({@link TreeLeavesBlock#regreen}). */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(TreeLeavesBlock.SCORCHED);
    }

    @Override
    protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (random.nextInt(TreeLeavesBlock.REGREEN_ONE_IN) == 0) {
            TreeLeavesBlock.regreen(state, level, pos);
        }
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(LEAF) == Leaf.NONE || state.getValue(LEAF).rim();
    }
}
