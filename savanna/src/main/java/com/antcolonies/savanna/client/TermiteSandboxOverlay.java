package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.sandbox.TermiteSandboxControls;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;

/** Vanilla nameplate rendering, not a rename, marker entity, or per-frame world scan. */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class TermiteSandboxOverlay {
    private TermiteSandboxOverlay() {}

    @SubscribeEvent
    public static void onName(RenderNameTagEvent event) {
        if (!(event.getEntity() instanceof TermiteWorkerEntity worker)) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.level != worker.level()) return;
        var text = TermiteSandboxControls.label(mc.getSingleplayerServer(), worker.level().dimension(),
                mc.player.getUUID(), worker.getUUID());
        if (text == null) return;
        event.setContent(text);
        event.setCanRender(TriState.TRUE);
    }
}
