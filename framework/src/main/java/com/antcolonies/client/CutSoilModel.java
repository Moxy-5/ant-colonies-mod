package com.antcolonies.client;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.cubes.CubeFaces;
import com.antcolonies.cubes.CutSoilBlock;
import com.antcolonies.cubes.CutSoilBlockEntity;
import com.antcolonies.cubes.CutSoils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * How a cut block looks ({@link CutSoilBlock}): its soil's own faces where the old outside still stands, cut to size (so
 * grass keeps its top, its colour and its fringe, and dirt its turned pictures), and inside the cut the picture of the
 * soil's underside (so grass shows earth). Works for any soil by itself: it takes the soil's own model apart.
 *
 * <p>Drawn into the chunk's picture once, as any block, by the threads that draw the land: no cost per frame. The cubes are
 * read from the block itself, not from the data the game hands to models, which can come a tick late when a chunk loads.
 */
@EventBusSubscriber(modid = ColonyFrameworkMod.MODID, value = Dist.CLIENT)
public final class CutSoilModel extends BakedModelWrapper<BakedModel> {
    /** What one cut block is drawn from: its soil and cubes, what lies against its six sides, its soil's own data and dice. */
    private record Look(BlockState soil, long cubes, int[] covered, ModelData soilData, long seed) {
    }

    private static final ModelProperty<Look> LOOK = new ModelProperty<>();
    private static final Direction[] SIDES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    /** Minecraft's corner order for each side (FaceInfo), as "is it the high end" of a and b ({@link CubeFaces}). */
    private static final boolean[][][] CORNERS = {
            {{false, true}, {false, false}, {true, false}, {true, true}},       // down
            {{false, false}, {false, true}, {true, true}, {true, false}},       // up
            {{true, true}, {true, false}, {false, false}, {false, true}},       // north
            {{false, true}, {false, false}, {true, false}, {true, true}},       // south
            {{false, true}, {false, false}, {true, false}, {true, true}},       // west
            {{true, true}, {true, false}, {false, false}, {false, true}}};      // east
    /** Ints of one corner in a baked quad, and where its texture place starts. */
    private static final int STRIDE = 8, UV = 4, NORMAL = 7;
    /**
     * Every face is drawn this much larger than it is, all round (in blocks). Joined faces have corners in the middle of
     * their neighbours' edges, and there the graphics card's rounding leaves single pixels open to the sky; overlapping
     * by a hair closes them (seen in the first pictures, December 2026).
     */
    private static final float HAIR = 1 / 2048F;

    private CutSoilModel(BakedModel plain) {
        super(plain);
    }

    private static BakedModel modelOf(BlockState soil) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(soil);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        CutSoilBlockEntity.Cut cut = CutSoilBlock.cut(level, pos);
        BlockState soil = cut.soil();
        if (soil.hasProperty(BlockStateProperties.SNOWY)) {
            soil = soil.setValue(BlockStateProperties.SNOWY, level.getBlockState(pos.above()).is(BlockTags.SNOW));
        }
        int[] covered = new int[SIDES.length];
        for (int side = 0; side < SIDES.length; side++) {
            BlockPos beside = pos.relative(SIDES[side]);
            BlockState next = level.getBlockState(beside);
            covered[side] = next.getBlock() instanceof CutSoilBlock ? CubeFaces.onSide(CutSoilBlock.cut(level, beside).cubes(), CubeFaces.opposite(side))
                    : next.isSolidRender(level, beside) ? CubeFaces.WHOLE_SIDE : 0;
        }
        return ModelData.builder().with(LOOK, new Look(soil, cut.cubes(), covered, modelOf(soil).getModelData(level, pos, soil, ModelData.EMPTY),
                soil.getSeed(pos))).build();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        Look look = data.get(LOOK);
        if (look == null) {
            return super.getRenderTypes(state, random, data);
        }
        random.setSeed(look.seed);
        return modelOf(look.soil).getRenderTypes(look.soil, random, look.soilData);
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        Look look = data.get(LOOK);
        return look == null ? super.getParticleIcon(data) : modelOf(look.soil).getParticleIcon(look.soilData);
    }

    /** All faces at once, as belonging to no side: which are hidden is worked out here, cube by cube. */
    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data,
            @Nullable RenderType type) {
        Look look = data.get(LOOK);
        if (look == null) {
            return super.getQuads(state, side, random, data, type);
        }
        if (side != null) {
            return List.of();
        }
        BakedModel model = modelOf(look.soil);
        List<List<BakedQuad>> outside = new ArrayList<>(SIDES.length);
        for (Direction d : SIDES) {
            random.setSeed(look.seed);
            outside.add(model.getQuads(look.soil, d, random, look.soilData, type));
        }
        // The cut faces go in the layer the underside is drawn in, with its picture.
        BakedQuad earth = outside.get(0).isEmpty() ? null : outside.get(0).get(0);
        List<BakedQuad> out = new ArrayList<>();
        CubeFaces.faces(look.cubes, look.covered, (s, plane, a0, b0, a1, b1) -> {
            if (plane == (s & 1) * 4) {
                for (BakedQuad quad : outside.get(s)) {
                    BakedQuad part = part(quad, s, a0 / 4F, b0 / 4F, a1 / 4F, b1 / 4F);
                    if (part != null) {
                        out.add(part);
                    }
                }
            } else if (earth != null) {
                out.add(cutFace(earth, s, plane / 4F, a0 / 4F, b0 / 4F, a1 / 4F, b1 / 4F));
            }
        });
        return out;
    }

    /**
     * The part of a face of the soil's own model inside a rectangle: every corner drawn in to it, with the place in the
     * picture that belongs there. All else stays the face's own, its height too (a land's fringe lies a hair over the top).
     */
    @Nullable
    private static BakedQuad part(BakedQuad quad, int side, float a0, float b0, float a1, float b1) {
        int[] from = quad.getVertices();
        int atA = side < 4 ? 0 : 2, atB = side < 2 ? 2 : 1;
        float a = get(from, 0, atA), b = get(from, 0, atB), u = get(from, 0, UV), v = get(from, 0, UV + 1);
        // Two edges of the face, and how the picture runs along them.
        float ea = get(from, 1, atA) - a, eb = get(from, 1, atB) - b, eu = get(from, 1, UV) - u, ev = get(from, 1, UV + 1) - v;
        float fa = get(from, 3, atA) - a, fb = get(from, 3, atB) - b, fu = get(from, 3, UV) - u, fv = get(from, 3, UV + 1) - v;
        float area = ea * fb - eb * fa;
        if (Math.abs(area) < 1.0E-6F) {
            return null;
        }
        int[] to = from.clone();
        float lowA = 9, lowB = 9, highA = -9, highB = -9;
        for (int i = 0; i < 4; i++) {
            float na = Mth.clamp(get(from, i, atA), a0, a1), nb = Mth.clamp(get(from, i, atB), b0, b1);
            float s = ((na - a) * fb - (nb - b) * fa) / area, t = ((nb - b) * ea - (na - a) * eb) / area;
            put(to, i, atA, na + (na * 2 > a0 + a1 ? HAIR : -HAIR));
            put(to, i, atB, nb + (nb * 2 > b0 + b1 ? HAIR : -HAIR));
            put(to, i, UV, u + s * eu + t * fu);
            put(to, i, UV + 1, v + s * ev + t * fv);
            lowA = Math.min(lowA, na);
            lowB = Math.min(lowB, nb);
            highA = Math.max(highA, na);
            highB = Math.max(highB, nb);
        }
        return highA - lowA < 1.0E-4F || highB - lowB < 1.0E-4F ? null
                : new BakedQuad(to, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion());
    }

    private static float get(int[] vertices, int corner, int at) {
        return Float.intBitsToFloat(vertices[corner * STRIDE + at]);
    }

    private static void put(int[] vertices, int corner, int at, float value) {
        vertices[corner * STRIDE + at] = Float.floatToRawIntBits(value);
    }

    /**
     * A face inside the cut: the soil's underside picture, laid by the block's own pixels, so joined faces of any size show
     * it unstretched. Without Minecraft's soft corner shadows: those would shade the same tunnel light and dark in turns, by
     * where it lies in its blocks.
     */
    private static BakedQuad cutFace(BakedQuad earth, int side, float plane, float a0, float b0, float a1, float b1) {
        TextureAtlasSprite sprite = earth.getSprite();
        Direction d = SIDES[side];
        int normal = (d.getStepX() * 127 & 255) | (d.getStepY() * 127 & 255) << 8 | (d.getStepZ() * 127 & 255) << 16;
        int[] to = earth.getVertices().clone();
        for (int i = 0; i < 4; i++) {
            boolean highA = CORNERS[side][i][0], highB = CORNERS[side][i][1];
            float a = highA ? a1 : a0, b = highB ? b1 : b0;
            float drawnA = a + (highA ? HAIR : -HAIR), drawnB = b + (highB ? HAIR : -HAIR);
            put(to, i, 0, side < 4 ? drawnA : plane);
            put(to, i, 1, side < 2 ? plane : drawnB);
            put(to, i, 2, side < 2 ? drawnB : side < 4 ? plane : drawnA);
            put(to, i, UV, sprite.getU(d == Direction.NORTH || d == Direction.EAST ? 1 - a : a));
            put(to, i, UV + 1, sprite.getV(d == Direction.UP ? b : 1 - b));
            to[i * STRIDE + NORMAL] = normal;
        }
        return new BakedQuad(to, earth.getTintIndex(), d, sprite, true, false);
    }

    // --- signing up ------------------------------------------------------------------------------------------------------

    @SubscribeEvent
    static void onModelsBaked(ModelEvent.ModifyBakingResult event) {
        for (BlockState state : CutSoils.BLOCK.get().getStateDefinition().getPossibleStates()) {
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (id, model) -> new CutSoilModel(model));
        }
    }

    /** Coloured as its soil is there (grass by its land). */
    @SubscribeEvent
    static void onBlockColours(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> level == null || pos == null ? -1
                : event.getBlockColors().getColor(CutSoils.soilAt(level, pos), level, pos, tint), CutSoils.BLOCK.get());
    }

    /** Its dust is coloured only if its soil's is (grass gives brown dust, not green). */
    @SubscribeEvent
    static void onClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerBlock(new IClientBlockExtensions() {
            @Override
            public boolean areBreakingParticlesTinted(BlockState state, ClientLevel level, BlockPos pos) {
                BlockState soil = CutSoils.soilAt(level, pos);
                return !(soil.getBlock() instanceof CutSoilBlock) && IClientBlockExtensions.of(soil).areBreakingParticlesTinted(soil, level, pos);
            }
        }, CutSoils.BLOCK.get());
    }
}
