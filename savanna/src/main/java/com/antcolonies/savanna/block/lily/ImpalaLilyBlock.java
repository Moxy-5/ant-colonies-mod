package com.antcolonies.savanna.block.lily;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.registry.LilyBlocks;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A grown impala lily (Adenium multiflorum; {@code docs/plans/lilies-and-moth.md}, step 2; Neon's V2.2 models since
 * 2026-12-07, {@code docs/handoff/savanna_lilies.md}): a woody root crown and curving stems in one of five forms
 * ({@link LilyShape}), its guards in every block its crown reaches. Its trunk is
 * solid, a post half a block wide and {@link #TRUNK_TALL} tall, a wall to routes two blocks high (its root block and the
 * guard over it); its crown is not. Poisonous: nothing eats it. A succulent: a grass fire scorches it without harm (its
 * blocks never burn).
 * <ul>
 * <li><b>Its round:</b> Minecraft's random ticks move it on ({@link ImpalaLilyStage}, about 11 days a round), all year
 * for now (the real one flowers in the dry season: one change here when the seasons come).</li>
 * <li><b>Its pods</b> split and let silky seeds drift off on the wind (a few white tufts from its crown).</li>
 * <li>Broken, a grown one gives its seed ({@link SavannaItems#IMPALA_LILY_SEED}; three from one in pods).</li>
 * </ul>
 */
public class ImpalaLilyBlock extends GrownLilyBlock implements com.antcolonies.savanna.block.plant.Blooming {
    public static final EnumProperty<ImpalaLilyStage> STAGE = EnumProperty.create("stage", ImpalaLilyStage.class);
    /**
     * The trunk's height, in blocks: a post 0.5 wide, under the top of every form at every stage (Neon's lowest, the
     * low cushion in leaf, is 0.76 tall), so it never stands out over the plant (my pick, 2026-12-07; it was 1.2 for the
     * first lilies, 1.7 tall).
     */
    public static final double TRUNK_TALL = 0.75;
    private static final VoxelShape TRUNK = Block.box(4, 0, 4, 12, TRUNK_TALL * 16, 12);

    public ImpalaLilyBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, 0).setValue(FACING, Direction.NORTH)
                .setValue(STAGE, ImpalaLilyStage.LEAFY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, FACING, STAGE);
    }

    @Override
    public String species() {
        return "impala_lily";
    }

    @Override
    public String stageName(BlockState state) {
        return state.getValue(STAGE).getSerializedName();
    }

    /** Whether the ground under pos holds an impala lily: grass, dirt, coarse dirt and the rest of the dirt tag, or sand. */
    public static boolean soil(LevelReader level, BlockPos pos) {
        BlockState under = level.getBlockState(pos.below());
        return under.is(BlockTags.DIRT) || under.is(BlockTags.SAND);
    }

    @Override
    public boolean soilUnder(LevelReader level, BlockPos pos) {
        return soil(level, pos);
    }

    @Override
    protected PlantGuardBlock guardBlock() {
        return LilyBlocks.IMPALA_LILY_GUARD.get();
    }

    @Override
    public Block youngBlock() {
        return LilyBlocks.IMPALA_LILY_YOUNG.get();
    }

    @Override
    public Block smallBlock() {
        return LilyBlocks.IMPALA_LILY_SEEDLING.get();
    }

    /** A succulent, slow (my picks): a seedling young in about 4 days, grown in about 8 more. */
    @Override
    public float smallDays() {
        return 4F;
    }

    @Override
    public float youngDays() {
        return 8F;
    }

    @Override
    public Item seedItem() {
        return SavannaItems.IMPALA_LILY_SEED.get();
    }

    /** It grows on through the dry season (the real one flowers in it). */
    @Override
    public boolean youngRestWhenDry() {
        return false;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return TRUNK;
    }

    // ---- its round ----

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ImpalaLilyStage stage = state.getValue(STAGE);
        if (random.nextFloat() * stage.days * TICKS_A_DAY < 1F) {
            level.setBlock(pos, state.setValue(STAGE, stage.next()), Block.UPDATE_CLIENTS);
        }
    }

    /** Its pods split: now and then a silky seed drifts off its crown on the wind (white ash's look, my pick). */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(STAGE) != ImpalaLilyStage.PODS || random.nextInt(5) != 0) {
            return;
        }
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.6;
        double y = pos.getY() + 1.0 + random.nextDouble() * 0.7;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.6;
        level.addParticle(ParticleTypes.WHITE_ASH, x, y, z, 0.03 + random.nextDouble() * 0.02, 0.006, 0.01);
    }

    // ---- routes go round its trunk ----

    @Override
    public boolean guardWall(BlockState root, int ox, int oy, int oz) {
        return ox == 0 && oz == 0;                      // the guard over the trunk: a wall two blocks tall
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.BLOCKED;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(SavannaItems.IMPALA_LILY_SEED.get());
    }

    /** Its flower points for the honey bees' food (the bees' plan, stage 2). */
    @Override
    public int blooms(BlockState state) {
        return state.getValue(STAGE) == ImpalaLilyStage.FLOWERING ? BUSH : 0;
    }
}
