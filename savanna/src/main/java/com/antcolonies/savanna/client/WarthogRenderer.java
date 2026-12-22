package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Draws the warthog (2026-12-03): its look's model and coat ({@link WarthogModel}), each model drawn at the warthog's size
 * times {@link WarthogEntity#MODEL_SCALE} over its own share of a boar ({@link WarthogEntity.Look#share}: a piglet's small
 * model is made at a piglet's size, so a newborn, 0.36 of a boar, is drawn at its model's own size), with mud on its hide
 * when it has wallowed (the shared mud coat, drawn from its step masks: patches growing from its hooves up, 2026-12-03).
 * Its death clip rolls it onto its side, so Minecraft's tip-over is off.
 */
public class WarthogRenderer extends BoneMeshRenderer<WarthogEntity> {
    public WarthogRenderer(EntityRendererProvider.Context context) {
        super(context, new WarthogModel());
        addRenderLayer(new com.antcolonies.client.MudCoatLayer<>(this));
        withScale(WarthogEntity.MODEL_SCALE);
        shadowRadius = 0.45F * WarthogEntity.MODEL_SCALE;
    }

    @Override
    protected void draw(WarthogEntity warthog, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        withScale((float) (WarthogEntity.MODEL_SCALE / warthog.look().share));
        super.draw(warthog, yaw, partialTick, poseStack, buffers, packedLight);
    }

    /** In its burrow's mouth each part is lit where it is: it comes out of the dark head first (step 2, part B). */
    @Override
    protected boolean litPartByPart(WarthogEntity warthog) {
        return warthog.den() != com.antcolonies.savanna.animal.WarthogDen.OUT;
    }

    /**
     * On the burrow's slopes its body lies along the floor (its tilt, nose up, about its middle): it goes down the trench
     * and tunnel nose down and backs down them nose up.
     */
    @Override
    protected void applyRotations(WarthogEntity warthog, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick,
            float nativeScale) {
        super.applyRotations(warthog, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
        LyingBody.fall(poseStack, warthog, warthog.look().model, partialTick);       // (dying: onto the ground, not into it)
        float tilt = net.minecraft.util.Mth.lerp(partialTick, warthog.tiltO, warthog.tilt);
        if (Math.abs(tilt) > 0.01F) {
            float middle = warthog.getBbHeight() * 0.5F;
            poseStack.translate(0.0F, middle, 0.0F);
            poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(tilt));
            poseStack.translate(0.0F, -middle, 0.0F);
        }
    }

    @Override
    protected float getDeathMaxRotation(WarthogEntity warthog) {
        return 0;
    }

    /** The shadow follows its own size (a piglet's is a piglet's). */
    @Override
    protected float getShadowRadius(WarthogEntity warthog) {
        return super.getShadowRadius(warthog) * warthog.getScale();
    }
}
