package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.VultureEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the vulture (2026-12-21): Neon's model in its coat. Its death clips lay it down, so Minecraft's tip-over is off. */
public class VultureRenderer extends BoneMeshRenderer<VultureEntity> {
    public VultureRenderer(EntityRendererProvider.Context context) {
        super(context, new VultureModel());
        withScale(VultureEntity.MODEL_SCALE);
        shadowRadius = 0.4F;
    }

    @Override
    protected float getDeathMaxRotation(VultureEntity vulture) {
        return 0;
    }
}
