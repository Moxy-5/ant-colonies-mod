package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.BurrowBlocks;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SpiderBurrowBlocks;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import org.jetbrains.annotations.Nullable;

/**
 * Blocks with a grass top of their own, drawn in the dry savanna (the drylands, step 2): the warthog burrow's turf lip
 * and the spider burrow's mouth (dug or being dug) carry Minecraft's grass top in their models, coloured by the biome.
 * Set in straw turf that would be a dull green square in the gold, so as a chunk's picture is made, one with straw
 * turf beside it has its grass faces moved onto the straw turf's paint (top and side; the green side fringe left out).
 * Nothing stored and no new block states: it follows the ground it lies in.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class StrawLandModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Boolean> STRAW = new ModelProperty<>();
    private static final String GRASS_TOP = "minecraft:block/grass_block_top", GRASS_SIDE = "minecraft:block/grass_block_side",
            GRASS_FRINGE = "minecraft:block/grass_block_side_overlay";

    private StrawLandModel(BakedModel model) {
        super(model);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        data = super.getModelData(level, pos, state, data);
        Block straw = GroundBlocks.STRAW_TURF.get();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(side)).is(straw)) {
                return data.derive().with(STRAW, true).build();
            }
        }
        return data;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
            @Nullable RenderType type) {
        List<BakedQuad> quads = originalModel.getQuads(state, side, rand, data, type);
        if (data.get(STRAW) == null || quads.isEmpty()) {
            return quads;
        }
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad q : quads) {
            String name = q.getSprite().contents().name().toString();
            if (name.equals(GRASS_TOP) || name.equals(GRASS_SIDE)) {
                BakedQuad moved = TrunkLook.swap(q, sprite(name.equals(GRASS_TOP) ? "straw_turf_top" : "straw_turf_side"));
                // The straw paint carries its own colour: no biome tint.
                out.add(new BakedQuad(moved.getVertices(), -1, moved.getDirection(), moved.getSprite(), moved.isShade(), moved.hasAmbientOcclusion()));
            } else if (!name.equals(GRASS_FRINGE)) {
                out.add(q);
            }
        }
        return out;
    }

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "block/" + name));
    }

    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.ModifyBakingResult event) {
        for (Block block : List.of(BurrowBlocks.TURF_LIP.get(), SpiderBurrowBlocks.SPIDER_BURROW_MOUTH.get(), SpiderBurrowBlocks.SPIDER_DIG.get())) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (id, model) -> new StrawLandModel(model));
            }
        }
    }
}
