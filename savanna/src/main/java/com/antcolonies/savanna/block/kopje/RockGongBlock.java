package com.antcolonies.savanna.block.kopje;

import com.antcolonies.savanna.registry.SavannaParticles;
import com.antcolonies.savanna.registry.SavannaSounds;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A rock gong ({@code docs/plans/rocky-steppe.md}, step 5; Neon's model): a loose granite slab balanced on two stones on a kopje's sunny
 * terrace, as on the Moru kopjes in the Serengeti, where people struck such slabs with stones and they rang. Struck (a click, a hit, an
 * arrow) it rings at its {@link #PITCH} (low, mid or high, {@code tools/rock_gong_sound.py}), heard about {@link #HEARD} blocks away,
 * and rings of sound spread flat from it ({@code client/GongWaveParticle}). It stands on rock or ground; a pickaxe takes it.
 */
public class RockGongBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<RockGongBlock> CODEC = simpleCodec(RockGongBlock::new);
    /** How far it is heard (blocks; my pick): a ringing stone carries across the plain. */
    public static final int HEARD = 48;
    /** The rings of sound sent at each strike, each waiting this many ticks more (my picks: three beats of the note). */
    static final int[] RINGS = {0, 7, 14};

    public enum Pitch implements StringRepresentable {
        LOW("low"), MID("mid"), HIGH("high");

        private final String name;

        Pitch(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        SoundEvent sound() {
            return switch (this) {
                case LOW -> SavannaSounds.GONG_LOW.get();
                case MID -> SavannaSounds.GONG_MID.get();
                case HIGH -> SavannaSounds.GONG_HIGH.get();
            };
        }
    }

    public static final EnumProperty<Pitch> PITCH = EnumProperty.create("pitch", Pitch.class);
    private static final VoxelShape ALONG_X = Block.box(0.5, 0, 2, 15.5, 9, 14), ALONG_Z = Block.box(2, 0, 0.5, 14, 9, 15.5);

    public RockGongBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PITCH, Pitch.MID));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PITCH);
    }

    /** It lying this way with this note. */
    public BlockState lying(Direction facing, Pitch pitch) {
        return defaultBlockState().setValue(FACING, facing).setValue(PITCH, pitch);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_X : ALONG_Z;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return lying(context.getHorizontalDirection(), Pitch.values()[context.getLevel().getRandom().nextInt(Pitch.values().length)]);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        ring(level, pos, state, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        ring(level, pos, state, player);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        ring(level, hit.getBlockPos(), state, projectile.getOwner() != null ? projectile.getOwner() : projectile);
    }

    /** Rings it: the note at its pitch, heard {@link #HEARD} blocks off, and its rings of sound. */
    public static void ring(Level level, BlockPos pos, BlockState state, Entity by) {
        if (!(level instanceof ServerLevel server) || !(state.getBlock() instanceof RockGongBlock)) {
            return;
        }
        server.playSound(null, pos, state.getValue(PITCH).sound(), SoundSource.BLOCKS, HEARD / 16.0F, 1.0F);
        for (int wait : RINGS) {
            server.sendParticles(SavannaParticles.KOPJE_GONG_WAVE.get(), pos.getX() + 0.5, pos.getY() + 9.3 / 16, pos.getZ() + 0.5, 0, wait, 0, 0, 1.0);
        }
        server.gameEvent(by, GameEvent.NOTE_BLOCK_PLAY, pos);
    }
}
