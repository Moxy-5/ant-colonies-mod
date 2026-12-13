package com.antcolonies.savanna.block.stone;

import com.antcolonies.savanna.registry.StoneBlocks;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A piece of a boulder (Neon's sunken boulders, {@code docs/handoff/deadwood_flats_biome.md} 2B, approved by the user
 * 2026-12-13): the block's eight half-block cells, each there or not, so a boulder is exactly the shape of the approved
 * page ({@code worldgen/BoulderShape}), whose rounded corners stairs and slabs cannot make. {@link #FOOT}: it stands on
 * the ground, dust at its foot. Drawn by {@code client/BoulderModel}.
 *
 * <p>A player climbs it half a block at a time. To an animal's routes it is a fence: never walked through and never
 * stepped onto, so a herd goes round (a big animal's legs on half steps would stand in the stone). A pickaxe gets a slab
 * of savanna stone from each piece; laid by the world only, so it has no item of its own.
 */
public class BoulderBlock extends Block {
    /** The cells by number: 1 east, 2 south, 4 up (0: low north-west). */
    public static final BooleanProperty[] CELLS = {cell("low_nw"), cell("low_ne"), cell("low_sw"), cell("low_se"),
            cell("high_nw"), cell("high_ne"), cell("high_sw"), cell("high_se")};
    public static final BooleanProperty FOOT = BooleanProperty.create("foot");
    /** All eight cells; the four low ones. */
    public static final int FULL = 0xFF, LOW = 0x0F;

    private static final VoxelShape[] SHAPES = new VoxelShape[256];

    public BoulderBlock(Properties properties) {
        super(properties);
        registerDefaultState(with(stateDefinition.any().setValue(FOOT, false), FULL));
    }

    private static BooleanProperty cell(String name) {
        return BooleanProperty.create(name);
    }

    /** This state with these cells (a bit each, {@link #CELLS}' order). */
    public static BlockState with(BlockState state, int cells) {
        for (int i = 0; i < 8; i++) {
            state = state.setValue(CELLS[i], (cells >> i & 1) != 0);
        }
        return state;
    }

    /** Its cells, a bit each. */
    public static int cells(BlockState state) {
        int cells = 0;
        for (int i = 0; i < 8; i++) {
            cells |= state.getValue(CELLS[i]) ? 1 << i : 0;
        }
        return cells;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CELLS).add(FOOT);
    }

    /** The shape of these cells. */
    private static VoxelShape shape(int cells) {
        VoxelShape made = SHAPES[cells];
        if (made == null) {
            made = Shapes.empty();
            for (int i = 0; i < 8; i++) {
                if ((cells >> i & 1) != 0) {
                    double x = (i & 1) * 0.5, z = (i >> 1 & 1) * 0.5, y = (i >> 2) * 0.5;
                    made = Shapes.or(made, Shapes.box(x, y, z, x + 0.5, y + 0.5, z + 0.5));
                }
            }
            SHAPES[cells] = made = made.optimize();
        }
        return made;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(cells(state));
    }

    /** Light and the hiding of faces go by its shape, as with stairs. */
    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return cells(state) != FULL;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.FENCE;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(StoneBlocks.SAVANNA_STONE.get());
    }
}
