package com.antcolonies.savanna.client;

import com.antcolonies.savanna.animal.GiantWaterBugEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the giant water bug ({@code docs/plans/giant-water-bug-game.md} step 1): a small creature whose milky hind wings
 * are see-through between their veins and whose oars' golden fringes are cut-out hairs (Neon's card: drawn see-through,
 * as the dragonfly's wings are). Its two coats by {@link GiantWaterBugEntity#coat}.
 */
public class GiantWaterBugRenderer extends SmallCreatureRenderer<GiantWaterBugEntity> {
    public GiantWaterBugRenderer(EntityRendererProvider.Context context) {
        super(context, new SmallCreatureModel<>("giant_water_bug", GiantWaterBugEntity.COATS), GiantWaterBugEntity.MODEL_SCALE, 0.16F);
    }

    @Override
    public RenderType getRenderType(GiantWaterBugEntity bug, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }
}
