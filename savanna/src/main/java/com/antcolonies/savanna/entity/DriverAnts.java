package com.antcolonies.savanna.entity;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

/** The driver ants' own sign-ups: their health and pace, and their spawn eggs' place in the creative menu. */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class DriverAnts {
    private DriverAnts() {
    }

    /**
     * Health, jaws and pace in blocks a second: my picks, no fights to tune them by yet. About three times the
     * films' pace, which would look asleep in the game, and slow enough for the eye to follow the legs: 10 strides a
     * second for the small one, 8 for the medium one, 5 or 6 for the soldier.
     */
    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(SavannaEntities.DRIVER_ANT_SMALL.get(), DriverAnt.createAttributes(2.0, 0.5, 0.47).build());
        event.put(SavannaEntities.DRIVER_ANT_MEDIUM.get(), DriverAnt.createAttributes(4.0, 1.0, 0.65).build());
        event.put(SavannaEntities.DRIVER_ANT_SOLDIER.get(), DriverAnt.createAttributes(8.0, 2.0, 0.60).build());
        event.put(SavannaEntities.DRIVER_ANT_QUEEN.get(), DriverAnt.createAttributes(30.0, 1.0, 0.35).build());
    }

    @SubscribeEvent
    public static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SavannaItems.DRIVER_ANT_SMALL_SPAWN_EGG);
            event.accept(SavannaItems.DRIVER_ANT_MEDIUM_SPAWN_EGG);
            event.accept(SavannaItems.DRIVER_ANT_SOLDIER_SPAWN_EGG);
            event.accept(SavannaItems.DRIVER_ANT_QUEEN_SPAWN_EGG);
        }
    }
}
