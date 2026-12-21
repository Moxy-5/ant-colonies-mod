package com.antcolonies.savanna.block;

import com.antcolonies.savanna.worldgen.EagleNests;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The martial eagle's nest (2026-11-30, {@code docs/plans/eagle-nest.md}; Neon's look, approved by the user): a big
 * platform of sticks in its tree's main fork, one block whose model reaches a block past its cell on every side (up to
 * 3 blocks across). Built stick by stick (Neon's 32-step nest, 2026-11-30 evening): {@link #BUILD} 1 to 32, each step
 * one load more than the one before (Neon's build list, {@code nest/eagle_eyrie_build_plan.json}): 1 to 6 the sticks
 * across the fork, 7 to 15 the platform, 16 to 24 the rim, 25 and 26 the dead grass of the cup, 27 the down, 28 the
 * green sprigs ({@link #LINED}, the first an egg is laid in), 29 to 32 the years' top-ups ({@link #OLD}). Its solid part
 * is the middle cell up to the cup's floor, where a bird (or a player) stands; an egg lies in the cell over it
 * ({@link EagleEggBlock}). It rests on its tree's wood: the wood under it gone (a fall, an axe, a fire), it comes down as
 * sticks and its egg goes with it (review R13-5).
 */
public class EagleNestBlock extends Block {
    public static final MapCodec<EagleNestBlock> CODEC = simpleCodec(EagleNestBlock::new);
    /** The last step of the build. */
    public static final int FULL = 32;
    public static final IntegerProperty BUILD = IntegerProperty.create("build", 1, FULL);
    /** The lined nest (dead grass, down and green sprigs in), the first an egg is laid in. */
    public static final int LINED = 28;
    /** An old nest, topped up over the years: its cup at the block's top, an egg lying in the cell over it as on a floor. */
    public static final int OLD = FULL;
    /**
     * Each step's floor (pixels over the block's foot), measured from Neon's models: the highest stick or straw over the
     * middle of the cup (2.4 to 5.1 while the fork sticks go in, 8.2 on the platform, 12 on the lined cup's straw, 15.6 on
     * the old one's, kept at the block's top so its egg lies in the cell over it as before).
     */
    private static final double[] FLOOR = {
        2.4, 3.3, 3.8, 3.8, 4.4, 4.4, 5.1, 5.1, 5.1, 5.1, 5.1, 5.1, 5.1, 5.1,   // 1 to 14
        8.2, 8.2, 8.2, 8.2, 8.2, 8.2, 8.2, 8.2, 8.2, 8.2,                       // 15 to 24
        12.0, 12.0, 12.0, 12.0, 12.0, 12.0, 12.0,                               // 25 to 31
        16.0                                                                    // 32
    };
    private static final VoxelShape[] SHAPES = new VoxelShape[FLOOR.length];
    /**
     * Each step's load (Neon's build list, {@code nest/eagle_eyrie_build_plan.json}, 2026-11-30 night: the unit test
     * {@code EagleNestStepsTest} keeps the two the same): {@code f} a forked stick, {@code t} a thorny one, {@code g} a
     * green sprig, {@code s} a scatter of twigs, {@code d} dead grass, {@code w} the down (no trip: she adds it after
     * preening on the nest).
     */
    public static final String LOADS = "fftftfssftftftfftftftftfddwgftfd";

    static {
        for (int i = 0; i < FLOOR.length; i++) {
            SHAPES[i] = Block.box(0, 0, 0, 16, FLOOR[i], 16);
        }
    }

    public EagleNestBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BUILD, LINED));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BUILD);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(BUILD) - 1];
    }

    /**
     * It rests on a tree's wood, read as the nest finder reads it ({@link EagleNests#wood}: living, dead or charred, a limb
     * grown into the leaves too), so it stands wherever new land puts one or its pair may build one.
     */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return EagleNests.wood(level.getBlockState(pos.below()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction facing, BlockState facingState, LevelAccessor level, BlockPos pos, BlockPos facingPos) {
        return facing == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    /** The cup's floor, where a bird stands (blocks over the block's foot). */
    public static double floor(BlockState state) {
        return floor(state.getValue(BUILD));
    }

    /** The floor of a nest built this far (blocks over the block's foot). */
    public static double floor(int build) {
        return FLOOR[build - 1] / 16.0;
    }

    /** The load of step {@code step} (1 to 32; see {@link #LOADS}). */
    public static char load(int step) {
        return LOADS.charAt(step - 1);
    }

    /** Whether step {@code step} is dead grass (else a stick, or the down). */
    public static boolean grassStep(int step) {
        return load(step) == 'd';
    }

    /** Whether an egg may be laid in it: a lined nest (or an old one). */
    public static boolean lined(BlockState state) {
        return state.getBlock() instanceof EagleNestBlock && state.getValue(BUILD) >= LINED;
    }

    /** Whether an egg over it is drawn low, down in the cup (every lined nest but an old one, whose cup is at the top). */
    public static boolean lowCup(BlockState state) {
        return state.getBlock() instanceof EagleNestBlock && state.getValue(BUILD) < OLD;
    }
}
