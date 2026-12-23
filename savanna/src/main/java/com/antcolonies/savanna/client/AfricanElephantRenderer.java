package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.AfricanElephantEntity;
import com.antcolonies.savanna.client.trunk.TrunkPlay;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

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
        ItemStack carried = elephant.carried();
        Vec3 at = carried.isEmpty() ? null : TrunkPlay.of(elephant).holds(elephant);
        if (at != null) {
            Vec3 off = at.subtract(elephant.getPosition(partialTick)), way = TrunkPlay.of(elephant).holdsWay();
            poseStack.pushPose();
            poseStack.translate(off.x, off.y, off.z);
            // seen from its side, and turning with the tip that holds it
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F - Mth.rotLerp(partialTick, elephant.yBodyRotO, elephant.yBodyRot)));
            poseStack.mulPose(Axis.ZP.rotation((float) Math.asin(Mth.clamp(way.y, -1.0, 1.0))));
            poseStack.scale(0.5F, 0.5F, 0.5F);
            Minecraft.getInstance().getItemRenderer().renderStatic(carried, ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, buffers, elephant.level(), elephant.getId());
            poseStack.popPose();
        }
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
