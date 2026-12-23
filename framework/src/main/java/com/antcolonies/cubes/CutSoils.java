package com.antcolonies.cubes;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.colony.LandReady;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The ground by cubes: how much of a block is left, of what soil, and taking cubes out. The only door to it: nobody else
 * reads or writes a cut block's stored cubes, so how they are kept can change behind it. Digging for a colony goes through
 * {@link CubeDig#dig}, which pays and tells; this only changes the ground. How it is built and why:
 * {@code docs/plans/half-tunnels.md}, "The cube block".
 */
public final class CutSoils {
    /** Soils that may be dug cube by cube (data/colonyframework/tags/block/cuttable.json); a species mod may add its own. */
    public static final TagKey<Block> CUTTABLE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ColonyFrameworkMod.MODID, "cuttable"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ColonyFrameworkMod.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ColonyFrameworkMod.MODID);

    /**
     * Any soil with some of its cubes gone. {@code forceSolidOn}: water does not wash it away. Never {@code dynamicShape}:
     * Minecraft's shortcuts, and our {@code speed/PlainGround}, would stop for the whole section it lies in.
     */
    public static final DeferredBlock<CutSoilBlock> BLOCK = BLOCKS.registerBlock("cut_soil", CutSoilBlock::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.DIRT).strength(0.5F).forceSolidOn().pushReaction(PushReaction.BLOCK).noLootTable()
            .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false).isRedstoneConductor((state, level, pos) -> false));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CutSoilBlockEntity>> ENTITY = ENTITIES.register("cut_soil",
            () -> BlockEntityType.Builder.of(CutSoilBlockEntity::new, BLOCK.get()).build(null));

    private CutSoils() {
    }

    /** Called once while the framework loads. */
    public static void signUp(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ENTITIES.register(modEventBus);
    }

    /** Whether this whole block may be dug in cubes. */
    public static boolean mayCut(BlockState state) {
        return state.is(CUTTABLE) && canBeSoil(state);
    }

    /** Whether a cut block can be made of this: a plain whole block with nothing stored in it. Without this a bad save could crash the game. */
    static boolean canBeSoil(BlockState state) {
        return !(state.getBlock() instanceof CutSoilBlock) && !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && state.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    /**
     * The cubes left of the block at {@code pos} ({@link CubeMask}): none where one can walk through (air, a tuft of grass),
     * all 64 for every other block that is not cut, stone and water too. The land there must be loaded.
     */
    public static long remaining(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof CutSoilBlock) {
            return CutSoilBlock.cut(level, pos).cubes();
        }
        boolean open = state.isAir() || state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty()
                && !state.is(BlockTags.FIRE) && !state.is(Blocks.COBWEB) && !state.is(Blocks.POWDER_SNOW);
        return open ? CubeMask.EMPTY : CubeMask.FULL;
    }

    /** The world as the cube rules see it. Land that is not loaded is full, and is never loaded by asking. */
    public static CubeGround ground(Level level) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        return (x, y, z) -> LandReady.at(level, x, z) ? remaining(level, at.set(x, y, z)) : CubeMask.FULL;
    }

    /** The soil the block at {@code pos} is of: a cut block's own soil, else the block itself. */
    public static BlockState soilAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof CutSoilBlock ? CutSoilBlock.cut(level, pos).soil() : state;
    }

    /**
     * Takes cubes out of the soil at {@code pos}: those of {@code cubes} that are still there, given back. The first turns
     * the block into cut soil, the last into air. Nothing happens to what is no soil. Pays nobody and tells nobody.
     */
    static long take(ServerLevel level, BlockPos pos, long cubes) {
        BlockState state = level.getBlockState(pos);
        CutSoilBlockEntity.Cut cut = state.getBlock() instanceof CutSoilBlock ? CutSoilBlock.cut(level, pos)
                : mayCut(state) ? new CutSoilBlockEntity.Cut(state, CubeMask.FULL) : null;
        long gone = cut == null ? 0 : cut.cubes() & cubes;
        if (gone == 0) {
            return 0;
        }
        return put(level, pos, state, cut.cubes() & ~gone, cut.soil()) ? gone : 0;
    }

    /**
     * Lays cubes of soil down at {@code pos}, where there is air, a plant that gives way, or soil already cut (of whatever soil:
     * a block is of one only, the first one's). Those that were free there are given back. {@code soil}: as in {@link #mayCut},
     * else nothing happens. Pays nobody and tells nobody.
     */
    public static long lay(ServerLevel level, BlockPos pos, BlockState soil, long cubes) {
        BlockState state = level.getBlockState(pos);
        long there;
        if (state.getBlock() instanceof CutSoilBlock) {
            CutSoilBlockEntity.Cut cut = CutSoilBlock.cut(level, pos);
            there = cut.cubes();
            soil = cut.soil();
        } else if ((state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty()) && canBeSoil(soil)) {
            there = CubeMask.EMPTY;
        } else {
            return 0;
        }
        long laid = cubes & ~there;
        return laid != 0 && put(level, pos, state, there | laid, soil) ? laid : 0;
    }

    /**
     * Sets how much of {@code soil} is at {@code pos}, for digging, and later for filling and repairs: the ordinary block
     * for all 64 cubes, air for none. Marks the ground as changed. {@code before}: the block there now.
     */
    private static boolean put(ServerLevel level, BlockPos pos, BlockState before, long cubes, BlockState soil) {
        if (CubeMask.isEmpty(cubes) || CubeMask.isFull(cubes)) {
            if (!level.setBlock(pos, CubeMask.isEmpty(cubes) ? Blocks.AIR.defaultBlockState() : soil, Block.UPDATE_ALL)) {
                return false;
            }
        } else {
            BlockState after = CutSoilBlock.stateFor(cubes);
            // The neighbours are told last: a flower on top asks what it stands on, and the block must know its soil by then.
            if (after != before && !level.setBlock(pos, after, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) {
                return false;
            }
            if (!(level.getBlockEntity(pos) instanceof CutSoilBlockEntity entity)) {
                return false;
            }
            entity.set(new CutSoilBlockEntity.Cut(soil, cubes));
            if (after != before) {
                level.markAndNotifyBlock(pos, level.getChunkAt(pos), before, after, Block.UPDATE_ALL, Block.UPDATE_LIMIT);
                breakWhatStoodOn(level, pos, before, after);
            }
        }
        GroundVersions.mark(level, pos);
        if (CubeMask.isEmpty(cubes) && soil.getBlock() instanceof DugAway told) {
            told.dugAway(level, pos);
        }
        return true;
    }

    /** The top is no longer whole: a plant or snow on it goes, as many plants only ask what kind of block is under them. */
    private static void breakWhatStoodOn(ServerLevel level, BlockPos pos, BlockState before, BlockState after) {
        boolean wasWhole = !(before.getBlock() instanceof CutSoilBlock) || before.getValue(CutSoilBlock.UP);
        BlockPos above = pos.above();
        BlockState on = level.getBlockState(above);
        if (wasWhole && !after.getValue(CutSoilBlock.UP) && !on.isAir() && on.getFluidState().isEmpty()
                && on.getPistonPushReaction() == PushReaction.DESTROY && on.getCollisionShape(level, above).isEmpty()) {
            level.destroyBlock(above, true);
        }
    }

    /** Puts right a cut block whose sides do not fit its cubes, or that has all or none of them (a command, a turned building, a broken save). */
    static void settle(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof CutSoilBlock) {
            CutSoilBlockEntity.Cut cut = CutSoilBlock.cut(level, pos);
            if (!CutSoilBlock.fits(state, cut.cubes())) {
                put(level, pos, state, cut.cubes(), cut.soil());
            }
        }
    }
}
