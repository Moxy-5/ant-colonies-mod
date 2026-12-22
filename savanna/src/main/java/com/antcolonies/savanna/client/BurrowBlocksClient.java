package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.BurrowBlocks;
import com.antcolonies.savanna.registry.SpiderBurrowBlocks;

import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.GrassColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * The burrows' blocks drawn: the warthog burrow's turf lip (step 2, part A) and the spider burrow's mouth (the hunt plan's
 * part A1) take the grass's own colour where they lie, on their grass top and side overlay.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class BurrowBlocksClient {
    private BurrowBlocksClient() {
    }

    @SubscribeEvent
    public static void onBlockColours(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> level != null && pos != null ? BiomeColors.getAverageGrassColor(level, pos)
                : GrassColor.getDefaultColor(), BurrowBlocks.TURF_LIP.get(),
                SpiderBurrowBlocks.SPIDER_BURROW_MOUTH.get(), SpiderBurrowBlocks.SPIDER_DIG.get());
    }
}
