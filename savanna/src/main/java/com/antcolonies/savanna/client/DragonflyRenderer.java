package com.antcolonies.savanna.client;

import com.antcolonies.savanna.animal.DragonflyEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the dragonfly (Neon's prey batch 2, {@code docs/plans/prey-batch-2-game.md} step 3): a small creature whose four
 * wings are glass, their cells see-through between the dark veins (Neon's card: drawn see-through, both sides, as the
 * honey bee's wings are). Its two coats by {@link DragonflyEntity#coat}.
 */
public class DragonflyRenderer extends SmallCreatureRenderer<DragonflyEntity> {
    public DragonflyRenderer(EntityRendererProvider.Context context) {
        super(context, new SmallCreatureModel<>("dragonfly", DragonflyEntity.COATS), DragonflyEntity.MODEL_SCALE, 0.14F);
    }

    @Override
    public RenderType getRenderType(DragonflyEntity dragonfly, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }
}
