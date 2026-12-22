package com.antcolonies.savanna.client.bee;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.antcolonies.savanna.SavannaMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Neon's honey bee worker ({@code geo/entity/honey_bee.geo.json}) as ready-made faces, in blocks, standing at 0 0 0 at
 * the card's scale: what the hive's still wall ({@link BeeWall}) and its moving bees ({@link BeeBatch}) are drawn from,
 * so neither works a bone out while drawing (2026-12-07; taken out of the measuring bench, {@code docs/research/
 * bee-cost.md}; the plan {@code docs/plans/honey-bees-game.md}). The sting and the pollen loads are left out, as the
 * card says for every wall and swarm bee.
 *
 * <p>A pose's faces come in three lots: the {@code body} (every box but legs and wings, the thin cards with it), the
 * {@code legs} thickest box first, so the batch can stop at the first leg too thin to see ({@link #legsShown}), and the
 * {@code wings}, which are drawn see-through in their own pass.
 *
 * <p>Each face is {@link #FACE} numbers: its normal (3), 1 if its box is a whole box and 0 for a thin card (a card is
 * seen from both sides, so it is never left out for facing away), then four corners of x y z u v.
 */
public final class BeeFaces {
    public static final ResourceLocation GEO = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/honey_bee.geo.json");
    public static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/honey_bee.animation.json");
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/honey_bee.png");
    /** The same picture in the block atlas ({@code assets/minecraft/atlases/blocks.json}), for bees in a chunk's picture. */
    public static final ResourceLocation SPRITE = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "entity/honey_bee");
    /** The card's scale: a model pixel is 0.008875 blocks, the worker 0.23 blocks long. */
    public static final float SCALE = 0.142F;
    public static final int FACE = 24;
    private static final Set<String> HIDDEN = Set.of("stinger", "pollen_l", "pollen_r");
    private static final Set<String> FAR = Set.of("body", "head", "abdomen_1", "abdomen_2", "abdomen_3");
    private static final float[] NONE = new float[0];

    /** A change to a bone before its boxes are read: the wings swung out to fly, a clip's pose for the legs. */
    public interface Pose {
        /** The stack stands at the bone (its own turn already in); turn it about the bone's pivot. */
        void bend(PoseStack stack, GeoBone bone);
    }

    /** No change: the model as it stands. */
    public static final Pose AS_MADE = (stack, bone) -> { };

    /** Flying wings: swung out from the back, then {@code up} degrees up (negative: down). The fly cloud's way. */
    public static Pose wingsOut(float up) {
        return (stack, bone) -> {
            String name = bone.getName();
            if (name.startsWith("wing")) {
                int side = name.endsWith("_l") ? 1 : -1;
                RenderUtil.translateToPivotPoint(stack, bone);
                stack.mulPose(Axis.YP.rotationDegrees(-side * 70));
                stack.mulPose(Axis.ZP.rotationDegrees(side * up));
                RenderUtil.translateAwayFromPivotPoint(stack, bone);
            }
        };
    }

    public final float[] body, legs, wings;
    /** For each face of {@link #legs}, how wide its box is in blocks (its middle side), widest first. */
    public final float[] legWidth;

    private BeeFaces(float[] body, float[] legs, float[] legWidth, float[] wings) {
        this.body = body;
        this.legs = legs;
        this.legWidth = legWidth;
        this.wings = wings;
    }

    /** The model's faces in a pose. */
    public static BeeFaces of(BakedGeoModel model, Pose pose) {
        return read(model, pose, false, Set.of());
    }

    /** The card's far look: the head, thorax and abdomen only, no legs and no wings. */
    public static BeeFaces farLook(BakedGeoModel model) {
        return read(model, AS_MADE, true, Set.of());
    }

    private record Box(float width, List<float[]> faces) {
    }

    /**
     * The model's faces; the bones named in {@code live} read as they stand now, the others at the rest GeckoLib saved
     * (the last real bee drawn leaves every bone in its own pose, review R15-9).
     */
    private static BeeFaces read(BakedGeoModel model, Pose pose, boolean far, Set<String> live) {
        List<float[]> body = new ArrayList<>(), wings = new ArrayList<>();
        List<Box> legs = new ArrayList<>();
        PoseStack stack = new PoseStack();
        stack.scale(SCALE, SCALE, SCALE);
        for (GeoBone bone : model.topLevelBones()) {
            walk(stack, bone, pose, far, live, body, legs, wings);
        }
        legs.sort(Comparator.comparingDouble((Box box) -> box.width).reversed());
        List<float[]> legFaces = new ArrayList<>();
        for (Box box : legs) {
            legFaces.addAll(box.faces);
        }
        float[] widths = new float[legFaces.size()];
        int at = 0;
        for (Box box : legs) {
            for (int i = 0; i < box.faces.size(); i++) {
                widths[at++] = box.width;
            }
        }
        return new BeeFaces(flat(body), flat(legFaces), widths, flat(wings));
    }

    private static float[] flat(List<float[]> faces) {
        if (faces.isEmpty()) {
            return NONE;
        }
        float[] mesh = new float[faces.size() * FACE];
        for (int i = 0; i < faces.size(); i++) {
            System.arraycopy(faces.get(i), 0, mesh, i * FACE, FACE);
        }
        return mesh;
    }

    /** A bone's own place and turn put on the stack ({@code RenderUtil.prepMatrixForBone}), read from its saved rest. */
    private static void atRest(PoseStack stack, GeoBone bone) {
        BoneSnapshot rest = bone.getInitialSnapshot();
        if (rest == null) {
            RenderUtil.prepMatrixForBone(stack, bone);      // no real bee drawn yet: it stands at its rest
            return;
        }
        stack.translate(-rest.getOffsetX() / 16.0F, rest.getOffsetY() / 16.0F, rest.getOffsetZ() / 16.0F);
        RenderUtil.translateToPivotPoint(stack, bone);
        stack.mulPose(Axis.ZP.rotation(rest.getRotZ()));
        stack.mulPose(Axis.YP.rotation(rest.getRotY()));
        stack.mulPose(Axis.XP.rotation(rest.getRotX()));
        stack.scale(rest.getScaleX(), rest.getScaleY(), rest.getScaleZ());
        RenderUtil.translateAwayFromPivotPoint(stack, bone);
    }

    private static void walk(PoseStack stack, GeoBone bone, Pose pose, boolean far, Set<String> live, List<float[]> body, List<Box> legs,
            List<float[]> wings) {
        String name = bone.getName();
        if (HIDDEN.contains(name)) {
            return;
        }
        boolean wing = name.startsWith("wing"), leg = name.startsWith("leg_");
        stack.pushPose();
        if (live.contains(name)) {
            RenderUtil.prepMatrixForBone(stack, bone);
        } else {
            atRest(stack, bone);
        }
        pose.bend(stack, bone);
        if (far ? FAR.contains(name) : true) {
            for (GeoCube cube : bone.getCubes()) {
                stack.pushPose();
                RenderUtil.translateToPivotPoint(stack, cube);
                RenderUtil.rotateMatrixAroundCube(stack, cube);
                RenderUtil.translateAwayFromPivotPoint(stack, cube);
                Matrix4f place = stack.last().pose();
                Matrix3f normals = stack.last().normal();
                float a = (float) Math.abs(cube.size().x()), b = (float) Math.abs(cube.size().y()), c = (float) Math.abs(cube.size().z());
                boolean whole = Math.min(a, Math.min(b, c)) >= 0.25F;
                List<float[]> faces = new ArrayList<>(6);
                for (GeoQuad quad : cube.quads()) {
                    if (quad == null) {
                        continue;
                    }
                    float[] face = new float[FACE];
                    Vector3f n = normals.transform(new Vector3f(quad.normal())).normalize();
                    face[0] = n.x();
                    face[1] = n.y();
                    face[2] = n.z();
                    face[3] = whole ? 1 : 0;
                    GeoVertex[] corners = quad.vertices();
                    for (int v = 0; v < 4; v++) {
                        Vector3f p = place.transformPosition(new Vector3f(corners[v].position()));
                        face[4 + v * 5] = p.x();
                        face[5 + v * 5] = p.y();
                        face[6 + v * 5] = p.z();
                        face[7 + v * 5] = corners[v].texU();
                        face[8 + v * 5] = corners[v].texV();
                    }
                    faces.add(face);
                }
                if (wing) {
                    wings.addAll(faces);
                } else if (leg) {
                    // a leg's width is its box's middle side (the longest is its length), in blocks
                    float middle = a + b + c - Math.max(a, Math.max(b, c)) - Math.min(a, Math.min(b, c));
                    legs.add(new Box(middle / 16.0F * SCALE, faces));
                } else {
                    body.addAll(faces);
                }
                stack.popPose();
            }
        }
        for (GeoBone child : bone.getChildBones()) {
            walk(stack, child, pose, far, live, body, legs, wings);
        }
        stack.popPose();
    }

    /**
     * How much of {@link #legs} to draw (an index into it) when a box under {@code thinnest} blocks wide is under one
     * pixel on the screen: the legs' boxes at least that wide, the thickest first.
     */
    public int legsShown(float thinnest) {
        int faces = 0;
        while (faces < legWidth.length && legWidth[faces] >= thinnest) {
            faces++;
        }
        return faces * FACE;
    }

    /** Faces in all three lots. */
    public int faces() {
        return (body.length + legs.length + wings.length) / FACE;
    }

    // ---------------------------------------------------------------- the worker's ready poses

    // ---------------------------------------------------------------- a clip's pose

    /**
     * The model's faces in a moment of one of Neon's clips, every bone the clip moves set as GeckoLib plays it (its
     * turn and move added to the bone's rest, read from GeckoLib's own baked clip, linear between keys: the bee's clips
     * are keyed every half tick), then set back as they were (the model is the one every real bee is drawn from).
     * On the render thread.
     */
    public static synchronized BeeFaces ofClip(BakedGeoModel model, Animation clip, double tick) {
        List<Runnable> undo = new ArrayList<>();
        Set<String> moved = new HashSet<>();
        try {
            for (BoneAnimation anim : clip.boneAnimations()) {
                GeoBone bone = model.getBone(anim.boneName()).orElse(null);
                if (bone == null) {
                    continue;
                }
                float rx = bone.getRotX(), ry = bone.getRotY(), rz = bone.getRotZ(), px = bone.getPosX(), py = bone.getPosY(),
                        pz = bone.getPosZ(), sx = bone.getScaleX(), sy = bone.getScaleY(), sz = bone.getScaleZ();
                boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
                undo.add(() -> {
                    bone.setRotX(rx);
                    bone.setRotY(ry);
                    bone.setRotZ(rz);
                    bone.setPosX(px);
                    bone.setPosY(py);
                    bone.setPosZ(pz);
                    bone.setScaleX(sx);
                    bone.setScaleY(sy);
                    bone.setScaleZ(sz);
                    if (!marked) {
                        bone.resetStateChanges();
                    }
                });
                if (bone.getInitialSnapshot() == null) {
                    bone.saveInitialSnapshot();     // no real bee drawn yet: GeckoLib has not saved its rest (BUGS 610)
                }
                BoneSnapshot rest = bone.getInitialSnapshot();
                moved.add(bone.getName());
                KeyframeStack<Keyframe<MathValue>> r = anim.rotationKeyFrames(), p = anim.positionKeyFrames(), s = anim.scaleKeyFrames();
                if (any(r)) {
                    bone.setRotX((float) at(r.xKeyframes(), tick, 0) + rest.getRotX());
                    bone.setRotY((float) at(r.yKeyframes(), tick, 0) + rest.getRotY());
                    bone.setRotZ((float) at(r.zKeyframes(), tick, 0) + rest.getRotZ());
                }
                if (any(p)) {
                    bone.setPosX((float) at(p.xKeyframes(), tick, 0) + rest.getOffsetX());
                    bone.setPosY((float) at(p.yKeyframes(), tick, 0) + rest.getOffsetY());
                    bone.setPosZ((float) at(p.zKeyframes(), tick, 0) + rest.getOffsetZ());
                }
                if (any(s)) {
                    bone.setScaleX((float) at(s.xKeyframes(), tick, 1));
                    bone.setScaleY((float) at(s.yKeyframes(), tick, 1));
                    bone.setScaleZ((float) at(s.zKeyframes(), tick, 1));
                }
            }
            return read(model, AS_MADE, false, moved);
        } finally {
            for (int i = undo.size() - 1; i >= 0; i--) {
                undo.get(i).run();
            }
        }
    }

    private static boolean any(KeyframeStack<Keyframe<MathValue>> stack) {
        return !stack.xKeyframes().isEmpty() || !stack.yKeyframes().isEmpty() || !stack.zKeyframes().isEmpty();
    }

    /** One axis of a clip at a tick: the key it falls in, linear from its start to its end; past the last, the last. */
    private static double at(List<Keyframe<MathValue>> keys, double tick, double none) {
        if (keys.isEmpty()) {
            return none;
        }
        double from = 0;
        for (Keyframe<MathValue> key : keys) {
            if (tick <= from + key.length()) {
                double f = key.length() <= 0 ? 1 : (tick - from) / key.length();
                return key.startValue().get() + (key.endValue().get() - key.startValue().get()) * f;
            }
            from += key.length();
        }
        return keys.get(keys.size() - 1).endValue().get();
    }

    private static BeeFaces[] walk;
    /** The model {@link #walk} and the ready poses were made from: made again once GeckoLib holds another (a reload). */
    private static BakedGeoModel walkOf, readyOf;

    /**
     * A crawling wall bee's walk (the bees' plan, stage 4, part D): Neon's {@code walk} clip baked a tick apart, its
     * pose {@code i} of {@link #walkPoses}; null before GeckoLib has read the bee's model and clips. On the render thread.
     */
    public static synchronized BeeFaces walk(int i) {
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(GEO);
        if (walk == null || (model != null && model != walkOf)) {
            var clips = GeckoLibCache.getBakedAnimations().get(ANIMATIONS);
            Animation clip = clips == null ? null : clips.getAnimation("walk");
            if (model == null || clip == null) {
                return null;
            }
            BeeFaces[] poses = new BeeFaces[Math.max(1, (int) Math.round(clip.length()))];
            for (int k = 0; k < poses.length; k++) {
                poses[k] = ofClip(model, clip, k);
            }
            walk = poses;
            walkOf = model;
        }
        return walk[Math.floorMod(i, walk.length)];
    }

    /** How many poses the walk has (a tick each); 0 before it is baked. */
    public static synchronized int walkPoses() {
        return walk == null ? 0 : walk.length;
    }

    private static BeeFaces rest, wingsUp, wingsDown, farLook;

    /**
     * Whether the worker's model is loaded and its poses are made. Never true before GeckoLib has read the models, and
     * never false again after: the game's resources loaded again, the old poses stay till GeckoLib holds the new model,
     * then new ones take their place. (They were emptied while the models were still being read, in the background: a
     * frame under way could find no pose and crash, and new ones were made of the old model, reviews R20-58 and R15-9.)
     */
    public static synchronized boolean ready() {
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(GEO);
        if (rest != null && (model == null || model == readyOf)) {
            return true;
        }
        if (model == null) {
            return false;
        }
        rest = of(model, AS_MADE);
        wingsUp = of(model, wingsOut(40));
        wingsDown = of(model, wingsOut(-22));
        farLook = farLook(model);
        readyOf = model;
        return true;
    }

    /** Sitting, the wings folded over the back: a wall bee. Call {@link #ready} first. */
    public static BeeFaces rest() {
        return rest;
    }

    /** The two flying poses the card asks for, the wings up and down; a flying bee takes them in turn. */
    public static BeeFaces wingsUp() {
        return wingsUp;
    }

    public static BeeFaces wingsDown() {
        return wingsDown;
    }

    public static BeeFaces farLook() {
        return farLook;
    }
}
