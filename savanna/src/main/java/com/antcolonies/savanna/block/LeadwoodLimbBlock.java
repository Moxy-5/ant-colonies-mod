package com.antcolonies.savanna.block;

import java.util.List;

import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.worldgen.DeadForestFeature;
import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

/**
 * The wood of a dead leadwood of the deadwood flats, trunk, roots and boughs alike: quarter-block cubes
 * ({@link CubeWoodBlock}; the trees: {@code tree/leadwood}). Chopped it gives a block of leadwood where at least half the
 * block is wood, else sticks (my pick). Nothing eats it: real leadwood is so hard and heavy that termites leave it alone,
 * which is why the dead trees stand for centuries. A blast that takes some of it counts as a chop: what hung on it comes down.
 */
public class LeadwoodLimbBlock extends CubeWoodBlock {
    public static final MapCodec<LeadwoodLimbBlock> CODEC = simpleCodec(LeadwoodLimbBlock::new);

    public LeadwoodLimbBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        if (level instanceof ServerLevel server) {
            DeadForestFeature.wake(server, pos);
            Forest.get(server).brokenAt(pos);
        }
        super.onBlockExploded(state, level, pos, explosion);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return woodOrSticks(params, LeadwoodBlocks.DEAD_WOOD);
    }

    @Override
    protected ItemLike wood(BlockState state, @Nullable BlockEntity cubes) {
        return LeadwoodBlocks.DEAD_WOOD;
    }
}
