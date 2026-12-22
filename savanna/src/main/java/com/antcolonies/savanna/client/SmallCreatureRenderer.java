package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.SmallCreature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Draws a small creature (2026-12-03: the King Baboon spider and the three prey insects): its model at its kind's drawn
 * scale times its own size, with a small shadow under it. Its death clip lays it down itself, so Minecraft's tip-over is
 * off.
 */
public class SmallCreatureRenderer<T extends SmallCreature> extends BoneMeshRenderer<T> {
    public SmallCreatureRenderer(EntityRendererProvider.Context context, SmallCreatureModel<T> model, float modelScale, float shadow) {
        super(context, model);
        withScale(modelScale);
        shadowRadius = shadow;
    }

    /**
     * Pinned to a place (the spider in its burrow), it is turned that place's way, never its body's. Up a plant (a cricket
     * climbing its bush, {@code animal/BushClimb}) its body is pitched to its climb's slope about its feet, the middle of
     * its box's floor (on a line's point).
     */
    @Override
    protected void applyRotations(T creature, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick,
            float nativeScale) {
        super.applyRotations(creature, poseStack, ageInTicks, creature.pinnedRoot() != null ? creature.pinnedYaw() : rotationYaw,
                partialTick, nativeScale);
        float pitch = creature.drawnPitch(partialTick);
        if (pitch != 0.0F) {
            poseStack.mulPose(Axis.XP.rotationDegrees(PITCH_SIGN * pitch));
        }
    }

    /** Which way round a nose-up slope turns the model about its x axis (GeckoLib's models face -z once turned). */
    private static final float PITCH_SIGN = 1.0F;

    @Override
    protected float getDeathMaxRotation(T creature) {
        return 0;
    }

    /** Held in a hunter's jaws it is drawn there by the hunter's renderer, never on its own. */
    @Override
    public boolean shouldRender(T creature, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
        return !creature.held() && super.shouldRender(creature, frustum, x, y, z);
    }

    /** Killed and held, no red: it is prey, not a hurt animal. */
    @Override
    public int getPackedOverlay(T creature, float u, float partialTick) {
        return creature.held() ? net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY : super.getPackedOverlay(creature, u, partialTick);
    }

    /**
     * The shadow follows its own size; up a plant (a cricket hidden in its bush) it throws none onto the ground under the
     * leaves (the first film, 2026-12-09: a round shadow under each bush gave the hidden crickets away).
     */
    @Override
    protected float getShadowRadius(T creature) {
        return creature.onPlant() || creature.blendingIn() ? 0.0F : super.getShadowRadius(creature) * creature.getScale();
    }

    /** New to sight, it is drawn once its first clip has blended in from the model's rest pose ({@link SmallCreature#blendingIn}). */
    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
            int colour) {
        if (animatable == null || !animatable.blendingIn()) {
            super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, colour);
        }
    }
}
