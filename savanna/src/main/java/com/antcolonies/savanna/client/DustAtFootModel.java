package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.ground.DustDriftBlock;
import com.antcolonies.savanna.block.ground.DustFill;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.antcolonies.savanna.registry.StoneBlocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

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
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;

/**
 * Draws a still dust pile on into the block of the rock or dead trunk it lies against. A boulder's rounded edge and a lying
 * trunk often fill only half of their block, so a pile in the next block would stop half a block short of them; here the dust runs on
 * at the pile's height, quarter block by quarter block, till it meets the stone or wood ({@link DustFill}). Looks only. Drawn into the chunk once,
 * as any block; no cost per frame.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class DustAtFootModel extends BakedModelWrapper<BakedModel> {
    private static final Direction[] SIDES = DustFill.SIDES;
    /** The bits for a depth of dust (0 to 4 layers, or {@link DustFill#WALL}). */
    private static final int ACROSS = DustFill.ACROSS, BITS = 3, WALL = DustFill.WALL;
    /** The depth of dust in each of the 16 columns (x first, then z), then beyond each side: three bits each. */
    private static final ModelProperty<Long> DUST = new ModelProperty<>();
    private static final Map<Long, List<BakedQuad>> MADE = new ConcurrentHashMap<>();

    private DustAtFootModel(BakedModel model) {
        super(model);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        data = super.getModelData(level, pos, state, data);
        long dust = dust(level, pos, state);
        return dust == 0 ? data : data.derive().with(DUST, dust).build();
    }

    /** The dust in a block, packed (see {@link #DUST}); 0 for none. */
    private static long dust(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        int[] beyond = new int[4];
        int most = 0;
        for (int k = 0; k < 4; k++) {
            BlockPos next = pos.relative(SIDES[k]);
            BlockState there = level.getBlockState(next);
            // (the flats' pale dust only: what is drawn here has its colour)
            beyond[k] = there.isSolidRender(level, next) ? WALL : there.is(GroundBlocks.DUST_DRIFT.get()) ? DustDriftBlock.layers(there) : 0;
            most = beyond[k] == WALL ? most : Math.max(most, beyond[k]);
        }
        if (most == 0) {
            return 0;
        }
        List<AABB> boxes = state.getShape(level, pos).toAabbs();
        int[] deep = DustFill.columns(beyond, (x, y, z) -> boxes.stream().anyMatch(b -> b.contains(x, y, z)));
        if (deep == null) {
            return 0;
        }
        long packed = 0;
        for (int c = 0; c < deep.length; c++) {
            packed |= (long) deep[c] << BITS * c;
        }
        for (int k = 0; k < 4; k++) {
            packed |= (long) beyond[k] << BITS * (deep.length + k);
        }
        return packed;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType type) {
        List<BakedQuad> own = originalModel.getQuads(state, side, rand, data, type);
        Long dust = side == null && (type == null || type == RenderType.solid()) ? data.get(DUST) : null;
        if (dust == null) {
            return own;
        }
        List<BakedQuad> all = new ArrayList<>(own);
        all.addAll(MADE.computeIfAbsent(dust, DustAtFootModel::build));
        return all;
    }

    private static List<BakedQuad> build(long dust) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "block/dust_earth"));
        List<BakedQuad> out = new ArrayList<>();
        for (int c = 0; c < ACROSS * ACROSS; c++) {
            int deep = at(dust, c), qx = c % ACROSS, qz = c / ACROSS;
            if (deep == 0) {
                continue;
            }
            float q = 1F / ACROSS, x = qx * q, z = qz * q, top = deep * DustDriftBlock.THICK / 16F;
            out.add(quad(sprite, Direction.UP, new float[][] {{x, top, z}, {x, top, z + q}, {x + q, top, z + q}, {x + q, top, z}}));
            for (int k = 0; k < 4; k++) {
                int nx = qx + SIDES[k].getStepX(), nz = qz + SIDES[k].getStepZ();
                boolean edge = nx < 0 || nz < 0 || nx >= ACROSS || nz >= ACROSS;
                int next = at(dust, edge ? ACROSS * ACROSS + k : nx + ACROSS * nz);
                if (next >= deep) {
                    continue; // (as deep there, or a wall)
                }
                float low = next * DustDriftBlock.THICK / 16F;
                float[] left = switch (SIDES[k]) { // seen from outside; then the right end
                    case NORTH -> new float[] {x + q, z, x, z};
                    case SOUTH -> new float[] {x, z + q, x + q, z + q};
                    case WEST -> new float[] {x, z, x, z + q};
                    default -> new float[] {x + q, z + q, x + q, z};
                };
                out.add(quad(sprite, SIDES[k], new float[][] {{left[0], top, left[1]}, {left[0], low, left[1]}, {left[2], low, left[3]}, {left[2], top, left[3]}}));
            }
        }
        return List.copyOf(out);
    }

    private static int at(long dust, int i) {
        return (int) (dust >>> BITS * i) & WALL;
    }

    /** One face, its corners in Minecraft's order; its picture lies as on a whole block. */
    private static BakedQuad quad(TextureAtlasSprite sprite, Direction d, float[][] corners) {
        QuadBakingVertexConsumer quad = new QuadBakingVertexConsumer();
        quad.setSprite(sprite);
        quad.setDirection(d);
        quad.setTintIndex(-1);
        quad.setShade(true);
        quad.setHasAmbientOcclusion(true);
        for (float[] p : corners) {
            float u = switch (d) {
                case NORTH -> 1 - p[0];
                case EAST -> 1 - p[2];
                case WEST -> p[2];
                default -> p[0];
            };
            quad.addVertex(p[0], p[1], p[2]);
            quad.setColor(255, 255, 255, 255);
            quad.setUv(sprite.getU(u), sprite.getV(d == Direction.UP ? p[2] : 1 - p[1]));
            quad.setNormal(d.getStepX(), d.getStepY(), d.getStepZ());
        }
        return quad.bakeQuad();
    }

    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.ModifyBakingResult event) {
        for (Block block : List.of(StoneBlocks.SAVANNA_BOULDER.get(), LeadwoodBlocks.LIMB.get())) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (id, model) -> new DustAtFootModel(model));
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
