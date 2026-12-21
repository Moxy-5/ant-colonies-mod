package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.SpottedHyenaEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the spotted hyena (2026-12-21): Neon's model in its coat, a cub at its size. Its death clip lays it on its side, so Minecraft's tip-over is off. */
public class SpottedHyenaRenderer extends BoneMeshRenderer<SpottedHyenaEntity> {
    public SpottedHyenaRenderer(EntityRendererProvider.Context context) {
        super(context, new SpottedHyenaModel());
        withScale(SpottedHyenaEntity.MODEL_SCALE);
        shadowRadius = 0.5F;
    }

    @Override
    protected float getDeathMaxRotation(SpottedHyenaEntity hyena) {
        return 0;
    }

    /** The shadow follows its own size (a cub's is a cub's). */
    @Override
    protected float getShadowRadius(SpottedHyenaEntity hyena) {
        return super.getShadowRadius(hyena) * hyena.getScale();
    }
}
