package com.antcolonies.savanna.block;

import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A leaf cell of a new acacia's crown (Neon's V2, the remake's step 4): a whole block in one of three tones (sunlit top,
 * middle, shaded underside), or the umbrella thorn's rim, a feathered plate on the cell's upper half. As the page draws
 * them, leaves hide the sides they share: a whole leaf hides its side against another whole leaf (in a leaf block or a
 * limb block holding a leaf); a rim hides its sides (not its top or bottom) against any leaf.
 */
public class AcaciaLeavesBlock extends Block {
    public static final MapCodec<AcaciaLeavesBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.fieldOf("rim").forGetter(b -> b.rim), propertiesCodec()).apply(i, AcaciaLeavesBlock::new));

    public enum Tone implements StringRepresentable {
        /** {@code DRY}: dried brown, the day the tree dies (the remake's step 6; Neon's scorched leaves, as today's trees
         * wither and scorch to one dead leaf). */
        TOP("top"), MID("mid"), SHADE("shade"), DRY("dry");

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
    private static final VoxelShape RIM = box(0, 8, 0, 16, 16, 16);

    /** No leaf, a whole leaf cell, a rim: what {@link #leafKind} answers. */
    public static final int NONE = 0, CUBE = 1, RIM_LEAF = 2;

    private final boolean rim;

    public AcaciaLeavesBlock(boolean rim, Properties properties) {
        super(properties);
        this.rim = rim;
        registerDefaultState(defaultBlockState().setValue(TONE, Tone.MID).setValue(TreeLeavesBlock.SCORCHED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TONE, TreeLeavesBlock.SCORCHED);
    }

    public boolean rim() {
        return rim;
    }

    /** Creative's middle mouse button: a new acacia's crown has no item of its own, it gives its tree's leaves (review R21-56). */
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return asItem() != Items.AIR ? super.getCloneItemStack(level, pos, state)
                : new ItemStack(state.is(AcaciaBlocks.CAMEL_THORN.leaves().get()) ? TreeBlocks.CAMEL_THORN.leaves() : TreeBlocks.UMBRELLA_THORN.leaves());
    }

    /** What leaf a new acacia's block holds: {@link #NONE}, {@link #CUBE} or {@link #RIM_LEAF}. */
    public static int leafKind(BlockState s) {
        if (s.getBlock() instanceof AcaciaLeavesBlock l) {
            return l.rim ? RIM_LEAF : CUBE;
        }
        if (s.getBlock() instanceof AcaciaLimbBlock) {
            AcaciaLimbBlock.Leaf leaf = s.getValue(AcaciaLimbBlock.LEAF);
            return leaf == AcaciaLimbBlock.Leaf.NONE ? NONE : leaf.rim() ? RIM_LEAF : CUBE;
        }
        return NONE;
    }

    /** Whether a leaf of this kind hides its side toward a neighbour holding {@code other} (the page's rule). */
    public static boolean hidesSide(int kind, int other, Direction dir) {
        if (kind == CUBE) {
            return other == CUBE;
        }
        return kind == RIM_LEAF && dir.getAxis().isHorizontal() && other != NONE;
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction dir) {
        return hidesSide(rim ? RIM_LEAF : CUBE, leafKind(adjacent), dir);
    }

    /** Nothing to an elephant, which walks through a crown's edge; as it looks to anyone else. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return com.antcolonies.savanna.animal.AfricanElephantEntity.asks(context) ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return rim ? RIM : Shapes.block();
    }

    /**
     * Fire (the remake's step 7, as today's leaves): a green leaf feeds a fire beside it but never burns away; scorched
     * ({@link TreeLeavesBlock#SCORCHED}, drawn in the dry paint) it feeds it no more and greens again over the days; a
     * dying tree's dry leaf burns like Minecraft's.
     */
    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(TreeLeavesBlock.SCORCHED) ? 0
                : state.getValue(TONE) == Tone.DRY ? 100 : super.getFlammability(state, level, pos, direction);
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(TreeLeavesBlock.SCORCHED) ? 30
                : state.getValue(TONE) == Tone.DRY ? 60 : super.getFireSpreadSpeed(state, level, pos, direction);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(TreeLeavesBlock.SCORCHED);
    }

    /** A scorched leaf greens again, unless a fire still burns beside it ({@link TreeLeavesBlock#regreen}). */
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
        return rim;
    }
}
