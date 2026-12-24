package com.antcolonies.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.antcolonies.entity.body.BodyPlans;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/**
 * A bone's boxes where it meets another at a <b>soft joint</b> (2026-12-12, {@code docs/plans/soft-spine.md}, step 5): the
 * two bones' boxes bend there like a hose where they would hinge apart and leave a notch (the honey badger's back, from about 10
 * degrees on). Which joints are soft is the body plan's word ({@code "soft": {child bone: blend length in model pixels}},
 * {@link com.antcolonies.entity.body.BodyPlans.Plan#soft}); the model's own file is not touched, and at rest nothing moves.
 *
 * <p><b>The rule</b> is the offline one ({@code tools/soft_joints.py}, drawn by every viewer page): change it there first, then
 * copy it here; {@code SoftMeshTest} checks every corner drawn here against places that tool worked out. A corner lies
 * {@code d} from the joint along the body into the child bone; the child's share of it is smoothstep(-length, length, d). It is
 * placed on the parent bone and turned about the joint's pivot by that share of the joint's own turn (and moved by that share of
 * its shift), so corners at one rest place land on one place whichever bone's box they belong to.
 *
 * <p>The faces are cut once, when the bone is made ready ({@link BoneMesh}), at the same {@link #SLICES} + 1 planes across the body
 * for every box, so neighbouring slices share their corners and only a few shares have to be worked out a frame: one matrix a
 * share, then each corner by its share's matrix. Faces buried in the bone's other boxes are left out slice by slice, and slices
 * turned away from the eye too, judged by where their bent corners really lie.
 *
 * <p><b>What rides on the back</b> (2026-12-24, {@link BodyPlans.Soft#rides}): a bone that hangs on one of the back's bones and
 * whose boxes stand along it over a joint (a mane's tufts, a crest) would tear off the bent back, all of them being stiff on one
 * bone. Each of its boxes keeps its shape and is carried whole by the share of the spot it is rooted in (the middle of its foot, the
 * offline {@code SoftBody.riding}); all its faces are kept, as the boxes move against each other.
 */
final class SoftMesh {
    /** How many slices a joint's blend is cut into: 0.4 model pixels each for the badger's 1.2 either side (the offline tool's). */
    private static final int SLICES = 6;
    /** Corners closer to a cutting plane than this lie on it (model pixels). */
    private static final float ON = 1.0E-3F;
    /** Whole numbers a face: its marks and its four corners (indices into {@link #corners}). */
    private static final int FACE = 5;
    /** Numbers a face: its normal (3), then u v of each of its corners. */
    private static final int PAINT = 11;

    /** A soft joint as one of its two bones sees it: {@code mine}, this bone is the child; {@code at} the pivot's and {@code way} the child's side along the body. */
    private record Joint(GeoBone child, boolean mine, float at, float way, float length) {
        float into(float z) {
            return (z * 16.0F - at) * way;
        }
    }

    /** The bone itself when it only rides on the back ({@link BodyPlans.Soft#rides}), else null. */
    @Nullable
    private final GeoBone rider;
    private final List<Joint> joints;
    /** Each share's joint (an index into {@link #joints}) and how much of the child's turn it takes; share 0 is the bone's own place. */
    private final int[] joint;
    private final float[] part;
    /** The corners, each once (neighbouring slices share theirs): x y z. */
    private final float[] corners;
    /** Which share each corner moves by. */
    private final int[] shares;
    private final int[] faces;
    private final float[] paint;

    private SoftMesh(@Nullable GeoBone rider, List<Joint> joints, int[] joint, float[] part, float[] corners, int[] shares, int[] faces, float[] paint) {
        this.rider = rider;
        this.joints = joints;
        this.joint = joint;
        this.part = part;
        this.corners = corners;
        this.shares = shares;
        this.faces = faces;
        this.paint = paint;
    }

    /** The soft joints this bone has a side of (its own to its parent, and those of the bones that hang from it). */
    private static List<Joint> jointsOf(GeoBone bone, Map<String, Float> soft) {
        List<Joint> out = new ArrayList<>();
        Float own = soft.get(bone.getName());
        if (own != null && bone.getParent() != null) {
            out.add(new Joint(bone, true, bone.getPivotZ(), way(bone), own));
        }
        for (GeoBone child : bone.getChildBones()) {
            Float length = soft.get(child.getName());
            if (length != null) {
                out.add(new Joint(child, false, child.getPivotZ(), way(child), length));
            }
        }
        return out;
    }

    /** Which way along the body the bone's boxes lie from its pivot (1 toward the tail, -1 toward the head). */
    private static float way(GeoBone bone) {
        double mid = 0.0;
        for (GeoCube cube : bone.getCubes()) {
            float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
            for (GeoQuad quad : cube.quads()) {
                if (quad != null) {
                    for (GeoVertex vertex : quad.vertices()) {
                        lo = Math.min(lo, vertex.position().z());
                        hi = Math.max(hi, vertex.position().z());
                    }
                }
            }
            mid += (lo + hi) * 8.0 / Math.max(1, bone.getCubes().size());
        }
        return mid < bone.getPivotZ() ? -1.0F : 1.0F;
    }

    /** The bone made ready with its soft joints, or null when it has none ({@link BoneMesh} then draws it firm). */
    @Nullable
    static SoftMesh of(GeoBone bone, BodyPlans.Soft soft) {
        boolean rides = bone.getParent() != null && bone.getParent().getName().equals(soft.rides().get(bone.getName()));
        List<Joint> joints = soft.isEmpty() ? List.of() : jointsOf(rides ? bone.getParent() : bone, soft.joints());
        if (joints.isEmpty()) {
            return null;
        }
        List<float[]> cut = new ArrayList<>();
        List<Float> roots = new ArrayList<>();              // (riding: where along the body each face's box is rooted)
        if (rides) {
            for (BoneMesh.Loose box : BoneMesh.looseBoxes(bone)) {
                box.faces().forEach(f -> roots.add(box.root().z()));
                cut.addAll(box.faces());
            }
        } else {
            cut = BoneMesh.faces(bone, face -> slices(face, joints));
        }
        List<Integer> joint = new ArrayList<>(List.of(0));
        List<Float> part = new ArrayList<>(List.of(1.0F));
        int[] faces = new int[cut.size() * FACE];
        float[] paint = new float[cut.size() * PAINT];
        Map<List<Float>, Integer> known = new LinkedHashMap<>();
        for (int i = 0; i < cut.size(); i++) {
            float[] face = cut.get(i);
            faces[i * FACE] = (int) face[3];
            System.arraycopy(face, 0, paint, i * PAINT, 3);
            for (int c = 0; c < 4; c++) {
                int from = 4 + c * 5;
                float share = share(rides ? roots.get(i) : face[from + 2], joints, joint, part);
                faces[i * FACE + 1 + c] = known.computeIfAbsent(List.of(face[from], face[from + 1], face[from + 2], share), k -> known.size());
                System.arraycopy(face, from + 3, paint, i * PAINT + 3 + c * 2, 2);
            }
        }
        float[] corners = new float[known.size() * 3];
        int[] shares = new int[known.size()];
        int at = 0;
        for (List<Float> corner : known.keySet()) {
            for (int k = 0; k < 3; k++) {
                corners[at * 3 + k] = corner.get(k);
            }
            shares[at++] = (int) (float) corner.get(3);
        }
        int[] js = new int[joint.size()];
        float[] ps = new float[js.length];
        for (int i = 0; i < js.length; i++) {
            js[i] = joint.get(i);
            ps[i] = part.get(i);
        }
        return new SoftMesh(rides ? bone : null, joints, js, ps, corners, shares, faces, paint);
    }

    /** The share a corner this far along the body moves by (made if it is a new one). */
    private static int share(float z, List<Joint> joints, List<Integer> joint, List<Float> part) {
        for (int j = 0; j < joints.size(); j++) {
            Joint jt = joints.get(j);
            float d = jt.into(z), reach = jt.length() - ON;
            if (jt.mine() ? d >= reach : d <= -reach) {
                continue;                               // past the blend on this bone's own side: its own place
            }
            float t = Math.max(0.0F, Math.min(1.0F, (d + jt.length()) / (2.0F * jt.length())));
            float w = t * t * (3.0F - 2.0F * t);
            for (int s = 1; s < part.size(); s++) {
                if (joint.get(s) == j && Math.abs(part.get(s) - w) < 1.0E-4F) {
                    return s;
                }
            }
            joint.add(j);
            part.add(w);
            return part.size() - 1;
        }
        return 0;
    }

    /** A face ({@link BoneMesh}'s numbers) cut at every soft joint's planes across the body. */
    private static List<float[]> slices(float[] face, List<Joint> joints) {
        List<List<float[]>> pieces = new ArrayList<>();
        List<float[]> whole = new ArrayList<>();
        for (int c = 0; c < 4; c++) {
            whole.add(java.util.Arrays.copyOfRange(face, 4 + c * 5, 9 + c * 5));
        }
        pieces.add(whole);
        for (Joint jt : joints) {
            for (int i = 0; i <= SLICES; i++) {
                float at = -jt.length() + 2.0F * jt.length() * i / SLICES;
                List<List<float[]>> next = new ArrayList<>();
                for (List<float[]> piece : pieces) {
                    split(piece, jt, at, next);
                }
                pieces = next;
            }
        }
        if (pieces.size() == 1) {
            return List.of(face);
        }
        List<float[]> out = new ArrayList<>();
        for (List<float[]> p : pieces) {
            for (int c = 1; c + 1 < p.size(); c += 2) {     // a piece of 3 to 8 corners as four-cornered ones (the last may repeat a corner)
                float[] quad = new float[face.length];
                System.arraycopy(face, 0, quad, 0, 4);
                int k = 4;
                for (float[] corner : List.of(p.get(0), p.get(c), p.get(c + 1), p.get(Math.min(c + 2, p.size() - 1)))) {
                    System.arraycopy(corner, 0, quad, k, 5);
                    k += 5;
                }
                out.add(quad);
            }
        }
        return out;
    }

    /** A flat piece cut in two by the plane {@code at} along a joint, its corners kept in their order. */
    private static void split(List<float[]> piece, Joint jt, float at, List<List<float[]>> out) {
        List<float[]> low = new ArrayList<>(), high = new ArrayList<>();
        boolean below = false, above = false;
        for (int c = 0; c < piece.size(); c++) {
            float[] a = piece.get(c), b = piece.get((c + 1) % piece.size());
            float da = jt.into(a[2]) - at, db = jt.into(b[2]) - at;
            below |= da < -ON;
            above |= da > ON;
            if (da <= ON) {
                low.add(a);
            }
            if (da >= -ON) {
                high.add(a);
            }
            if (da < -ON && db > ON || da > ON && db < -ON) {
                float t = da / (da - db);
                float[] m = new float[5];
                for (int k = 0; k < 5; k++) {
                    m[k] = a[k] + (b[k] - a[k]) * t;
                }
                low.add(m);
                high.add(m);
            }
        }
        if (below && above) {
            out.add(low);
            out.add(high);
        } else {
            out.add(piece);
        }
    }

    // --- drawing (the game's one drawing thread, so its scratch numbers are shared) ------------------------------------
    private static final Matrix4f BASE = new Matrix4f();
    private static final Matrix3f TURN_BASE = new Matrix3f();
    private static final Quaternionf OWN = new Quaternionf(), BACK = new Quaternionf();
    /** A matrix a share: 12 numbers for a corner's place, 9 for its normal. */
    private static final int SHARE = 21;
    private static float[] places = new float[64 * SHARE];
    /** Where each corner lies now: x y z. */
    private static float[] now = new float[1024];

    /** Every share's matrices for the bones' turns now. */
    private void pose(PoseStack.Pose pose) {
        if (places.length < part.length * SHARE) {
            places = new float[part.length * SHARE];
        }
        keep(0, pose.pose(), pose.normal());
        if (rider != null) {
            ride(pose);
            return;
        }
        for (int j = 0; j < joints.size(); j++) {
            Joint jt = joints.get(j);
            GeoBone c = jt.child();
            float px = c.getPivotX() / 16.0F, py = c.getPivotY() / 16.0F, pz = c.getPivotZ() / 16.0F;
            float mx = -c.getPosX() / 16.0F, my = c.getPosY() / 16.0F, mz = c.getPosZ() / 16.0F;
            float sx = c.getScaleX(), sy = c.getScaleY(), sz = c.getScaleZ();
            OWN.rotationZYX(c.getRotZ(), c.getRotY(), c.getRotX());
            BASE.set(pose.pose()).translate(px, py, pz);
            TURN_BASE.set(pose.normal());
            if (jt.mine()) {                            // the pose is the child's own: back to its parent's
                OWN.conjugate(BACK);
                BASE.scale(1.0F / sx, 1.0F / sy, 1.0F / sz).rotate(BACK).translate(-mx, -my, -mz);
                TURN_BASE.rotate(BACK);
            }
            // the joint's own turn as one angle about one axis: a share of it is that share of the angle
            float sin = (float) Math.sqrt(OWN.x * OWN.x + OWN.y * OWN.y + OWN.z * OWN.z);
            float angle = 2.0F * (float) Math.atan2(OWN.w < 0.0F ? -sin : sin, Math.abs(OWN.w));
            float ax = sin > 1.0E-6F ? OWN.x / sin : 1.0F, ay = sin > 1.0E-6F ? OWN.y / sin : 0.0F, az = sin > 1.0E-6F ? OWN.z / sin : 0.0F;
            for (int s = 1; s < part.length; s++) {
                if (joint[s] == j) {
                    float w = part[s];
                    place(s, angle * w, ax, ay, az, mx * w, my * w, mz * w, 1.0F + (sx - 1.0F) * w, 1.0F + (sy - 1.0F) * w,
                            1.0F + (sz - 1.0F) * w, px, py, pz);
                }
            }
        }
    }

    private static final Matrix4f OF_RIDER = new Matrix4f(), OF_JOINT = new Matrix4f(), PLACE = new Matrix4f();
    private static final Matrix3f TURN = new Matrix3f();
    private static final Quaternionf RIDER_TURN = new Quaternionf(), RIDER_BACK = new Quaternionf(), PART = new Quaternionf();

    /**
     * Every share's matrices for a bone that rides on its parent, the host: its boxes are where it puts them on the host, and that is
     * carried by the share of the joint's own turn ({@code pose} is the rider's: back to the host's, and past a joint that is the
     * host's own back to the bone the host hangs from).
     */
    private void ride(PoseStack.Pose pose) {
        RIDER_TURN.rotationZYX(rider.getRotZ(), rider.getRotY(), rider.getRotX()).conjugate(RIDER_BACK);
        local(rider, 1.0F, RIDER_TURN, OF_RIDER);
        for (int j = 0; j < joints.size(); j++) {
            GeoBone c = joints.get(j).child();
            boolean mine = joints.get(j).mine();
            OWN.rotationZYX(c.getRotZ(), c.getRotY(), c.getRotX()).conjugate(BACK);
            BASE.set(pose.pose()).mul(OF_RIDER.invert(PLACE));
            TURN_BASE.set(pose.normal()).rotate(RIDER_BACK);
            if (mine) {
                BASE.mul(local(c, 1.0F, OWN, OF_JOINT).invert());
                TURN_BASE.rotate(BACK);
            }
            for (int s = 1; s < part.length; s++) {
                if (joint[s] == j) {
                    PART.identity().slerp(OWN, part[s]);
                    PLACE.set(BASE).mul(local(c, part[s], PART, OF_JOINT)).mul(OF_RIDER);
                    keep(s, PLACE, TURN.set(TURN_BASE).rotate(PART).rotate(RIDER_TURN));
                }
            }
        }
    }

    /** A bone's own move, turn (given) and scale about its pivot, this share of the move and the scale: GeckoLib's own steps for a bone. */
    private static Matrix4f local(GeoBone b, float w, Quaternionf turn, Matrix4f to) {
        float px = b.getPivotX() / 16.0F, py = b.getPivotY() / 16.0F, pz = b.getPivotZ() / 16.0F;
        return to.translation(px - b.getPosX() / 16.0F * w, py + b.getPosY() / 16.0F * w, pz + b.getPosZ() / 16.0F * w).rotate(turn)
                .scale(1.0F + (b.getScaleX() - 1.0F) * w, 1.0F + (b.getScaleY() - 1.0F) * w, 1.0F + (b.getScaleZ() - 1.0F) * w)
                .translate(-px, -py, -pz);
    }

    /** A share's matrices: {@link #BASE}, moved by m, turned by the angle about the axis, scaled, and back from the pivot p. */
    private static void place(int share, float angle, float ax, float ay, float az, float mx, float my, float mz, float sx, float sy, float sz,
            float px, float py, float pz) {
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle), t = 1.0F - c;
        float r00 = c + ax * ax * t, r01 = ay * ax * t + az * s, r02 = az * ax * t - ay * s;     // (the turn's columns)
        float r10 = ax * ay * t - az * s, r11 = c + ay * ay * t, r12 = az * ay * t + ax * s;
        float r20 = ax * az * t + ay * s, r21 = ay * az * t - ax * s, r22 = c + az * az * t;
        Matrix3f n = TURN_BASE;
        float[] to = places;
        int i = share * SHARE;
        to[i + 12] = n.m00 * r00 + n.m10 * r01 + n.m20 * r02;
        to[i + 13] = n.m01 * r00 + n.m11 * r01 + n.m21 * r02;
        to[i + 14] = n.m02 * r00 + n.m12 * r01 + n.m22 * r02;
        to[i + 15] = n.m00 * r10 + n.m10 * r11 + n.m20 * r12;
        to[i + 16] = n.m01 * r10 + n.m11 * r11 + n.m21 * r12;
        to[i + 17] = n.m02 * r10 + n.m12 * r11 + n.m22 * r12;
        to[i + 18] = n.m00 * r20 + n.m10 * r21 + n.m20 * r22;
        to[i + 19] = n.m01 * r20 + n.m11 * r21 + n.m21 * r22;
        to[i + 20] = n.m02 * r20 + n.m12 * r21 + n.m22 * r22;
        r00 *= sx;
        r01 *= sx;
        r02 *= sx;
        r10 *= sy;
        r11 *= sy;
        r12 *= sy;
        r20 *= sz;
        r21 *= sz;
        r22 *= sz;
        float x = mx - r00 * px - r10 * py - r20 * pz, y = my - r01 * px - r11 * py - r21 * pz, z = mz - r02 * px - r12 * py - r22 * pz;
        Matrix4f m = BASE;
        float m00 = m.m00(), m01 = m.m01(), m02 = m.m02(), m10 = m.m10(), m11 = m.m11(), m12 = m.m12(), m20 = m.m20(), m21 = m.m21(), m22 = m.m22();
        to[i] = m00 * r00 + m10 * r01 + m20 * r02;
        to[i + 1] = m01 * r00 + m11 * r01 + m21 * r02;
        to[i + 2] = m02 * r00 + m12 * r01 + m22 * r02;
        to[i + 3] = m00 * r10 + m10 * r11 + m20 * r12;
        to[i + 4] = m01 * r10 + m11 * r11 + m21 * r12;
        to[i + 5] = m02 * r10 + m12 * r11 + m22 * r12;
        to[i + 6] = m00 * r20 + m10 * r21 + m20 * r22;
        to[i + 7] = m01 * r20 + m11 * r21 + m21 * r22;
        to[i + 8] = m02 * r20 + m12 * r21 + m22 * r22;
        to[i + 9] = m00 * x + m10 * y + m20 * z + m.m30();
        to[i + 10] = m01 * x + m11 * y + m21 * z + m.m31();
        to[i + 11] = m02 * x + m12 * y + m22 * z + m.m32();
    }

    /** A share that is a whole bone's place as it is. */
    private static void keep(int share, Matrix4f m, Matrix3f n) {
        float[] to = places;
        int i = share * SHARE;
        to[i] = m.m00();
        to[i + 1] = m.m01();
        to[i + 2] = m.m02();
        to[i + 3] = m.m10();
        to[i + 4] = m.m11();
        to[i + 5] = m.m12();
        to[i + 6] = m.m20();
        to[i + 7] = m.m21();
        to[i + 8] = m.m22();
        to[i + 9] = m.m30();
        to[i + 10] = m.m31();
        to[i + 11] = m.m32();
        to[i + 12] = n.m00();
        to[i + 13] = n.m01();
        to[i + 14] = n.m02();
        to[i + 15] = n.m10();
        to[i + 16] = n.m11();
        to[i + 17] = n.m12();
        to[i + 18] = n.m20();
        to[i + 19] = n.m21();
        to[i + 20] = n.m22();
    }

    /** {@link BoneMesh#draw} for a bone with soft joints (the same light, marks and left-out faces). */
    void draw(PoseStack.Pose pose, VertexConsumer buffer, int packedLight, int packedOverlay, int colour, boolean eyeAtTheMiddle) {
        pose(pose);
        if (now.length < corners.length) {
            now = new float[corners.length];
        }
        float[] by = places, p = now;
        for (int i = 0, c = 0; c < shares.length; c++, i += 3) {
            int m = shares[c] * SHARE;
            float x = corners[i], y = corners[i + 1], z = corners[i + 2];
            p[i] = by[m] * x + by[m + 3] * y + by[m + 6] * z + by[m + 9];
            p[i + 1] = by[m + 1] * x + by[m + 4] * y + by[m + 7] * z + by[m + 10];
            p[i + 2] = by[m + 2] * x + by[m + 5] * y + by[m + 8] * z + by[m + 11];
        }
        for (int f = 0, t = 0; f < faces.length; f += FACE, t += PAINT) {
            int marks = faces[f], flat = marks & 7;
            float fx = paint[t], fy = paint[t + 1], fz = paint[t + 2], nx = 0.0F, ny = 0.0F, nz = 0.0F;
            int last = -1;
            for (int c = 0; c < 4; c++) {
                int corner = faces[f + 1 + c], share = shares[corner], i = corner * 3;
                if (share != last) {
                    last = share;
                    int m = share * SHARE + 12;
                    nx = by[m] * fx + by[m + 3] * fy + by[m + 6] * fz;
                    ny = by[m + 1] * fx + by[m + 4] * fy + by[m + 7] * fz;
                    nz = by[m + 2] * fx + by[m + 5] * fy + by[m + 8] * fz;
                    if (c == 0 && eyeAtTheMiddle && (marks & BoneMesh.WHOLE) != 0
                            && away(p, i, faces[f + 2] * 3, faces[f + 3] * 3, faces[f + 4] * 3, nx, ny, nz, (marks & BoneMesh.INWARD) != 0)) {
                        break;
                    }
                    if (flat != 0) {            // RenderUtil.fixInvertedFlatCube, as BoneMesh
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
                }
                buffer.addVertex(p[i], p[i + 1], p[i + 2], colour, paint[t + 3 + c * 2], paint[t + 4 + c * 2], packedOverlay, packedLight, nx, ny, nz);
            }
        }
    }

    /**
     * Whether the slice of corners a b c d shows the eye (the middle) its back: by the way its bent corners really lie, not by its
     * normal at rest (a slice on the outline leans up to 8 degrees off it), and only when all four say so clearly
     * ({@link BoneMesh#EYE_SLACK}).
     */
    private static boolean away(float[] p, int a, int b, int c, int d, float nx, float ny, float nz, boolean inward) {
        float ax = p[c] - p[a], ay = p[c + 1] - p[a + 1], az = p[c + 2] - p[a + 2];
        float bx = p[d] - p[b], by = p[d + 1] - p[b + 1], bz = p[d + 2] - p[b + 2];
        float x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx;
        if (x * nx + y * ny + z * nz < 0.0F != inward) {
            x = -x;
            y = -y;
            z = -z;
        }
        float behind = Math.min(Math.min(x * p[a] + y * p[a + 1] + z * p[a + 2], x * p[b] + y * p[b + 1] + z * p[b + 2]),
                Math.min(x * p[c] + y * p[c + 1] + z * p[c + 2], x * p[d] + y * p[d + 1] + z * p[d + 2]));
        return behind > 0.0F && behind * behind > BoneMesh.EYE_SLACK * BoneMesh.EYE_SLACK * (x * x + y * y + z * z);
    }
}
