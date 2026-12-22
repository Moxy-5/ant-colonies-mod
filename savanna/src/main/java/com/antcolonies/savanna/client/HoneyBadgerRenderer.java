package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.HoneyBadgerEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Draws the honey badger (2026-12-12): Neon's model in his coat at its own size. His death clips roll him onto his side, so
 * Minecraft's tip-over is off.
 */
public class HoneyBadgerRenderer extends BoneMeshRenderer<HoneyBadgerEntity> {
    public HoneyBadgerRenderer(EntityRendererProvider.Context context) {
        super(context, new HoneyBadgerModel());
        withScale(HoneyBadgerEntity.MODEL_SCALE);
        shadowRadius = 0.4F;
    }

    @Override
    protected float getDeathMaxRotation(HoneyBadgerEntity badger) {
        return 0;
    }
}
