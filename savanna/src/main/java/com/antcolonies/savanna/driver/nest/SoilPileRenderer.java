package com.antcolonies.savanna.driver.nest;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Draws a {@link SoilPile}. (Step 0: a small flat block; the digging session's.) */
public class SoilPileRenderer extends EntityRenderer<SoilPile> {
    public SoilPileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SoilPile pile, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float wide = 0.3F * pile.size();
        pose.pushPose();
        pose.translate(-wide / 2, 0.0, -wide / 2);
        pose.scale(wide, wide * 0.5F, wide);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(pile.look(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(SoilPile pile) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
