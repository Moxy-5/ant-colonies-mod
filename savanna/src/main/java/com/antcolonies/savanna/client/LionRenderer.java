package com.antcolonies.savanna.client;

import com.antcolonies.savanna.animal.LionEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.antcolonies.client.BoneMeshRenderer;

/**
 * Draws the lion, the lioness and the cub (2026-11-25; its form, coat, tilt and head in {@link LionModel}). Its death clip
 * lays it down itself, so Minecraft's tip-over is off.
 */
public class LionRenderer extends BoneMeshRenderer<LionEntity> {
    /** A cub's shadow (blocks: its model is about 0.4 of a grown lion's). */
    private static final float CUB_SHADOW = 0.35F;

    public LionRenderer(EntityRendererProvider.Context context) {
        super(context, new LionModel());
        shadowRadius = 0.8F;
    }

    @Override
    protected float getDeathMaxRotation(LionEntity lion) {
        return 0;
    }

    /** The shadow follows its own size; a cub's is a cub's. */
    @Override
    protected float getShadowRadius(LionEntity lion) {
        return (lion.form() == LionEntity.Form.CUB ? CUB_SHADOW : super.getShadowRadius(lion)) * lion.getScale();
    }
}
