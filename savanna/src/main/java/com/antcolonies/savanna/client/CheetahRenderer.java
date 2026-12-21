package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.CheetahEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the cheetah (2026-12-21): Neon's model in its coat. Its death clip lays it on its side, so Minecraft's tip-over is off. */
public class CheetahRenderer extends BoneMeshRenderer<CheetahEntity> {
    public CheetahRenderer(EntityRendererProvider.Context context) {
        super(context, new CheetahModel());
        withScale(CheetahEntity.MODEL_SCALE);
        shadowRadius = 0.5F;
    }

    @Override
    protected float getDeathMaxRotation(CheetahEntity cheetah) {
        return 0;
    }
}
