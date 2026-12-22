package com.antcolonies.client;

import java.util.function.Function;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.entity.body.SnakeRail;

import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Client, the body only: a long model's bones laid on its rail ({@link SnakeRail}, 2026-12-02,
 * {@code docs/plans/python-rail.md}). The rail gives the body's joints in the world, from the nose back; each piece of
 * the model (one bone from one joint to the next) is turned so it lies from its joint to the next, its back up, worked
 * out with GeckoLib's own drawing sums ({@link BoneFrames}) so what is worked out is what is drawn. One bone is the base
 * the others hang from (the python's forebody): it is put on its joint; the bones ahead of it (neck, head) each hang
 * from the one behind and are aimed forward at their joints, the bones behind it each from the one before and aimed
 * back. Every bone is aimed at its own joint in the world, so no error adds up along the body.
 * <p>
 * The clips ride on top: a bone keeps its clip's nod and roll (its turns about its side and its length); its clip's
 * side to side turn is left out behind the base and at the base (the rail lays the wave itself, in the world), and kept
 * ahead of the base by the share the caller gives (a neck held in an S while it warns; none while it crawls). Under a
 * low roof the rail presses the body flatter: each piece is scaled in height.
 * <p>
 * Species-neutral: any model whose body is a row of bones with no turn at rest. One per model; the bones are shared by
 * every animal drawn with the model, so it is called for each animal drawn (also with no weight, to take the pressing
 * off again).
 */
public final class RailedBody {
    private final String[] names;
    private final int base;
    private boolean ready, bad;
    /** Each bone's pivot, and each joint at rest (model blocks): the nose, where each piece meets the next, the tip. */
    private Vector3f[] pivot, joint;

    /**
     * @param fromNose the body's bones from the nose back
     * @param base     which of them the others hang from: those before it each hang from the next, those after each from
     *                 the one before
     */
    public RailedBody(int base, String... fromNose) {
        this.names = fromNose.clone();
        this.base = base;
    }

    /**
     * The body's numbers for its rail, read from the model: its joints along the model and over its belly (model
     * pixels), with the nose's tip and the tail's tip given (the bones do not say where their boxes end).
     *
     * @return null if the model lacks a bone or its bones do not hang as said
     */
    public SnakeRail.Body body(Function<String, GeoBone> bones, double noseZPx, double tipZPx, double tipYPx, double widePx,
            double thickPx, double nosePx) {
        if (!prepare(bones, noseZPx, tipZPx, tipYPx)) {
            return null;
        }
        double[] jz = new double[joint.length], jy = new double[joint.length];
        for (int i = 0; i < joint.length; i++) {
            jz[i] = joint[i].z * 16.0;
            jy[i] = joint[i].y * 16.0;
        }
        return new SnakeRail.Body(jz, jy, widePx, thickPx, nosePx);
    }

    private boolean prepare(Function<String, GeoBone> bones, double noseZPx, double tipZPx, double tipYPx) {
        if (ready || bad) {
            return ready;
        }
        int n = names.length;
        GeoBone[] b = new GeoBone[n];
        for (int i = 0; i < n; i++) {
            b[i] = bones.apply(names[i]);
            if (b[i] == null) {
                bad = true;
                return false;
            }
            BoneSnapshot s = b[i].getInitialSnapshot();
            if (Math.abs(s.getRotX()) + Math.abs(s.getRotY()) + Math.abs(s.getRotZ()) > 1.0E-4f) {
                bad = true;                              // (a body made bent at rest is not laid by this)
                return false;
            }
        }
        for (int i = 0; i < n; i++) {
            if (i < base && b[i].getParent() != b[i + 1] || i > base && b[i].getParent() != b[i - 1]) {
                bad = true;
                return false;
            }
        }
        pivot = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            pivot[i] = BoneFrames.pivot(b[i]);
        }
        joint = new Vector3f[n + 1];
        joint[0] = new Vector3f(pivot[0].x, pivot[0].y, (float) (noseZPx / 16.0));
        for (int i = 1; i <= base; i++) {
            joint[i] = new Vector3f(pivot[i - 1]);       // ahead of the base a bone turns about its rear end
        }
        for (int i = base + 1; i < n; i++) {
            joint[i] = new Vector3f(pivot[i]);           // behind it about its front end
        }
        joint[n] = new Vector3f(pivot[n - 1].x, (float) (tipYPx / 16.0), (float) (tipZPx / 16.0));
        ready = true;
        return true;
    }

    /**
     * Lays the bones on the rail's joints by the weight given.
     *
     * @param frame    from the model to the world for the frame the base bone hangs in, without its clip's own moves
     *                 (the world measured from the same place as the joints)
     * @param joints   the rail's joints from the nose back: x, y, z each, then from {@code 3 * (bones + 1)} how flat each
     *                 is pressed
     * @param weight   0: the clips have the body; 1: the rail has it
     * @param foreSway the share of their clip's side to side turn the bones ahead of the base keep (0 to 1)
     */
    public void pose(Function<String, GeoBone> bones, Matrix4f frame, double[] joints, float weight, float foreSway) {
        if (!ready) {
            return;
        }
        int n = names.length;
        float w = Math.max(0f, Math.min(1f, weight));
        if (w < 1.0E-3f) {
            for (String name : names) {
                scaleY(bones.apply(name), 1f);            // (the bones are shared: another snake's pressing must not stay)
            }
            return;
        }
        Matrix4f inverse = new Matrix4f(frame).invert();
        Vector3f[] j = new Vector3f[n + 1];
        float[] flat = new float[n];
        for (int i = 0; i <= n; i++) {
            j[i] = inverse.transformPosition(new Vector3f((float) joints[3 * i], (float) joints[3 * i + 1], (float) joints[3 * i + 2]));
        }
        for (int i = 0; i < n; i++) {
            flat[i] = (float) Math.max(0.3, Math.min(1.0, (joints[3 * (n + 1) + i] + joints[3 * (n + 1) + i + 1]) / 2.0));
        }
        Vector3f up = inverse.transformDirection(new Vector3f(0, 1, 0)).normalize();

        // the base: its front joint put on the rail's, lying toward its rear joint
        GeoBone bone = bones.apply(names[base]);
        Vector3f p = pivot[base];
        Vector3f lie = new Vector3f(j[base + 1]).sub(j[base]);
        Matrix3f turn = turn(new Vector3f(joint[base + 1]).sub(joint[base]), lie, up);
        if (turn == null) {
            return;
        }
        Vector3f angles = angles(turn);
        Vector3f arm = new Vector3f(joint[base]).sub(p);
        arm.y *= flat[base];
        Vector3f offset = new Vector3f(j[base]).sub(p).sub(turn.transform(arm));
        Vector3f clip = BoneFrames.offset(bone);
        boolean marked = marked(bone);
        bone.setPosX(-(clip.x + w * (offset.x - clip.x)) * 16f);
        bone.setPosY((clip.y + w * (offset.y - clip.y)) * 16f);
        bone.setPosZ((clip.z + w * (offset.z - clip.z)) * 16f);
        bone.setRotX(bone.getRotX() + w * angles.x);
        bone.setRotY(bone.getRotY() * (1f - w) + w * angles.y);
        bone.setRotZ(bone.getRotZ() + w * angles.z);
        bone.setScaleY(1f + w * (flat[base] - 1f));
        unmark(bone, marked);
        Matrix4f atBase = new Matrix4f().translate(offset).translate(p).rotateZ(angles.z).rotateY(angles.y).rotateX(angles.x)
                .scale(1f, flat[base], 1f).translate(-p.x, -p.y, -p.z);

        // ahead of the base, each aimed forward at its front joint; behind it, each aimed back at its rear joint
        Matrix4f m = new Matrix4f(atBase);
        for (int i = base - 1; i >= 0; i--) {
            if (!aim(bones.apply(names[i]), m, i, joint[i], j[i], up, flat[i] / flat[i + 1], w, 1f - w * (1f - foreSway))) {
                return;
            }
        }
        m.set(atBase);
        for (int i = base + 1; i < n; i++) {
            if (!aim(bones.apply(names[i]), m, i, joint[i + 1], j[i + 1], up, flat[i] / flat[i - 1], w, 1f - w)) {
                return;
            }
        }
    }

    /**
     * Turns bone {@code i} about its pivot so the point {@code far} of it (at rest) lies toward {@code target} (in the
     * base's frame), its back up; {@code m}, from the frame it hangs in to the base's frame, is taken on by its own step.
     */
    private boolean aim(GeoBone bone, Matrix4f m, int i, Vector3f far, Vector3f target, Vector3f up, float flat, float w, float keepY) {
        Vector3f p = pivot[i];
        Vector3f offset = BoneFrames.offset(bone);
        Matrix4f back = new Matrix4f(m).invert();
        Vector3f lie = back.transformPosition(new Vector3f(target)).sub(offset).sub(p);
        Matrix3f turn = turn(new Vector3f(far).sub(p), lie, back.transformDirection(new Vector3f(up)).normalize());
        if (turn == null) {
            return false;
        }
        Vector3f angles = angles(turn);
        boolean marked = marked(bone);
        bone.setRotX(bone.getRotX() + w * angles.x);
        bone.setRotY(bone.getRotY() * keepY + w * angles.y);
        bone.setRotZ(bone.getRotZ() + w * angles.z);
        bone.setScaleY(1f + w * (flat - 1f));
        unmark(bone, marked);
        m.translate(offset).translate(p).rotateZ(angles.z).rotateY(angles.y).rotateX(angles.x).scale(1f, flat, 1f).translate(-p.x, -p.y, -p.z);
        return true;
    }

    /**
     * The turn that lays a piece lying along {@code rest} (its back toward the model's up) along {@code lie} with its
     * back as near {@code up} as its lie allows; null for a piece of no length.
     */
    private static Matrix3f turn(Vector3f rest, Vector3f lie, Vector3f up) {
        if (rest.lengthSquared() < 1.0E-12f || lie.lengthSquared() < 1.0E-12f) {
            return null;
        }
        rest.normalize();
        lie.normalize();
        Vector3f restUp = new Vector3f(0, 1, 0).sub(new Vector3f(rest).mul(rest.y));
        Vector3f lieUp = new Vector3f(up).sub(new Vector3f(lie).mul(up.dot(lie)));
        if (restUp.lengthSquared() < 1.0E-6f || lieUp.lengthSquared() < 1.0E-6f) {
            // (straight up or down: no back to keep up; the shortest turn)
            return new Matrix3f().set(new Quaternionf().rotationTo(rest, lie));
        }
        restUp.normalize();
        lieUp.normalize();
        Matrix3f from = new Matrix3f(new Vector3f(restUp).cross(rest), restUp, rest).transpose();
        return new Matrix3f(new Vector3f(lieUp).cross(lie), lieUp, lie).mul(from);
    }

    /** A turn as GeckoLib turns a bone: about Z, then Y, then X (radians; x, y, z in the vector). */
    private static Vector3f angles(Matrix3f turn) {
        return new Matrix4f().set(turn).getEulerAnglesZYX(new Vector3f());
    }

    private static boolean marked(GeoBone bone) {
        return bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
    }

    private static void unmark(GeoBone bone, boolean marked) {
        if (!marked) {
            bone.resetStateChanges();                    // (the bones are shared by every animal drawn: the marks stay as they were)
        }
    }

    private static void scaleY(GeoBone bone, float scale) {
        if (bone == null || bone.getScaleY() == scale) {
            return;
        }
        boolean marked = marked(bone);
        bone.setScaleY(scale);
        unmark(bone, marked);
    }
}
