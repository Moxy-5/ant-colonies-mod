package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.hole.TreeHoleBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * The tree hole's picture (the tree holes' plan, step 1): its models ({@code tools/tree_hole.py game}) carry the umbrella
 * thorn's bark and paint; as its chunk is drawn they are swapped for the trunk's bark and the paint of its look
 * ({@link TrunkLook}: umbrella thorn, camel thorn, baobab, dead or burnt). The swapped faces are made once for each state,
 * side and trunk, and kept.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class TreeHoleModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<TrunkLook.Trunk> TRUNK = new ModelProperty<>();
    /** The bark the models carry, swapped for the trunk's. */
    private static final String BARK = SavannaMod.MODID + ":block/umbrella_thorn_bark_live_0";
    /** The paint the models carry: the umbrella thorn's folder. */
    private static final String PAINT = SavannaMod.MODID + ":block/tree_hole/umbrella/";

    private record Key(BlockState state, Direction side, RenderType type, TrunkLook.Trunk trunk) {
    }

    private static final Map<Key, List<BakedQuad>> SWAPPED = new ConcurrentHashMap<>();

    private TreeHoleModel(BakedModel model) {
        super(model);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        data = super.getModelData(level, pos, state, data);
        if (!TreeHoleBlock.is(state)) {
            return data;
        }
        TrunkLook.Trunk trunk = TrunkLook.of(level, TreeHoleBlock.upper(state) ? pos : pos.above());
        return trunk == null ? data : data.derive().with(TRUNK, trunk).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType type) {
        List<BakedQuad> quads = originalModel.getQuads(state, side, rand, data, type);
        TrunkLook.Trunk trunk = data.get(TRUNK);
        if (trunk == null || quads.isEmpty() || state == null) {
            return quads;
        }
        return SWAPPED.computeIfAbsent(new Key(state, side, type, trunk), k -> {
            List<BakedQuad> out = new ArrayList<>(quads.size());
            for (BakedQuad q : quads) {
                String name = q.getSprite().contents().name().toString();
                if (name.equals(BARK)) {
                    out.add(TrunkLook.swap(q, trunk.bark()));
                } else if (trunk.look() != TrunkLook.Look.UMBRELLA && name.startsWith(PAINT)) {
                    out.add(TrunkLook.swap(q, TrunkLook.sprite("block/tree_hole/" + trunk.look().folder() + "/"
                            + name.substring(PAINT.length()))));
                } else {
                    out.add(q);
                }
            }
            return List.copyOf(out);
        });
    }

    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.ModifyBakingResult event) {
        for (Map.Entry<ModelResourceLocation, BakedModel> model : event.getModels().entrySet()) {
            ModelResourceLocation id = model.getKey();
            if (id.id().getNamespace().equals(SavannaMod.MODID) && id.id().getPath().equals("tree_hole")
                    && !id.variant().equals("inventory")) {
                model.setValue(new TreeHoleModel(model.getValue()));
            }
        }
        SWAPPED.clear();
    }
}
