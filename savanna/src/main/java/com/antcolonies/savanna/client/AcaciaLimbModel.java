package com.antcolonies.savanna.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.CubeWoodBlock;
import com.antcolonies.savanna.block.TreeLeavesBlock;
import com.antcolonies.savanna.tree.acacia.AcaciaPlacer;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/**
 * How a new acacia's limb block is drawn (Neon's V2, the remake's step 4): its quarter-block cubes
 * ({@link AcaciaLimbBlockEntity}) made into faces as the page makes them ({@link LimbCubes#faces}: faces two cubes share
 * left out, here and across into the next limb block or a solid block; the rest merged into rectangles of one bark),
 * each face showing the part of its bark texture under it, as a whole block would (the page's pixel-locked bark).
 * A leaf sharing the cell is drawn round the wood with the leaf blocks' rule (a whole leaf hides its sides against
 * whole leaves, a rim its sides against any leaf); a limb inside the crown, a whole leaf on it and a leaf under it, is
 * hidden as the page hides it. The quads go into the chunk's picture like any block's: no cost per frame. A dead leadwood's
 * wood ({@code block/LeadwoodLimbBlock}) is drawn the same way, bare, with a bark of its own for tops and undersides.
 */
public final class AcaciaLimbModel implements IDynamicBakedModel {
    /** The model file's loader name: {@code "loader": "antcolonies:acacia_limb"}. */
    public static final ResourceLocation LOADER = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "acacia_limb");
    /** What lies round the block, read from the world as the chunk is drawn. */
    public static final ModelProperty<Around> AROUND = new ModelProperty<>();

    /** The page's side order: +x, -x, +y, -y, +z, -z (as {@link LimbCubes}). */
    private static final Direction[] DIRS = { Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN, Direction.SOUTH, Direction.NORTH };
    /** Each side's outward normal, the way across it and the way up it, as seen from outside (as {@code DoumModel}). */
    private static final int[][] NORMAL = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
    private static final int[][] RIGHT = { { 0, 0, -1 }, { 0, 0, 1 }, { 1, 0, 0 }, { 1, 0, 0 }, { 1, 0, 0 }, { -1, 0, 0 } };
    private static final int[][] UP = { { 0, 1, 0 }, { 0, 1, 0 }, { 0, 0, -1 }, { 0, 0, 1 }, { 0, 1, 0 }, { 0, 1, 0 } };
    /** Minecraft's corner order (counter-clockwise from outside): top left, bottom left, bottom right, top right. */
    private static final int[][] CORNER = { { -1, 1 }, { -1, -1 }, { 1, -1 }, { 1, 1 } };
    private static final int KEEP = 2048;

    /**
     * Round the block: on each side what covers it ({@link LimbCubes#sidePattern} of a limb neighbour, all 16 for a solid
     * block), sides 0 to 3 in {@code lo} and 4 and 5 in {@code hi}, 16 bits each; the leaf there ({@link AcaciaLeavesBlock#leafKind},
     * 2 bits a side); and whether the wood is buried in the crown.
     */
    public record Around(long lo, int hi, int leaves, boolean buried) {
        static final Around NONE = new Around(0, 0, 0, false);

        int covered(int dir) {
            return dir < 4 ? (int) ((lo >>> (16 * dir)) & 0xFFFF) : (hi >>> (16 * (dir - 4))) & 0xFFFF;
        }

        int leaf(int dir) {
            return (leaves >>> (2 * dir)) & 3;
        }
    }

    /** {@code charred}: the wood burnt black; {@code scorched}: the leaf scorched brown (drawn as dried; the remake's step 7). */
    private record Key(LimbCubes cubes, AcaciaLimbBlock.Leaf leaf, boolean charred, boolean scorched, Around around) {
    }

    private record Built(List<BakedQuad> wood, List<BakedQuad> leaf, List<BakedQuad> all) {
    }

    /** The bark of each tile, and where it has one its own for the faces up and down. */
    private final Map<Integer, TextureAtlasSprite> tiles, tops;
    private final Map<AcaciaLimbBlock.Leaf, TextureAtlasSprite> leafSprites;
    private final TextureAtlasSprite particle, charred, deadCharred;
    private final Map<Key, Built> made = new LinkedHashMap<>(256, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Built> eldest) {
            return size() > KEEP;
        }
    };

    private AcaciaLimbModel(Map<Integer, TextureAtlasSprite> tiles, Map<Integer, TextureAtlasSprite> tops, Map<AcaciaLimbBlock.Leaf, TextureAtlasSprite> leafSprites,
            TextureAtlasSprite particle, TextureAtlasSprite charred, TextureAtlasSprite deadCharred) {
        this.tiles = tiles;
        this.tops = tops;
        this.leafSprites = leafSprites;
        this.particle = particle;
        this.charred = charred;
        this.deadCharred = deadCharred;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        LimbCubes cubes = data.get(AcaciaLimbBlockEntity.CUBES);
        if (cubes == null && level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be) {
            cubes = be.cubes();
        }
        long lo = 0;
        int hi = 0, leaves = 0;
        for (int dir = 0; dir < 6; dir++) {
            BlockPos n = pos.relative(DIRS[dir]);
            BlockState ns = level.getBlockState(n);
            int covered = 0;
            if (ns.getBlock() instanceof CubeWoodBlock) {
                if (level.getBlockEntity(n) instanceof AcaciaLimbBlockEntity be) {
                    covered = be.cubes().sidePattern(dir ^ 1);
                }
            } else if (ns.isSolidRender(level, n)) {
                covered = 0xFFFF;
            }
            if (dir < 4) {
                lo |= (long) covered << (16 * dir);
            } else {
                hi |= covered << (16 * (dir - 4));
            }
            leaves |= AcaciaLeavesBlock.leafKind(ns) << (2 * dir);
        }
        boolean buried = AcaciaLeavesBlock.leafKind(state) == AcaciaLeavesBlock.CUBE
                && AcaciaLeavesBlock.leafKind(level.getBlockState(pos.below())) != AcaciaLeavesBlock.NONE;
        ModelData.Builder b = data.derive().with(AROUND, new Around(lo, hi, leaves, buried));
        if (cubes != null) {
            b.with(AcaciaLimbBlockEntity.CUBES, cubes);
        }
        return b.build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
            @Nullable RenderType renderType) {
        if (side != null || state == null || !(state.getBlock() instanceof CubeWoodBlock)) {
            return List.of();
        }
        LimbCubes cubes = data.get(AcaciaLimbBlockEntity.CUBES);
        Around around = data.get(AROUND);
        boolean acacia = state.getBlock() instanceof AcaciaLimbBlock;
        Key key = new Key(cubes != null ? cubes : LimbCubes.EMPTY, leaf(state), acacia && state.getValue(AcaciaTrunkBlock.CHARRED),
                acacia && state.getValue(TreeLeavesBlock.SCORCHED), around != null ? around : Around.NONE);
        Built built;
        synchronized (made) {
            built = made.get(key);
        }
        if (built == null) {
            // Worked out outside the lock: the chunk builders draw on several threads at once.
            built = build(key);
            synchronized (made) {
                made.put(key, built);
            }
        }
        if (renderType == null) {
            return built.all;
        }
        if (renderType == RenderType.solid()) {
            return built.wood;
        }
        return renderType == RenderType.cutoutMipped() ? built.leaf : List.of();
    }

    /** The leaf sharing the block's cell (a leadwood's wood has none). */
    private static AcaciaLimbBlock.Leaf leaf(BlockState state) {
        return state.getBlock() instanceof AcaciaLimbBlock ? state.getValue(AcaciaLimbBlock.LEAF) : AcaciaLimbBlock.Leaf.NONE;
    }

    private Built build(Key key) {
        Around a = key.around;
        List<BakedQuad> wood = new ArrayList<>();
        if (!a.buried) {
            int[] covered = new int[6];
            for (int dir = 0; dir < 6; dir++) {
                covered[dir] = a.covered(dir);
            }
            for (LimbCubes.Face f : key.cubes.faces(covered)) {
                int axis = f.dir() >> 1;
                double[] lo = new double[3], hi = new double[3];
                // The face's slab: its slice along the side's axis, its rectangle across and up.
                int ua = axis == 0 ? 2 : 0, va = axis == 1 ? 2 : 1;
                lo[axis] = f.slice() / 4.0;
                hi[axis] = (f.slice() + 1) / 4.0;
                lo[ua] = f.u() / 4.0;
                hi[ua] = (f.u() + f.w()) / 4.0;
                lo[va] = f.v() / 4.0;
                hi[va] = (f.v() + f.h()) / 4.0;
                if (leafOver(key, f.dir())) { // (behind the leaf drawn on that side, never in one plane with it: the two would flicker)
                    lo[axis] = Math.max(lo[axis], BEHIND);
                    hi[axis] = Math.min(hi[axis], 1 - BEHIND);
                }
                TextureAtlasSprite top = axis == 1 ? tops.get(f.tile()) : null;
                TextureAtlasSprite sprite = !key.charred ? top != null ? top : tiles.getOrDefault(f.tile(), particle)
                        : AcaciaPlacer.dead(f.tile()) ? deadCharred : charred;
                wood.add(quad(f.dir(), lo, hi, sprite, false));
            }
        }
        List<BakedQuad> leaf = new ArrayList<>();
        AcaciaLimbBlock.Leaf l = key.leaf;
        if (l != AcaciaLimbBlock.Leaf.NONE) {
            boolean rim = l.rim();
            double[] lo = { 0, rim ? 0.5 : 0, 0 }, hi = { 1, 1, 1 };
            TextureAtlasSprite sprite = leafSprites.getOrDefault(key.scorched ? l.dried() : l, particle);
            for (int dir = 0; dir < 6; dir++) {
                if (!leafOver(key, dir)) {
                    continue;
                }
                leaf.add(quad(dir, lo, hi, sprite, false));
                leaf.add(quad(dir, lo, hi, sprite, true));      // its back, as the leaf blocks' models (two-sided leaves)
            }
        }
        List<BakedQuad> all = new ArrayList<>(wood);
        all.addAll(leaf);
        return new Built(List.copyOf(wood), List.copyOf(leaf), List.copyOf(all));
    }

    /** How far behind a leaf the wood that reaches to the same side of the block is drawn. */
    private static final double BEHIND = 1 / 512.0;

    /** Whether the leaf sharing the block's cell is drawn on a side (not where another leaf or whole wood lies against it). */
    private static boolean leafOver(Key key, int dir) {
        if (key.leaf == AcaciaLimbBlock.Leaf.NONE) {
            return false;
        }
        boolean rim = key.leaf.rim();
        return rim && DIRS[dir].getAxis().isVertical() || key.around.covered(dir) != 0xFFFF
                && !AcaciaLeavesBlock.hidesSide(rim ? AcaciaLeavesBlock.RIM_LEAF : AcaciaLeavesBlock.CUBE, key.around.leaf(dir), DIRS[dir]);
    }

    /**
     * The side {@code dir} of the box {@code lo .. hi} (in blocks), its texture the part of the sprite under it; or (back)
     * the same face seen from inside the box: its corners the other way round and facing the other way, each pixel where
     * the outer face has it (Neon's viewer draws leaves from both sides).
     */
    private static BakedQuad quad(int dir, double[] lo, double[] hi, TextureAtlasSprite sprite, boolean back) {
        net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer quad =
                new net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer();
        quad.setSprite(sprite);
        quad.setDirection(DIRS[back ? dir ^ 1 : dir]);
        quad.setTintIndex(-1);
        quad.setShade(true);
        quad.setHasAmbientOcclusion(false);
        double[] c = { (lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2 };
        double[] h = { (hi[0] - lo[0]) / 2, (hi[1] - lo[1]) / 2, (hi[2] - lo[2]) / 2 };
        for (int i = 0; i < 4; i++) {
            int[] corner = CORNER[back ? 3 - i : i];
            float x = (float) (c[0] + (NORMAL[dir][0] + corner[0] * RIGHT[dir][0] + corner[1] * UP[dir][0]) * h[0]);
            float y = (float) (c[1] + (NORMAL[dir][1] + corner[0] * RIGHT[dir][1] + corner[1] * UP[dir][1]) * h[1]);
            float z = (float) (c[2] + (NORMAL[dir][2] + corner[0] * RIGHT[dir][2] + corner[1] * UP[dir][2]) * h[2]);
            // Minecraft's own texture placing for a block's side (as a whole block shows its bark).
            float u, v;
            switch (dir) {
                case 0 -> { u = 1 - z; v = 1 - y; }
                case 1 -> { u = z; v = 1 - y; }
                case 2 -> { u = x; v = z; }
                case 3 -> { u = x; v = 1 - z; }
                case 4 -> { u = x; v = 1 - y; }
                default -> { u = 1 - x; v = 1 - y; }
            }
            quad.addVertex(x, y, z);
            quad.setColor(255, 255, 255, 255);
            quad.setUv(sprite.getU0() + (sprite.getU1() - sprite.getU0()) * u, sprite.getV0() + (sprite.getV1() - sprite.getV0()) * v);
            int sign = back ? -1 : 1;
            quad.setNormal(sign * NORMAL[dir][0], sign * NORMAL[dir][1], sign * NORMAL[dir][2]);
        }
        return quad.bakeQuad();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return leaf(state) == AcaciaLimbBlock.Leaf.NONE ? ChunkRenderTypeSet.of(RenderType.solid())
                : ChunkRenderTypeSet.of(RenderType.solid(), RenderType.cutoutMipped());
    }

    @Override
    public boolean useAmbientOcclusion() {
        return false;
    }

    @Override
    public boolean isGui3d() {
        return false;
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
        return particle;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }

    @Override
    public ItemTransforms getTransforms() {
        return ItemTransforms.NO_TRANSFORMS;
    }

    /**
     * The model file's side: the bark of each page tile ({@code tile_<n>}; {@code top_<n>} on faces up and down, if named), the leaves ({@code leaf_<tone>}, {@code
     * leaf_rim}) and the burnt barks ({@code charred} for living wood, {@code dead_charred} for dead).
     */
    public static final class Geometry implements IUnbakedGeometry<Geometry> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                ModelState state, ItemOverrides overrides) {
            Map<Integer, TextureAtlasSprite> tiles = new HashMap<>(), tops = new HashMap<>();
            for (int t = 0; t < 32; t++) {
                if (context.hasMaterial("tile_" + t)) {
                    tiles.put(t, sprites.apply(context.getMaterial("tile_" + t)));
                }
                if (context.hasMaterial("top_" + t)) {
                    tops.put(t, sprites.apply(context.getMaterial("top_" + t)));
                }
            }
            Map<AcaciaLimbBlock.Leaf, TextureAtlasSprite> leaves = new HashMap<>();
            for (AcaciaLimbBlock.Leaf l : AcaciaLimbBlock.Leaf.values()) {
                if (l != AcaciaLimbBlock.Leaf.NONE && context.hasMaterial("leaf_" + l.getSerializedName())) {
                    leaves.put(l, sprites.apply(context.getMaterial("leaf_" + l.getSerializedName())));
                }
            }
            TextureAtlasSprite particle = sprites.apply(context.getMaterial("particle"));
            return new AcaciaLimbModel(tiles, tops, leaves, particle,
                    context.hasMaterial("charred") ? sprites.apply(context.getMaterial("charred")) : particle,
                    context.hasMaterial("dead_charred") ? sprites.apply(context.getMaterial("dead_charred")) : particle);
        }
    }

    /** Reads {@code "loader": "antcolonies:acacia_limb"} model files. */
    public static final class Loader implements IGeometryLoader<Geometry> {
        public static final Loader INSTANCE = new Loader();

        @Override
        public Geometry read(JsonObject json, JsonDeserializationContext context) {
            return new Geometry();
        }
    }
}
