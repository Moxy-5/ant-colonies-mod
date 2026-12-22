package com.antcolonies.savanna.client.bee;

import java.util.Arrays;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * The hive's moving bees, all drawn in one go a frame from {@link BeeFaces}' ready-made faces (the card's "one batched
 * pass": the angry swarm, the wall's shimmering bees, any bee that is not a real mob). 9.4 microseconds a bee with
 * every face written (measured, {@code docs/research/bee-cost.md}); this leaves out what cannot be seen, by the user's
 * yes (2026-12-07, "that sounds perfect ... just build it"):
 *
 * <ul>
 * <li><b>Faces turned away</b> of whole boxes: a box's back is always behind its own front. The thin cards (wings,
 * antennae, fur) keep both sides.</li>
 * <li><b>Legs too thin to see:</b> a leg's box is left out once it is under one pixel wide on the screen, worked out
 * from the picture's own lens and height, so a spyglass or a bigger screen shows legs further off (a 1080p screen at
 * Minecraft's normal view: the front legs to about 8 blocks, the hind legs to about 12).</li>
 * <li><b>Bees off the screen</b> (Claude's addition, the same kind): a bee behind the camera or outside the picture
 * is not written at all. Round a player's head that is most of a swarm.</li>
 * </ul>
 *
 * Use, on the render thread, once a frame (from {@code RenderLevelStageEvent}, stage {@code AFTER_ENTITIES}):
 * {@link #begin}, {@link #add} for every bee (its place relative to the camera), {@link #end}. Bodies and wings are
 * two render types, and Minecraft's buffers hold one at a time, which is why the bees are gathered first.
 */
public final class BeeBatch {
    /** A bee's furthest part from its feet, in blocks, for the off-screen check. */
    private static final float SIZE = 0.3F;
    /** Numbers kept a bee: its place (12) and how far in front of the camera it is. */
    private static final int KEPT = 13;

    /** For measuring only: every face of every bee written, as the card's plain version. */
    public boolean everyFace;

    private float[] kept = new float[KEPT * 128];
    private int[] light = new int[128], tint = new int[128];
    private BeeFaces[] pose = new BeeFaces[128];
    private int count;
    private final Vector3f ahead = new Vector3f(), up = new Vector3f(), left = new Vector3f();
    private float across, down, reach;

    /**
     * How far off (blocks in front of the camera) a box one block wide is still one pixel on the screen: a box
     * {@code w} wide is under a pixel past {@code w * reach}. {@code lens} is the projection's m11 (1 / tan of half
     * the view's height), so zooming in raises it.
     */
    public static float reach(float lens, int screenHeight) {
        return lens * screenHeight / 2.0F;
    }

    /** Start a frame's bees: the camera they are seen from, the frame's projection, the picture's height in pixels. */
    public void begin(Camera camera, Matrix4f projection, int screenHeight) {
        count = 0;
        ahead.set(camera.getLookVector());
        up.set(camera.getUpVector());
        left.set(camera.getLeftVector());
        across = Math.abs(projection.m00());
        down = Math.abs(projection.m11());
        reach = reach(down, screenHeight);
    }

    /**
     * A bee to draw: {@code place} takes the model's blocks to blocks from the camera's eye (its last column the bee's
     * feet); {@code wingTint} is the wings' colour and see-through (0xFFFFFFFF for folded wings, less for a blur).
     */
    public void add(Matrix4f place, BeeFaces faces, int packedLight, int wingTint) {
        float x = place.m30(), y = place.m31(), z = place.m32();
        float depth = x * ahead.x + y * ahead.y + z * ahead.z;
        if (!everyFace) {
            // off the screen: behind the eye, or past the picture's edge (a sixth wider, for the walking bob's tilt)
            if (depth < -SIZE) {
                return;
            }
            float room = (depth + SIZE) * 1.15F;
            if (Math.abs(x * left.x + y * left.y + z * left.z) > room / across + SIZE
                    || Math.abs(x * up.x + y * up.y + z * up.z) > room / down + SIZE) {
                return;
            }
        }
        if (count == light.length) {
            kept = Arrays.copyOf(kept, kept.length * 2);
            light = Arrays.copyOf(light, count * 2);
            tint = Arrays.copyOf(tint, count * 2);
            pose = Arrays.copyOf(pose, count * 2);
        }
        int at = count * KEPT;
        kept[at] = place.m00();
        kept[at + 1] = place.m01();
        kept[at + 2] = place.m02();
        kept[at + 3] = place.m10();
        kept[at + 4] = place.m11();
        kept[at + 5] = place.m12();
        kept[at + 6] = place.m20();
        kept[at + 7] = place.m21();
        kept[at + 8] = place.m22();
        kept[at + 9] = x;
        kept[at + 10] = y;
        kept[at + 11] = z;
        kept[at + 12] = depth;
        light[count] = packedLight;
        tint[count] = wingTint;
        pose[count] = faces;
        count++;
    }

    /** The bees gathered since {@link #begin}: those not off the screen. */
    public int gathered() {
        return count;
    }

    /** Draw the frame's bees and send them off; returns the faces written. */
    public int end(MultiBufferSource.BufferSource buffers) {
        if (count == 0) {
            return 0;
        }
        int written = 0;
        RenderType bodies = RenderType.entityCutoutNoCull(BeeFaces.TEXTURE), wings = RenderType.entityTranslucent(BeeFaces.TEXTURE);
        VertexConsumer buffer = buffers.getBuffer(bodies);
        for (int i = 0; i < count; i++) {
            BeeFaces faces = pose[i];
            written += draw(i, faces.body, faces.body.length, buffer, 0xFFFFFFFF);
            // legs: only the boxes at least a pixel wide where this bee is
            int legs = everyFace ? faces.legs.length : faces.legsShown(Math.max(0.0F, kept[i * KEPT + 12]) / reach);
            written += draw(i, faces.legs, legs, buffer, 0xFFFFFFFF);
        }
        buffers.endBatch(bodies);
        buffer = buffers.getBuffer(wings);
        for (int i = 0; i < count; i++) {
            written += draw(i, pose[i].wings, pose[i].wings.length, buffer, tint[i]);
        }
        buffers.endBatch(wings);
        Arrays.fill(pose, 0, count, null);
        count = 0;
        return written;
    }

    /** Bee {@code bee}'s ready faces up to {@code end} through its place (as the framework's {@code BoneMesh.draw}). */
    private int draw(int bee, float[] mesh, int end, VertexConsumer buffer, int colour) {
        int k = bee * KEPT;
        float m00 = kept[k], m01 = kept[k + 1], m02 = kept[k + 2], m10 = kept[k + 3], m11 = kept[k + 4], m12 = kept[k + 5];
        float m20 = kept[k + 6], m21 = kept[k + 7], m22 = kept[k + 8], m30 = kept[k + 9], m31 = kept[k + 10], m32 = kept[k + 11];
        int packed = light[bee];
        boolean cull = !everyFace;
        int written = 0;
        for (int i = 0; i < end; i += BeeFaces.FACE) {
            float x = mesh[i], y = mesh[i + 1], z = mesh[i + 2];
            float nx = m00 * x + m10 * y + m20 * z, ny = m01 * x + m11 * y + m21 * z, nz = m02 * x + m12 * y + m22 * z;
            int v = i + 4;
            x = mesh[v];
            y = mesh[v + 1];
            z = mesh[v + 2];
            float px = m00 * x + m10 * y + m20 * z + m30, py = m01 * x + m11 * y + m21 * z + m31, pz = m02 * x + m12 * y + m22 * z + m32;
            if (cull && mesh[i + 3] != 0 && nx * px + ny * py + nz * pz > 0.02F) {
                continue;                       // the eye is behind this side of a whole box
            }
            buffer.addVertex(px, py, pz, colour, mesh[v + 3], mesh[v + 4], OverlayTexture.NO_OVERLAY, packed, nx, ny, nz);
            for (v += 5; v < i + BeeFaces.FACE; v += 5) {
                x = mesh[v];
                y = mesh[v + 1];
                z = mesh[v + 2];
                buffer.addVertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31,
                        m02 * x + m12 * y + m22 * z + m32, colour, mesh[v + 3], mesh[v + 4], OverlayTexture.NO_OVERLAY, packed,
                        nx, ny, nz);
            }
            written++;
        }
        return written;
    }
}
