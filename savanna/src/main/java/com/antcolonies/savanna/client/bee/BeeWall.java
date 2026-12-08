package com.antcolonies.savanna.client.bee;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/**
 * The hive's still wall of bees: Neon's slots ({@code assets/antcolonies/beehive/curtain_slots.json}), a bee's place on
 * one, and the wall as plain block faces to go into a hive block's model, so the chunk's own picture holds them and
 * they cost nothing a frame (measured: five mature walls, 179,400 faces, no drawing time; {@code docs/research/
 * bee-cost.md}; taken out of the measuring bench 2026-12-07). The moving bees are {@link BeeBatch}'s.
 *
 * <p>A slot is seven numbers: x y z from the middle of the bottom of the hive's upper block, the outward normal x y z,
 * and the bee's turn about that normal. A stage's slots are in the card's launch order: the first fly off first when
 * the hive is angry ({@link #launched}), the last stay when it is smoked ({@link #smoked}).
 */
public final class BeeWall {
    private static JsonObject file;

    private BeeWall() {
    }

    private static synchronized JsonObject file() {
        if (file == null) {
            try (var in = BeeWall.class.getResourceAsStream("/assets/antcolonies/beehive/curtain_slots.json")) {
                file = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException | RuntimeException e) {
                throw new IllegalStateException("no beehive/curtain_slots.json", e);
            }
        }
        return file;
    }

    private static float number(String key) {
        return file().getAsJsonObject("bee_model").get(key).getAsFloat();
    }

    /** The slots of a hanging hive's stage, {@code stage} as the file names it ({@code kind} is {@code hanging}). */
    public static float[][] slots(String kind, String stage) {
        return read(file().getAsJsonObject(kind).getAsJsonObject(stage).getAsJsonArray("slots"));
    }

    /**
     * The bees of a hollow-tree hive's stage: closed, only the guards on the landing apron outside the bark (Neon's
     * {@code exterior_slots}); opened, those and the bees on the combs inside ({@code interior_slots}).
     */
    public static float[][] cavity(String stage, boolean opened) {
        JsonObject s = file().getAsJsonObject("cavity").getAsJsonObject(stage);
        float[][] out = read(s.getAsJsonArray("exterior_slots"));
        if (!opened) {
            return out;
        }
        float[][] in = read(s.getAsJsonArray("interior_slots"));
        float[][] both = Arrays.copyOf(out, out.length + in.length);
        System.arraycopy(in, 0, both, out.length, in.length);
        return both;
    }

    /**
     * The slots of one of a hive's two blocks, in that block's own frame: the upper block's are those from its floor up,
     * the lower block's those below it, lifted a block (the file's are all from the upper block's floor). Each half's
     * bees are drawn and lit with its own block.
     */
    public static float[][] half(float[][] slots, boolean lower) {
        List<float[]> out = new ArrayList<>();
        for (float[] slot : slots) {
            if ((slot[1] < 0) == lower) {
                float[] s = slot.clone();
                if (lower) {
                    s[1] += 1;
                }
                out.add(s);
            }
        }
        return out.toArray(new float[0][]);
    }

    private static float[][] read(JsonArray list) {
        float[][] slots = new float[list.size()][7];
        for (int i = 0; i < slots.length; i++) {
            JsonObject slot = list.get(i).getAsJsonObject();
            JsonArray pos = slot.getAsJsonArray("pos"), norm = slot.getAsJsonArray("norm");
            for (int k = 0; k < 3; k++) {
                slots[i][k] = pos.get(k).getAsFloat();
                slots[i][3 + k] = norm.get(k).getAsFloat();
            }
            slots[i][6] = slot.get("yaw_j").getAsFloat();
        }
        return slots;
    }

    /** How many of a wall's bees fly off when the hive is angry (the card: up to 120, at most 52 in 100). */
    public static int launched(int wall) {
        return Math.min(120, (int) Math.floor(wall * 0.52));
    }

    /** The wall an angry hive keeps: the first {@code flown} slots are in the air. */
    public static float[][] afterLaunch(float[][] slots, int flown) {
        return Arrays.copyOfRange(slots, Math.min(flown, slots.length), slots.length);
    }

    /** The wall a smoked hive keeps: the last 34 in 100 (the file's {@code smoked_keep_ratio}), up at the crown. */
    public static float[][] smoked(float[][] slots) {
        return Arrays.copyOfRange(slots, slots.length - Math.round(slots.length * number("smoked_keep_ratio")), slots.length);
    }

    /**
     * A bee's place on the wall, in the block's own blocks (0 to 1 across the hive's upper block): head up along the
     * comb, its feet on it, tipped like a roof tile (the card's basis). {@code quarterTurns} turns the whole hive about
     * its middle, a quarter a step, for the block's facing.
     */
    public static Matrix4f cling(float[] slot, int quarterTurns) {
        Vector3f at = new Vector3f(slot[0], slot[1], slot[2]), n = new Vector3f(slot[3], slot[4], slot[5]).normalize();
        float turn = (float) (Math.PI / 2) * quarterTurns;
        at.rotateY(turn);
        n.rotateY(turn);
        Vector3f u = new Vector3f(0, 1, 0).sub(new Vector3f(n).mul(n.y()));
        if (u.lengthSquared() < 1.0E-4F) {
            u.set(0, 0, 1).rotateY(turn);
        }
        u.normalize().rotateAxis(slot[6], n.x(), n.y(), n.z());
        Vector3f x = new Vector3f(u).cross(n);
        Matrix4f m = new Matrix4f(x.x(), x.y(), x.z(), 0, n.x(), n.y(), n.z(), 0, -u.x(), -u.y(), -u.z(), 0,
                at.x() + 0.5F, at.y(), at.z() + 0.5F, 1);
        return m.rotateX(number("curtain_shingle_pitch_rad"));
    }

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
     * wings in their own layer when they are drawn see-through).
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
            Matrix4f m = cling(slot, quarterTurns);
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
