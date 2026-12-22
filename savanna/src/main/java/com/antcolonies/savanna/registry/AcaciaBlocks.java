package com.antcolonies.savanna.registry;

import java.util.List;

import com.antcolonies.savanna.block.AcaciaDeadTrunkBlock;
import com.antcolonies.savanna.block.AcaciaHangingBlock;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaRootBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;

import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The blocks of Neon's new acacias (V2, the remake's step 4, docs/plans/acacia-remake.md): for each kind its trunk (bark
 * by property), limbs (cubes kept in a block entity), leaves in three tones, root steps and hanging wisps; the umbrella
 * thorn's leaf rim; the hanging thorns and the camel thorn's hanging pods. No items of their own: chopped, the
 * wood gives the kind's logs and sticks, the leaves what the older acacia leaves give (2026-12-21). The tree book grows them (step 5),
 * but only trees {@code /antcolonies trees acacia} plants till new land has them (step 8). A limb block is solid (the
 * world's height maps stop on it, so an eagle finds it as a perch top, and water does not wash it away), whatever its
 * cubes.
 */
public final class AcaciaBlocks {
    /** One kind's blocks. */
    public record Kind(String name, boolean umbrella, DeferredBlock<AcaciaTrunkBlock> trunk, DeferredBlock<AcaciaDeadTrunkBlock> deadTrunk,
                       DeferredBlock<AcaciaLimbBlock> limb,
                       DeferredBlock<AcaciaLeavesBlock> leaves, DeferredBlock<AcaciaRootBlock> root,
                       DeferredBlock<AcaciaHangingBlock> wisp) {
    }

    // Real wood as today's acacias: umbrella thorn very hard, camel thorn the hardest (TreeBlocks).
    public static final Kind UMBRELLA_THORN = kind("umbrella_thorn", true, MapColor.COLOR_GRAY, 2.0F, MapColor.PLANT);
    public static final Kind CAMEL_THORN = kind("camel_thorn", false, MapColor.TERRACOTTA_GRAY, 2.5F, MapColor.TERRACOTTA_GREEN);
    public static final List<Kind> KINDS = List.of(UMBRELLA_THORN, CAMEL_THORN);

    /** The umbrella thorn's crown edge: a feathered plate on the cell's upper half (Neon's {@code umbrella_thorn_leaves_rim}). */
    public static final DeferredBlock<AcaciaLeavesBlock> UMBRELLA_THORN_RIM = SavannaBlocks.BLOCKS.registerBlock(
            "umbrella_thorn_leaves_rim", p -> new AcaciaLeavesBlock(true, p), leaves(MapColor.PLANT));
    /** Paired white thorns hanging under a crown's outer leaves. */
    public static final DeferredBlock<AcaciaHangingBlock> HANGING_THORNS = SavannaBlocks.BLOCKS.registerBlock(
            "acacia_hanging_thorns", AcaciaHangingBlock::new, hanging(MapColor.TERRACOTTA_WHITE));
    /** Curled grey-velvet pods hanging under a camel thorn's crown. */
    public static final DeferredBlock<AcaciaHangingBlock> CAMEL_THORN_HANGING_PODS = SavannaBlocks.BLOCKS.registerBlock(
            "camel_thorn_hanging_pods", AcaciaHangingBlock::new, hanging(MapColor.TERRACOTTA_LIGHT_GRAY));

    private static Kind kind(String name, boolean umbrella, MapColor bark, float hardness, MapColor leafColour) {
        var trunk = SavannaBlocks.BLOCKS.registerBlock(name + "_trunk", AcaciaTrunkBlock::new,
                BlockBehaviour.Properties.of().mapColor(bark).strength(hardness).sound(SoundType.WOOD).ignitedByLava());
        // Dead wood as today's bleached logs: silver, softer (TreeBlocks.deadWood).
        var deadTrunk = SavannaBlocks.BLOCKS.registerBlock(name + "_dead_trunk", AcaciaDeadTrunkBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.5F).sound(SoundType.WOOD).ignitedByLava());
        var limb = SavannaBlocks.BLOCKS.registerBlock(name + "_limb", AcaciaLimbBlock::new,
                BlockBehaviour.Properties.of().mapColor(bark).strength(hardness * 0.6F).sound(SoundType.WOOD).noOcclusion()
                        .dynamicShape().forceSolidOn().ignitedByLava().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)
                        .isRedstoneConductor((s, l, p) -> false).pushReaction(PushReaction.BLOCK));
        var leaves = SavannaBlocks.BLOCKS.registerBlock(name + "_canopy", p -> new AcaciaLeavesBlock(false, p), leaves(leafColour));
        var root = SavannaBlocks.BLOCKS.registerBlock(name + "_root", AcaciaRootBlock::new,
                BlockBehaviour.Properties.of().mapColor(bark).strength(hardness).sound(SoundType.WOOD).ignitedByLava());
        var wisp = SavannaBlocks.BLOCKS.registerBlock(name + "_wisp", AcaciaHangingBlock::new, hanging(leafColour));
        return new Kind(name, umbrella, trunk, deadTrunk, limb, leaves, root, wisp);
    }

    static BlockBehaviour.Properties leaves(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).strength(0.2F).sound(SoundType.GRASS).noOcclusion()
                .isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false).isRedstoneConductor((state, level, pos) -> false)
                .ignitedByLava().pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties hanging(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).instabreak().noCollission().noOcclusion().sound(SoundType.GRASS)
                .ignitedByLava().pushReaction(PushReaction.DESTROY);
    }

    /**
     * How the new acacias feed a fire (the remake's step 7, as today's trees: {@code TreeBlocks.setFlammable}): their wood
     * and green leaves catch it and pass it on but never burn away (they char and scorch instead, {@code tree/TreeFire}),
     * dead wood a little more readily; the wisps, thorns and pods hanging under the crown burn away.
     */
    public static void setFlammable() {
        FireBlock fire = (FireBlock) Blocks.FIRE;
        for (Kind k : KINDS) {
            fire.setFlammable(k.trunk().get(), 5, 0);
            fire.setFlammable(k.limb().get(), 5, 0);
            fire.setFlammable(k.root().get(), 5, 0);
            fire.setFlammable(k.deadTrunk().get(), 10, 0);
            fire.setFlammable(k.leaves().get(), 30, 0);
            fire.setFlammable(k.wisp().get(), 30, 60);
        }
        fire.setFlammable(UMBRELLA_THORN_RIM.get(), 30, 0);
        fire.setFlammable(HANGING_THORNS.get(), 60, 100);
        fire.setFlammable(CAMEL_THORN_HANGING_PODS.get(), 30, 60);
    }

    public static Kind kind(boolean umbrella) {
        return umbrella ? UMBRELLA_THORN : CAMEL_THORN;
    }

    /** The log a new acacia's wood is of: what its trunk blocks and thick limbs give (its own blocks have no items). */
    public static ItemLike log(boolean umbrella, boolean dead, boolean charred) {
        return charred ? TreeBlocks.CHARRED_LOG : dead ? TreeBlocks.BLEACHED_LOG : umbrella ? TreeBlocks.UMBRELLA_THORN.log() : TreeBlocks.CAMEL_THORN.log();
    }

    static void init() {
    }

    private AcaciaBlocks() {
    }
}
