package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.MartialEagleChickEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Draws a martial eagle chick (2026-11-30): at half its model's size, as the grown eagle, the hatchling
 * {@link MartialEagleChickEntity#HATCHLING_DRAWN} times bigger so it meets the brancher when it changes.
 */
public class MartialEagleChickRenderer extends BoneMeshRenderer<MartialEagleChickEntity> {
    public MartialEagleChickRenderer(EntityRendererProvider.Context context) {
        super(context, new MartialEagleChickModel());
        withScale(MartialEagleChickEntity.MODEL_SCALE);
        shadowRadius = 0.2F;
    }

    @Override
    protected void draw(MartialEagleChickEntity chick, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        float s = MartialEagleChickEntity.MODEL_SCALE * (chick.brancher() ? 1.0F : MartialEagleChickEntity.HATCHLING_DRAWN);
        withScale(s);
        super.draw(chick, yaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    protected float getShadowRadius(MartialEagleChickEntity chick) {
        return super.getShadowRadius(chick) * chick.getScale();
    }
}
