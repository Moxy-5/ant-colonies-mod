package com.antcolonies.client;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.body.AntAnimationController;
import com.antcolonies.entity.body.BodyPlans;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * A hurt nestmate in an ant's jaws (2026-12-22): held by the waist, in front, head the way they go, on its back, the
 * gaster curled over it and the legs folded round it (its own {@code carried} clip). Real: a hurt Megaponera is carried
 * home and folds its legs and body up for it (Frank et al. 2017, "Saving the injured"). My picks: held by the waist, on
 * its back, head first.
 *
 * <p>It is drawn in the frame of the carrier's hold bone, so it turns with the carrier's neck and lies the same way in
 * the jaws on a floor, a slope, a wall and a ceiling. The clip's note {@code held <y> <z>} says which point of it (its
 * model's units) the jaws hold. The layer only notes the frame while the carrier is drawn; {@link AntRenderer} draws the
 * nestmate after it, as both may use the same model's bones.
 */
class HeldNestmate<T extends AbstractAntEntity> extends GeoRenderLayer<T> {
    /** The clip whose note says where the jaws hold it. */
    private static final String CLIP = "carried";
    private static final double[] NO_NOTE = {0.0, 0.0};

    private final Matrix4f pose = new Matrix4f();
    private final Matrix3f normal = new Matrix3f();
    private boolean seen;

    HeldNestmate(GeoRenderer<T> renderer) {
        super(renderer);
    }

    /** Before the carrier is drawn: no hold seen yet this frame. */
    void forget() {
        seen = false;
    }

    @Override
    public void renderForBone(PoseStack poseStack, T ant, GeoBone bone, RenderType renderType, MultiBufferSource bufferSource,
            VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        if (!ant.isVehicle() || !BodyPlans.isHoldBone(bone.getName())) {
            return;
        }
        pose.set(poseStack.last().pose()).translate(bone.getPivotX() / 16.0F, bone.getPivotY() / 16.0F, bone.getPivotZ() / 16.0F);
        normal.set(poseStack.last().normal());
        seen = true;
    }

    /**
     * Puts the pose where this hurt nestmate is to be drawn: the held point of it at the jaws, at its own size (the
     * carrier's, {@code width} and {@code height}, taken off). False if the jaws were not drawn this frame.
     */
    boolean toTheHold(PoseStack poseStack, float width, float height, AbstractAntEntity hurt, AntRenderer<?> its) {
        if (!seen) {
            return false;
        }
        poseStack.last().pose().set(pose);
        poseStack.last().normal().set(normal);
        poseStack.scale(1.0F / width, 1.0F / height, 1.0F / width);
        double[] at = heldAt(its, hurt);
        float size = hurt.getScale() / 16.0F;
        poseStack.translate(0.0, -at[0] * its.modelScaleHeight() * size, -at[1] * its.modelScaleWidth() * size);
        return true;
    }

    /** The point of it the jaws hold (up and back in its model), from its clip's note. */
    @SuppressWarnings("unchecked")
    private static double[] heldAt(AntRenderer<?> its, AbstractAntEntity hurt) {
        Animation clip = ((AntRenderer<AbstractAntEntity>) its).getGeoModel().getAnimation(hurt, CLIP);
        double @Nullable [] note = clip == null ? null : AntAnimationController.notesOf(clip, "held");
        return note != null && note.length == 2 ? note : NO_NOTE;
    }
}
