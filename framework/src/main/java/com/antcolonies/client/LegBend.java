package com.antcolonies.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.mojang.blaze3d.vertex.PoseStack;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Client: one leg of three bones (thigh, shin, foot), bent so that the end of its foot comes to a given place, from the
 * pose a clip has just given it. Worked out from the model's own bones, so any model's leg will do. The thigh turns at
 * the hip and the shin at the knee, the knee staying on the side it was on: two sides of a triangle keep their lengths,
 * so the foot lands exactly where it is asked to (or as near as the leg reaches). The foot bone keeps its own bend.
 *
 * <p>Places are in the model's own frame, in blocks (model pixels over 16; -z is forward, +x its right).
 */
final class LegBend {
    private final GeoBone thigh;
    private final GeoBone shin;
    private final GeoBone foot;
    /** The end of the foot: the middle of its lowest corners at rest, in the foot bone's own frame. */
    private final Vector3f end;
    /** Where the end of the foot is with the model at rest. */
    final Vector3f rest = new Vector3f();
    /** Where the end of the foot is in the clip's pose ({@link #read}). */
    final Vector3f at = new Vector3f();

    // The sums' own numbers, kept between frames (drawing is one thread).
    private final Vector3f hip = new Vector3f();
    private final Vector3f toKnee = new Vector3f();
    private final Vector3f toEnd = new Vector3f();
    private final Quaternionf thighTurn = new Quaternionf();
    private final Quaternionf shinTurn = new Quaternionf();
    private final Matrix4f work = new Matrix4f();
    private final Vector3f shift = new Vector3f();
    private final Vector3f goal = new Vector3f();
    private final Vector3f along = new Vector3f();
    private final Vector3f side = new Vector3f();
    private final Vector3f hinge = new Vector3f();
    private final Vector3f newHinge = new Vector3f();
    private final Vector3f newKnee = new Vector3f();
    private final Vector3f newEnd = new Vector3f();
    private final Matrix3f before = new Matrix3f();
    private final Matrix3f after = new Matrix3f();
    private final Matrix3f turned = new Matrix3f();
    private final Matrix3f whole = new Matrix3f();
    private final Vector3f column = new Vector3f();

    LegBend(GeoBone thigh, GeoBone shin, GeoBone foot) {
        this.thigh = thigh;
        this.shin = shin;
        this.foot = foot;
        end = endOf(foot);
        BoneFrames.chain(foot, true).transformPosition(end, rest);
        at.set(rest);
    }

    /** The bone the leg hangs from. */
    GeoBone body() {
        return thigh.getParent();
    }

    /** The middle of the bone's lowest corners at rest (within a quarter of a model pixel), in the bone's own frame. */
    private static Vector3f endOf(GeoBone foot) {
        Matrix4f rest = BoneFrames.chain(foot, true);
        java.util.List<Vector3f> corners = new java.util.ArrayList<>();
        float lowest = Float.MAX_VALUE;
        for (GeoCube cube : foot.getCubes()) {
            PoseStack stack = new PoseStack();
            RenderUtil.translateToPivotPoint(stack, cube);
            RenderUtil.rotateMatrixAroundCube(stack, cube);
            RenderUtil.translateAwayFromPivotPoint(stack, cube);
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) {
                    continue;
                }
                for (GeoVertex vertex : quad.vertices()) {
                    Vector3f p = stack.last().pose().transformPosition(vertex.position(), new Vector3f());
                    corners.add(p);
                    lowest = Math.min(lowest, rest.transformPosition(p, new Vector3f()).y);
                }
            }
        }
        if (corners.isEmpty()) {
            return BoneFrames.pivot(foot);
        }
        Vector3f sum = new Vector3f();
        int n = 0;
        for (Vector3f p : corners) {
            if (rest.transformPosition(p, new Vector3f()).y < lowest + 0.25F / 16.0F) {
                sum.add(p);
                n++;
            }
        }
        return sum.div(n);
    }

    /** Reads the leg as the clip has it: {@link #at} is the end of its foot. {@code body}: the frame of the bone it hangs from. */
    void read(Matrix4f body) {
        hip.set(-thigh.getPosX() + thigh.getPivotX(), thigh.getPosY() + thigh.getPivotY(), thigh.getPosZ() + thigh.getPivotZ()).div(16.0F);
        thighTurn.rotationZ(thigh.getRotZ()).rotateY(thigh.getRotY()).rotateX(thigh.getRotX());
        shinTurn.rotationZ(shin.getRotZ()).rotateY(shin.getRotY()).rotateX(shin.getRotX());
        toKnee.set(-shin.getPosX() + shin.getPivotX() - thigh.getPivotX(), shin.getPosY() + shin.getPivotY() - thigh.getPivotY(),
                shin.getPosZ() + shin.getPivotZ() - thigh.getPivotZ()).div(16.0F).rotate(thighTurn);
        shift.set(foot.getPivotX(), foot.getPivotY(), foot.getPivotZ()).div(16.0F);
        work.translation(-foot.getPosX() / 16.0F, foot.getPosY() / 16.0F, foot.getPosZ() / 16.0F).translate(shift)
                .rotateZ(foot.getRotZ()).rotateY(foot.getRotY()).rotateX(foot.getRotX()).translate(-shift.x, -shift.y, -shift.z);
        work.transformPosition(end, toEnd);
        shift.set(shin.getPivotX(), shin.getPivotY(), shin.getPivotZ()).div(16.0F);
        toEnd.sub(shift).rotate(shinTurn).rotate(thighTurn);
        at.set(hip).add(toKnee).add(toEnd);
        body.transformPosition(at);
    }

    /**
     * Bends the leg just read so that the end of its foot is at {@code place}. {@code bodyBack}: from the model's frame
     * into the frame of the bone the leg hangs from. Leaves the bones' marks as they were ({@link BoneFrames#setTurn}).
     */
    void bend(Matrix4f bodyBack, Vector3fc place) {
        float a = toKnee.length();
        float b = toEnd.length();
        bodyBack.transformPosition(place, goal).sub(hip);
        float d = goal.length();
        hinge.set(toKnee).cross(toEnd);
        if (a < 1.0E-5F || b < 1.0E-5F || d < 1.0E-5F || hinge.length() < 1.0E-3F * a * b) {
            return;                                     // a leg stretched out straight has no knee to bend
        }
        hinge.normalize();
        along.set(goal).div(d);
        d = Math.clamp(d, Math.abs(a - b) * 1.001F, (a + b) * 0.999F);
        // The knee keeps to the side of the line from the hip to the foot that it is on.
        side.set(along).mul(-toKnee.dot(along)).add(toKnee);
        if (side.length() < 1.0E-3F * a) {
            return;
        }
        side.normalize();
        float cos = Math.clamp((a * a + d * d - b * b) / (2.0F * a * d), -1.0F, 1.0F);
        float sin = (float) Math.sqrt(1.0F - cos * cos);
        newKnee.set(along).mul(a * cos).add(side.x * a * sin, side.y * a * sin, side.z * a * sin);
        newEnd.set(along).mul(d).sub(newKnee);
        newHinge.set(newKnee).cross(newEnd).normalize();

        // The thigh: from its old line and hinge to the new ones.
        frame(toKnee, hinge, before);
        frame(newKnee, newHinge, after);
        after.mul(before.transpose(), turned);          // the turn itself (the inverse of a turn is its transpose)
        whole.rotation(thighTurn);
        turned.mul(whole);
        frame(toEnd, hinge, before);
        frame(newEnd, newHinge, after);
        after.mul(before.transpose());                  // the shin's turn, about the same hinge
        whole.rotate(shinTurn);                         // the shin as it lay (thigh and shin)
        after.mul(whole);                               // the shin as it is to lie
        setTurn(thigh, turned);
        turned.transpose().mul(after);                  // what the thigh's turn leaves for the knee
        setTurn(shin, turned);
    }

    private void frame(Vector3f line, Vector3f hinge, Matrix3f out) {
        column.set(line).normalize();
        out.setColumn(0, column);
        out.setColumn(1, hinge);
        column.cross(hinge);
        out.setColumn(2, column);
    }

    /** The bone's three turns (Z, then Y, then X, as GeckoLib draws them) that make this one. */
    private static void setTurn(GeoBone bone, Matrix3f m) {
        BoneFrames.setTurn(bone, (float) Math.atan2(m.m12, m.m22), (float) Math.asin(Math.clamp(-m.m02, -1.0F, 1.0F)),
                (float) Math.atan2(m.m01, m.m00));
    }
}
