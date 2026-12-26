package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.GemsbokEntity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Renders the Gemsbok (Bull, Cow, and Calf) at its sculpted 1.0 scale. Vanilla death tipping is disabled
 * because {@code animation.gemsbok.death} lays the animal on its side cleanly.
 */
public class GemsbokRenderer extends BoneMeshRenderer<GemsbokEntity> {
    public GemsbokRenderer(EntityRendererProvider.Context context) {
        super(context, new GemsbokModel());
        withScale(GemsbokEntity.MODEL_SCALE);
        shadowRadius = 0.65F;
    }

    /** Each model is drawn at the gemsbok's size over the model's own share (the calf's small model is made at a calf's size). */
    @Override
    protected void draw(GemsbokEntity gemsbok, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        withScale((float) (GemsbokEntity.MODEL_SCALE / gemsbok.look().share) * gemsbok.duet().fit(partialTick));
        super.draw(gemsbok, yaw, partialTick, poseStack, buffers, packedLight);
    }

    /** Dying, it comes to lie on the ground, not in it ({@link LyingBody}). */
    @Override
    protected void applyRotations(GemsbokEntity gemsbok, com.mojang.blaze3d.vertex.PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick,
            float nativeScale) {
        super.applyRotations(gemsbok, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
        LyingBody.fall(poseStack, gemsbok, gemsbok.look().model, partialTick);
    }

    @Override
    protected float getDeathMaxRotation(GemsbokEntity gemsbok) {
        return 0;
    }

    @Override
    protected float getShadowRadius(GemsbokEntity gemsbok) {
        return 0.65F * gemsbok.getScale();
    }
}
