package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.DryGrassBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.client.renderer.BiomeColors;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * The lush savanna grass's green (the user, 2026-12-13: "slightly lusher darker green like the color the vanilla grass
 * plant is"): the land's own grass colour, as Minecraft gives its grass plant, a step greener and darker. So it goes
 * with the olive turf of the woodland and the greener turf by the rivers, and will turn with the seasons when those
 * come. In the dry savanna, whose grass colour is gold, what stays green (the rings round old mounds) is the woodland's
 * green. The other stages have paint of their own and take no colour.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class LushGrassClient {
    /** Minecraft's savanna's grass colour. */
    private static final int SAVANNA = 0xBFB755;
    private static final float RED = 0.90F, GREEN = 1.04F, BLUE = 0.86F;

    private LushGrassClient() {
    }

    @SubscribeEvent
    public static void onBlockColours(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> state.getValue(DryGrassBlock.GROWTH) != DryGrassBlock.Growth.LUSH ? -1
                : lush(level != null && pos != null ? BiomeColors.getAverageGrassColor(level, pos) : SAVANNA),
                SavannaBlocks.DRY_GRASS.get(), SavannaBlocks.TALL_DRY_GRASS.get());
    }

    /** The lush grass's colour on land whose grass colour is {@code land}. */
    static int lush(int land) {
        int r = land >> 16 & 255, g = land >> 8 & 255, b = land & 255;
        if (r > g * 1.1F) {
            r = SAVANNA >> 16 & 255;
            g = SAVANNA >> 8 & 255;
            b = SAVANNA & 255;
        }
        return Math.round(r * RED) << 16 | Math.min(255, Math.round(g * GREEN)) << 8 | Math.round(b * BLUE);
    }
}
