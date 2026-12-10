package com.antcolonies.savanna.client;

import org.joml.Quaternionf;

import com.antcolonies.savanna.animal.DeathsHeadHawkMothEntity;
import com.antcolonies.savanna.animal.HoneyBeeEntity;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the death's-head hawk moth (Neon's prey batch 2, {@code docs/plans/prey-batch-2-game.md} step 4): a small creature,
 * solid (Neon's card: its wings are solid boxes, no see-through), its two coats by {@link DeathsHeadHawkMothEntity#coat}. On
 * what it sits on it is turned as it clings there ({@link DeathsHeadHawkMothEntity#surface}: head up on bark, on a comb's
 * bees, head down coming out of a hollow, belly up under a crown's leaves, level on the ground); in the air along its
 * heading; taking off it turns from the one to the other over its takeoff, and landing back, as the honey bee does (under
 * leaves a roll about its length: the two turns share its head's way). Inside a hive's hollow it is not drawn; deep
 * in a tree hole (its day roost, the tree holes' plan step 5) it is drawn a little dimmer ({@link DeathsHeadHawkMothEntity#holeDim}).
 */
public class DeathsHeadHawkMothRenderer extends SmallCreatureRenderer<DeathsHeadHawkMothEntity> {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    public DeathsHeadHawkMothRenderer(EntityRendererProvider.Context context) {
        super(context, new SmallCreatureModel<>("deaths_head_hawk_moth", DeathsHeadHawkMothEntity.COATS), DeathsHeadHawkMothEntity.MODEL_SCALE,
                0.14F);
    }

    @Override
    public RenderType getRenderType(DeathsHeadHawkMothEntity moth, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    /** How far it is turned from its perch's turn toward its flight's (0 sitting, 1 flying). */
    static float airborne(DeathsHeadHawkMothEntity moth, float partialTick) {
        float t = moth.doingFor() + partialTick;
        byte d = moth.doing();
        if (d == DeathsHeadHawkMothEntity.TAKEOFF) {
            return Mth.clamp(t / 17.0F, 0.0F, 1.0F);
        }
        if (d == DeathsHeadHawkMothEntity.LAND) {
            return 1.0F - Mth.clamp(t / 16.0F, 0.0F, 1.0F);
        }
        return DeathsHeadHawkMothEntity.airDoing(d) ? 1.0F : 0.0F;
    }

    @Override
    protected void applyRotations(DeathsHeadHawkMothEntity moth, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick,
            float nativeScale) {
        if (moth.isDeadOrDying()) {
            super.applyRotations(moth, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
            return;
        }
        Quaternionf air = HoneyBeeEntity.turnOf(HoneyBeeEntity.headAt(rotationYaw, 0), UP);
        float t = airborne(moth, partialTick);
        t = t * t * (3 - 2 * t);
        Quaternionf surface = moth.surface();
        poseStack.mulPose(t >= 1.0F || surface.lengthSquared() < 0.5F ? air : surface.slerp(air, t));
    }

    /** Deep in a tree hole it is lit a few levels darker (the dark inside the trunk). */
    @Override
    protected int getSkyLightLevel(DeathsHeadHawkMothEntity moth, BlockPos pos) {
        return Math.max(0, super.getSkyLightLevel(moth, pos) - moth.holeDim());
    }

    @Override
    protected int getBlockLightLevel(DeathsHeadHawkMothEntity moth, BlockPos pos) {
        return Math.max(0, super.getBlockLightLevel(moth, pos) - moth.holeDim());
    }

    /** Gone into a hive's hollow, it is not drawn. */
    @Override
    public boolean shouldRender(DeathsHeadHawkMothEntity moth, Frustum frustum, double x, double y, double z) {
        return !moth.isInvisible() && super.shouldRender(moth, frustum, x, y, z);
    }
}
