package com.antcolonies.savanna.client.driver;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * A stand-in driver ant as ready-made faces (step 1 of {@code docs/plans/driver-ants.md}, a throwaway test; its real
 * look is step 2): a worker and a big-headed soldier, each in {@link #POSES} poses of one walk, shared by every ant
 * drawn. One body length is 1; the ant stands at 0 0 0, its head towards +z, its back towards +y.
 *
 * <p>Each face is {@link #FACE} numbers: its normal (3), its colour (an int's bits), four corners of x y z. The boxes
 * come thickest first, so an ant far off is drawn only up to the first box too thin to see ({@link #shown}).
 */
final class DriverAntFaces {
    static final int FACE = 16, POSES = 16;
    /** Body lengths an ant walks in one round of its legs: the standing feet then stay where they are. */
    static final float STRIDE = 0.48F;
    private static final float SWING = STRIDE / 4.0F;

    static final DriverAntFaces[] WORKER = poses(false), SOLDIER = poses(true);

    final float[] mesh;
    /** Of each box: where its faces end in {@link #mesh}, and its width on the screen (body lengths). */
    private final int[] ends;
    private final float[] widths;

    private record Box(Vector3f middle, Matrix3f turn, float hx, float hy, float hz, int colour, boolean ends) {
        float width() {
            return 2.0F * Math.min(hx, hy);
        }
    }

    private DriverAntFaces(List<Box> boxes) {
        boxes.sort(Comparator.comparingDouble(Box::width).reversed());
        ends = new int[boxes.size()];
        widths = new float[boxes.size()];
        float[] all = new float[boxes.size() * 6 * FACE];
        int at = 0;
        for (int b = 0; b < boxes.size(); b++) {
            Box box = boxes.get(b);
            for (int axis = 0; axis < (box.ends ? 3 : 2); axis++) {
                for (int sign = -1; sign <= 1; sign += 2) {
                    Vector3f normal = box.turn.transform(axis(axis, sign));
                    all[at] = normal.x;
                    all[at + 1] = normal.y;
                    all[at + 2] = normal.z;
                    all[at + 3] = Float.intBitsToFloat(box.colour);
                    for (int c = 0; c < 4; c++) {
                        int s = c == 0 || c == 3 ? -1 : 1, t = c < 2 ? -1 : 1;
                        Vector3f p = axis(axis, sign).add(axis((axis + 1) % 3, s)).add(axis((axis + 2) % 3, t));
                        box.turn.transform(p.mul(box.hx, box.hy, box.hz)).add(box.middle);
                        all[at + 4 + c * 3] = p.x;
                        all[at + 5 + c * 3] = p.y;
                        all[at + 6 + c * 3] = p.z;
                    }
                    at += FACE;
                }
            }
            ends[b] = at;
            widths[b] = box.width();
        }
        mesh = java.util.Arrays.copyOf(all, at);
    }

    private static Vector3f axis(int axis, float sign) {
        return new Vector3f(axis == 0 ? sign : 0, axis == 1 ? sign : 0, axis == 2 ? sign : 0);
    }

    /** How much of {@link #mesh} to draw when a box {@code least} body lengths wide is one pixel; three boxes always. */
    int shown(float least) {
        int b = 3;
        while (b < ends.length && widths[b] >= least) {
            b++;
        }
        return ends[b - 1];
    }

    private static DriverAntFaces[] poses(boolean soldier) {
        DriverAntFaces[] poses = new DriverAntFaces[POSES];
        for (int i = 0; i < POSES; i++) {
            poses[i] = new DriverAntFaces(ant(soldier, (float) i / POSES));
        }
        return poses;
    }

    private static List<Box> ant(boolean soldier, float phase) {
        int dark = soldier ? 0xFF4A1C10 : 0xFF36140C, body = soldier ? 0xFF6A2A16 : 0xFF4E1E12, limb = soldier ? 0xFF7A3A20 : 0xFF63301C;
        List<Box> boxes = new ArrayList<>();
        Matrix3f flat = new Matrix3f();
        boxes.add(new Box(new Vector3f(0, 0.19F, -0.32F), flat, 0.105F, 0.09F, 0.17F, dark, true));                 // gaster
        boxes.add(new Box(new Vector3f(0, 0.19F, -0.11F), flat, 0.035F, 0.05F, 0.04F, body, true));                 // waist
        boxes.add(new Box(new Vector3f(0, 0.19F, 0.07F), flat, 0.065F, 0.065F, 0.15F, body, true));                 // thorax
        float head = soldier ? 0.15F : 0.09F, front = soldier ? 0.5F : 0.42F;
        boxes.add(new Box(new Vector3f(0, 0.2F, front - head), flat, head, head * 0.75F, head, dark, true));
        for (int side = -1; side <= 1; side += 2) {
            float jaw = soldier ? 0.17F : 0.07F;
            limb(boxes, new Vector3f(side * head * 0.8F, 0.17F, front - 0.02F), new Vector3f(side * head * 0.15F, 0.16F, front + jaw),
                    soldier ? 0.018F : 0.012F, dark);
            limb(boxes, new Vector3f(side * head * 0.5F, 0.25F, front - 0.03F),
                    new Vector3f(side * (head + 0.14F), 0.2F + 0.03F * (float) Math.sin(phase * 2 * Math.PI + side), front + 0.17F), 0.009F, limb);
            for (int leg = 0; leg < 3; leg++) {
                // two tripods, half a round apart; a foot stands for half the round and swings forward for the other
                float own = (phase + ((leg + (side + 1) / 2) % 2) * 0.5F) % 1.0F;
                float reach = own < 0.5F ? SWING - own * 4 * SWING : -SWING + (own - 0.5F) * 4 * SWING;
                float lift = own < 0.5F ? 0.0F : 0.07F * (float) Math.sin((own - 0.5F) * 2 * Math.PI);
                Vector3f hip = new Vector3f(side * 0.05F, 0.16F, 0.16F - leg * 0.09F);
                Vector3f foot = new Vector3f(side * (leg == 1 ? 0.38F : 0.31F), lift, (leg == 0 ? 0.36F : leg == 1 ? 0.05F : -0.3F) + reach);
                Vector3f knee = new Vector3f(hip).lerp(foot, 0.5F);
                knee.y = 0.27F + lift * 0.5F;
                limb(boxes, hip, knee, 0.014F, limb);
                limb(boxes, knee, foot, 0.010F, limb);
            }
        }
        return boxes;
    }

    /** A thin box from {@code from} to {@code to}, without its two ends. */
    private static void limb(List<Box> boxes, Vector3f from, Vector3f to, float half, int colour) {
        Vector3f z = new Vector3f(to).sub(from);
        float length = z.length();
        z.normalize();
        Vector3f x = new Vector3f(0, 1, 0).cross(z).normalize();
        Vector3f y = new Vector3f(z).cross(x);
        boxes.add(new Box(new Vector3f(from).lerp(to, 0.5F), new Matrix3f(x, y, z), half, half, length / 2, colour, false));
    }
}
