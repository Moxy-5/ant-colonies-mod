package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.RockPythonEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Draws the rock python (2026-12-02): Neon's model in its two looks (the old river giant's from 10 blocks long, by
 * {@link RockPythonModel#getTextureResource}), at its own size. It lies flat on the ground, so no shadow (one round its
 * box would sit under its head alone); its death clip lays it down, so Minecraft's tip-over is off.
 */
public class RockPythonRenderer extends BoneMeshRenderer<RockPythonEntity> {
    public RockPythonRenderer(EntityRendererProvider.Context context) {
        super(context, new RockPythonModel());
        withScale(RockPythonEntity.MODEL_SCALE);
        shadowRadius = 0.0F;
    }

    @Override
    protected float getDeathMaxRotation(RockPythonEntity python) {
        return 0;
    }
}
