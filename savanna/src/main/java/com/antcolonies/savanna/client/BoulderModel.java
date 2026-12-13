package com.antcolonies.savanna.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.stone.BoulderBlock;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/**
 * How a piece of a boulder is drawn ({@link BoulderBlock}), as Neon's approved page draws it: each half-block cell's
 * face shows its own quarter of the 16 by 16 stone picture where it lies in the block, so the rock is Minecraft's own
 * pixel size all over; faces two cells share are left out. By the block's place, about half the pieces have lichen on
 * their tops and two in five rain-washed sides; a piece on the ground has dust at its foot.
 */
public final class BoulderModel implements IDynamicBakedModel {
    /** The model file's loader name: {@code "loader": "antcolonies:boulder"}. */
    public static final ResourceLocation LOADER = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "boulder");
    /** The shares of pieces with lichen on top and with rain-washed sides (the page's). */
    private static final float LICHEN = 0.48F, STREAKED = 0.42F;
    private static final FaceBakery FACES = new FaceBakery();

    private final TextureAtlasSprite core, lichen, streaked, dusty;
    /** Made quads by cells and look: the six sides', then those inside the block. */
    private final Map<Integer, List<List<BakedQuad>>> made = new ConcurrentHashMap<>();

    private BoulderModel(TextureAtlasSprite core, TextureAtlasSprite lichen, TextureAtlasSprite streaked, TextureAtlasSprite dusty) {
        this.core = core;
        this.lichen = lichen;
        this.streaked = streaked;
        this.dusty = dusty;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType type) {
        int cells = state == null ? BoulderBlock.FULL : BoulderBlock.cells(state);
        float roll = random.nextFloat();
        boolean mossy = roll < LICHEN;
        int sides = state != null && state.getValue(BoulderBlock.FOOT) ? 2 : roll < STREAKED ? 1 : 0;
        return made.computeIfAbsent(cells | (mossy ? 1 : 0) << 8 | sides << 9,
                key -> quads(cells, mossy ? lichen : core, sides == 2 ? dusty : sides == 1 ? streaked : core)).get(side == null ? 6 : side.get3DDataValue());
    }

    private List<List<BakedQuad>> quads(int cells, TextureAtlasSprite tops, TextureAtlasSprite sides) {
        List<List<BakedQuad>> out = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            out.add(new ArrayList<>());
        }
        for (Direction d : Direction.values()) {
            // a cell's number counts 1 for east, 2 for south, 4 for up
            int along = d.getAxis() == Direction.Axis.X ? 1 : d.getAxis() == Direction.Axis.Z ? 2 : 4;
            boolean far = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            TextureAtlasSprite paint = d == Direction.UP ? tops : d == Direction.DOWN ? core : sides;
            for (int layer = 0; layer < 2; layer++) {
                boolean outer = layer == 1 == far;
                List<Integer> shown = new ArrayList<>();
                for (int c = 0; c < 8; c++) {
                    if ((c & along) / along == layer && (cells >> c & 1) != 0 && (outer || (cells >> (c ^ along) & 1) == 0)) {
                        shown.add(c);
                    }
                }
                List<BakedQuad> into = out.get(outer ? d.get3DDataValue() : 6);
                if (shown.size() == 4) {
                    into.add(quad(shown.get(0), shown.get(3), d, outer, paint)); // (one whole face)
                } else {
                    shown.forEach(c -> into.add(quad(c, c, d, outer, paint)));
                }
            }
        }
        return out;
    }

    /** One face of the box from cell {@code a} to cell {@code b} (pixels, as a model file's elements). */
    private static BakedQuad quad(int a, int b, Direction d, boolean outer, TextureAtlasSprite paint) {
        float x0 = (a & 1) * 8, z0 = (a >> 1 & 1) * 8, y0 = (a >> 2) * 8;
        float x1 = (b & 1) * 8 + 8, z1 = (b >> 1 & 1) * 8 + 8, y1 = (b >> 2) * 8 + 8;
        float[] uv = switch (d) {
            case UP -> new float[] {x0, z0, x1, z1};
            case DOWN -> new float[] {x0, 16 - z1, x1, 16 - z0};
            case NORTH -> new float[] {16 - x1, 16 - y1, 16 - x0, 16 - y0};
            case SOUTH -> new float[] {x0, 16 - y1, x1, 16 - y0};
            case EAST -> new float[] {16 - z1, 16 - y1, 16 - z0, 16 - y0};
            case WEST -> new float[] {z0, 16 - y1, z1, 16 - y0};
        };
        return FACES.bakeQuad(new Vector3f(x0, y0, z0), new Vector3f(x1, y1, z1), new BlockElementFace(outer ? d : null, -1, "", new BlockFaceUV(uv, 0)),
                paint, d, BlockModelRotation.X0_Y0, null, true);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return true;
    }

    @Override
    public boolean isGui3d() {
        return true;
    }

    @Override
    public boolean usesBlockLight() {
        return true;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return core;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }

    /** Reads the model file: the four pictures, {@code core}, {@code lichen}, {@code streaked} and {@code dusty}. */
    private enum Loader implements IGeometryLoader<Geometry> {
        INSTANCE;

        @Override
        public Geometry read(JsonObject json, JsonDeserializationContext context) {
            return new Geometry();
        }
    }

    private record Geometry() implements IUnbakedGeometry<Geometry> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state,
                ItemOverrides overrides) {
            return new BoulderModel(sprites.apply(context.getMaterial("core")), sprites.apply(context.getMaterial("lichen")),
                    sprites.apply(context.getMaterial("streaked")), sprites.apply(context.getMaterial("dusty")));
        }
    }

    @EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
    private static final class SignUp {
        @SubscribeEvent
        public static void onRegisterGeometry(ModelEvent.RegisterGeometryLoaders event) {
            event.register(LOADER, Loader.INSTANCE);
        }
    }
}
