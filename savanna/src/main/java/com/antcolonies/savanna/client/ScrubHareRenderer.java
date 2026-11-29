package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.ScrubHareEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Draws the scrub hare (2026-11-28): its one model and coat, at its real size. Its death clip rolls it onto its side, so
 * Minecraft's tip-over is off.
 */
public class ScrubHareRenderer extends BoneMeshRenderer<ScrubHareEntity> {
    public ScrubHareRenderer(EntityRendererProvider.Context context) {
        super(context, new ScrubHareModel());
        withScale(ScrubHareEntity.MODEL_SCALE);
        shadowRadius = 0.22F;
    }

    @Override
    protected float getDeathMaxRotation(ScrubHareEntity hare) {
        return 0;
    }

    /** The shadow follows its own size (a leveret's is a leveret's). */
    @Override
    protected float getShadowRadius(ScrubHareEntity hare) {
        return super.getShadowRadius(hare) * hare.getScale();
    }
}
