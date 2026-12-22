package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.LeopardTortoiseEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Draws the leopard tortoise (2026-12-10): Neon's one model and coat at {@link LeopardTortoiseEntity#MODEL_SCALE} of the
 * model's size times its own size. Its death clip tilts it over itself, so Minecraft's tip-over is off.
 */
public class LeopardTortoiseRenderer extends BoneMeshRenderer<LeopardTortoiseEntity> {
    public LeopardTortoiseRenderer(EntityRendererProvider.Context context) {
        super(context, new LeopardTortoiseModel());
        withScale(LeopardTortoiseEntity.MODEL_SCALE);
        shadowRadius = 0.5F;
    }

    @Override
    protected float getDeathMaxRotation(LeopardTortoiseEntity tortoise) {
        return 0;
    }

    /** The shadow follows its own size (a young one's is a young one's). */
    @Override
    protected float getShadowRadius(LeopardTortoiseEntity tortoise) {
        return super.getShadowRadius(tortoise) * tortoise.getScale();
    }
}
