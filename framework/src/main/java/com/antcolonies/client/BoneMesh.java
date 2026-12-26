package com.antcolonies.client;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.antcolonies.entity.body.BodyPlans;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

/**
 * A bone's boxes made ready once (2026-11-09, the drawn-only insects' step 3): every face of every box of the bone with
 * its box's own turn already worked in, kept as plain numbers, so drawing the bone is one pass over them with the
 * bone's matrix. GeckoLib works each box's turn out again for every insect every frame (three rotations and two shifts
 * a box, a new matrix and new vectors a corner); the profile of a crowd ({@code tools/film_profile.py}) gave that and
 * the writing of the corners about 38 percent of the drawing time.
 *
 * <p><b>Buried faces are left out</b>: a face with all four corners inside one other box of the same bone can never be
 * seen (the models are built from overlapping boxes, so many are). Only boxes of the same bone count, as they never
 * move against each other; a face lying in another box's surface is kept. This takes the textures to be solid: a model
 * with see-through pixels on a box that hides another's face would show the gap. The one kind of box that may have them
 * is a <b>card</b> (2026-12-03, the king baboon spider's bristle combs and the sun beetle's wings, 0.04 and 0.12 px
 * thin): a box thinner than {@link #CARD} on some side hides no other face, and both its sides are drawn whichever way
 * it is turned, as GeckoLib draws them (the savanna mod's {@code BoneMeshTexturesTest} allows see-through pixels on
 * cards only).
 *
 * <p><b>Faces turned away from the camera are left out</b> (code review R4-18, 2026-11-26: with the boxes ready-made,
 * writing their corners was 58 percent of what drawing a river of animals cost): a whole box with solid sides never
 * shows a side that faces away, so only the sides the eye is in front of are written, about half. Not for a flat box
 * (both its sides show) or one with a side missing (its inside shows), and only in the world's own picture, where the
 * eye stands at the middle the corners are measured from ({@link #eyeAtTheMiddle}); the eye may be {@link #EYE_SLACK}
 * off it (the view bobs as the player walks).
 *
 * <p>The look is the same as GeckoLib's own drawing, corner for corner (its flat-box normal fix included); only the
 * order of the sums differs, by a rounding. But for a bone at a <b>soft joint</b> of its body plan (2026-12-12): its boxes bend
 * there with the next bone's ({@link SoftMesh}). {@code -Dantcolonies.plainBoxes=true} draws GeckoLib's way, to compare;
 * {@code -Dantcolonies.allFaces=true} keeps the faces turned away.
 */
public final class BoneMesh {
    /** GeckoLib's own drawing in place of the ready-made faces (for comparing pictures and timings). */
    public static final boolean PLAIN = Boolean.getBoolean("antcolonies.plainBoxes");
    /** Every face written whichever way it is turned (for comparing pictures and timings). */
    private static final boolean ALL_FACES = Boolean.getBoolean("antcolonies.allFaces");
    /**
     * Numbers a face: its normal (3), a number of marks (1: which of its box's sizes are 0, {@link #WHOLE},
     * {@link #INWARD}), then four corners of x y z u v.
     */
    public static final int FACE = 24;
    /** Marks of a face: its box is whole and not flat, so the face never shows from behind; its normal points into its box (a mirrored box). */
    public static final int WHOLE = 8, INWARD = 16;
    /**
     * How far the eye may be from the middle the corners are measured from (blocks): a face is left out only when
     * that middle is this far behind it. The view's bob as the player walks moves the eye up to about 0.11.
     */
    static final float EYE_SLACK = 0.15F;
    /** How far inside another box a corner must be to count as buried (model units; a 16th of a block is 1). */
    private static final float INSIDE = 0.001F;
    /**
     * A box thinner than this on some side (model units) is a card: it may be see-through, so it hides no other face and
     * both its sides are drawn. Read by the savanna mod's {@code BoneMeshTexturesTest} too.
     */
    public static final float CARD = 0.25F;
    /**
     * The ready faces of each bone, by the bone itself (two models' bones of one name are equal to GeckoLib). A reload
     * of the models makes new bones, so the old ones are dropped once this many have piled up, or when the body plans were
     * read again (their soft joints may have changed).
     */
    private static final Map<GeoBone, Ready> MESHES = new IdentityHashMap<>();
    private static final int MOST = 4096;
    private static int plansRead;

    /** A bone made ready: its faces, or with a soft joint its slices. */
    private record Ready(float[] firm, @Nullable SoftMesh soft) {
    }

    private BoneMesh() {
    }

    /**
     * Whether the picture being drawn is one where the eye stands at the middle the corners are measured from, so a
     * face turned away from that middle is turned away from the eye: the world's own picture (a view with depth, the
     * world turned round the eye and not shifted). Not a flat picture (an inventory, a shader's shadow map), nor a
     * view some mod has shifted: there every face is written.
     */
    public static boolean eyeAtTheMiddle() {
        if (ALL_FACES) {
            return false;
        }
        Matrix4f view = RenderSystem.getModelViewMatrix();
        return RenderSystem.getProjectionMatrix().m33() == 0.0F
                && Math.abs(view.m30()) < 1.0E-4F && Math.abs(view.m31()) < 1.0E-4F && Math.abs(view.m32()) < 1.0E-4F;
    }

    /**
     * Draws the bone's boxes: what {@code GeoRenderer.renderCubesOfBone} draws for a bone that is not hidden.
     *
     * @param eyeAtTheMiddle {@link #eyeAtTheMiddle}: the faces turned away from the eye are left out
     * @param softJoints     the soft joints of the model the bone is of (asked only as the bone is made ready)
     */
    public static void draw(PoseStack.Pose pose, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
            int colour, boolean eyeAtTheMiddle, Supplier<BodyPlans.Soft> softJoints) {
        Ready ready = MESHES.get(bone);
        if (ready == null || plansRead != BodyPlans.reads()) {
            if (MESHES.size() >= MOST || plansRead != BodyPlans.reads()) {
                MESHES.clear();
                plansRead = BodyPlans.reads();
            }
            SoftMesh soft = SoftMesh.of(bone, softJoints.get());
            ready = new Ready(soft == null ? bake(bone) : null, soft);
            MESHES.put(bone, ready);
        }
        if (ready.soft() != null) {
            ready.soft().draw(pose, buffer, packedLight, packedOverlay, colour, eyeAtTheMiddle);
            return;
        }
        float[] mesh = ready.firm();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        float m00 = m.m00(), m01 = m.m01(), m02 = m.m02(), m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
        float m20 = m.m20(), m21 = m.m21(), m22 = m.m22(), m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
        float n00 = n.m00(), n01 = n.m01(), n02 = n.m02(), n10 = n.m10(), n11 = n.m11(), n12 = n.m12();
        float n20 = n.m20(), n21 = n.m21(), n22 = n.m22();
        for (int i = 0; i < mesh.length; i += FACE) {
            float x = mesh[i], y = mesh[i + 1], z = mesh[i + 2];
            float nx = n00 * x + n10 * y + n20 * z;
            float ny = n01 * x + n11 * y + n21 * z;
            float nz = n02 * x + n12 * y + n22 * z;
            int marks = (int) mesh[i + 3];
            int v = i + 4;
            x = mesh[v];
            y = mesh[v + 1];
            z = mesh[v + 2];
            float px = m00 * x + m10 * y + m20 * z + m30, py = m01 * x + m11 * y + m21 * z + m31, pz = m02 * x + m12 * y + m22 * z + m32;
            if (eyeAtTheMiddle && (marks & WHOLE) != 0) {
                // how far the eye (the middle) is behind the face's plane, times the normal's length
                float behind = nx * px + ny * py + nz * pz;
                if ((marks & INWARD) != 0) {
                    behind = -behind;
                }
                if (behind > 0.0F && behind * behind > EYE_SLACK * EYE_SLACK * (nx * nx + ny * ny + nz * nz)) {
                    continue;
                }
            }
            int flat = marks & 7;
            if (flat != 0) {                    // RenderUtil.fixInvertedFlatCube: a flat box's normals never point away
                if (nx < 0.0F && (flat & 6) != 0) {
                    nx = -nx;
                }
                if (ny < 0.0F && (flat & 5) != 0) {
                    ny = -ny;
                }
                if (nz < 0.0F && (flat & 3) != 0) {
                    nz = -nz;
                }
            }
            buffer.addVertex(px, py, pz, colour, mesh[v + 3], mesh[v + 4], packedOverlay, packedLight, nx, ny, nz);
            for (v += 5; v < i + FACE; v += 5) {
                x = mesh[v];
                y = mesh[v + 1];
                z = mesh[v + 2];
                buffer.addVertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31,
                        m02 * x + m12 * y + m22 * z + m32, colour, mesh[v + 3], mesh[v + 4], packedOverlay, packedLight,
                        nx, ny, nz);
            }
        }
    }

    /** A box of the bone, ready: its own turn as matrices, and its plain bounds before the turn. */
    private record Box(GeoCube cube, Matrix4f turn, Matrix3f normals, Matrix4f back, float[] lo, float[] hi, boolean whole) {
    }

    private static float[] bake(GeoBone bone) {
        List<float[]> faces = faces(bone, List::of);
        float[] mesh = new float[faces.size() * FACE];
        for (int i = 0; i < faces.size(); i++) {
            System.arraycopy(faces.get(i), 0, mesh, i * FACE, FACE);
        }
        return mesh;
    }

    /** The bone's faces that can ever be seen, each {@link #FACE} numbers, in the model's own blocks (for a crowd's own drawing). */
    public static List<float[]> faces(GeoBone bone) {
        return faces(bone, List::of);
    }

    /** The bone's faces, each {@link #FACE} numbers, cut up by {@code cut} and the buried pieces left out. */
    static List<float[]> faces(GeoBone bone, Function<float[], List<float[]>> cut) {
        List<Box> boxes = boxes(bone);
        List<float[]> faces = new ArrayList<>();
        for (Box box : boxes) {
            faces(box, boxes, cut, faces);
        }
        return faces;
    }

    /** One box of a bone whose boxes move against each other ({@link SoftMesh}'s riding ones): the middle of its foot, and all its faces. */
    record Loose(Vector3f root, List<float[]> faces) {
    }

    static List<Loose> looseBoxes(GeoBone bone) {
        List<Loose> out = new ArrayList<>();
        for (Box box : boxes(bone)) {
            List<float[]> faces = new ArrayList<>();
            faces(box, List.of(), List::of, faces);         // (what one box hides now shows when they fan apart)
            out.add(new Loose(box.turn().transformPosition(new Vector3f((box.lo()[0] + box.hi()[0]) / 2.0F, box.lo()[1],
                    (box.lo()[2] + box.hi()[2]) / 2.0F)), faces));
        }
        return out;
    }

    private static List<Box> boxes(GeoBone bone) {
        List<Box> boxes = new ArrayList<>();
        for (GeoCube cube : bone.getCubes()) {
            PoseStack stack = new PoseStack();  // exactly GeoRenderer.renderCube's own steps, on a clean matrix
            RenderUtil.translateToPivotPoint(stack, cube);
            RenderUtil.rotateMatrixAroundCube(stack, cube);
            RenderUtil.translateAwayFromPivotPoint(stack, cube);
            Matrix4f turn = new Matrix4f(stack.last().pose());
            float[] lo = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
            float[] hi = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            boolean whole = cube.quads().length == 6;
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) {
                    whole = false;              // a side missing: the box's inside shows through it
                    continue;
                }
                for (GeoVertex vertex : quad.vertices()) {
                    Vector3f p = vertex.position();
                    lo[0] = Math.min(lo[0], p.x());
                    lo[1] = Math.min(lo[1], p.y());
                    lo[2] = Math.min(lo[2], p.z());
                    hi[0] = Math.max(hi[0], p.x());
                    hi[1] = Math.max(hi[1], p.y());
                    hi[2] = Math.max(hi[2], p.z());
                }
            }
            boxes.add(new Box(cube, turn, new Matrix3f(stack.last().normal()), new Matrix4f(turn).invert(), lo, hi, whole));
        }
        return boxes;
    }

    /** One box's faces cut up, those inside another of {@code boxes} left out. */
    private static void faces(Box box, List<Box> boxes, Function<float[], List<float[]>> cut, List<float[]> faces) {
        Vector3f point = new Vector3f();
        int flat = (box.cube().size().x() == 0.0 ? 1 : 0) | (box.cube().size().y() == 0.0 ? 2 : 0)
                | (box.cube().size().z() == 0.0 ? 4 : 0);
        for (GeoQuad quad : box.cube().quads()) {
            if (quad == null) {
                continue;
            }
            float[] face = new float[FACE];
            Vector3f normal = box.normals().transform(new Vector3f(quad.normal()));
            face[0] = normal.x();
            face[1] = normal.y();
            face[2] = normal.z();
            GeoVertex[] vertices = quad.vertices();
            float midX = 0.0F, midY = 0.0F, midZ = 0.0F;
            for (int v = 0; v < 4; v++) {
                box.turn().transformPosition(vertices[v].position(), point);
                face[4 + v * 5] = point.x();
                face[5 + v * 5] = point.y();
                face[6 + v * 5] = point.z();
                face[7 + v * 5] = vertices[v].texU();
                face[8 + v * 5] = vertices[v].texV();
                midX += point.x() / 4.0F;
                midY += point.y() / 4.0F;
                midZ += point.z() / 4.0F;
            }
            int marks = flat;
            if (flat == 0 && box.whole() && !card(box)) {
                // which way the face really looks: from its box's middle out through its own (a mirrored box's
                // normal is turned round, and stays so for the light)
                box.turn().transformPosition((box.lo()[0] + box.hi()[0]) / 2.0F, (box.lo()[1] + box.hi()[1]) / 2.0F,
                        (box.lo()[2] + box.hi()[2]) / 2.0F, point);
                float out = normal.x() * (midX - point.x()) + normal.y() * (midY - point.y()) + normal.z() * (midZ - point.z());
                if (Math.abs(out) > INSIDE) {
                    marks |= WHOLE | (out < 0.0F ? INWARD : 0);
                }
            }
            face[3] = marks;
            for (float[] piece : cut.apply(face)) {
                if (!buried(piece, box, boxes)) {
                    faces.add(piece);
                }
            }
        }
    }

    /** Whether the box is a card: thinner than {@link #CARD} on some side (flat boxes are cards too). */
    private static boolean card(Box box) {
        var size = box.cube().size();
        return Math.min(Math.abs(size.x()), Math.min(Math.abs(size.y()), Math.abs(size.z()))) < CARD;
    }

    /** Whether all four corners of the face lie inside one other box of the bone. */
    private static boolean buried(float[] face, Box own, List<Box> boxes) {
        Vector3f point = new Vector3f();
        for (Box other : boxes) {
            if (other == own || card(other)) {
                continue;               // a card may be see-through: nothing behind it is hidden
            }
            boolean inside = true;
            for (int v = 0; v < 4 && inside; v++) {
                other.back().transformPosition(face[4 + v * 5], face[5 + v * 5], face[6 + v * 5], point);
                inside = point.x() > other.lo()[0] + INSIDE && point.x() < other.hi()[0] - INSIDE
                        && point.y() > other.lo()[1] + INSIDE && point.y() < other.hi()[1] - INSIDE
                        && point.z() > other.lo()[2] + INSIDE && point.z() < other.hi()[2] - INSIDE;
            }
            if (inside) {
                return true;
            }
        }
        return false;
    }
}
