package com.antcolonies.savanna.block;

import com.antcolonies.savanna.registry.SavannaBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Only there so that the roots are drawn anew each frame, as they sway ({@link TreeRootsBlock}). It keeps nothing. */
public class TreeRootsBlockEntity extends BlockEntity {
    public TreeRootsBlockEntity(BlockPos pos, BlockState state) {
        super(SavannaBlockEntities.TREE_ROOTS.get(), pos, state);
    }
}
