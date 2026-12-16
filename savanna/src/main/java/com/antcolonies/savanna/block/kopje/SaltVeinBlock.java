package com.antcolonies.savanna.block.kopje;

import java.util.List;

import com.antcolonies.savanna.registry.SavannaItems;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

/**
 * Salt crust on a grotto's walls ({@code docs/plans/rocky-steppe.md}, step 5; Neon's look): water seeping through the rock leaves its salts
 * where it dries, as in Kenya's Kitum Cave, where elephants come to dig at the walls for them. One block on any of its six sides, as
 * lichen is; each side gives a lump of mineral salt. It grows too slowly to see: it stays as it was laid.
 */
public class SaltVeinBlock extends MultifaceBlock {
    public static final MapCodec<SaltVeinBlock> CODEC = simpleCodec(SaltVeinBlock::new);
    private final MultifaceSpreader spreader = new MultifaceSpreader(this);

    public SaltVeinBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends MultifaceBlock> codec() {
        return CODEC;
    }

    @Override
    public MultifaceSpreader getSpreader() {
        return spreader;
    }

    /** It on these sides. */
    public BlockState on(Iterable<Direction> sides) {
        BlockState state = defaultBlockState();
        for (Direction side : sides) {
            state = state.setValue(getFaceProperty(side), true);
        }
        return state;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(SavannaItems.KOPJE_MINERAL_SALT.get(), availableFaces(state).size()));
    }
}
