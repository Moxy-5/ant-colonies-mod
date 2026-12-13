package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.List;

import com.antcolonies.savanna.block.stone.BoulderBlock;
import com.antcolonies.savanna.registry.StoneBlocks;

import org.junit.jupiter.api.Test;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Every one of a boulder piece's 512 looks drawn with no game window ({@link BoulderModel}): its faces are exactly the
 * open sides of its cells, those at the block's own sides filed under that side (so a neighbour hides them), and each
 * point of a face shows the picture's pixel that lies there in the block (Neon's rule: Minecraft's own pixel size).
 */
class BoulderModelTest {
    private static final ModelData NONE = ModelData.EMPTY;

    /** A sprite that fills an atlas of the game's size, made with no window to make a real one in. */
    private static TextureAtlasSprite sprite() throws Exception {
        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) f.get(null);
        SpriteContents contents = (SpriteContents) unsafe.allocateInstance(SpriteContents.class);
        TextureAtlasSprite sprite = (TextureAtlasSprite) unsafe.allocateInstance(TextureAtlasSprite.class);
        unsafe.putInt(contents, unsafe.objectFieldOffset(SpriteContents.class.getDeclaredField("width")), 4096);
        unsafe.putInt(contents, unsafe.objectFieldOffset(SpriteContents.class.getDeclaredField("height")), 4096);
        unsafe.putObject(sprite, unsafe.objectFieldOffset(TextureAtlasSprite.class.getDeclaredField("contents")), contents);
        unsafe.putFloat(sprite, unsafe.objectFieldOffset(TextureAtlasSprite.class.getDeclaredField("u1")), 1);
        unsafe.putFloat(sprite, unsafe.objectFieldOffset(TextureAtlasSprite.class.getDeclaredField("v1")), 1);
        return sprite;
    }

    @Test
    void everyPieceIsDrawnAsItsCells() throws Exception {
        BoulderModel model = new BoulderModel(sprite(), sprite(), sprite(), sprite());
        for (int cells = 1; cells < 256; cells++) {
            for (boolean foot : new boolean[] {false, true}) {
                BlockState state = BoulderBlock.with(StoneBlocks.SAVANNA_BOULDER.get().defaultBlockState(), cells).setValue(BoulderBlock.FOOT, foot);
                assertEquals(cells, BoulderBlock.cells(state));
                for (Direction d : Direction.values()) {
                    int along = d.getAxis() == Direction.Axis.X ? 1 : d.getAxis() == Direction.Axis.Z ? 2 : 4;
                    boolean far = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                    int outer = 0, inner = 0;
                    for (int c = 0; c < 8; c++) {
                        if ((cells >> c & 1) != 0) {
                            boolean edge = (c & along) != 0 == far;
                            outer += edge ? 1 : 0;
                            inner += !edge && (cells >> (c ^ along) & 1) == 0 ? 1 : 0;
                        }
                    }
                    String what = "cells " + cells + " " + d;
                    assertEquals(outer * 0.25, area(model.getQuads(state, d, RandomSource.create(cells), NONE, null), d, what), 1e-5, what + " at the side");
                    assertEquals(inner * 0.25, area(model.getQuads(state, null, RandomSource.create(cells), NONE, null), d, what), 1e-5, what + " inside");
                }
            }
        }
    }

    /** The size of the faces turned {@code d}, each checked to show the pixels that lie where it does. */
    private static double area(List<BakedQuad> quads, Direction d, String what) {
        double all = 0;
        for (BakedQuad quad : quads) {
            if (quad.getDirection() != d) {
                continue;
            }
            int[] v = quad.getVertices();
            float[] lo = {9, 9, 9}, hi = {-9, -9, -9};
            for (int i = 0; i < 4; i++) {
                float x = Float.intBitsToFloat(v[i * 8]), y = Float.intBitsToFloat(v[i * 8 + 1]), z = Float.intBitsToFloat(v[i * 8 + 2]);
                float[] p = {x, y, z};
                for (int k = 0; k < 3; k++) {
                    lo[k] = Math.min(lo[k], p[k]);
                    hi[k] = Math.max(hi[k], p[k]);
                }
                float u = d.getAxis() == Direction.Axis.Y || d == Direction.SOUTH ? x : d == Direction.NORTH ? 1 - x : d == Direction.EAST ? 1 - z : z;
                float w = d == Direction.UP ? z : d == Direction.DOWN ? 1 - z : 1 - y;
                // (Minecraft draws a face's picture in by a hair so no neighbour on the atlas shows)
                assertEquals(u, Float.intBitsToFloat(v[i * 8 + 4]), 0.002, what + " u at " + x + " " + y + " " + z);
                assertEquals(w, Float.intBitsToFloat(v[i * 8 + 5]), 0.002, what + " v at " + x + " " + y + " " + z);
            }
            double size = 1;
            for (int k = 0; k < 3; k++) {
                size *= k == d.getAxis().ordinal() ? 1 : hi[k] - lo[k];
            }
            assertTrue(hi[d.getAxis().ordinal()] - lo[d.getAxis().ordinal()] < 1e-5, what + " is not flat");
            all += size;
        }
        return all;
    }
}
