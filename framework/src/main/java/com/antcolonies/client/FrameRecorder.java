package com.antcolonies.client;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.debug.RunRecorder;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

/**
 * The player's side of {@link RunRecorder}: every frame's drawing, and the time from its start to the next one's (what
 * the player feels, with the world and any frame limit in it). Off unless the recorder is on; starts once the player has
 * been in the world for ten seconds. One world a run: the file ends as the player leaves.
 */
@EventBusSubscriber(modid = ColonyFrameworkMod.MODID, value = Dist.CLIENT)
public final class FrameRecorder {
    private static final int LINE = 200;
    private static final long SETTLE = 10_000_000_000L;
    private static final long[] draw = new long[LINE], gap = new long[LINE];
    private static RunRecorder.File file;
    private static boolean done;
    private static int held;
    private static long entered, opened, started, drawn;

    private FrameRecorder() {
    }

    @SubscribeEvent
    public static void onFrameStart(RenderFrameEvent.Pre event) {
        if (RunRecorder.FOLDER == null || done || Minecraft.getInstance().level == null) {
            return;
        }
        long now = System.nanoTime();
        if (entered == 0) {
            entered = now;
        }
        if (now - entered < SETTLE) {
            return;
        }
        if (file == null) {
            file = RunRecorder.File.open("client", Minecraft.getInstance().hasSingleplayerServer() ? "single player" : "dedicated", null);
            opened = now;
        } else if (drawn != 0) {                    // the frame before this one is whole now
            draw[held] = drawn;
            gap[held] = now - started;
            file.count++;
            if (++held == LINE) {
                write(now);
            }
            file.own += System.nanoTime() - now;
        }
        drawn = 0;
        started = System.nanoTime();
    }

    @SubscribeEvent
    public static void onFrameEnd(RenderFrameEvent.Post event) {
        if (file != null && started != 0) {
            drawn = System.nanoTime() - started;
        }
    }

    @SubscribeEvent
    public static void onLeaving(ClientPlayerNetworkEvent.LoggingOut event) {
        end();
    }

    @SubscribeEvent
    public static void onClosing(GameShuttingDownEvent event) {
        end();
    }

    private static void write(long now) {
        StringBuilder s = new StringBuilder(LINE * 18).append("{\"k\":\"f\",\"at\":").append(now - opened).append(",\"draw\":");
        RunRecorder.numbers(s, draw, held).append(",\"gap\":");
        RunRecorder.numbers(s, gap, held).append('}');
        file.line(s.toString());
        held = 0;
    }

    private static void end() {
        if (file != null) {
            long now = System.nanoTime();
            if (held > 0) {
                write(now);
            }
            file.end(now - opened);
            file = null;
            done = true;
        }
    }
}
