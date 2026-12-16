package com.antcolonies.savanna.client;

import org.joml.Quaternionf;

import com.antcolonies.savanna.animal.CicadaEntity;
import com.antcolonies.savanna.animal.HoneyBeeEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the cicada ({@code docs/plans/singing-insects.md} step 2): see-through wings (Neon's card: drawn translucent), on the
 * bark turned as it clings there ({@link CicadaEntity#surface}), in the air along its heading; taking off it turns from the
 * one to the other, and landing back, as the hawk moth does.
 */
public class CicadaRenderer extends SmallCreatureRenderer<CicadaEntity> {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    public CicadaRenderer(EntityRendererProvider.Context context) {
        super(context, new SmallCreatureModel<>("cicada", CicadaEntity.COATS), CicadaEntity.MODEL_SCALE, 0.0F);
    }

    @Override
    public RenderType getRenderType(CicadaEntity cicada, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    /** How far it is turned from the bark's turn toward its flight's (0 sitting, 1 flying). */
    private static float airborne(CicadaEntity cicada, float partialTick) {
        float t = cicada.doingFor() + partialTick;
        return switch (cicada.doing()) {
            case CicadaEntity.TAKEOFF -> Mth.clamp((t - 8.0F) / 8.0F, 0.0F, 1.0F);
            case CicadaEntity.LAND -> 1.0F - Mth.clamp(t / 14.0F, 0.0F, 1.0F);
            case CicadaEntity.FLY -> 1.0F;
            default -> 0.0F;
        };
    }

    @Override
    protected void applyRotations(CicadaEntity cicada, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
        if (cicada.isDeadOrDying()) {
            super.applyRotations(cicada, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
            return;
        }
        Quaternionf air = HoneyBeeEntity.turnOf(HoneyBeeEntity.headAt(rotationYaw, 0), UP), surface = cicada.surface();
        float t = airborne(cicada, partialTick);
        t = t * t * (3 - 2 * t);
        poseStack.mulPose(t >= 1.0F || surface.lengthSquared() < 0.5F ? air : surface.slerp(air, t));
    }
}
