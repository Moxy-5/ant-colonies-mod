package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CutSoils;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * How a block of soil looks just now, taken face by face from the game's own drawing of it, soft corner shadows, light, tint and
 * all, by whatever draws the land (Sodium has its own way). Out of it any small piece of a face can be had looking the same as it
 * does in the wall, so that a loose bit can stand in for it unseen.
 */
final class WallLook {
    /** A corner: place in the block, picture, colour, light. Eleven numbers. */
    private static final int X = 0, U = 3, R = 5, LIGHT = 8, SIZE = 10;
    /** Every face is this much larger all round than it is, as the wall's own are (CutSoilModel.HAIR), and stands this far before it. */
    private static final float HAIR = 1 / 2048F, BEFORE = 1 / 8192F;

    /** A flat piece with four corners on one side of something: numbers as above, corner after corner. {@code clear}: its picture has holes. */
    record Face(Direction side, float[] corners, boolean clear) {
        float at(int corner, int what) {
            return corners[corner * SIZE + what];
        }

        /** One colour for all of it, for a crumb: the corner's numbers at s, t (0 to 1 along its two edges). */
        float[] at(float s, float t) {
            float[] all = new float[SIZE];
            for (int k = 0; k < SIZE; k++) {
                all[k] = mix(corners, k, s, t);
            }
            return all;
        }
    }

    private final List<Face> faces;
    private final TextureAtlasSprite earth;

    private WallLook(List<Face> faces, TextureAtlasSprite earth) {
        this.faces = faces;
        this.earth = earth;
    }

    /** As the block at {@code pos} is drawn now; {@code earth}: what it was made of, if it is gone already. */
    static WallLook of(ClientLevel level, BlockPos pos, BlockState earth) {
        // (gone: there is air, or the roots of a tree that hang there now)
        boolean gone = CutSoils.remaining(level, pos) == CubeMask.EMPTY;
        BlockState state = level.getBlockState(pos), soil = gone ? earth : CutSoils.soilAt(level, pos);
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        List<Face> faces = new ArrayList<>();
        if (!gone) {
            BakedModel model = blocks.getBlockModel(state);
            ModelData data = model.getModelData(level, pos, state, level.getModelData(pos));
            long seed = state.getSeed(pos);
            for (RenderType type : model.getRenderTypes(state, RandomSource.create(seed), data)) {
                blocks.getModelRenderer().tesselateBlock(level, model, state, pos, new PoseStack(), new Taker(faces, type != RenderType.solid()), true, RandomSource.create(seed), seed,
                        OverlayTexture.NO_OVERLAY, data, type);
            }
        }
        return new WallLook(faces, underside(blocks, soil, pos));
    }

    /** Any cut in this soil: for what nobody saw come out of its wall. */
    static WallLook bare(BlockState earth, BlockPos pos) {
        return new WallLook(List.of(), underside(Minecraft.getInstance().getBlockRenderer(), earth, pos));
    }

    /** The picture inside a cut: that of the soil's underside (as CutSoilModel has it). */
    private static TextureAtlasSprite underside(BlockRenderDispatcher blocks, BlockState soil, BlockPos pos) {
        BakedModel model = blocks.getBlockModel(soil);
        List<BakedQuad> under = model.getQuads(soil, Direction.DOWN, RandomSource.create(soil.getSeed(pos)), ModelData.EMPTY, null);
        return under.isEmpty() ? model.getParticleIcon(ModelData.EMPTY) : under.get(0).getSprite();
    }

    /**
     * The side of a cube of the block, {@code size} wide with its lowest corner at x, y, z (blocks), as it is seen in the wall; what
     * was hidden in the soil looks like any cut. Its corners are told from the block's corner.
     */
    List<Face> side(ClientLevel level, Direction side, float x, float y, float z, float size, int lightInside) {
        float[] low = {x, y, z}, high = {x + size, y + size, z + size};
        int n = side.getAxis().ordinal(), a = n == 0 ? 2 : 0, b = n == 1 ? 2 : 1;
        float plane = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? high[n] : low[n];
        List<Face> all = new ArrayList<>(1);
        for (Face face : faces) {
            Face piece = face.side == side && Math.abs(face.at(0, n) - plane) < 0.012F ? piece(face, a, b, low, high) : null;
            if (piece != null) {
                all.add(piece);
            }
        }
        return all.isEmpty() ? List.of(cut(level, side, n, a, b, plane, low, high, lightInside)) : all;
    }

    /** The part of a face inside a square; null if it does not reach all over it. */
    @Nullable
    private static Face piece(Face face, int a, int b, float[] low, float[] high) {
        // two edges of the face from its first corner: one runs along a, the other along b
        boolean first = Math.abs(face.at(1, a) - face.at(0, a)) > Math.abs(face.at(1, b) - face.at(0, b));
        int sAxis = first ? a : b, tAxis = first ? b : a;
        float s0 = face.at(0, sAxis), sLong = face.at(1, sAxis) - s0, t0 = face.at(0, tAxis), tLong = face.at(3, tAxis) - t0;
        if (Math.abs(sLong) < 1.0E-4F || Math.abs(tLong) < 1.0E-4F) {
            return null;
        }
        float sa = (low[sAxis] - s0) / sLong, sb = (high[sAxis] - s0) / sLong, ta = (low[tAxis] - t0) / tLong, tb = (high[tAxis] - t0) / tLong;
        float s1 = Math.min(sa, sb), s2 = Math.max(sa, sb), t1 = Math.min(ta, tb), t2 = Math.max(ta, tb);
        if (s1 < -0.02F || t1 < -0.02F || s2 > 1.02F || t2 > 1.02F) {
            return null;
        }
        float sHair = HAIR / Math.abs(sLong), tHair = HAIR / Math.abs(tLong);
        float[][] st = {{s1 - sHair, t1 - tHair}, {s2 + sHair, t1 - tHair}, {s2 + sHair, t2 + tHair}, {s1 - sHair, t2 + tHair}};
        float[] to = new float[4 * SIZE];
        for (int i = 0; i < 4; i++) {
            for (int k = 0; k < SIZE; k++) {
                // (the place may reach a hair over the face's edge, the picture and the shade may not)
                to[i * SIZE + k] = k < U ? mix(face.corners, k, st[i][0], st[i][1]) : mix(face.corners, k, Mth.clamp(st[i][0], 0, 1), Mth.clamp(st[i][1], 0, 1));
            }
            before(to, i, face.side);
        }
        return new Face(face.side, to, face.clear);
    }

    /** Between the corners as the graphics card does it: two triangles, 0 1 2 and 0 2 3. */
    private static float mix(float[] c, int k, float s, float t) {
        float v0 = c[k], v1 = c[SIZE + k], v2 = c[2 * SIZE + k], v3 = c[3 * SIZE + k];
        return s >= t ? v0 + (s - t) * (v1 - v0) + t * (v2 - v0) : v0 + s * (v2 - v0) + (t - s) * (v3 - v0);
    }

    private static void before(float[] corners, int i, Direction side) {
        corners[i * SIZE] += side.getStepX() * BEFORE;
        corners[i * SIZE + 1] += side.getStepY() * BEFORE;
        corners[i * SIZE + 2] += side.getStepZ() * BEFORE;
    }

    private Face cut(ClientLevel level, Direction side, int n, int a, int b, float plane, float[] low, float[] high, int light) {
        float[] to = new float[4 * SIZE];
        boolean[][] order = CORNERS[side.ordinal()];
        float shade = (int) (255 * level.getShade(side, true));
        for (int i = 0; i < 4; i++) {
            float pa = order[i][0] ? high[a] : low[a], pb = order[i][1] ? high[b] : low[b];
            int c = i * SIZE;
            to[c + n] = plane;
            to[c + a] = pa;                         // (no hair here: it would look out as a bright line round the face before it)
            to[c + b] = pb;
            before(to, i, side);
            to[c + U] = earth.getU(side == Direction.NORTH || side == Direction.EAST ? 1 - pa : pa);
            to[c + U + 1] = earth.getV(side == Direction.UP ? pb : 1 - pb);
            to[c + R] = to[c + R + 1] = to[c + R + 2] = shade;
            to[c + LIGHT] = light & 0xFFFF;
            to[c + LIGHT + 1] = light >> 16 & 0xFFFF;
        }
        return new Face(side, to, false);
    }

    /** Minecraft's corner order for each side, as "is it the high end" of a and b (as CutSoilModel has it). */
    private static final boolean[][][] CORNERS = {
            {{false, true}, {false, false}, {true, false}, {true, true}},       // down
            {{false, false}, {false, true}, {true, true}, {true, false}},       // up
            {{true, true}, {true, false}, {false, false}, {false, true}},       // north
            {{false, true}, {false, false}, {true, false}, {true, true}},       // south
            {{false, true}, {false, false}, {true, false}, {true, true}},       // west
            {{true, true}, {true, false}, {false, false}, {false, true}}};      // east

    static int numbers() {
        return SIZE;
    }

    /** Takes down the corners the game's drawing gives, four a face. */
    private static final class Taker implements VertexConsumer {
        private final List<Face> into;
        private final boolean clear;
        private float[] now = new float[4 * SIZE];
        /** The corner being told, its colour's strength (0: a clear pixel, never). */
        private int corner = -1;

        Taker(List<Face> into, boolean clear) {
            this.into = into;
            this.clear = clear;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            corner++;
            now[corner * SIZE + X] = x;
            now[corner * SIZE + X + 1] = y;
            now[corner * SIZE + X + 2] = z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            now[corner * SIZE + R] = red;
            now[corner * SIZE + R + 1] = green;
            now[corner * SIZE + R + 2] = blue;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            now[corner * SIZE + U] = u;
            now[corner * SIZE + U + 1] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            now[corner * SIZE + LIGHT] = u;
            now[corner * SIZE + LIGHT + 1] = v;
            return this;
        }

        /** The last thing told of a corner. */
        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            if (corner == 3) {
                into.add(new Face(Direction.getNearest(x, y, z), now, clear));
                now = new float[4 * SIZE];
                corner = -1;
            }
            return this;
        }
    }
}
