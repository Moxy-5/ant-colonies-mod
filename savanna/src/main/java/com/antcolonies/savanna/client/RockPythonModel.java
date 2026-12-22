package com.antcolonies.savanna.client;

import java.util.function.Function;

import org.joml.Matrix4f;
import org.joml.Vector3d;

import com.antcolonies.client.BoneFrames;
import com.antcolonies.client.RailedBody;
import com.antcolonies.entity.body.SnakeRail;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.RockPythonEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The rock python's model (2026-12-02, {@code docs/plans/rock-python-game.md}): Neon's clips as made, drawn on its body's
 * own rules.
 * <ul>
 * <li><b>Behind its box:</b> its box is its head, the box's front its snout's tip ({@link RockPythonEntity#HEAD_PX});
 * coiled, the model is drawn round where it coiled ({@link RockPythonEntity#drawnCoil}), its own heading then.</li>
 * <li><b>Its body lies on its rail</b> ({@link RailedBody}, {@link SnakeRail}; rethought 2026-12-02,
 * {@code docs/plans/python-rail.md}): one line laid through the world behind the head (smoothed, the slither's wave
 * laid square to it and fixed in the world so the body slides through its own curves, its height a heavy stiff rope
 * over the blocks) and every bone from the snout to the tail's tip put on it. The rail has the body in the clips that
 * leave it where it lies (calm, the slithers, swim, the tongue, the yawn, the hiss, death), the clips' nods and rolls
 * riding on top, the neck's own sway too while it is not crawling; the coils, the turret and the strike gather the body
 * themselves, and it lies straight behind its head after them.</li>
 * <li><b>It looks:</b> lying still, coiled or warning, its neck and head turned toward what it watches
 * ({@link RockPythonEntity#attention}; 35 in a hundred of the turn in the neck, Neon's card).</li>
 * <li><b>Its pupils follow the light:</b> a slit in bright sun, round at night, on top of what each clip does with them
 * (a real python's pupils; Neon's card).</li>
 * </ul>
 */
public class RockPythonModel extends DefaultedEntityGeoModel<RockPythonEntity> {
    private static final ResourceLocation LOOK = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/african_rock_python.png");
    private static final ResourceLocation GIANT = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/african_rock_python_giant.png");
    /** Its body from the snout back; the forebody ({@code body_1}, the fourth) is the bone the others hang from. */
    private static final RailedBody BODY = new RailedBody(3, "head", "neck_1", "neck_2", "body_1", "body_2", "body_3", "body_4",
            "body_5", "body_6", "body_7", "body_8", "body_9", "body_10", "body_11", "body_12", "body_13", "body_14", "body_15",
            "body_16", "body_17", "body_18", "tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6", "tail_7", "tail_8");
    /**
     * Measured on the model's boxes, which the bones do not tell (model px; {@code tools/snake_rail.js} measures the same
     * for the offline page): where the snout's tip and the tail's tip are along the model, the tail tip's middle over the
     * ground, and the body's greatest width and height.
     */
    private static final double NOSE_Z = -64.0, TIP_Z = 64.0, TIP_Y = 0.3, WIDE = 9.034, THICK = 7.595;
    /** It looks at things only within this many blocks of the camera. */
    private static final double NEAR = 64.0;
    /** How far its head turns to look at most (degrees), and the neck's share of the turn. */
    private static final double HEAD_TURN = 50.0, NECK_SHARE = 0.35;
    /** Its snout swings about this far out from its neck when its head turns square to its body (blocks at size 1). */
    private static final double HEAD_SWING = 0.8;
    /** Coiled, its eyes are this far ahead of the coil's middle (blocks at size 1: the coiled head, measured on the clip). */
    private static final double COILED_EYES = 1.0;
    /** Its pupils' width for the light: this in the dark, this in full sun (shares of the clip's), and how fast they follow (seconds). */
    private static final float PUPIL_DARK = 1.35F, PUPIL_SUN = 0.5F, PUPIL_EASE = 1.0F;

    public RockPythonModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "african_rock_python"));
    }

    /** Its look: the old river giant's from 10 blocks long (Neon's card), else the savanna adult's. */
    @Override
    public ResourceLocation getTextureResource(RockPythonEntity python) {
        return python.getScale() >= RockPythonEntity.GIANT_LOOK ? GIANT : LOOK;
    }

    @Override
    public void setCustomAnimations(RockPythonEntity python, long instanceId, AnimationState<RockPythonEntity> state) {
        super.setCustomAnimations(python, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, python.xo, python.getX()), y = Mth.lerp(pt, python.yo, python.getY()), z = Mth.lerp(pt, python.zo, python.getZ());
        float yaw = Mth.rotLerp(pt, python.yBodyRotO, python.yBodyRot);
        double scale = RockPythonEntity.MODEL_SCALE * python.getScale();
        Function<String, GeoBone> bones = getAnimationProcessor()::getBone;
        GeoBone root = bones.apply("root"), fore = bones.apply("body_1");
        if (root == null || fore == null) {
            return;
        }
        // where the model's middle is drawn: behind its head (its box), or where it coiled
        RockPythonEntity.Coil coil = python.drawnCoil();
        double back = RockPythonEntity.HEAD_PX * scale / 16.0;
        double mx = coil != null ? coil.x() : x + Mth.sin(yaw * Mth.DEG_TO_RAD) * back;
        double my = coil != null ? coil.y() : y;
        double mz = coil != null ? coil.z() : z - Mth.cos(yaw * Mth.DEG_TO_RAD) * back;
        float heading = coil != null ? coil.yaw() : yaw;
        Vector3d m = new Vector3d(mx - x, my - y, mz - z).rotateY(-Math.toRadians(180.0 - yaw)).div(scale);
        root.setPosX((float) (root.getPosX() - m.x * 16.0));       // (GeckoLib draws a bone's x move the other way)
        root.setPosY((float) (root.getPosY() + m.y * 16.0));
        root.setPosZ((float) (root.getPosZ() + m.z * 16.0));
        if (coil != null) {
            root.setRotY(root.getRotY() - (float) Math.toRadians(Mth.wrapDegrees(heading - yaw)));
        }
        body(python, bones, root, m, coil != null ? -(float) Math.toRadians(Mth.wrapDegrees(heading - yaw)) : 0.0F, x, y, z, yaw, scale, pt);
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) < NEAR * NEAR) {
            look(python, bones, pt, mx, mz, heading, scale, coil != null);
        }
        pupils(python, bones, pt);
    }

    /**
     * The body on its rail ({@link RockPythonEntity#rail}, made here at the first draw from the model's own bones and
     * ticked by the python): laid on the rail's joints at this moment between two ticks, by how much the rail has the
     * body now.
     *
     * @param moved how far the model's middle is drawn from its box (model blocks), and {@code turned} how far it is
     *              turned from its box's heading (radians, about its up): where the forebody hangs, its clip's moves apart
     */
    private void body(RockPythonEntity python, Function<String, GeoBone> bones, GeoBone root, Vector3d moved, float turned, double x,
            double y, double z, float yaw, double scale, float pt) {
        if (python.rail == null) {
            SnakeRail.Body made = BODY.body(bones, NOSE_Z, TIP_Z, TIP_Y, WIDE, THICK, -NOSE_Z - RockPythonEntity.HEAD_PX);
            if (made == null) {
                return;
            }
            python.startRail(made);
        }
        float w = python.rail.ready() ? python.railWeight(pt) : 0.0F;
        if (joints.length < python.rail.joints() * 4) {
            joints = new double[python.rail.joints() * 4];
        }
        org.joml.Vector3f p = BoneFrames.pivot(root);
        Matrix4f frame = BoneFrames.placement(0.0, 0.0, 0.0, yaw, scale).translate((float) moved.x, (float) moved.y, (float) moved.z)
                .translate(p).rotateY(turned).translate(-p.x, -p.y, -p.z);
        BODY.pose(bones, frame, python.rail.joints(pt, x, y, z, joints), w, python.railSway(pt));
    }

    private double[] joints = new double[0];

    /** Its neck and head turned toward what it watches, lying still, coiled or warning. */
    private static void look(RockPythonEntity python, Function<String, GeoBone> bones, float pt, double mx, double mz, float heading,
            double scale, boolean coiled) {
        byte d = python.doing();
        boolean looks = !python.isDeadOrDying() && !python.walking() && !python.swimming() && !python.duet().on()
                && (d == RockPythonEntity.CALM || d == RockPythonEntity.COILED || d == RockPythonEntity.HISS || d == RockPythonEntity.TURRET)
                && !(python.getCustomName() != null && python.getCustomName().getString().startsWith("film:"));
        double ahead = coiled ? COILED_EYES * scale : RockPythonEntity.HEAD_PX * scale / 16.0;
        double ex = mx - Mth.sin(heading * Mth.DEG_TO_RAD) * ahead, ez = mz + Mth.cos(heading * Mth.DEG_TO_RAD) * ahead;
        python.attention.aim(python, pt, ex, ez, heading, looks ? HEAD_TURN : 0.0);
        if (Math.abs(python.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            double aim = python.attention.headAim;
            if (!coiled && python.rail != null && python.rail.ready()) {
                // lying out beside a wall or an edge it turns its head only as far as there is room (in a tunnel one
                // block wide a head turned 40 degrees was a quarter of a block in the wall: the course film, 2026-12-03)
                double room = python.rail.roomAtHead(aim < 0.0);
                double most = Math.toDegrees(Math.asin(Math.min(1.0, room / (HEAD_SWING * scale))));
                aim = Mth.clamp(aim, -most, most);
            }
            turnY(bones.apply("neck_1"), aim * NECK_SHARE);
            turnY(bones.apply("head"), aim * (1.0 - NECK_SHARE));
        }
    }

    /** Its pupils' width for the light where its head is, eased, on top of its clip's. */
    private static void pupils(RockPythonEntity python, Function<String, GeoBone> bones, float pt) {
        float light = python.level().getMaxLocalRawBrightness(python.blockPosition()) / 15.0F;
        float want = Mth.lerp(light, PUPIL_DARK, PUPIL_SUN);
        python.pupilLight += (want - python.pupilLight) * Math.min(1.0F, Minecraft.getInstance().getTimer().getRealtimeDeltaTicks() / (20.0F * PUPIL_EASE));
        for (String name : new String[] {"pupil_left", "pupil_right"}) {
            GeoBone pupil = bones.apply(name);
            if (pupil != null) {
                pupil.setScaleZ(Math.min(1.9F, pupil.getScaleZ() * python.pupilLight));
            }
        }
    }

    /** Turns a bone this many degrees more about its up axis (toward its right for positive), leaving the marks. */
    private static void turnY(GeoBone bone, double degrees) {
        if (bone == null) {
            return;
        }
        boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
        bone.setRotY(bone.getRotY() - (float) Math.toRadians(degrees));
        if (!marked) {
            bone.resetStateChanges();
        }
    }
}
