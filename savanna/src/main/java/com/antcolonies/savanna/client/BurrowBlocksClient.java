package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.BurrowBlocks;

import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.GrassColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** The warthog burrow's blocks drawn (step 2, part A): the turf lip's top takes the grass's own colour where it lies. */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class BurrowBlocksClient {
    private BurrowBlocksClient() {
    }

    @SubscribeEvent
    public static void onBlockColours(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> level != null && pos != null ? BiomeColors.getAverageGrassColor(level, pos)
                : GrassColor.getDefaultColor(), BurrowBlocks.TURF_LIP.get());
    }
}
