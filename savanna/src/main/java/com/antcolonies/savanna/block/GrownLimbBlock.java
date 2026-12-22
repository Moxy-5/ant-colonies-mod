package com.antcolonies.savanna.block;

import java.util.List;

import com.antcolonies.savanna.tree.acacia.AcaciaTiles;
import com.antcolonies.savanna.tree.cube.CubeKind;
import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * The wood of a tree made whole of quarter-block cubes that grows up ({@link CubeKind}: the shepherd's tree, the corkwood,
 * the rock fig), trunk, roots and boughs alike, its leaves grown round its thinner boughs ({@link AcaciaLimbBlock}).
 */
public class GrownLimbBlock extends AcaciaLimbBlock {
    public static final MapCodec<GrownLimbBlock> CODEC = simpleCodec(GrownLimbBlock::new);

    public GrownLimbBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return woodOrSticks(params, wood(state, params.getOptionalParameter(LootContextParams.BLOCK_ENTITY)));
    }

    @Override
    protected ItemLike wood(BlockState state, @Nullable BlockEntity cubes) {
        return CubeKind.of(state).wood(cubes instanceof AcaciaLimbBlockEntity be && be.cubes().hasTile(AcaciaTiles.DEAD_SILVER)).getBlock();
    }
}
