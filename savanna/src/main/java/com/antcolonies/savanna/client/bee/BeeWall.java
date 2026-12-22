package com.antcolonies.savanna.client.bee;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.antcolonies.savanna.bee.HiveSlots;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/**
 * The hive's still wall of bees: Neon's slots ({@code assets/antcolonies/beehive/curtain_slots.json}), a bee's place on
 * one, and the wall as plain block faces to go into a hive block's model, so the chunk's own picture holds them and
 * they cost nothing a frame (measured: five mature walls, 179,400 faces, no drawing time; {@code docs/research/
 * bee-cost.md}; taken out of the measuring bench 2026-12-07). The moving bees are {@link BeeBatch}'s.
 *
 * <p>The slots and a bee's place on one are read by {@link HiveSlots} (the real bees land on the same slots).
 */
public final class BeeWall {
    /**
     * The wall's bees as block faces, for a hive block's model to hand out in the cut-out layer (with no side, so they
     * are never hidden by a neighbour). {@code sprite} is {@link BeeFaces#SPRITE} from the block atlas. Every face of
     * every bee: the legs and bellies stay, the wall's edge bees are seen from the side (the cost note's pick 4, not
     * taken). 8.65 ms and 4.4 MB for a mature wall when its chunk part is drawn again, off the main thread; keep the
     * lists of only a few walls at a time (a mature one is about 6.6 MB of memory).
     *
     * <p>The faces are lit from the hive block's own cell, so the hive block must not be a full solid cube (in the
     * bench, on a bee nest, they came out black).
     */
    public static List<BakedQuad> quads(float[][] slots, int quarterTurns, TextureAtlasSprite sprite) {
        return quads(slots, quarterTurns, sprite, true, true);
    }

    /**
     * The same with a choice of lots: {@code bodies} the body and legs, {@code wings} the wings (the hive block puts the
     * wings in the chunk's see-through layer).
     */
    public static List<BakedQuad> quads(float[][] slots, int quarterTurns, TextureAtlasSprite sprite, boolean bodies, boolean wings) {
        if (!BeeFaces.ready()) {
            return List.of();
        }
        BeeFaces bee = BeeFaces.rest();
        List<float[]> lots = new ArrayList<>();
        if (bodies) {
            lots.add(bee.body);
            lots.add(bee.legs);
        }
        if (wings) {
            lots.add(bee.wings);
        }
        List<BakedQuad> quads = new ArrayList<>(slots.length * bee.faces());
        Vector3f p = new Vector3f(), n = new Vector3f();
        for (float[] slot : slots) {
            Matrix4f m = HiveSlots.cling(slot, quarterTurns);
            for (float[] mesh : lots) {
                for (int i = 0; i < mesh.length; i += BeeFaces.FACE) {
                    m.transformDirection(mesh[i], mesh[i + 1], mesh[i + 2], n).normalize();
                    int normal = ((byte) Math.round(n.x() * 127) & 0xFF) | ((byte) Math.round(n.y() * 127) & 0xFF) << 8
                            | ((byte) Math.round(n.z() * 127) & 0xFF) << 16;
                    int[] data = new int[32];
                    for (int v = 0; v < 4; v++) {
                        int at = i + 4 + v * 5;
                        m.transformPosition(mesh[at], mesh[at + 1], mesh[at + 2], p);
                        data[v * 8] = Float.floatToRawIntBits(p.x());
                        data[v * 8 + 1] = Float.floatToRawIntBits(p.y());
                        data[v * 8 + 2] = Float.floatToRawIntBits(p.z());
                        data[v * 8 + 3] = -1;
                        data[v * 8 + 4] = Float.floatToRawIntBits(sprite.getU(mesh[at + 3]));
                        data[v * 8 + 5] = Float.floatToRawIntBits(sprite.getV(mesh[at + 4]));
                        data[v * 8 + 7] = normal;
                    }
                    // (lit flat, no corner shading: a bee's boxes are far smaller than a block)
                    quads.add(new BakedQuad(data, -1, Direction.getNearest(n.x(), n.y(), n.z()), sprite, true, false));
                }
            }
        }
        return quads;
    }
}
