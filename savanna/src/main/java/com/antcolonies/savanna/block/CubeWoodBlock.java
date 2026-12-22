package com.antcolonies.savanna.block;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Wood made of quarter-block cubes: a new acacia's limbs ({@link AcaciaLimbBlock}) and the whole of a dead leadwood
 * ({@link LeadwoodLimbBlock}) or a shepherd's tree ({@link GrownLimbBlock}). The cubes are kept in its block entity ({@link AcaciaLimbBlockEntity}, one 64-bit mask per
 * bark tile) and drawn from there ({@code client/AcaciaLimbModel}), since a tree holds hundreds of different ones. It is
 * not whole wood: what asks for a trunk block passes it by.
 */
public abstract class CubeWoodBlock extends Block implements EntityBlock {
    private static final VoxelShape FALLBACK = box(6, 6, 6, 10, 10, 10);
    /** Cubes (of a block's 64) for a whole block of wood, and for each stick of a thinner piece ({@link #woodOrSticks}). */
    private static final int A_BLOCK = 32, A_STICK = 8;

    protected CubeWoodBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AcaciaLimbBlockEntity(pos, state);
    }

    /** The whole block its wood is of ({@code cubes}: its block entity, if it is there). */
    protected abstract ItemLike wood(BlockState state, @Nullable BlockEntity cubes);

    /** Creative's middle mouse button gives a whole block of its wood: it has no item of its own (review R21-56). */
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(wood(state, level.getBlockEntity(pos)));
    }

    /** What the wood of a tree made whole of cubes gives, chopped: a block of it where at least half the block is wood, else sticks (my pick). */
    protected static List<ItemStack> woodOrSticks(LootParams.Builder params, ItemLike wood) {
        return woodOrSticks(params, wood, A_BLOCK);
    }

    /** The same, a block of it from this many of its 64 cubes on. */
    protected static List<ItemStack> woodOrSticks(LootParams.Builder params, ItemLike wood, int aBlock) {
        int cubes = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof AcaciaLimbBlockEntity be ? be.cubes().count() : 0;
        return cubes >= aBlock ? List.of(new ItemStack(wood))
                : cubes >= A_STICK ? List.of(new ItemStack(Items.STICK, cubes / A_STICK)) : List.of();
    }

    /** The cubes. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be && !be.cubes().isEmpty() ? be.shape() : FALLBACK;
    }

    /**
     * To an animal's route it is a wall (its cubes are in its block entity, which Minecraft's own reading cannot see: it
     * took every trunk of cubes for open air, and animals walked into it and pushed; review R18-4). A root no higher than
     * half a block, lying on the ground, is stepped over as before.
     */
    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        VoxelShape wood = getShape(state, level, pos, CollisionContext.empty());
        return wood.min(Direction.Axis.Y) < 1.0E-6 && wood.max(Direction.Axis.Y) <= 0.5 ? null : PathType.BLOCKED;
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
        return true;
    }
}
