package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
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
 */
public class AcaciaTrunkBlock extends Block {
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

    /**
     * The default state: bark {@code live_0} (a dead trunk's {@code silver}), no rot mark (each setting's first value) and
     * not charred (said outright: an on/off setting's first value is on).
     */
    public AcaciaTrunkBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().trySetValue(CHARRED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BARK, CHARRED, ROT);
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
