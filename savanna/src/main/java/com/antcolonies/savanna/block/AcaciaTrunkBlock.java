package com.antcolonies.savanna.block;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.acacia.TrunkCuts;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A whole block of a living new acacia's trunk, roots or stump (Neon's V2 acacias, the remake's step 4): bark on every
 * side, as the page draws it. Its bark is one of the page's trunk tiles: two living barks, the furrowed rib Neon paints on
 * some trunk columns and the ancient tree's grey patches. A dead tree's trunk is {@link AcaciaDeadTrunkBlock} (a trunk
 * too, so whatever asks for a new acacia's trunk finds both), as today's trees have bleached logs: every system tells dead
 * wood from living by its block (the termites' food, their mud, the dead-wood call; the remake's step 7).
 * <p>
 * {@link #CHARRED}: burnt black by a fire beside it (the remake's step 7, as today's trees char, {@code tree/TreeFire}):
 * a grass fire's scar at the foot, a lightning scar; a tree killed by fire stands and lies black. Shared by the new
 * acacia's trunk, dead trunk, limbs and root steps; it stays as the tree changes.
 * <p>
 * {@link #ROT}: a heart rot mark on a living trunk's bark ({@code tree/RotMarks}, the remake's step 7): spore-dusted
 * under a grown bracket, or the wound where the rot got in (Neon's {@code *_wood_spores}, {@code *_wood_wound}).
 * <p>
 * {@link #CUT}: trunk wood beside it has gone (the trunk rings, {@code docs/plans/trunk-rings.md}): the sides that faced
 * it show the tree's rings, kept in its {@link AcaciaTrunkBlockEntity}. A side is marked when the wood beside it goes
 * ({@link TrunkCuts#woodGone}), never judged from the tree's plan (a trunk grown flat against a termite mound keeps its
 * bark there). It stays as the tree changes, its block entity going over to the dead trunk.
 */
public class AcaciaTrunkBlock extends Block implements EntityBlock {
    public static final MapCodec<AcaciaTrunkBlock> CODEC = simpleCodec(AcaciaTrunkBlock::new);

    public enum Bark implements StringRepresentable {
        LIVE_0("live_0"), LIVE_2("live_2"), RIB("rib"), ANCIENT("ancient");

        private final String name;

        Bark(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Bark> BARK = EnumProperty.create("bark", Bark.class);
    public static final BooleanProperty CHARRED = BooleanProperty.create("charred");

    /** A heart rot mark on the bark: none, spore-dusted, the wound. */
    public enum Rot implements StringRepresentable {
        NONE("none"), SPORES("spores"), WOUND("wound");

        private final String name;

        Rot(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Rot> ROT = EnumProperty.create("rot", Rot.class);
    public static final BooleanProperty CUT = BooleanProperty.create("cut");

    /**
     * The default state: bark {@code live_0} (a dead trunk's {@code silver}), no rot mark (each setting's first value) and
     * neither charred nor cut (said outright: an on/off setting's first value is on).
     */
    public AcaciaTrunkBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().trySetValue(CHARRED, false).trySetValue(CUT, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BARK, CHARRED, ROT, CUT);
    }

    /** Only a cut block keeps anything: the rings its cut sides show. */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isCut(state) ? new AcaciaTrunkBlockEntity(pos, state) : null;
    }

    /** A player breaking it: its neighbours' cut sides are fresh, not weathered. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            TrunkCuts.byPlayer(pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * Its wood goes: the trunk blocks beside it that it touched are cut on those sides. The same wood changing (its bark,
     * a fire's char, a rot mark, a living trunk dying) keeps its block entity: the cut goes over.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (newState.getBlock() instanceof AcaciaTrunkBlock) {
            // The wood is still there (a new bark, charred, dead): its cut goes over with it, or goes if the block put is
            // uncut (a fallen log laid fresh where the standing trunk was).
            if (!isCut(newState)) {
                level.removeBlockEntity(pos);
            }
            return;
        }
        if (level instanceof ServerLevel server) {
            TrunkCuts.woodGone(server, pos, state, level.getBlockEntity(pos) instanceof AcaciaTrunkBlockEntity be ? be : null);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Creative's middle mouse button gives the log it chops to: it has no item of its own (review R21-56). */
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        if (!isCharred(state) && state.hasProperty(AcaciaDeadTrunkBlock.DEAD_BARK) && state.getValue(AcaciaDeadTrunkBlock.DEAD_BARK) == AcaciaDeadTrunkBlock.Dead.PEEL) {
            return new ItemStack(TreeBlocks.PEELING_BLEACHED_LOG);
        }
        return new ItemStack(AcaciaBlocks.log(this == AcaciaBlocks.UMBRELLA_THORN.trunk().get(), this instanceof AcaciaDeadTrunkBlock, isCharred(state)));
    }

    /** Whether a block is a new acacia's trunk with a cut side. */
    public static boolean isCut(BlockState state) {
        return state.hasProperty(CUT) && state.getValue(CUT);
    }

    /** Whether a block is a new acacia's wood burnt black. */
    public static boolean isCharred(BlockState state) {
        return state.hasProperty(CHARRED) && state.getValue(CHARRED);
    }

    /**
     * Whether a block is a living new acacia's trunk, whose bark weeps the sap the sun beetle and the death's-head hawk
     * moth come to (2026-12-09): a dead trunk ({@link AcaciaDeadTrunkBlock}, a trunk too) never does.
     */
    public static boolean weepsSap(BlockState state) {
        return state.getBlock() instanceof AcaciaTrunkBlock && !(state.getBlock() instanceof AcaciaDeadTrunkBlock);
    }
}
