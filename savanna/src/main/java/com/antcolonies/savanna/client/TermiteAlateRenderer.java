package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.species.SpeciesBodies;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Adult body shares the nursery palette; the long thorax-attached folded wings distinguish it at play scale. */
public final class TermiteAlateRenderer extends EntityRenderer<TermiteAlateEntity> {
    private final ModelPart model;

    public TermiteAlateRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = context.bakeLayer(TermiteNymphRenderer.LAYER);
    }

    @Override
    public void render(TermiteAlateEntity insect, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180F - yaw));
        float scale = 1.12F * SavannaEntities.TERMITE_SIZE;
        pose.scale(scale, scale, scale);
        var skin = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(insect)));
        model.getChild("nymph").render(pose, skin, light, OverlayTexture.NO_OVERLAY, 0xffbc9575);
        switch (insect.adultLook()) {
            case FOLDED -> model.getChild("folded_wings").render(pose, skin, light, OverlayTexture.NO_OVERLAY, 0xffdbbe9d);
            case AIRBORNE -> {
                var wings = buffers.getBuffer(RenderType.entityTranslucent(getTextureLocation(insect)));
                var left = model.getChild("flight_wing_left");
                var right = model.getChild("flight_wing_right");
                float swing = (float) Math.sin((insect.tickCount + partialTick) * 1.85) * .36F;
                left.zRot = .15F + swing;
                right.zRot = -.15F - swing;
                left.yRot = -.34F;
                right.yRot = .34F;
                left.render(pose, wings, light, OverlayTexture.NO_OVERLAY, 0xc6e4caab);
                right.render(pose, wings, light, OverlayTexture.NO_OVERLAY, 0xc6e4caab);
            }
            case SHED, SETTLED, UNRESOLVED -> { } // No reappearing wings, second body, or item credit.
        }
        pose.popPose();
        super.render(insect, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(TermiteAlateEntity insect) {
        return SpeciesBodies.of(SavannaSpecies.MACROTERMES).youngLook();
    }
}
