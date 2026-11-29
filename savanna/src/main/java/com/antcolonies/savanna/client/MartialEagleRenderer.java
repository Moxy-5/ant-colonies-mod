package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.MartialEagleEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Draws the martial eagle (2026-11-29): its one model and plumage, drawn at half its model's size. Its death clip lays it
 * down, so Minecraft's tip-over is off.
 */
public class MartialEagleRenderer extends BoneMeshRenderer<MartialEagleEntity> {
    public MartialEagleRenderer(EntityRendererProvider.Context context) {
        super(context, new MartialEagleModel());
        withScale(MartialEagleEntity.MODEL_SCALE);
        shadowRadius = 0.4F;
    }

    @Override
    protected float getDeathMaxRotation(MartialEagleEntity eagle) {
        return 0;
    }

    /** The shadow follows its own size. */
    @Override
    protected float getShadowRadius(MartialEagleEntity eagle) {
        return super.getShadowRadius(eagle) * eagle.getScale();
    }
}
