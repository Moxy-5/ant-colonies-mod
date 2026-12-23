package com.antcolonies.client;

import java.util.function.Function;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.body.AntAnimationController;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.LostLegs;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.dataticket.DataTicket;

/**
 * The legs-in walk (2026-12-23, {@code docs/plans/half-tunnels.md} piece 1): where the space beside it is narrow, an
 * insect draws its legs in by itself, pair by pair as it comes to it, and spreads them again where it opens. Drawing
 * only: its body box and its walking know nothing of it. On top of whatever clip plays, each frame:
 * <ol>
 * <li>the solid blocks beside it, gathered once a tick ({@link SideRoom#gather}); none near and its legs out: nothing to do;
 * <li>where each foot is in the clip's pose ({@link LegBend#read});
 * <li>how far in that foot stands ({@link LegStance}), from the room to each side where it is set down ({@link SideRoom});
 * <li>the leg bent so that its foot comes there ({@link LegBend#bend}).
 * </ol>
 * Which model does it, and how far in, is in its body plan ({@link BodyPlans.LegsIn}): a new model needs that line and six
 * legs of three bones by their role names, nothing else. Never for the far look; one that is carried, stung or dead lets its
 * legs out.
 */
public final class LegsIn {
    /** No farther from the camera than this (blocks): beyond it a drawn-in leg is a pixel or two. */
    private static final double NEAR = 12.0;
    /** The room is looked for this high above the feet, a share of the width of its feet (about at its knees' half). */
    private static final double EYE = 0.3;
    /** How far ahead of its middle and behind it blocks matter, a share of the width of its feet. */
    private static final double LENGTH = 1.2;
    /** Standing still it looks at the blocks again this often (ticks). */
    private static final int LOOK_AGAIN = 10;
    /** A drawn-in middle foot passes close by its own hip: lifted as high as in the open, its knee would tip over the back. */
    private static final double MIDDLE_LOWER = 0.5;
    /** A foot drawn in this much stands as far forward or back, and steps as low, as it ever does. */
    private static final double DEEP = 0.45;
    private static final DataTicket<Mine> MINE = new DataTicket<>("antcolonies_legs_in", Mine.class);

    /** What is kept for one insect between frames. */
    static final class Mine {
        final LegStance stance = new LegStance();
        final SideRoom room = new SideRoom();
        private boolean out = true;
        private int gatheredAt = Integer.MIN_VALUE;
        /** The block its places are counted from (numbers stay small, so exact, far from the world's middle too). */
        private BlockPos from = BlockPos.ZERO;
        private double x;
        private double y;
        private double z;
        private float turned;
        @Nullable
        private Animation clip;
        private double stride = Double.NaN;
    }

    private final BodyPlans.LegsIn rule;
    private final LegBend[] legs = new LegBend[6];
    /** The bone the legs hang from (every leg of an insect hangs from its thorax). */
    private final GeoBone body;
    /** How far apart its widest feet stand at rest (model pixels). */
    public final double width;
    private final double[] ends = new double[18];
    private final double[] rest = new double[18];
    private final Matrix4f bodyFrame = new Matrix4f();
    private final Matrix4f bodyBack = new Matrix4f();
    private final Matrix4f placed = new Matrix4f();
    private final Vector3f place = new Vector3f();

    private LegsIn(BodyPlans.LegsIn rule, LegBend[] found) {
        this.rule = rule;
        System.arraycopy(found, 0, legs, 0, 6);
        body = legs[0].body();
        double widest = 0.0;
        for (int i = 0; i < 6; i++) {
            put(rest, i, legs[i].rest);
            widest = Math.max(widest, Math.abs(rest[i * 3]));
        }
        width = 2.0 * widest;
    }

    /** The legs of a model whose plan says it draws them in, or null (no such line, or not six legs of three bones). */
    @Nullable
    public static LegsIn of(@Nullable BodyPlans.Plan plan, Function<String, GeoBone> bones) {
        if (plan == null || plan.legsIn() == null) {
            return null;
        }
        LegBend[] found = new LegBend[6];
        for (int i = 0; i < 6; i++) {
            String leg = "leg_" + LostLegs.LEGS.get(i);
            GeoBone thigh = bones.apply(plan.bone(leg));
            GeoBone shin = bones.apply(plan.bone(leg + "_lower"));
            GeoBone foot = bones.apply(plan.bone(leg + "_foot"));
            if (thigh == null || shin == null || foot == null || shin.getParent() != thigh || foot.getParent() != shin
                    || i > 0 && thigh.getParent() != found[0].body()) {
                return null;
            }
            found[i] = new LegBend(thigh, shin, foot);
        }
        return new LegsIn(plan.legsIn(), found);
    }

    /** One frame of one insect, after the clips and the rest of the live layer. */
    void apply(AbstractAntEntity insect, AnimatableManager<?> manager, @Nullable BodyPlans.Plan plan, float partialTick) {
        if (insect.isFarLook()) {
            return;
        }
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (insect.position().distanceToSqr(camera) > NEAR * NEAR) {
            return;
        }
        Mine mine = manager.getData(MINE);
        boolean limp = insect.getVehicle() != null || insect.isParalysed() || insect.isDeadOrDying();
        if (limp && (mine == null || mine.out)) {
            return;
        }
        if (mine == null) {
            mine = new Mine();
            manager.setData(MINE, mine);
        }
        double size = insect.getDrawScale();
        double now = insect.tickCount + partialTick;
        if (!limp && looksAgain(insect, mine)) {
            mine.from = insect.blockPosition();
            place(placed, insect, plan, mine.from, 1.0F);
            mine.room.gather(insect.level(), insect, mine.from, placed, EYE * width / 16.0, LENGTH * width / 16.0,
                    LegStance.reach(width * size, rule) / 16.0 / size);
        }
        if (mine.out && mine.room.isEmpty()) {
            mine.stance.allOut(now);
            return;
        }
        place(placed, insect, plan, mine.from, partialTick);
        boolean wide = limp || insect.isStriking() || insect.isClampingOn() || insect.clampedLegLiving() >= 0;
        mine.out = frame(mine.stance, mine.room, placed, size, now, strideOf(manager, mine), wide, insect.lostLegs());
    }

    /**
     * Works out and bends the six legs as the bones are now.
     *
     * @param placed from the model's frame to the world
     * @param size how big it is drawn (1: a model pixel is a pixel of a block)
     * @param wide whether its legs are to go out at once (a fight)
     * @return whether every leg stands as the clip has it
     */
    public boolean frame(LegStance stance, SideRoom room, Matrix4f placed, double size, double now, double stride, boolean wide, int lost) {
        chain(body, bodyFrame);
        for (int i = 0; i < 6; i++) {
            if (!LostLegs.isGone(lost, i)) {
                legs[i].read(bodyFrame);
                put(ends, i, legs[i].at);
            }
        }
        double drawnWidth = width * size;
        double reach = LegStance.reach(drawnWidth, rule) / 16.0;
        stance.frame(now, width, stride, wide, lost, ends, rest, (leg, back) -> {
            // (where the body's line runs into the wall round a bend, the room nearer its middle)
            for (double nearer = 1.0; nearer >= 0.0; nearer -= 0.5) {
                if (room.look(placed, EYE * width / 16.0, back * nearer / 16.0, reach)) {
                    return LegStance.forRoom(room.left * 16.0, room.right * 16.0, leg % 2 == 0, drawnWidth, rule);
                }
            }
            return Double.NaN;
        });
        boolean out = true;
        boolean back = false;
        for (int i = 0; i < 6; i++) {
            if (LostLegs.isGone(lost, i)) {
                continue;
            }
            double s = stance.stance(i);
            double hop = stance.hop(i);
            out &= s > 0.999 && hop == 0.0;
            double x = ends[i * 3];
            double y = ends[i * 3 + 1];
            double z = ends[i * 3 + 2];
            double kept = LegStance.share(y, width);
            if (kept <= 0.0 || s > 0.999 && hop == 0.0) {
                continue;
            }
            if (!back) {
                bodyFrame.invert(bodyBack);
                back = true;
            }
            // Drawn in, the front feet stand a little farther forward and the hind feet farther back.
            double deep = Math.min(1.0, (1.0 - s) / DEEP);
            double spread = (i / 2 - 1) * rule.spread() / size * deep;
            double lower = i / 2 == 1 ? MIDDLE_LOWER * deep * Math.max(0.0, y) : 0.0;
            place.set((float) (x + x * (s - 1.0) * kept), (float) (y + (hop * width - lower) * kept), (float) (z + spread * kept)).div(16.0F);
            legs[i].bend(bodyBack, place);
        }
        return out;
    }

    private static void put(double[] to, int leg, Vector3f end) {
        to[leg * 3] = end.x * 16.0;
        to[leg * 3 + 1] = end.y * 16.0;
        to[leg * 3 + 2] = end.z * 16.0;
    }

    /** From the model's frame to a bone's own, root first (as {@link BoneFrames#chain}, into one matrix). */
    private static void chain(GeoBone bone, Matrix4f out) {
        if (bone.getParent() == null) {
            out.identity();
        } else {
            chain(bone.getParent(), out);
        }
        float px = bone.getPivotX() / 16.0F;
        float py = bone.getPivotY() / 16.0F;
        float pz = bone.getPivotZ() / 16.0F;
        out.translate(px - bone.getPosX() / 16.0F, py + bone.getPosY() / 16.0F, pz + bone.getPosZ() / 16.0F)
                .rotateZ(bone.getRotZ()).rotateY(bone.getRotY()).rotateX(bone.getRotX())
                .scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ()).translate(-px, -py, -pz);
    }

    /** From the model's frame to the world (counted from a block), as {@code AntRenderer} draws it (on a floor, a slope, a wall, a ceiling, an edge). */
    private static void place(Matrix4f out, AbstractAntEntity insect, @Nullable BodyPlans.Plan plan, BlockPos from,
            float partialTick) {
        float size = insect.getDrawScale();
        Vec3 edge = insect.getEdgeShift(partialTick);
        double x = Mth.lerp(partialTick, insect.xo, insect.getX()) - from.getX();
        double y = Mth.lerp(partialTick, insect.yo, insect.getY()) - from.getY();
        double z = Mth.lerp(partialTick, insect.zo, insect.getZ()) - from.getZ();
        if (edge != null) {
            x += edge.x;
            y += edge.y;
            z += edge.z;
        }
        out.translation((float) x, (float) y, (float) z).scale(size);
        if (!insect.isInWallPose()) {
            out.rotateY((180.0F - Mth.rotLerp(partialTick, insect.yBodyRotO, insect.yBodyRot)) * Mth.DEG_TO_RAD)
                    .rotateX(insect.getSlopePitch(partialTick) * Mth.DEG_TO_RAD)
                    .rotateZ(insect.getSlopeRoll(partialTick) * Mth.DEG_TO_RAD);
            return;
        }
        out.rotateY((180.0F - insect.getWallYaw(partialTick)) * Mth.DEG_TO_RAD);
        float tilt = insect.getBodyTilt(partialTick);
        if (edge == null) {
            BodyPlans.Climb climb = plan != null ? plan.climb() : BodyPlans.WORKER_CLIMB;
            float lift = (float) climb.liftFor(insect.getBbHeight(), size);
            float into = (float) climb.intoWallFor(insect.getBbWidth(), size);
            if (tilt <= 90.0F) {
                out.translate(0.0F, lift * tilt / 90.0F, -into * tilt / 90.0F);
            } else {
                float share = (tilt - 90.0F) / 90.0F;
                out.translate(0.0F, lift + (insect.getBbHeight() / size - lift) * share, -into * (1.0F - share));
            }
        }
        out.rotateX(tilt * Mth.DEG_TO_RAD).rotateY(insect.getBodyHeading(partialTick) * Mth.DEG_TO_RAD);
    }

    /** Whether the blocks beside it are to be gathered again: once a tick while it moves or turns, now and then while it does not. */
    private static boolean looksAgain(AbstractAntEntity insect, Mine mine) {
        int tick = insect.tickCount;
        int since = tick - mine.gatheredAt;
        if (since == 0) {
            return false;
        }
        float turned = insect.isInWallPose() ? insect.getBodyHeading(1.0F) + insect.getBodyTilt(1.0F) + insect.getWallYaw(1.0F)
                : insect.yBodyRot;
        if (since > 0 && since < LOOK_AGAIN && insect.getX() == mine.x && insect.getY() == mine.y && insect.getZ() == mine.z
                && turned == mine.turned) {
            return false;
        }
        mine.gatheredAt = tick;
        mine.x = insect.getX();
        mine.y = insect.getY();
        mine.z = insect.getZ();
        mine.turned = turned;
        return true;
    }

    /** How far it walks in one play of the walk its body plays now (model pixels), NaN if that is no walk. */
    private static double strideOf(AnimatableManager<?> manager, Mine mine) {
        AnimationController<?> player = manager.getAnimationControllers().get(AbstractAntEntity.BODY_PLAYER);
        Animation clip = player == null || player.getCurrentAnimation() == null ? null : player.getCurrentAnimation().animation();
        if (clip != mine.clip) {
            mine.clip = clip;
            mine.stride = clip == null ? Double.NaN : AntAnimationController.strideOf(clip);
        }
        return mine.stride;
    }
}
