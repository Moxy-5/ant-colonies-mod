package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.SmallCreature;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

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

    /** Pinned to a place (the spider in its burrow), it is turned that place's way, never its body's. */
    @Override
    protected void applyRotations(T creature, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick,
            float nativeScale) {
        super.applyRotations(creature, poseStack, ageInTicks, creature.pinnedRoot() != null ? creature.pinnedYaw() : rotationYaw,
                partialTick, nativeScale);
    }

    @Override
    protected float getDeathMaxRotation(T creature) {
        return 0;
    }

    /** The shadow follows its own size. */
    @Override
    protected float getShadowRadius(T creature) {
        return super.getShadowRadius(creature) * creature.getScale();
    }
}
