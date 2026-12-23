package com.antcolonies.savanna.registry;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.DoumBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The savanna mod's own block entities (floodplain trees step 5: the doum palm's sculpted pieces keep their recipe). */
public final class SavannaBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,
            SavannaMod.MODID);

    /** A doum crown, nut bunch, seedling or rosette: the recipe its model draws. */
    @SuppressWarnings("DataFlowIssue") // Minecraft's own blocks pass null for the data fixer type, as here
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DoumBlockEntity>> DOUM_PIECE = BLOCK_ENTITIES.register("doum_piece",
            () -> BlockEntityType.Builder.of(DoumBlockEntity::new, TreeBlocks.DOUM_CROWN.get(), TreeBlocks.DOUM_NUT_BUNCH.get(),
                    TreeBlocks.DOUM_SEEDLING.get(), TreeBlocks.DOUM_ROSETTE.get(), TreeBlocks.DOUM_FRONDS.get()).build(null));

    /** A clutch of eggs (the animal life kit's {@code EggClutchBlockEntity}): the river snail's eggs, the catfish's eggs on the algae, the crocodile's nest and the bullfrog's eggs. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.antcolonies.animal.EggClutchBlockEntity>> EGG_CLUTCH = BLOCK_ENTITIES.register("egg_clutch",
            () -> BlockEntityType.Builder.<com.antcolonies.animal.EggClutchBlockEntity>of(
                    (pos, state) -> new com.antcolonies.animal.EggClutchBlockEntity(SavannaBlockEntities.EGG_CLUTCH.get(), pos, state),
                    SavannaBlocks.SNAIL_EGGS.get(), SavannaBlocks.CATFISH_EGGS.get(), SavannaBlocks.CROCODILE_NEST.get(),
                    SavannaBlocks.FROG_EGGS.get(), SavannaBlocks.EAGLE_EGG.get()).build(null));

    /** A new acacia's limb block (V2, the remake's step 4) , a dead leadwood's or another tree of cubes': its quarter-block cubes. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.antcolonies.savanna.block.AcaciaLimbBlockEntity>> ACACIA_LIMB = BLOCK_ENTITIES.register("acacia_limb",
            () -> BlockEntityType.Builder.of(com.antcolonies.savanna.block.AcaciaLimbBlockEntity::new,
                    AcaciaBlocks.UMBRELLA_THORN.limb().get(), AcaciaBlocks.CAMEL_THORN.limb().get(), LeadwoodBlocks.LIMB.get(),
                    ShepherdBlocks.LIMB.get(), SteppeTreeBlocks.CORKWOOD.limb().get(), SteppeTreeBlocks.ROCK_FIG.limb().get(),
                    RiverTreeBlocks.RIVER_WILLOW.limb().get(), RiverTreeBlocks.WATERBERRY.limb().get(), RiverTreeBlocks.WILD_OLIVE.limb().get(),
                    RiverTreeBlocks.RIVER_BUSHWILLOW.limb().get(), RiverTreeBlocks.FEVER_TREE.limb().get()).build(null));

    /** A new acacia's trunk or dead trunk block beside a cut: its cut sides and their rings (the trunk rings, step 1). */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.antcolonies.savanna.block.AcaciaTrunkBlockEntity>> ACACIA_TRUNK = BLOCK_ENTITIES.register("acacia_trunk",
            () -> BlockEntityType.Builder.of(com.antcolonies.savanna.block.AcaciaTrunkBlockEntity::new,
                    AcaciaBlocks.UMBRELLA_THORN.trunk().get(), AcaciaBlocks.CAMEL_THORN.trunk().get(),
                    AcaciaBlocks.UMBRELLA_THORN.deadTrunk().get(), AcaciaBlocks.CAMEL_THORN.deadTrunk().get()).build(null));

    /** The thin roots hanging where rooted soil was dug ({@code block/TreeRootsBlock}): only to be drawn swaying. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.antcolonies.savanna.block.TreeRootsBlockEntity>> TREE_ROOTS = BLOCK_ENTITIES.register("tree_roots",
            () -> BlockEntityType.Builder.of(com.antcolonies.savanna.block.TreeRootsBlockEntity::new, RootBlocks.TREE_ROOTS.get()).build(null));

    private SavannaBlockEntities() {
    }
}
