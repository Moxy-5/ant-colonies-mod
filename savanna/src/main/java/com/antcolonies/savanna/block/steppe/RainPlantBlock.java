package com.antcolonies.savanna.block.steppe;

import java.util.List;
import java.util.function.Supplier;

import com.antcolonies.savanna.block.SwayingPlant;
import com.antcolonies.savanna.block.plant.Blooming;
import com.antcolonies.savanna.block.plant.StageProperty;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.registry.SavannaTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A plant of the rocky steppe that waits for rain ({@code docs/plans/rocky-steppe.md}, step 3, "the desert bloom"): the resurrection bush, a
 * bundle of dry sticks that is green again within a quarter of a minute, and the fireball lily, a bulb's nose in the gravel that buds and opens.
 * Rain falling on it wakes it, or a bucket of water; it is awake a day or two, and goes back to sleep once no rain falls. One rule for
 * both, each a {@link Kind}. The weather is asked of the world itself: it is no season.
 */
public abstract class RainPlantBlock extends Block implements SwayingPlant, Blooming {
    /** How long a plant still in the rain stays awake before it looks again. */
    private static final int STILL_RAINING = 2400;

    /**
     * What tells one from the other. The times are Neon's card's.
     *
     * @param waking how long it takes to wake, in ticks, at least and at most
     * @param awake  how long it stays awake
     * @param tall   how tall it is drawn at each stage, in sixteenths of a block
     */
    public enum Kind {
        /** The resurrection bush (<i>Myrothamnus flabellifolia</i>), in cracks of the rock. */
        RESURRECTION_BUSH(new StageProperty("state", List.of("dry", "waking", "alive")), new int[] {160, 240}, new int[] {24000, 48000}, new int[] {10, 12, 14}, false,
                () -> SavannaItems.RESURRECTION_BUSH.get()),
        /** The fireball lily (<i>Scadoxus multiflorus</i>), on the gravel the rain runs over; in bloom the bees and the moth drink at it. */
        RAIN_LILY(new StageProperty(List.of("dormant", "bud", "blooming")), new int[] {2000, 5000}, new int[] {24000, 48000}, new int[] {4, 12, 16}, true,
                () -> SavannaItems.KOPJE_RAIN_LILY_BULB.get());

        public final StageProperty stage;
        final int[] waking, awake, tall;
        final boolean nectar;
        final Supplier<Item> gives;

        Kind(StageProperty stage, int[] waking, int[] awake, int[] tall, boolean nectar, Supplier<Item> gives) {
            this.stage = stage;
            this.waking = waking;
            this.awake = awake;
            this.tall = tall;
            this.nectar = nectar;
            this.gives = gives;
        }
    }

    public static class ResurrectionBush extends RainPlantBlock {
        public ResurrectionBush(Properties properties) {
            super(properties);
        }

        @Override
        public Kind kind() {
            return Kind.RESURRECTION_BUSH;
        }
    }

    public static class RainLily extends RainPlantBlock {
        public RainLily(Properties properties) {
            super(properties);
        }

        @Override
        public Kind kind() {
            return Kind.RAIN_LILY;
        }
    }

    protected RainPlantBlock(Properties properties) {
        super(properties);
        registerDefaultState(at(0));
    }

    /** (Asked while the block is being made too: a constant of the class.) */
    public abstract Kind kind();

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(kind().stage);
    }

    /** It asleep (0), waking (1) or awake (2). */
    public BlockState at(int how) {
        return stateDefinition.any().setValue(kind().stage, kind().stage.names().get(how));
    }

    public int how(BlockState state) {
        return kind().stage.names().indexOf(state.getValue(kind().stage));
    }

    // ---- the rain ----

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return how(state) == 0;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.isRainingAt(pos)) {
            level.setBlock(pos, at(1), Block.UPDATE_CLIENTS);
        }
    }

    /** Waking or awake, however it came to be, it knows when that ends. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState was, boolean moving) {
        int how = how(state);
        if (how > 0 && state != was) {
            int[] ticks = how == 1 ? kind().waking : kind().awake;
            level.scheduleTick(pos, this, level.random.nextIntBetweenInclusive(ticks[0], ticks[1]));
        }
    }

    /** Gone: when it would have ended goes with it, or one planted here again would wait for that (review R18-13). */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!next.is(this) && level instanceof ServerLevel server) {
            server.getBlockTicks().clearArea(new BoundingBox(pos));
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int how = how(state);
        if (how == 2 && level.isRainingAt(pos)) {
            level.scheduleTick(pos, this, STILL_RAINING);
        } else if (how > 0) {
            level.setBlock(pos, at(how == 1 ? 2 : 0), Block.UPDATE_CLIENTS);
        }
    }

    /** A bucket of water poured over it is rain enough. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.WATER_BUCKET) || how(state) != 0) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof ServerLevel server) {
            level.setBlock(pos, at(1), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.8F, 1.1F);
            server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 24, 0.25, 0.2, 0.25, 0);
            player.setItemInHand(hand, BucketItem.getEmptySuccessItem(stack, player));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    // ---- where it stands ----

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState under = level.getBlockState(pos.below());
        return under.is(BlockTags.DIRT) || under.is(BlockTags.SAND) || under.is(SavannaTags.PLANTS_ROOT_IN_ROCK);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(3, 0, 3, 13, kind().tall[how(state)], 13);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(kind().gives.get()));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(kind().gives.get());
    }

    // ---- the bees and the moth, and how it bends ----

    @Override
    public int blooms(BlockState state) {
        return kind().nectar && how(state) == 2 ? FLOWER : 0;
    }

    @Override
    public boolean feedsMoths() {
        return kind().nectar;
    }

    @Override
    public Feel feel() {
        return kind().nectar ? Feel.SOFT : Feel.STIFF;
    }

    @Override
    public double swayTop(BlockState state) {
        return kind().tall[how(state)] / 16.0;
    }

    @Override
    public double swaySpread(BlockState state) {
        return 0.4;
    }
}
