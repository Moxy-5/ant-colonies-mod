package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.ScrubHareEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;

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

    /** Carried in an eagle's talons, it is drawn at his feet by his renderer, not where it is kept. */
    @Override
    public boolean shouldRender(ScrubHareEntity hare, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
        return !hare.carried() && super.shouldRender(hare, frustum, x, y, z);
    }

    @Override
    protected float getDeathMaxRotation(ScrubHareEntity hare) {
        return 0;
    }

    /**
     * A hare an eagle took lies dead while the eagle feeds (up to two minutes): drawn in its own coat, not in Minecraft's
     * red of a dying animal (meant for its last second).
     */
    @Override
    public int getPackedOverlay(ScrubHareEntity hare, float u, float partialTick) {
        return hare.taken() ? OverlayTexture.NO_OVERLAY : super.getPackedOverlay(hare, u, partialTick);
    }

        /** The shadow follows its own size (a leveret's is a leveret's). */
    @Override
    protected float getShadowRadius(ScrubHareEntity hare) {
        return super.getShadowRadius(hare) * hare.getScale();
    }
}
