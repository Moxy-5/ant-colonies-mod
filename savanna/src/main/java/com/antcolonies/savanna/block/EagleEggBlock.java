package com.antcolonies.savanna.block;

import com.antcolonies.animal.AnimalLives;
import com.antcolonies.animal.EggClutchBlock;
import com.antcolonies.animal.EggClutchBlockEntity;
import com.antcolonies.savanna.animal.MartialEagleChickEntity;
import com.antcolonies.savanna.registry.SavannaBlockEntities;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A martial eagle's egg in its nest (2026-11-30, {@code docs/plans/eagle-nest.md}; Neon's "Style A" egg, approved by the
 * user): chalky cream with rusty speckles, leaning in the straw. It lies in the cell over the nest ({@link EagleNestBlock}),
 * drawn down into a lined nest's cup ({@link #LOW}: its {@code _low} models, {@code tools/eagle_egg_low.py}). The life
 * kit's clutch ({@link EggClutchBlock}): it hatches after the eagle's hatching days, watched and with no other chick in
 * the nest, into a chick that plays its hatching (its own egg breaking, the block gone the same tick); the shells stay in
 * the nest. Its last fifth it shows its crack ({@link Look#PIPPING}). An egg that never hatched is left as shells.
 */
public class EagleEggBlock extends EggClutchBlock {
    public static final MapCodec<EagleEggBlock> CODEC = simpleCodec(EagleEggBlock::new);
    public static final EnumProperty<Look> LOOK = EnumProperty.create("state", Look.class);
    /** Drawn down into a lined nest's cup (its floor 3.8 pixels under the nest block's top); an old nest's is at its top. */
    public static final BooleanProperty LOW = BooleanProperty.create("low");
    /** How far down a {@link #LOW} egg is drawn (blocks): where a lined nest's cup is under the nest block's top. */
    public static final double LOW_SINK = 3.8 / 16.0;
    /** The share of its hatching time after which it shows its crack. */
    static final double PIPS_AT = 0.8;
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 7, 11), SHAPE_LOW = Block.box(5, 0, 5, 11, 3.2, 11);

    /** How it looks: one egg, two (made, not laid: martial eagles lay one), cracking, or the shells left. */
    public enum Look implements StringRepresentable {
        SINGLE("single"), PAIR("pair"), PIPPING("pipping"), HATCHED("hatched");

        private final String name;

        Look(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public EagleEggBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LOOK, Look.SINGLE).setValue(LOW, true));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LOOK, LOW);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EggClutchBlockEntity(SavannaBlockEntities.EGG_CLUTCH.get(), pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(LOW) ? SHAPE_LOW : SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    /** It lies in a nest: a nest right under it. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).getBlock() instanceof EagleNestBlock;
    }

    /**
     * The nest under it gone, it goes too; the nest built on, it lies as high as the cup now is (the old shells came to lie
     * under the floor when his top-up to the last step raised it; review R13-21).
     */
    @Override
    protected BlockState updateShape(BlockState state, Direction facing, BlockState facingState, LevelAccessor level, BlockPos pos, BlockPos facingPos) {
        if (facing != Direction.DOWN) {
            return state;
        }
        return canSurvive(state, level, pos) ? state.setValue(LOW, EagleNestBlock.lowCup(facingState)) : Blocks.AIR.defaultBlockState();
    }

    /** Shells do nothing; an egg shows its crack late in its time, then hatches by the kit's clock. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(LOOK) == Look.HATCHED) {
            return;
        }
        if (state.getValue(LOOK) != Look.PIPPING && level.getBlockEntity(pos) instanceof EggClutchBlockEntity clutch
                && clutch.motherKind() != null
                && level.getGameTime() - clutch.laid() >= PIPS_AT * AnimalLives.get(clutch.motherKind()).hatchTicks()) {
            level.setBlock(pos, state.setValue(LOOK, Look.PIPPING), Block.UPDATE_ALL);
            state = level.getBlockState(pos);
        }
        super.randomTick(state, level, pos, random);
    }

    /** Room to hatch: no other chick in this nest. */
    @Override
    protected boolean roomFor(ServerLevel level, BlockPos pos, EntityType<?> kind) {
        return level.getEntitiesOfClass(MartialEagleChickEntity.class, new AABB(pos).inflate(3.0)).isEmpty();
    }

    /** The chick comes out where the egg lay, playing its hatching with its own egg; the block egg goes the same tick. */
    @Override
    protected void hatch(ServerLevel level, BlockPos pos, BlockState state, EggClutchBlockEntity clutch, EntityType<?> kind, RandomSource random) {
        MartialEagleChickEntity chick = SavannaEntities.MARTIAL_EAGLE_CHICK.get().create(level);
        level.removeBlock(pos, false);
        if (chick == null) {
            return;
        }
        double floor = pos.getY() - (state.getValue(LOW) ? LOW_SINK : 0.0);
        chick.moveTo(pos.getX() + 0.5, floor, pos.getZ() + 0.5, MartialEagleChickEntity.HATCH_YAW, 0.0F);
        chick.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.BREEDING, null);
        chick.life().setUp(true, random);
        chick.life().setAge(0);
        chick.hatchHere(pos);
        level.addFreshEntity(chick);
    }

    /** An egg long past its time that never hatched: shells. */
    @Override
    protected void toShells(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(LOOK, Look.HATCHED), Block.UPDATE_ALL);
    }

    /** Leaves the shells where a chick hatched (at the end of its hatching), if the place is free. */
    public static void leaveShells(ServerLevel level, BlockPos pos) {
        BlockState under = level.getBlockState(pos.below());
        if (level.getBlockState(pos).isAir() && under.getBlock() instanceof EagleNestBlock) {
            level.setBlock(pos, SavannaBlocks.EAGLE_EGG.get().defaultBlockState().setValue(LOOK, Look.HATCHED)
                    .setValue(LOW, EagleNestBlock.lowCup(under)), Block.UPDATE_ALL);
        }
    }

    /** Whether an egg (not shells) lies over this nest. */
    public static boolean egg(LevelReader level, BlockPos nest) {
        BlockState s = level.getBlockState(nest.above());
        return s.getBlock() instanceof EagleEggBlock && s.getValue(LOOK) != Look.HATCHED;
    }

    /**
     * Lays one egg of {@code kind} over this nest: a lined nest with nothing but air or old shells over it. Whether it
     * laid.
     */
    public static boolean lay(ServerLevel level, BlockPos nest, EntityType<?> kind) {
        BlockState n = level.getBlockState(nest);
        BlockPos at = nest.above();
        BlockState there = level.getBlockState(at);
        boolean shells = there.getBlock() instanceof EagleEggBlock && there.getValue(LOOK) == Look.HATCHED;
        if (!EagleNestBlock.lined(n) || !(there.isAir() || shells)) {
            return false;
        }
        level.setBlock(at, SavannaBlocks.EAGLE_EGG.get().defaultBlockState().setValue(LOOK, Look.SINGLE)
                .setValue(LOW, EagleNestBlock.lowCup(n)), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof EggClutchBlockEntity clutch) {
            clutch.lay(kind, 1, level.getGameTime());
            return true;
        }
        return false;
    }
}
