package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.GroundBlocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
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
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;

import org.jetbrains.annotations.Nullable;

/**
 * The dry savanna's ragged ground edges (the drylands, step 2; the looks page's "Ragged" switch, the user's approved
 * look): where a ground meets a lower-ranked one level with it (turf over worn ochre over stony over red earth,
 * {@link GroundBlocks#ranked}; on the deadwood flats turf over dust over hard pan), its paint reaches a few ragged pixels over the lower one's top, so a patch reads as
 * soil showing through turf, not as squares.
 *
 * <p>No block of its own and nothing stored: as a chunk's picture is made, each earth block looks at the eight blocks
 * round it and lays the edge pictures ({@code textures/block/ground_fringe_*}, written by {@code tools/drylands_game.py
 * ground}) on its own top: one for each side a higher ground lies on, and a corner piece where one touches only by its
 * corner. Which of a ground's three edge pictures a side gets comes from the block's place, so it never changes. Drawn
 * into the chunk once, as any block; no cost per frame.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class GroundEdgeModel extends BakedModelWrapper<BakedModel> {
    /** The grounds that have an edge picture, by their place in {@link GroundBlocks#ranked} (those below these have none). */
    private static final String[] PAINT = {"turf", "ochre", "stony", "dust", "hardpan", "steppe"};
    /** Bits for a side (three for the higher ground, two for which picture), and the corners' first bit and their width. */
    private static final int SIDE_BITS = 5, CORNERS = 20, RANK_BITS = 3, RANK = 7;
    /** The four sides in turn (north, east, south, west); a corner lies between side {@code k - 1} and side {@code k}. */
    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    /** How far over the top the edge pictures lie, in blocks: enough never to flicker against the top, too little to see. */
    private static final float LIFT = 0.001F;

    /**
     * What lies round a block, packed into all 32 bits: for side k, from bit 5k, three bits for the higher ground there (0
     * none, else its rank + 1) and two for which of its three pictures; from bit 20, three bits for each corner's higher ground.
     */
    private static final ModelProperty<Integer> EDGES = new ModelProperty<>();
    private static final Map<Integer, List<BakedQuad>> MADE = new ConcurrentHashMap<>();

    private GroundEdgeModel(BakedModel model) {
        super(model);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        data = super.getModelData(level, pos, state, data);
        int edges = edges(level, pos, state);
        return edges == 0 ? data : data.derive().with(EDGES, edges).build();
    }

    /** The packed edges of the ground {@code state} at {@code pos} (see {@link #EDGES}); 0 for none. */
    static int edges(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        List<Block> ranked = GroundBlocks.ranked();
        int own = ranked.indexOf(state.getBlock());
        if (own <= 0) {
            return 0;
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int[] side = new int[4];
        int packed = 0;
        for (int k = 0; k < 4; k++) {
            side[k] = higher(ranked, own, level.getBlockState(at.set(pos.getX() + DX[k], pos.getY(), pos.getZ() + DZ[k])));
            if (side[k] != 0) {
                int picture = Math.floorMod(Mth.murmurHash3Mixer(pos.getX() * 73428767 ^ pos.getZ() * 912931 ^ pos.getY() * 31 ^ k * 5471), 3);
                packed |= (side[k] | picture << RANK_BITS) << SIDE_BITS * k;
            }
        }
        for (int k = 0; k < 4; k++) {
            int before = (k + 3) % 4; // the corner between the side before and this one (k = 0: west and north)
            if (side[before] == 0 && side[k] == 0) {
                int corner = higher(ranked, own, level.getBlockState(
                        at.set(pos.getX() + DX[before] + DX[k], pos.getY(), pos.getZ() + DZ[before] + DZ[k])));
                packed |= corner << CORNERS + RANK_BITS * k;
            }
        }
        return packed;
    }

    /** {@code there}'s rank + 1 if it is a ground lying over the ground ranked {@code own}, else 0. */
    private static int higher(List<Block> ranked, int own, BlockState there) {
        int rank = ranked.indexOf(there.getBlock());
        return rank >= 0 && rank < own && rank < PAINT.length ? rank + 1 : 0;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
            @Nullable RenderType type) {
        List<BakedQuad> own = originalModel.getQuads(state, side, rand, data, type);
        Integer edges = data.get(EDGES);
        if (edges == null || side != Direction.UP || own.isEmpty()) {
            return own;
        }
        List<BakedQuad> all = new ArrayList<>(own);
        all.addAll(MADE.computeIfAbsent(edges, GroundEdgeModel::build));
        return all;
    }

    /** The edge pictures of one packed surrounding, the lowest-ranked ground's first, so a higher one lies over it. */
    private static List<BakedQuad> build(int edges) {
        List<BakedQuad> out = new ArrayList<>();
        for (int rank = PAINT.length; rank >= 1; rank--) {
            for (int k = 0; k < 4; k++) {
                int at = edges >>> SIDE_BITS * k;
                if ((at & RANK) == rank) {
                    out.add(quad(sprite(PAINT[rank - 1] + "_" + (at >>> RANK_BITS & 3)), k));
                }
                if ((edges >>> CORNERS + RANK_BITS * k & RANK) == rank) {
                    out.add(quad(sprite(PAINT[rank - 1] + "_c"), k));
                }
            }
        }
        return List.copyOf(out);
    }

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "block/ground_fringe_" + name));
    }

    /**
     * A picture over the whole top, turned {@code turns} quarter turns clockwise seen from above: the pictures are drawn
     * reaching in from the north edge (a corner piece: from the north-west corner), so 0 is a ground to the north
     * (north-west), 1 to the east (north-east), 2 to the south, 3 to the west.
     */
    private static BakedQuad quad(TextureAtlasSprite sprite, int turns) {
        QuadBakingVertexConsumer quad = new QuadBakingVertexConsumer();
        quad.setSprite(sprite);
        quad.setDirection(Direction.UP);
        quad.setTintIndex(-1);
        quad.setShade(true);
        quad.setHasAmbientOcclusion(true);
        // Minecraft's corner order for a top: north-west, south-west, south-east, north-east.
        float[][] corner = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (int i = 0; i < 4; i++) {
            float[] uv = corner[(i + turns) % 4];
            quad.addVertex(corner[i][0], 1 + LIFT, corner[i][1]);
            quad.setColor(255, 255, 255, 255);
            quad.setUv(sprite.getU(uv[0]), sprite.getV(uv[1]));
            quad.setNormal(0, 1, 0);
        }
        return quad.bakeQuad();
    }

    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.ModifyBakingResult event) {
        List<Block> ranked = GroundBlocks.ranked();
        for (Block ground : ranked.subList(1, ranked.size())) {
            for (BlockState state : ground.getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (id, model) -> new GroundEdgeModel(model));
            }
        }
        MADE.clear();
    }

    /** Again once the new block sheet is up: a chunk drawn between the two by the old models kept their places in the old sheet (review R19-7). */
    @SubscribeEvent
    public static void onSheetUp(ModelEvent.BakingCompleted event) {
        MADE.clear();
    }
}
