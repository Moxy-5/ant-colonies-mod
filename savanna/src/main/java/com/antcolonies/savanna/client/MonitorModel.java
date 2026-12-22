package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneFrames;
import com.antcolonies.client.DraggedTail;
import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.entity.body.DrawClock;
import com.antcolonies.entity.body.GroundBend;
import com.antcolonies.entity.body.TailDrag;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.MonitorEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

import java.util.function.Function;

import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Nile monitor's model with its head and eyes on a near player (2026-11-17, the user's ask): resting, basking or
 * watching ({@link MonitorEntity#WATCH}), it turns its neck and head toward the nearest player within
 * {@link #LOOK_REACH} blocks, the turn shared along the neck, and its pupils slide round to them, on top of its clips.
 * With nobody near the head eases back and the clips' own glances play.
 * <p>
 * Its body lies on what is under it (2026-11-18, the user's ask, {@link GroundBend} as the crocodile's): over a step
 * the chest and neck tip down or up while the hips and tail stay on the ground behind, and going into the river the
 * head and chest dip over the bank's edge first, the forelegs fold back as their feet lose the ground while the hind
 * legs still walk, and the tail slides in last; climbing out the forelegs reach for the bank first.
 * <p>
 * Fixes from the user's reports (2026-11-18): the chest and hips stay closed where they meet, the chest turning on the
 * joint's outer edge (the top as the body crests, the bottom in a dip) and moved so that edge stays on the hips' own
 * (turning both on the middle of the body's height opened a dark wedge across the shoulders, and each on its own edge
 * pushed the front of the hips up out of the back going down a bank); a leg folds or unfolds along the shortest turn
 * between its two poses, the swim clip starting only once both pairs are folded ({@link MonitorEntity#swimClip}).
 * <p>
 * Going into and out of the water are moves of their own (the Animal Maker Engine step 4, 2026-11-19), made as the climbs
 * are (played and placed like them by the shared {@link BlockMoves}): walking in off a level bank, a dash in, sliding in off a bank a
 * block up, diving in off one two blocks up, swimming out onto a level bank and climbing out onto one a block up. Going
 * in, each leg hangs loose as it loses the bottom and folds for swimming a while after (the user's ask); coming out the
 * legs unfold to hanging and then find the bank.
 * <p>
 * Its tail is dragged behind it (the Animal Maker Engine step 2, stage A, 2026-11-19, {@link TailDrag}): walking and
 * standing on land, each joint is held in the world and pulled after the one in front, so round a turn the tail sweeps
 * after the body and over a step it drapes from the edge and is pulled up after the hips; afloat (step 4) it is dragged
 * too, each joint easing to just under the water's surface ({@link MonitorEntity#TAIL_FLOAT}), so it slides off the bank
 * into the water, and out of it after the hips. The other clips (bask, hiss, bite, eat, death) keep their own tail with
 * the body's lie as before, eased over.
 * <p>
 * Climbing a block (stage B, 2026-11-19, {@link BlockMoves.Play}) it is drawn on the climb's own path: its place
 * worked out from where the climb started and how far into the clip it is, not from its box (which steps up all at once
 * at the face), the body's lie on the ground eased away and the legs left to the clip; the tail hangs from the reared
 * hips and is dragged up after them. Where the drawing hands over between its box and the path it slides across
 * ({@link #HAND_OVER}) instead of jumping.
 */
public class MonitorModel extends DefaultedEntityGeoModel<MonitorEntity> {
    /** Who it looks at: a player within this many blocks (my pick, a little past the watch goal's reach). */
    private static final double LOOK_REACH = 16.0;
    /** Drawn only within this many blocks of the camera (farther the head turn and bend are too small to see; my pick). */
    private static final double NEAR = 48.0;
    /** How far forward of its middle the head is (blocks at its usual size), and how far the head turns at most (degrees; my picks). */
    private static final double HEAD_AHEAD = 1.4, HEAD_TURN = 60.0;
    /** How quickly the eyes and the head follow (seconds; my picks: the eyes flick, the head turns smoothly). */
    private static final double EYE_EASE = 0.08, HEAD_EASE = 0.45;
    /** The share of the head's turn at each neck bone and the head (as the clips share it). */
    private static final String[] TURNING = {"neck1", "neck2", "head"};
    private static final double[] SHARE = {0.4, 0.3, 0.3};

    /** How quickly a leg pair folds or stands (seconds; my pick). */
    private static final double LEG_EASE = 0.2;
    /**
     * How far under the body's own height a pair's feet still reach the ground, and how deep water they still wade in
     * (blocks, at size 1; my picks). The reach is more than a block, so a pair stepping down off a block stands on (its
     * legs fold back only over deep water, never over a drop on land, where folded forelegs stuck up like spikes).
     */
    private static final double REACH = 1.3, WADE = 0.4;
    /** How far a standing leg reaches down, or draws up, to keep its foot on the ground as the body bends (model pixels; my pick). */
    private static final double PLANT = 4.0;
    /** How far out from the middle line each pair's feet stand (model pixels; from the leg plans). */
    private static final double FOOT_OUT = 11.0;
    /** The body's bend pivot (model pixels: height, length), where chest and hips meet; its height as the model has it. */
    private static final double PIVOT_Y = 11.0, PIVOT_Z = -13.0;
    /** The body boxes' top and bottom (model pixels): the chest turns on the joint's outer edge, one or the other. */
    private static final double BODY_TOP = 16.0, BODY_BOTTOM = 5.0;
    /**
     * The swim clip's legs folded back along the body (degrees: each pair, each side, upper, lower and foot), for a pair
     * still afloat while the other stands, coming out where no move fits: the clip's own first pose, read from its file
     * ({@link SwimFold}; code review R12-70: a hand-copied table of the left side, the right made by mirroring it, drew
     * the right hind foot turned round).
     */
    private final double[][][][] fold = SwimFold.read("/assets/" + SavannaMod.MODID + "/animations/entity/monitor.animation.json", "swim");
    /** The tail, base to tip, dragged ({@link TailDrag}). */
    /** How quickly the drawing slides from its box onto the climb's path, or back (seconds; my pick). */
    private static final double HAND_OVER = 0.12;
    private static final DraggedTail TAIL = new DraggedTail("tail1", "tail2", "tail3", "tail4", "tail5", "tail6", "tail7",
            "tail8", "tail9", "tail10", "tail11", "tail12");

    public MonitorModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "monitor"));
    }

    @Override
    public void setCustomAnimations(MonitorEntity monitor, long instanceId, AnimationState<MonitorEntity> state) {
        super.setCustomAnimations(monitor, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, monitor.xo, monitor.getX()), y = Mth.lerp(pt, monitor.yo, monitor.getY());
        double z = Mth.lerp(pt, monitor.zo, monitor.getZ());
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        GeoBone waist = getAnimationProcessor().getBone("waist"), hips = getAnimationProcessor().getBone("hips");
        GeoBone[] spine = new GeoBone[MonitorEntity.TRUNK_PIECES];
        for (int i = 0; i < spine.length; i++) {
            spine[i] = getAnimationProcessor().getBone(MonitorEntity.BENT_BONES[i]);
        }
        // the bones are shared by every monitor drawn: put the hinges back before each one
        for (GeoBone bone : spine) {
            hinge(bone, PIVOT_Y);
        }
        hinge(hips, PIVOT_Y);
        // (far off it is drawn at its box with none of the body rules; never on a move, which is drawn on its own path:
        // its box climbs a step all at once at the face, code review R12-60)
        if (camera.distanceToSqr(x, y, z) > NEAR * NEAR && monitor.climb() == null) {
            monitor.lookNanos = 0;
            monitor.headAim = 0;
            monitor.legNanos = 0;
            double afloat = monitor.isInWater() && !monitor.onGround() ? 0 : 1;
            monitor.legStand[0] = afloat;
            monitor.legStand[1] = afloat;
            monitor.drawnNanos = 0;
            return;
        }
        float yaw = Mth.rotLerp(pt, monitor.yBodyRotO, monitor.yBodyRot);
        double scale = MonitorEntity.MODEL_SCALE * monitor.getScale();
        BlockMoves.Play climb = monitor.climb();
        // turning square to an edge on the spot before a move (step B), it stands and steps round as when walking
        boolean moving = monitor.moveClipOn();
        GroundBend bend = monitor.bend();
        bend.update(monitor.level(), x, y, z, yaw, scale, monitor.isInWater(), monitor.floatDepth(),
                !monitor.isDeadOrDying() && climb == null, DrawClock.nanos(monitor, pt));
        GeoBone body = getAnimationProcessor().getBone("body");
        if (body != null && bend.lift() > 1.0E-3) {      // the shoulders lifted onto a bank: the whole body up, in model pixels
            boolean marked = body.hasRotationChanged() || body.hasPositionChanged() || body.hasScaleChanged();
            body.setPosY(body.getPosY() + (float) (bend.lift() * 16.0 / scale));
            if (!marked) {
                body.resetStateChanges();
            }
        }
        int front = bend.frontPieces();
        // the tail bends with the body's lie only as far as the drag does not have it (TailDrag; the hand-over eased)
        double dragged = monitor.tail == null ? 0.0 : monitor.tail.weight();
        for (int i = 0; i < MonitorEntity.BENT_BONES.length; i++) {
            GeoBone bone = getAnimationProcessor().getBone(MonitorEntity.BENT_BONES[i]);
            if (bone != null) {
                double turn = Math.toRadians(bend.turn(i)) * (i > front ? 1.0 - dragged : 1.0);
                turnBy(bone, (float) (i < front ? turn : -turn));
            }
        }
        closeJoint(waist, hips);
        // the trunk's other joints turn on their outer edge too (each piece hangs from the one behind, so that edge stays put)
        for (int i = 1; i < spine.length; i++) {
            if (spine[i] != null) {
                hinge(spine[i], outerEdge(spine[i].getRotX()));
            }
        }
        byte doing = monitor.doing();
        boolean settling = monitor.settling();
        if (!monitor.isDeadOrDying() && !moving && !settling && (doing == MonitorEntity.CALM || doing == MonitorEntity.WATCH)) {
            legs(monitor, bend, scale, x, y, z, yaw, pt);
        } else if (moving || settling) {     // a move's clip or the settle's has the legs: as it ends, folded afloat or standing on land
            double end = settling || MonitorEntity.MOVES.move(climb.move()).endsAfloat ? 0.0 : 1.0;
            monitor.legStand[0] = end;
            monitor.legStand[1] = end;
            monitor.legNanos = 0;
        }
        Vector3d moved = place(monitor, climb, scale, x, y, z, yaw, pt);
        tail(monitor, bend, climb, moved, scale, x, y, z, yaw, pt);
        look(monitor, pt, x, z, yaw);
    }

    /**
     * Where it is drawn (2026-11-19): at its box, or climbing, on the climb's path (where the climb started, and how far
     * forward and up the clip has come by the moment it is drawn at), sliding over from one to the other when it starts
     * or ends ({@link #HAND_OVER}). Moves the whole model there by its root bone; says by how much (model blocks).
     */
    private Vector3d place(MonitorEntity monitor, BlockMoves.Play climb, double scale, double x, double y, double z, float yaw, float pt) {
        double wx = x, wy = y, wz = z;
        if (climb != null) {
            Vec3 at = MonitorEntity.MOVES.drawnAt(climb, Math.max(0.0, monitor.climbClipTicks(pt)), scale / 16.0);
            wx = at.x;
            wy = at.y;
            wz = at.z;
        }
        long now = DrawClock.nanos(monitor, pt);
        boolean climbing = climb != null;
        if (monitor.drawnNanos == 0) {           // first drawn (or drawn again after a while far off): no hand over
            monitor.shiftX = monitor.shiftY = monitor.shiftZ = 0;
        } else if (climbing != monitor.drawnClimbing) {     // handing over: from where it was drawn, sliding to its new place
            monitor.shiftX = monitor.drawnX - wx;
            monitor.shiftY = monitor.drawnY - wy;
            monitor.shiftZ = monitor.drawnZ - wz;
        }
        double dt = monitor.drawnNanos == 0 ? 1.0 : (now - monitor.drawnNanos) / 1.0E9;
        double keep = dt <= 0 ? 1.0 : dt > 0.5 ? 0.0 : Math.exp(-dt / HAND_OVER);
        monitor.shiftX *= keep;
        monitor.shiftY *= keep;
        monitor.shiftZ *= keep;
        monitor.drawnClimbing = climbing;
        monitor.drawnNanos = now;
        monitor.drawnX = wx + monitor.shiftX;
        monitor.drawnY = wy + monitor.shiftY;
        monitor.drawnZ = wz + monitor.shiftZ;
        // from the world into the model (the drawing is turned by 180 less its yaw and scaled, as BoneFrames.placement)
        Vector3d m = new Vector3d(monitor.drawnX - x, monitor.drawnY - y, monitor.drawnZ - z)
                .rotateY(-Math.toRadians(180.0 - yaw)).div(scale);
        GeoBone body = getAnimationProcessor().getBone("body");
        if (body == null || m.lengthSquared() < 1.0E-10) {
            return new Vector3d();
        }
        boolean marked = body.hasRotationChanged() || body.hasPositionChanged() || body.hasScaleChanged();
        body.setPosX((float) (body.getPosX() - m.x * 16.0));       // GeckoLib draws a bone's x move the other way
        body.setPosY((float) (body.getPosY() + m.y * 16.0));
        body.setPosZ((float) (body.getPosZ() + m.z * 16.0));
        if (!marked) {
            body.resetStateChanges();
        }
        return m;
    }

    /**
     * The tail dragged behind it ({@link TailDrag}): walking or standing on land (the walk and idle clips) the drag has it;
     * in the other clips and in the water the clip and the body's lie have it, as before (the engine's step 4 redoes the
     * water). The frame it hangs from is the hips as the body lies on the ground, lifted with the shoulders, without the
     * clips' own swing and bob, so on flat ground the tail is exactly the clip's; climbing, the hips as the climb clip
     * rears the body, where the climb has moved it ({@code moved}, model blocks).
     */
    private void tail(MonitorEntity monitor, GroundBend bend, BlockMoves.Play climb, Vector3d moved, double scale, double x,
            double y, double z, float yaw, float pt) {
        Function<String, GeoBone> bones = getAnimationProcessor()::getBone;
        GeoBone hips = bones.apply("hips");
        if (hips == null) {
            return;
        }
        if (monitor.tail == null) {
            monitor.tail = TAIL.newDrag(bones, MonitorEntity.TAIL_LOWEST);
            if (monitor.tail == null) {
                return;
            }
        }
        byte doing = monitor.doing();
        boolean on = !monitor.isDeadOrDying() && (doing == MonitorEntity.CALM || doing == MonitorEntity.WATCH);
        Matrix4f parent = BoneFrames.placement(x, y, z, yaw, scale).translate((float) moved.x, (float) moved.y, (float) moved.z)
                .translate(0f, (float) (bend.lift() / scale), 0f);
        GeoBone body = bones.apply("body");
        if (climb != null && body != null) {     // the climb's rear (its body turn about the body's pivot)
            // only the rear: the walk's body sway still easing out as the climb starts flicked the tail base 20 degrees
            parent.mul(BoneFrames.local(new Vector3f(), BoneFrames.pivot(body), 0f, 0f, body.getRotX()));
        }
        parent.mul(BoneFrames.local(hips, false));
        TAIL.pose(bones, parent, monitor.tail, TailDrag.Ground.floating(monitor.level(), y, MonitorEntity.TAIL_FLOAT * scale / 16.0),
                scale / 16.0, on, DrawClock.nanos(monitor, pt));
    }

    /**
     * The legs pair by pair (2026-11-18): coming out of the water where no move fits, each pair stands where its own feet
     * find a footing and stays folded back along the body where they do not, so swimming up to a bank the forelegs reach
     * out onto it while the hind legs stay folded; until both pairs stand the walk or idle clip plays and this turns a
     * folded pair from the clip's pose toward the swim clip's folded pose. Going in, the legs stand until it floats and
     * the settle's clip has them ({@link MonitorEntity#settling}, BUGS 519: folded here as their feet lost the bottom,
     * each bone turned straight to the swim pose, the legs snapped and the arms went the long way round). A standing
     * pair's feet are kept on the ground as the body bends over a step.
     */
    private void legs(MonitorEntity monitor, GroundBend bend, double scale, double x, double y, double z, float yaw, float pt) {
        long now = DrawClock.nanos(monitor, pt);
        double dt = monitor.legNanos == 0 ? 1.0 : (now - monitor.legNanos) / 1.0E9;
        monitor.legNanos = now;
        double k = dt <= 0 ? 0 : dt > 0.5 ? 1.0 : 1.0 - Math.exp(-dt / LEG_EASE);
        double perBlock = scale / 16.0;
        boolean[] feet = new boolean[MonitorEntity.LEG_PAIRS.length];
        for (int pair = 0; pair < feet.length; pair++) {
            feet[pair] = bend.footing(monitor.level(), -MonitorEntity.LEG_PAIRS[pair] * perBlock, REACH * monitor.getScale(),
                    WADE * monitor.getScale());
        }
        boolean swimming = monitor.swimClip();
        for (int pair = 0; pair < feet.length; pair++) {
            // a pair folds only for water (in it, or water under that pair): on land over a drop the legs stay standing
            // (BUGS 235: after a step up, the hind pair found no ground under the still-lifted body for a moment and
            // folded toward the swimming pose, a hind foot twisting round backwards). Into and out of the water the
            // moves fold and unfold the legs (step 4, 2026-11-19); this is for a way in or out no move fits
            boolean water = monitor.isInWater() || !feet[pair]
                    && bend.overWater(monitor.level(), -MonitorEntity.LEG_PAIRS[pair] * perBlock, REACH * monitor.getScale());
            double want = feet[pair] || !water || monitor.stood() ? 1.0 : 0.0;
            monitor.legStand[pair] += (want - monitor.legStand[pair]) * k;
            if (swimming) {                          // the swim clip sets every leg itself
                continue;
            }
            double fold = 1.0 - monitor.legStand[pair];
            String kind = SwimFold.KINDS[pair];
            for (int s = 1; s >= -1; s -= 2) {
                String side = SwimFold.SIDES[s > 0 ? 0 : 1];
                if (fold > 1.0E-3) {
                    for (int p = 0; p < SwimFold.PIECES.length; p++) {
                        GeoBone bone = getAnimationProcessor().getBone(kind + "_" + SwimFold.PIECES[p] + side);
                        double[] f = this.fold[pair][s > 0 ? 0 : 1][p];
                        // folded is the swim clip's turn on top of the leg's rest (a bone turns as -x, -y, z of a clip's),
                        // each side its own in the clip
                        turnToward(bone, -f[0], -f[1], f[2], fold);
                    }
                }
                if (monitor.legStand[pair] > 1.0E-3) {
                    plant(monitor, bend, pair, kind + "_upper" + side, s, monitor.legStand[pair], scale, x, y, z, yaw);
                }
            }
        }
    }

    /**
     * Keeps a standing foot on the ground as the body bends (2026-11-18): the clips set the feet on level ground, and
     * when the chest or hips tip over a step, or the shoulders lift onto a bank, the feet would come off it or sink in;
     * the leg reaches down or draws up (at most {@link #PLANT} pixels) until the sole rests on the ground under it again.
     * Only what the bend added is worked out (the clips' own steps and bobbing are left alone), in the side view.
     */
    private void plant(MonitorEntity monitor, GroundBend bend, int pair, String upperName, int side, double amount, double scale,
            double x, double y, double z, float yaw) {
        GeoBone upper = getAnimationProcessor().getBone(upperName);
        if (upper == null) {
            return;
        }
        double hipsTurn = -Math.toRadians(bend.turn(bend.frontPieces()));
        // where the leg's root is once the bend has turned the trunk or hips (as the drawing does): the forelegs ride on
        // the chest, turned at each trunk joint from the front one back to the waist's on the hips
        double ry = 0, rz = MonitorEntity.LEG_PAIRS[pair], a = hipsTurn;
        if (pair == 0) {
            a = 0;
            for (int i = MonitorEntity.TRUNK_PIECES - 1; i >= 0; i--) {
                double t = Math.toRadians(bend.turn(i));
                a += t;
                double e = outerEdge(t), j = MonitorEntity.FRONT_JOINTS[i];
                double[] at = i == 0 ? jointCorner(t, hipsTurn) : new double[] {e, j, e, j};
                double dy = ry - at[0], dz = rz - at[1];
                ry = at[2] + dy * Math.cos(t) - dz * Math.sin(t);
                rz = at[3] + dy * Math.sin(t) + dz * Math.cos(t);
            }
        } else {
            double dy = -PIVOT_Y, dz = rz - PIVOT_Z;
            ry = PIVOT_Y + dy * Math.cos(a) - dz * Math.sin(a);
            rz = PIVOT_Z + dy * Math.sin(a) + dz * Math.cos(a);
        }
        double perBlock = scale / 16.0;
        double sy = ry + bend.lift() / perBlock;
        double sz = rz;
        // the ground under the foot (the drawn model turned by 180 less its yaw, as GeckoLib draws it)
        double turn = Math.toRadians(180.0 - yaw), mx = side * FOOT_OUT;
        double wx = x + (mx * Math.cos(turn) + sz * Math.sin(turn)) * perBlock;
        double wz = z + (-mx * Math.sin(turn) + sz * Math.cos(turn)) * perBlock;
        double ground = (GroundBend.support(monitor.level(), wx, wz, y + sy * perBlock, false, 100.0) - y) / perBlock;
        double reach = Mth.clamp(sy - ground, -PLANT, PLANT) * amount / Math.max(0.5, Math.cos(a));
        if (Math.abs(reach) < 1.0E-3) {
            return;
        }
        boolean marked = upper.hasRotationChanged() || upper.hasPositionChanged() || upper.hasScaleChanged();
        upper.setPosY((float) (upper.getPosY() - reach));
        if (!marked) {
            upper.resetStateChanges();
        }
    }

    /**
     * Turns a bone from its clip's pose toward its rest pose plus this turn (degrees), by {@code amount} (0 to 1), along
     * the shortest turn between the two (2026-11-18: easing each of the three angles on its own swung the folding legs
     * through poses that are neither, a thigh up over the back), leaving the marks as they were. GeckoLib turns a bone
     * about Z, then Y, then X, as JOML's ZYX order does.
     */
    private static void turnToward(GeoBone bone, double x, double y, double z, double amount) {
        if (bone == null) {
            return;
        }
        boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
        BoneSnapshot rest = bone.getInitialSnapshot();
        Quaternionf from = new Quaternionf().rotationZYX(bone.getRotZ(), bone.getRotY(), bone.getRotX());
        Quaternionf to = new Quaternionf().rotationZYX(rest.getRotZ() + (float) Math.toRadians(z),
                rest.getRotY() + (float) Math.toRadians(y), rest.getRotX() + (float) Math.toRadians(x));
        Vector3f turn = from.slerp(to, (float) Mth.clamp(amount, 0.0, 1.0)).getEulerAnglesZYX(new Vector3f());
        bone.setRotX(turn.x);
        bone.setRotY(turn.y);
        bone.setRotZ(turn.z);
        if (!marked) {
            bone.resetStateChanges();
        }
    }

    /**
     * Where the chest turns and where that point is carried to (model pixels: y, z, then y, z), for the chest and hips
     * turned this much (radians, about X as GeckoLib turns them): the joint's outer edge (the top when the chest's front
     * is lower than the hips would carry it, a crest; the bottom in a dip), taken where the hips' own turn about the
     * body's pivot puts that edge. Turning the chest about it and moving it there keeps the two boxes closed along it
     * whatever each turns; when both turn alike it is the same as turning both about the pivot, so the choice of edge
     * never jumps.
     */
    private static double[] jointCorner(double chestTurn, double hipsTurn) {
        double cy = chestTurn - hipsTurn > 0 ? BODY_BOTTOM : BODY_TOP;
        double dy = cy - PIVOT_Y, cos = Math.cos(hipsTurn), sin = Math.sin(hipsTurn);
        return new double[] {cy, PIVOT_Z, PIVOT_Y + dy * cos, PIVOT_Z + dy * sin};
    }

    /** The edge a trunk piece hanging from another turns on (model pixels high) for its turn: the bottom turning up, else the top. */
    private static double outerEdge(double turn) {
        return turn > 0 ? BODY_BOTTOM : BODY_TOP;
    }

    /** Keeps the waist closed on the hips (the drawn turns, clips and bend together); see {@link #jointCorner}. */
    private static void closeJoint(GeoBone chest, GeoBone hips) {
        if (chest == null || hips == null) {
            return;
        }
        double[] c = jointCorner(chest.getRotX(), hips.getRotX());
        boolean marked = chest.hasRotationChanged() || chest.hasPositionChanged() || chest.hasScaleChanged();
        chest.setPivotY((float) c[0]);
        chest.setPosY((float) (chest.getPosY() + hips.getPosY() + c[2] - c[0]));
        chest.setPosZ((float) (chest.getPosZ() + hips.getPosZ() + c[3] - c[1]));
        if (!marked) {
            chest.resetStateChanges();
        }
    }

    /** Sets where a body bone turns (model pixels high); its length place stays. */
    private static void hinge(GeoBone bone, double y) {
        if (bone != null) {
            bone.setPivotY((float) y);
        }
    }

    /** Turns a bone this much more about X than its clip has it this frame, leaving the marks as they were (shared bones; the crocodile's lesson). */
    private static void turnBy(GeoBone bone, float x) {
        if (Math.abs(x) < 1.0E-4F) {
            return;
        }
        boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
        bone.setRotX(bone.getRotX() + x);
        if (!marked) {
            bone.resetStateChanges();
        }
    }

    /** The head and eyes on a near player (2026-11-17). */
    private void look(MonitorEntity monitor, float pt, double x, double z, float yaw) {
        Player on = watched(monitor);
        double want = 0.0, rel = 0.0;
        if (on != null) {
            double ahead = HEAD_AHEAD * monitor.ownSize();
            double hx = x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, hz = z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead;
            double tx = Mth.lerp(pt, on.xo, on.getX()), tz = Mth.lerp(pt, on.zo, on.getZ());
            rel = Mth.wrapDegrees(Math.toDegrees(Math.atan2(tz - hz, tx - hx)) - 90.0 - yaw);
            want = Math.abs(rel) < 150.0 ? Mth.clamp(rel, -HEAD_TURN, HEAD_TURN) : 0.0;
        }
        long now = DrawClock.nanos(monitor, pt);
        double dt = monitor.lookNanos == 0 ? 1.0 : (now - monitor.lookNanos) / 1.0E9;
        monitor.lookNanos = now;
        double eyeK = dt <= 0 ? 0 : dt > 0.5 ? 1.0 : 1.0 - Math.exp(-dt / EYE_EASE);
        double headK = dt <= 0 ? 0 : dt > 0.5 ? 1.0 : 1.0 - Math.exp(-dt / HEAD_EASE);
        monitor.headAim += (want - monitor.headAim) * headK;
        if (on != null) {
            monitor.eyeAim = Mth.wrapDegrees(monitor.eyeAim + Mth.wrapDegrees(rel - monitor.headAim - monitor.eyeAim) * eyeK);
            // a pupil sits at the front of its eye looking ahead (-0.25) and slides back to look aside (+0.1) and behind (+0.45)
            double slide = 0.1 - 0.35 * Math.cos(Math.toRadians(monitor.eyeAim));
            for (String name : new String[] {"pupil_left", "pupil_right"}) {
                GeoBone pupil = getAnimationProcessor().getBone(name);
                if (pupil != null) {
                    boolean marked = pupil.hasRotationChanged() || pupil.hasPositionChanged() || pupil.hasScaleChanged();
                    pupil.setPosZ((float) slide);
                    if (!marked) {
                        pupil.resetStateChanges();
                    }
                }
            }
        } else {
            monitor.eyeAim = 0;
        }
        if (Math.abs(monitor.headAim) < 1.0E-3) {
            return;
        }
        for (int i = 0; i < TURNING.length; i++) {
            GeoBone bone = getAnimationProcessor().getBone(TURNING[i]);
            if (bone != null) {
                boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
                bone.setRotY(bone.getRotY() - (float) Math.toRadians(monitor.headAim * SHARE[i]));
                if (!marked) {
                    bone.resetStateChanges();
                }
            }
        }
    }

    /** The nearest player it would look at: alive, resting, basking or watching, on land, and the player not a spectator. */
    private static Player watched(MonitorEntity monitor) {
        byte doing = monitor.doing();
        if (!monitor.isAlive() || monitor.isInWater() || monitor.climb() != null
                || doing != MonitorEntity.CALM && doing != MonitorEntity.BASK && doing != MonitorEntity.WATCH) {
            return null;
        }
        Player best = null;
        double bestD = LOOK_REACH * LOOK_REACH;
        for (Player p : monitor.level().players()) {
            double d = p.distanceToSqr(monitor);
            if (!p.isSpectator() && p.isAlive() && d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }
}
