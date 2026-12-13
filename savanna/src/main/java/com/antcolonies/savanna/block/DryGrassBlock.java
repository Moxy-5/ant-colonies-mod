package com.antcolonies.savanna.block;

import com.antcolonies.savanna.registry.SavannaBlocks;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A tuft of Dry Grass, the savanna grass Macrotermes live on (like real red oat grass and thatching grass). It grows up
 * {@link Growth#GREEN}, starts {@link Growth#DRYING} from the tips, and ends up {@link Growth#DRY} (straw coloured),
 * where it stays until something eats it. Termites only take it once it is dry: real Macrotermes eat dead plant
 * material, not living grass. Each step takes about a day and a half on average (random ticks), so a green tuft is dry
 * after about three in-game days (my pick). {@link Growth#LUSH} is the well-watered land's grass, the woodland's and the
 * riverside's, where it stands in place of Minecraft's own (the user, 2026-12-13): it stays green for good, so the
 * grazers there always find fresh grass and the termites no more food than before. {@link Growth#CLIPPED} is the deadwood
 * flats' last grass: dead stubble, half a tuft's food to the termites and none to a grazer. Later, seasons (Serene Seasons) can
 * make whole areas dry out together.
 * Placed by hand it is dry (ready for the termites); world generation puts down all three. Bone meal makes it grow into
 * {@link TallDryGrassBlock}. Dry grass burns well, green grass less so.
 */
public class DryGrassBlock extends BushBlock implements BonemealableBlock, SwayingPlant {
    public static final MapCodec<DryGrassBlock> CODEC = simpleCodec(DryGrassBlock::new);

    /** How far a tuft has dried. */
    public enum Growth implements StringRepresentable {
        GREEN("green"), DRYING("drying"), DRY("dry"), LUSH("lush"), CLIPPED("clipped");

        private final String name;

        Growth(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        /** The next step (dry stays dry, lush stays lush, clipped stays clipped). */
        public Growth next() {
            return this == GREEN ? DRYING : this == DRYING ? DRY : this;
        }

        /** Whether it is still on its way to dry. */
        public boolean dries() {
            return this == GREEN || this == DRYING;
        }

        /** Whether it is dead grass: gold, nothing in it for a grazer. */
        public boolean dead() {
            return this == DRY || this == CLIPPED;
        }
    }

    public static final EnumProperty<Growth> GROWTH = EnumProperty.create("growth", Growth.class);

    /**
     * Out of how many random ticks one dries the grass a step (a block gets a random tick about every 68 seconds, so 27
     * is about 30 minutes, a day and a half). My pick.
     */
    static final int DRY_CHANCE = 27;

    /** The lush tuft: what fresh grass is put down as wherever the savanna's code grows some. */
    public static BlockState lush() {
        return SavannaBlocks.DRY_GRASS.get().defaultBlockState().setValue(GROWTH, Growth.LUSH);
    }

    /** The lush plant two blocks tall (its lower half; {@link DoublePlantBlock#placeAt} sets both). */
    public static BlockState tallLush() {
        return SavannaBlocks.TALL_DRY_GRASS.get().defaultBlockState().setValue(GROWTH, Growth.LUSH);
    }

    /**
     * How long (ticks, a day and a half: what {@link #DRY_CHANCE} comes to on random ticks) one step of drying takes
     * for a tuft a colony ate and keeps the time of ({@code BarePatches}; review R5-53: Minecraft gives no random ticks
     * beside a spectator or far from every player, so eaten grass grew back green and never became food again).
     */
    public static final int STEP_TICKS = 36000;

    /**
     * The tuft standing at {@code pos} (short or tall, both halves) dries one step, if it is one and not dry yet.
     * Returns how dry it is after, or null if no tuft that dries stands there (a lush one never does).
     */
    @org.jetbrains.annotations.Nullable
    public static Growth dryOneStep(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(GROWTH) || !(state.getBlock() instanceof DryGrassBlock || state.getBlock() instanceof TallDryGrassBlock)) {
            return null;
        }
        Growth growth = state.getValue(GROWTH);
        if (!growth.dries()) {
            return growth == Growth.DRY ? growth : null;
        }
        level.setBlock(pos, state.setValue(GROWTH, growth.next()), 3);
        BlockState top = level.getBlockState(pos.above());
        if (state.getBlock() instanceof TallDryGrassBlock && top.is(state.getBlock())) {
            level.setBlock(pos.above(), top.setValue(GROWTH, growth.next()), 3);
        }
        return growth.next();
    }

    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 13.0, 14.0);

    public DryGrassBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GROWTH, Growth.DRY));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GROWTH);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 offset = state.getOffset(level, pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }

    // How it bends in the wind ({@code client/LilySway}).

    @Override
    public Feel feel() {
        return Feel.GRASS;
    }

    @Override
    public double swayTop(BlockState state) {
        return 1;
    }

    @Override
    public double swaySpread(BlockState state) {
        return 0.5;
    }

    @Override
    public boolean strawy(BlockState state) {
        return state.getValue(GROWTH).dead();
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(GROWTH).dries();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(DRY_CHANCE) == 0) {
            level.setBlock(pos, state.setValue(GROWTH, state.getValue(GROWTH).next()), 3);
        }
    }

    // Bone meal makes a tuft grow tall (as dry or green as it was), if there is room above it.

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return level.getBlockState(pos.above()).isAir();
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        Growth growth = state.getValue(GROWTH) == Growth.CLIPPED ? Growth.DRY : state.getValue(GROWTH); // (no tall plant is clipped)
        BlockState tall = SavannaBlocks.TALL_DRY_GRASS.get().defaultBlockState().setValue(GROWTH, growth);
        if (tall.canSurvive(level, pos) && level.isEmptyBlock(pos.above())) {
            DoublePlantBlock.placeAt(level, tall, pos, 2);
        }
    }

    // Fire: dry grass catches and spreads fire like vanilla grass, green grass half as well.

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return flammability(state);
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return fireSpread(state);
    }

    /** How easily this grass burns away (vanilla grass: 100). */
    static int flammability(BlockState state) {
        return fresh(state) ? 50 : 100;
    }

    /** How easily this grass catches fire (vanilla grass: 60). */
    static int fireSpread(BlockState state) {
        return fresh(state) ? 30 : 60;
    }

    private static boolean fresh(BlockState state) {
        return state.getValue(GROWTH) == Growth.GREEN || state.getValue(GROWTH) == Growth.LUSH;
    }
}
