package com.antcolonies.savanna.block.steppe;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;

/**
 * Crust lichen on the kopjes' rock ({@code docs/plans/rocky-steppe.md}, step 3; Neon's look), orange, gold or sage: one block clinging to any of its
 * six sides as Minecraft's glow lichen does, without the light. It grows too slowly to see: it stays as it was laid.
 */
public class GraniteLichenBlock extends MultifaceBlock {
    public static final MapCodec<GraniteLichenBlock> CODEC = simpleCodec(GraniteLichenBlock::new);

    public enum Tone implements StringRepresentable {
        ORANGE("orange"), GOLD("gold"), SAGE("sage");

        private final String name;

        Tone(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Tone> TONE = EnumProperty.create("tone", Tone.class);
    private final MultifaceSpreader spreader = new MultifaceSpreader(this);

    public GraniteLichenBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TONE, Tone.ORANGE));
    }

    @Override
    protected MapCodec<? extends MultifaceBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TONE);
    }

    @Override
    public MultifaceSpreader getSpreader() {
        return spreader;
    }

    /** It on these sides. */
    public BlockState on(Tone tone, Iterable<Direction> sides) {
        BlockState state = defaultBlockState().setValue(TONE, tone);
        for (Direction side : sides) {
            state = state.setValue(getFaceProperty(side), true);
        }
        return state;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState there = context.getLevel().getBlockState(context.getClickedPos()), state = super.getStateForPlacement(context);
        return state == null || there.is(this) ? state : state.setValue(TONE, Tone.values()[context.getLevel().getRandom().nextInt(3)]);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(this, availableFaces(state).size()));
    }
}
