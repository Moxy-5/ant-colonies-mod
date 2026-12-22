package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.ImpalaEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Draws the impala (2026-12-04): its look's model and coat ({@link ImpalaModel}), each model drawn at the impala's size
 * times {@link ImpalaEntity#MODEL_SCALE} over its own share ({@link ImpalaEntity.Look#share}: the fawn's small model is
 * made at a fawn's size, so a newborn is drawn at its model's own size). Its death clip lays it on its side, so
 * Minecraft's tip-over is off.
 */
public class ImpalaRenderer extends BoneMeshRenderer<ImpalaEntity> {
    public ImpalaRenderer(EntityRendererProvider.Context context) {
        super(context, new ImpalaModel());
        withScale(ImpalaEntity.MODEL_SCALE);
        shadowRadius = 0.45F;
    }

    @Override
    protected void draw(ImpalaEntity impala, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        withScale((float) (ImpalaEntity.MODEL_SCALE / impala.look().share));
        super.draw(impala, yaw, partialTick, poseStack, buffers, packedLight);
    }

    /** Dying, it comes to lie on the ground, not in it ({@link LyingBody}). */
    @Override
    protected void applyRotations(ImpalaEntity impala, com.mojang.blaze3d.vertex.PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick,
            float nativeScale) {
        super.applyRotations(impala, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
        LyingBody.fall(poseStack, impala, impala.look().model, partialTick);
    }

    @Override
    protected float getDeathMaxRotation(ImpalaEntity impala) {
        return 0;
    }

    /** The shadow follows its own size (a fawn's is a fawn's). */
    @Override
    protected float getShadowRadius(ImpalaEntity impala) {
        return super.getShadowRadius(impala) * impala.getScale() / (float) impala.look().share;
    }
}
