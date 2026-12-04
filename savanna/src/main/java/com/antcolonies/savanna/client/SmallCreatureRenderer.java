package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.SmallCreature;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Draws a small creature (2026-12-03: the King Baboon spider and the three prey insects): its model at its kind's drawn
 * scale times its own size, with a small shadow under it. Its death clip lays it down itself, so Minecraft's tip-over is
 * off.
 */
public class SmallCreatureRenderer<T extends SmallCreature> extends BoneMeshRenderer<T> {
    public SmallCreatureRenderer(EntityRendererProvider.Context context, SmallCreatureModel<T> model, float modelScale, float shadow) {
        super(context, model);
        withScale(modelScale);
        shadowRadius = shadow;
    }

    @Override
    protected float getDeathMaxRotation(T creature) {
        return 0;
    }

    /** The shadow follows its own size. */
    @Override
    protected float getShadowRadius(T creature) {
        return super.getShadowRadius(creature) * creature.getScale();
    }
}
