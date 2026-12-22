package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.AfricanElephantEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the African elephant (2026-12-21): each of Neon's models at its own size. Its death clip lays it on its side, so Minecraft's tip-over is off. */
public class AfricanElephantRenderer extends BoneMeshRenderer<AfricanElephantEntity> {
    public AfricanElephantRenderer(EntityRendererProvider.Context context) {
        super(context, new AfricanElephantModel());
        shadowRadius = 1.8F;
    }

    /** The calf's small model is made at a calf's size, so it is drawn at the elephant's size over the model's own share. */
    @Override
    protected void draw(AfricanElephantEntity elephant, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        withScale(1.0F / elephant.look().share);
        super.draw(elephant, yaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    protected float getDeathMaxRotation(AfricanElephantEntity elephant) {
        return 0;
    }

    @Override
    protected float getShadowRadius(AfricanElephantEntity elephant) {
        return super.getShadowRadius(elephant) * elephant.getScale();
    }
}
