package com.antcolonies.savanna.client;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.body.AntAnimationController;
import com.antcolonies.savanna.animal.FieldCricketEntity;
import com.antcolonies.savanna.animal.PulledLegs;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.util.Mth;
import org.joml.Matrix3d;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.GeoBone;

import javax.annotation.Nullable;
import java.util.function.Function;

/**
 * A cricket's legs in driver ants' jaws (docs/plans/driver-ants-behaviour.md, step 2): whatever its clip does, a held foot stays in
 * the jaws of the ant who has it, so the leg goes straight as she backs off and gives as the cricket heaves. When she lets go, or it
 * tears loose, the leg goes back to its clip. A leg too short to reach points at the jaws, straight.
 */
public final class HeldLegs {
    /** From its clip to the jaws, and back (ticks). My picks. */
    private static final double TAKEN = 3.0, FREED = 7.0;
    private static final String[] LEGS = {"leg_l1", "leg_r1", "leg_l2", "leg_r2", "leg_l3", "leg_r3"};
    /** From the last joint to the tip of the foot: front, middle, hind (model px, tools/field_cricket_models.py). */
    private static final double[] FEET = {1.874, 1.752, 2.766};

    /**
     * Where the jaws' tips are in her clips {@code bite}, {@code clamp_hold} and {@code let_go}, every 2 ticks: ahead of her middle, and
     * up (thousandths of her length). Made by {@code python tools/driver_ant_jaws.py}.
     */
    private static final int[][][] SMALL = {
            {{463, 456, 415, 403, 461, 478, 476, 464, 457, 441, 425}, {115, 114, 128, 132, 373, 383, 261, 189, 192, 196, 200}},
            {{421, 421, 367, 369, 394, 416, 421, 391, 393, 406, 418, 378, 380, 399, 417, 421, 421}, {203, 203, 201, 201, 202, 203, 204, 204, 205, 206, 206, 206, 206, 205, 205, 204, 203}},
            {{421, 430, 449, 461, 465, 466, 469, 461, 451, 446, 444, 443, 443, 444, 445, 447, 449}, {203, 218, 248, 275, 279, 281, 246, 186, 144, 124, 117, 114, 114, 115, 115, 115, 115}}};
    private static final int[][][] MEDIUM = {
            {{440, 423, 361, 340, 446, 478, 456, 437, 426, 397, 371}, {116, 114, 121, 123, 375, 391, 260, 183, 185, 187, 188}},
            {{365, 365, 321, 323, 342, 361, 365, 341, 341, 352, 362, 330, 331, 347, 361, 365, 365}, {190, 190, 191, 191, 190, 190, 191, 192, 193, 193, 193, 194, 194, 193, 192, 191, 190}},
            {{365, 380, 412, 437, 444, 446, 446, 431, 413, 409, 408, 407, 407, 404, 406, 410, 413}, {190, 207, 243, 275, 280, 283, 251, 189, 147, 127, 120, 117, 117, 117, 118, 117, 117}}};
    private static final int[][][] SOLDIER = {
            {{502, 503, 503, 499, 449, 395, 362, 420, 486, 508, 525, 523, 516, 508, 500, 492}, {117, 129, 132, 131, 142, 144, 139, 432, 492, 412, 305, 330, 294, 253, 222, 189}},
            {{488, 488, 450, 452, 469, 485, 488, 468, 468, 478, 486, 458, 459, 473, 485, 488, 488}, {176, 176, 181, 180, 177, 175, 175, 178, 179, 178, 177, 182, 182, 180, 178, 177, 176}},
            {{488, 466, 418, 377, 376, 398, 422, 440, 452, 459, 464, 469, 465, 450, 446, 449, 452, 452, 453, 457, 463, 467, 470, 469}, {176, 189, 207, 223, 234, 254, 275, 290, 300, 306, 310, 311, 307, 300, 293, 268, 229, 189, 156, 131, 114, 102, 97, 93}}};

    private HeldLegs() {
    }

    static void draw(FieldCricketEntity cricket, Function<String, GeoBone> bones, float pt) {
        PulledLegs legs = cricket.pulledLegs;
        double now = cricket.tickCount + pt, went = Mth.clamp(now - legs.drawn, 0.0, 20.0);
        legs.drawn = now;
        Matrix4d body = null;
        for (int leg = 0; leg < LEGS.length; leg++) {
            int by = cricket.pulledBy(leg);
            DriverAntEntity ant = by != 0 && cricket.level().getEntity(by) instanceof DriverAntEntity one ? one : null;
            if (ant == null && legs.share[leg] <= 0.0) {
                continue;
            }
            legs.share[leg] = Mth.clamp(legs.share[leg] + (ant == null ? -went / FREED : went / TAKEN), 0.0, 1.0);
            if (ant != null) {
                jaws(cricket, ant, pt, legs.at[leg]);
            }
            GeoBone femur = bones.apply(LEGS[leg] + "_femur"), tibia = bones.apply(LEGS[leg] + "_tibia"), foot = bones.apply(LEGS[leg] + "_tarsus");
            if (femur == null || tibia == null || foot == null) {
                continue;
            }
            if (body == null) {
                body = placed(femur.getParent());
            }
            reach(femur, tibia, foot, FEET[leg / 2], body, legs.at[leg], legs.share[leg]);
        }
    }

    /** Where her jaws' tips are drawn, in the cricket's model (its own space as GeckoLib has it, model px). */
    private static void jaws(FieldCricketEntity cricket, DriverAntEntity ant, float pt, Vector3d out) {
        double length = ant.bodyLength(), yaw = Math.toRadians(Mth.rotLerp(pt, ant.yBodyRotO, ant.yBodyRot));
        int[][] tips = tips(ant);
        double at = clipAt(ant) / 2.0;
        double ahead = sample(tips[0], at) * length, up = sample(tips[1], at) * length;
        out.set(Mth.lerp(pt, ant.xo, ant.getX()) - Math.sin(yaw) * ahead - Mth.lerp(pt, cricket.xo, cricket.getX()),
                Mth.lerp(pt, ant.yo, ant.getY()) + up - Mth.lerp(pt, cricket.yo, cricket.getY()),
                Mth.lerp(pt, ant.zo, ant.getZ()) + Math.cos(yaw) * ahead - Mth.lerp(pt, cricket.zo, cricket.getZ()));
        double turned = 180.0 - Mth.rotLerp(pt, cricket.yBodyRotO, cricket.yBodyRot);
        out.rotateY(-Math.toRadians(turned)).mul(16.0 / (cricket.modelScale() * Math.max(0.05, cricket.getScale())));
    }

    private static int[][] tips(DriverAntEntity ant) {
        int[][][] of = switch (ant.build()) {
            case SMALL -> SMALL;
            case MEDIUM -> MEDIUM;
            case SOLDIER -> SOLDIER;
        };
        return of[switch (ant.acts()) {
            case "bite" -> 0;
            case "let_go" -> 2;
            default -> 1;
        }];
    }

    /** How far she is drawn into her clip (ticks). */
    private static double clipAt(DriverAntEntity ant) {
        return ant.getAnimatableInstanceCache().getManagerForId(ant.getId()).getAnimationControllers().get(AbstractAntEntity.BODY_PLAYER)
                instanceof AntAnimationController<?> body ? body.clipTicks() : 0.0;
    }

    private static double sample(int[] of, double at) {
        double t = Mth.clamp(at, 0.0, of.length - 1.0);
        int i = Math.min((int) t, of.length - 2);
        return Mth.lerp(t - i, of[i], of[i + 1]) / 1000.0;
    }

    /** Where a bone's insides are drawn, all its parents' turns with it. */
    private static Matrix4d placed(@Nullable GeoBone bone) {
        if (bone == null) {
            return new Matrix4d();
        }
        return placed(bone.getParent()).translate(-bone.getPosX(), bone.getPosY(), bone.getPosZ())
                .translate(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ())
                .rotateZYX(bone.getRotZ(), bone.getRotY(), bone.getRotX())
                .translate(-bone.getPivotX(), -bone.getPivotY(), -bone.getPivotZ());
    }

    /** Turns a leg's three parts so that the tip of its foot is at that point, the knee up; this share of the way there from how its clip has it. */
    static void reach(GeoBone femur, GeoBone tibia, GeoBone foot, double footLong, Matrix4d body, Vector3d point, double share) {
        double thigh = tibia.getPivotX() - femur.getPivotX(), side = Math.signum(thigh);
        double first = Math.abs(thigh), second = Math.abs(foot.getPivotX() - tibia.getPivotX()) + footLong;
        Vector3d along = new Vector3d(point).sub(body.transformPosition(new Vector3d(femur.getPivotX(), femur.getPivotY(), femur.getPivotZ())));
        double far = Mth.clamp(along.length(), Math.abs(second - first) + 0.3, (first + second) * 0.9995);
        if (along.lengthSquared() < 1.0E-6) {
            return;
        }
        along.normalize();
        Vector3d up = new Vector3d(0.0, 1.0, 0.0).sub(new Vector3d(along).mul(along.y));
        if (up.lengthSquared() < 1.0E-4) {
            return;                                     // (straight up or down: no way to tell where its knee goes)
        }
        up.normalize();
        double cos = Mth.clamp((first * first + far * far - second * second) / (2.0 * first * far), -1.0, 1.0), sin = Math.sqrt(1.0 - cos * cos);
        Vector3d one = new Vector3d(along).mul(cos).add(new Vector3d(up).mul(sin));
        Vector3d two = new Vector3d(along).mul(far).sub(new Vector3d(one).mul(first)).normalize();
        Vector3d hinge = new Vector3d(along).cross(up);
        Matrix3d a = part(one, hinge, side), b = part(two, hinge, side);
        turn(femur, body.get3x3(new Matrix3d()).transpose().mul(a), share);
        turn(tibia, new Matrix3d(a).transpose().mul(b), share);
        turn(foot, new Matrix3d(), share);
    }

    /** How a part lies that points that way, its own up side up. */
    private static Matrix3d part(Vector3d along, Vector3d hinge, double side) {
        return new Matrix3d(new Vector3d(along).mul(side), new Vector3d(hinge).cross(along), new Vector3d(hinge).mul(side));
    }

    private static void turn(GeoBone bone, Matrix3d to, double share) {
        Quaterniond now = new Quaterniond().rotationZYX(bone.getRotZ(), bone.getRotY(), bone.getRotX());
        Matrix3d at = new Matrix3d().rotation(now.slerp(new Quaterniond().setFromNormalized(to), share));
        boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
        // (worked out here: JOML 1.10.5's Quaterniond.getEulerAnglesZYX gives a wrong twist)
        bone.setRotX((float) Math.atan2(at.m12, at.m22));
        bone.setRotY((float) Math.asin(Mth.clamp(-at.m02, -1.0, 1.0)));
        bone.setRotZ((float) Math.atan2(at.m01, at.m00));
        if (!marked) {
            bone.resetStateChanges();
        }
    }
}
