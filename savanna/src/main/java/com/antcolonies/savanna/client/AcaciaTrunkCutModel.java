package com.antcolonies.savanna.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.AcaciaDeadTrunkBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlockEntity;
import com.antcolonies.savanna.tree.acacia.TrunkRings;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;

/**
 * A cut new acacia trunk block (the trunk rings, {@code docs/plans/trunk-rings.md}, step 2): its own model (bark on
 * every side) with each cut side drawn as the tree's rings ({@link TrunkRings}) from its block entity's data. A cut
 * side's pixels are joined into rectangles of one colour, each a face coloured over a white texture, the bark rim's
 * the bark texture under it. Into the chunk's picture once, as any block: no cost per frame. Wraps every cut state's
 * model (an eaten dead trunk keeps the termites' look).
 */
public final class AcaciaTrunkCutModel extends BakedModelWrapper<BakedModel> {
    private static final int KEEP = 2048;

    private final TextureAtlasSprite white;
    private final boolean umbrella;

    private record Key(long pos, int dir, BlockState state, AcaciaTrunkBlockEntity.Cut cut, TextureAtlasSprite bark) {
    }

    private final Map<Key, List<BakedQuad>> made = new LinkedHashMap<>(256, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, List<BakedQuad>> eldest) {
            return size() > KEEP;
        }
    };

    public AcaciaTrunkCutModel(BakedModel original, TextureAtlasSprite white, boolean umbrella) {
        super(original);
        this.white = white;
        this.umbrella = umbrella;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        if (data.get(AcaciaTrunkBlockEntity.CUT) == null && level.getBlockEntity(pos) instanceof AcaciaTrunkBlockEntity be) {
            ModelData own = be.getModelData();
            if (own.get(AcaciaTrunkBlockEntity.CUT) != null) {
                return data.derive().with(AcaciaTrunkBlockEntity.CUT, own.get(AcaciaTrunkBlockEntity.CUT)).build();
            }
        }
        return super.getModelData(level, pos, state, data);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
            @Nullable RenderType renderType) {
        List<BakedQuad> own = originalModel.getQuads(state, side, rand, data, renderType);
        AcaciaTrunkBlockEntity.Cut cut = data.get(AcaciaTrunkBlockEntity.CUT);
        if (side == null || state == null || cut == null || (cut.faces() & (1 << side.get3DDataValue())) == 0) {
            return own;
        }
        if (renderType != null && renderType != RenderType.solid()) {
            return List.of();
        }
        TextureAtlasSprite bark = own.isEmpty() ? getParticleIcon() : own.get(0).getSprite();
        Key key = new Key(cut.pos(), side.get3DDataValue(), state, cut, bark);
        List<BakedQuad> quads;
        synchronized (made) {
            quads = made.get(key);
        }
        if (quads == null) {
            // Worked out outside the lock: the chunk builders draw on several threads at once.
            quads = build(key);
            synchronized (made) {
                made.put(key, quads);
            }
        }
        return quads;
    }

    private List<BakedQuad> build(Key key) {
        BlockPos pos = BlockPos.of(key.pos);
        boolean dead = key.state.getBlock() instanceof AcaciaDeadTrunkBlock;
        boolean weathered = (key.cut.weathered() & (1 << key.dir)) != 0;
        int[] px = TrunkRings.face(key.dir, pos.getX(), pos.getY(), pos.getZ(), key.cut.rings(), umbrella, dead,
                AcaciaTrunkBlock.isCharred(key.state), weathered);
        List<BakedQuad> out = new ArrayList<>();
        for (TrunkRings.Rect r : TrunkRings.rects(px)) {
            out.add(quad(key.dir, r, r.colour() == TrunkRings.BARK ? key.bark : white, r.colour()));
        }
        return List.copyOf(out);
    }

    /**
     * The rectangle {@code r} of side {@code dir}, on the side's plane: its texture the part of {@code sprite} under it
     * (the bark rim's bark lies as a whole block's would), coloured {@code colour} ({@link TrunkRings#BARK}: white).
     */
    private static BakedQuad quad(int dir, TrunkRings.Rect r, TextureAtlasSprite sprite, int colour) {
        QuadBakingVertexConsumer quad = new QuadBakingVertexConsumer();
        quad.setSprite(sprite);
        Direction d = Direction.from3DDataValue(dir);
        quad.setDirection(d);
        quad.setTintIndex(-1);
        quad.setShade(true);
        quad.setHasAmbientOcclusion(true);
        int cr = colour == TrunkRings.BARK ? 255 : (colour >> 16) & 255, cg = colour == TrunkRings.BARK ? 255 : (colour >> 8) & 255,
                cb = colour == TrunkRings.BARK ? 255 : colour & 255;
        float u0 = r.u() / 16f, u1 = (r.u() + r.w()) / 16f, v0 = r.v() / 16f, v1 = (r.v() + r.h()) / 16f;
        // Minecraft's corner order, counter-clockwise seen from outside: top left, bottom left, bottom right, top right
        // (in the texture's own way: u across, v down).
        float[][] uv = { { u0, v0 }, { u0, v1 }, { u1, v1 }, { u1, v0 } };
        for (float[] c : uv) {
            double[] p = TrunkRings.point(dir, c[0], c[1]);
            quad.addVertex((float) p[0], (float) p[1], (float) p[2]);
            quad.setColor(cr, cg, cb, 255);
            quad.setUv(sprite.getU(c[0]), sprite.getV(c[1]));
            quad.setNormal(d.getStepX(), d.getStepY(), d.getStepZ());
        }
        return quad.bakeQuad();
    }
}
