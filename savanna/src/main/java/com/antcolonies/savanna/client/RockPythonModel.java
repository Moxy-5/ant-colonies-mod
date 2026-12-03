package com.antcolonies.savanna.client;

import java.util.function.Function;

import org.joml.Matrix4f;
import org.joml.Vector3d;

import com.antcolonies.client.BoneFrames;
import com.antcolonies.client.DraggedTail;
import com.antcolonies.entity.body.DrawClock;
import com.antcolonies.entity.body.TailDrag;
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
 * <li><b>Behind its box:</b> its box is its head, so the model is drawn with the head's middle on it
 * ({@link RockPythonEntity#HEAD_PX}); coiled, round where it coiled ({@link RockPythonEntity#drawnCoil}), its own heading
 * then.</li>
 * <li><b>Its body follows its track</b> ({@link TailDrag} in track mode): every bone behind the forebody lies on the way
 * the forebody went and on the ground under it (draped over a step, afloat in water along the surface), the clip's own
 * wave riding on top, so going straight on flat ground the body is exactly the clip. The drag has the body in the clips
 * that keep the forebody where it lies (calm, the slithers, swim, the tongue, the yawn, the hiss, death); the coils, the
 * turret and the strike gather the body themselves, and it lies straight behind its head after them.</li>
 * <li><b>It looks:</b> lying still, coiled or warning, its neck and head turned toward what it watches
 * ({@link RockPythonEntity#attention}; 35 in a hundred of the turn in the neck, Neon's card).</li>
 * <li><b>Its pupils follow the light:</b> a slit in bright sun, round at night, on top of what each clip does with them
 * (a real python's pupils; Neon's card).</li>
 * </ul>
 */
public class RockPythonModel extends DefaultedEntityGeoModel<RockPythonEntity> {
    private static final ResourceLocation LOOK = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/african_rock_python.png");
    private static final ResourceLocation GIANT = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/african_rock_python_giant.png");
    /** Its body behind the forebody, base to tip (each bone hangs from the one before). */
    private static final DraggedTail BODY = new DraggedTail("body_2", "body_3", "body_4", "body_5", "body_6", "body_7",
            "body_8", "body_9", "body_10", "body_11", "body_12", "body_13", "body_14", "body_15", "body_16", "body_17", "body_18",
            "tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6", "tail_7", "tail_8");
    /**
     * The least each joint of the body lies over the ground (model px): its own height on flat ground at rest (each piece's
     * far end, the next bone's pivot in the model; the tip's last), so it lies on what is under it, never in it.
     */
    private static final double[] LOWEST = {3.06, 3.274, 3.338, 3.384, 3.45, 3.494, 3.476, 3.408, 3.337, 3.308, 3.176, 2.965,
            2.833, 2.709, 2.416, 2.245, 2.108, 1.823, 1.609, 1.509, 1.213, 0.958, 0.823, 0.487, 0.3};
    /** The body's rules only within this many blocks of the camera (farther it is drawn as its clips have it). */
    private static final double NEAR = 64.0;
    /** How far its head turns to look at most (degrees), and the neck's share of the turn. */
    private static final double HEAD_TURN = 50.0, NECK_SHARE = 0.35;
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
        boolean near = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) < NEAR * NEAR;
        if (near) {
            body(python, bones, root, fore, x, y, z, yaw, scale, pt);
            look(python, bones, pt, mx, mz, heading, scale, coil != null);
        }
        pupils(python, bones, pt);
    }

    /** Whether the drag has the body in this doing (the clips that keep the forebody where it lies). */
    private static boolean dragged(RockPythonEntity python) {
        if (python.isDeadOrDying()) {
            return true;
        }
        byte d = python.doing();
        return d == RockPythonEntity.CALM || d == RockPythonEntity.FLICK || d == RockPythonEntity.YAWN || d == RockPythonEntity.HISS_IN
                || d == RockPythonEntity.HISS || d == RockPythonEntity.HISS_OUT;
    }

    /** The body behind the forebody on its track ({@link TailDrag}), hung from the forebody at rest (its clip's sway rides on top). */
    private static void body(RockPythonEntity python, Function<String, GeoBone> bones, GeoBone root, GeoBone fore, double x,
            double y, double z, float yaw, double scale, float pt) {
        if (!(python.bodyDrag instanceof TailDrag)) {
            TailDrag made = BODY.newDrag(bones, LOWEST);
            if (made == null) {
                return;
            }
            python.bodyDrag = made.followingTrack();
        }
        TailDrag drag = (TailDrag) python.bodyDrag;
        boolean on = dragged(python) && !(python.getCustomName() != null && python.getCustomName().getString().startsWith("film:"));
        if (!on && !python.isDeadOrDying()) {
            drag.layStraight();                              // gathered by its clip: it ends lying straight behind its head
        }
        drag.holdTrack(!python.walking());                   // only going somewhere lays track (lying still, its clips sway it in place)
        Matrix4f parent = BoneFrames.placement(x, y, z, yaw, scale).mul(BoneFrames.local(root, false)).mul(BoneFrames.local(fore, true));
        BODY.pose(bones, parent, drag, TailDrag.Ground.floating(python.level(), y, RockPythonEntity.BODY_UNDER_PX * scale / 16.0),
                scale / 16.0, on, DrawClock.nanos(python, pt));
    }

    /** Its neck and head turned toward what it watches, lying still, coiled or warning. */
    private static void look(RockPythonEntity python, Function<String, GeoBone> bones, float pt, double mx, double mz, float heading,
            double scale, boolean coiled) {
        byte d = python.doing();
        boolean looks = !python.isDeadOrDying() && !python.walking() && !python.swimming()
                && (d == RockPythonEntity.CALM || d == RockPythonEntity.COILED || d == RockPythonEntity.HISS || d == RockPythonEntity.TURRET)
                && !(python.getCustomName() != null && python.getCustomName().getString().startsWith("film:"));
        double ahead = coiled ? COILED_EYES * scale : RockPythonEntity.HEAD_PX * scale / 16.0;
        double ex = mx - Mth.sin(heading * Mth.DEG_TO_RAD) * ahead, ez = mz + Mth.cos(heading * Mth.DEG_TO_RAD) * ahead;
        python.attention.aim(python, pt, ex, ez, heading, looks ? HEAD_TURN : 0.0);
        if (Math.abs(python.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            turnY(bones.apply("neck_1"), python.attention.headAim * NECK_SHARE);
            turnY(bones.apply("head"), python.attention.headAim * (1.0 - NECK_SHARE));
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
