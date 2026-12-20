package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.GemsbokEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Renders the Gemsbok (Bull, Cow, and Calf) at its sculpted 1.0 scale. Vanilla death tipping is disabled
 * because {@code animation.gemsbok.death} lays the animal on its side cleanly.
 */
public class GemsbokRenderer extends BoneMeshRenderer<GemsbokEntity> {
    public GemsbokRenderer(EntityRendererProvider.Context context) {
        super(context, new GemsbokModel());
        withScale(GemsbokEntity.MODEL_SCALE);
        shadowRadius = 0.65F;
    }

    @Override
    protected float getDeathMaxRotation(GemsbokEntity gemsbok) {
        return 0;
    }

    @Override
    protected float getShadowRadius(GemsbokEntity gemsbok) {
        return gemsbok.isCalf() ? 0.42F : 0.65F;
    }
}
