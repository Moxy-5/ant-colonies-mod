package com.antcolonies.client;

import java.util.List;

import com.antcolonies.ColonyFrameworkMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.SessionSearchTrees;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.CreativeModeTabSearchRegistry;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The creative menu's tabs and its search filled behind the loading screen (2026-12-22). Minecraft fills them the first
 * time the menu is opened in each world: 100 to 175 ms of standing picture at the first press of E. A player who joins
 * in creative has them filled while "Loading terrain" is still up; the menu then finds them ready. Everything else is
 * Minecraft's own: the same calls with the same answers as its menu makes ({@code CreativeModeInventoryScreen}'s own
 * {@code tryRebuildTabContents}), so whatever is not yet right, or changes later (the operator tab switched on, another
 * world), the menu fills again itself as it always did.
 */
@EventBusSubscriber(modid = ColonyFrameworkMod.MODID, value = Dist.CLIENT)
public final class EarlyCreativeMenu {
    private EarlyCreativeMenu() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (!(game.screen instanceof ReceivingLevelScreen) || game.player == null || game.gameMode == null || !game.gameMode.hasInfiniteItems()) {
            return;
        }
        LocalPlayer player = game.player;
        long start = System.nanoTime();
        // (asked every tick of the loading screen: once filled for the same world, features and rights it answers no at once)
        if (fill(player.connection.searchTrees(), player.connection.enabledFeatures(),
                player.canUseGameMasterBlocks() && game.options.operatorItemsTab().get(), player.level().registryAccess())) {
            ColonyFrameworkMod.LOGGER.info("[creative menu] filled behind the loading screen in {} ms", (System.nanoTime() - start) / 1_000_000L);
        }
    }

    /** As {@code CreativeModeInventoryScreen.tryRebuildTabContents}: the tabs, then each searchable tab's two search lists. */
    private static boolean fill(SessionSearchTrees search, FeatureFlagSet features, boolean operator, HolderLookup.Provider registries) {
        if (!CreativeModeTabs.tryRebuildTabContents(features, operator, registries)) {
            return false;
        }
        for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
            if (tab.hasSearchBar()) {
                List<ItemStack> items = List.copyOf(tab.getDisplayItems());
                search.updateCreativeTooltips(registries, items, CreativeModeTabSearchRegistry.getNameSearchKey(tab));
                search.updateCreativeTags(items, CreativeModeTabSearchRegistry.getTagSearchKey(tab));
            }
        }
        return true;
    }
}
