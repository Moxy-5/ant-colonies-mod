package com.antcolonies.savanna.client.dust;

import java.util.Random;

import com.antcolonies.savanna.SavannaMod;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * The dust over the screen while the eye is in a dust devil, by Neon's approved page ({@code renderScreenDustOverlay}): it closes in over {@link #CLOSES} seconds and clears in
 * {@link #CLEARS}. Three things over each other: a thin sunlit haze, Neon's ragged rim of dust creeping inward (a second one over it once it is thick), and streaks of grit whipping
 * across. It lies under Minecraft's own camera overlays and under the hotbar, as the mud's does.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class DustScreen {
    static final double CLOSES = 3.5, CLEARS = 2.5;
    private static final ResourceLocation RIM = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/misc/dust_devil_overlay.png");
    /** The page's window was about so many dots high; the streaks keep their size in it. */
    static final float PAGE_HIGH = 950;
    private static final int STREAKS = 46;
    private static final float[] STREAK_X = new float[STREAKS], STREAK_Y = new float[STREAKS], LONG = new float[STREAKS], SPEED = new float[STREAKS];
    private static final int[] THICK = new int[STREAKS];

    static {
        Random random = new Random(90913);
        for (int i = 0; i < STREAKS; i++) {
            STREAK_X[i] = random.nextFloat();
            STREAK_Y[i] = random.nextFloat();
            LONG[i] = 0.04F + random.nextFloat() * 0.11F;
            THICK[i] = 2 + random.nextInt(4);
            SPEED[i] = 0.65F + random.nextFloat() * 1.15F;
        }
    }

    /** How thick it is, 0 to 1, now and a tick ago; and the seconds it has been there. */
    private static double thick, oldThick, seconds;

    private DustScreen() {
    }

    static void clear() {
        thick = oldThick = 0;
    }

    static void tick(boolean inside) {
        oldThick = thick;
        thick = next(thick, inside);
        if (thick > 0) {
            seconds += 0.05;
            for (int i = 0; i < STREAKS; i++) {
                STREAK_X[i] = streakX(i, 0.05) % 1.2F;
                STREAK_Y[i] = streakY(i, 0.05) % 1.2F;
            }
        }
    }

    /** How thick it is a tick on. */
    static double next(double thick, boolean inside) {
        return Mth.clamp(thick + (inside ? 0.05 / CLOSES : -0.05 / CLEARS), 0, 1);
    }

    private static float streakX(int i, double dt) {
        return (float) (STREAK_X[i] + SPEED[i] * dt * (0.7 + thick * 0.9));
    }

    private static float streakY(int i, double dt) {
        return (float) (STREAK_Y[i] - SPEED[i] * 0.18 * dt + 1.2);
    }

    /**
     * Where the rim's picture lies on a window {@code w} wide and {@code h} high: left, top, width, height. It shakes a little and is always bigger than the window on
     * every side, whatever the window's shape. {@code unit}: a dot of the page's window; {@code second}: the one over it, or null if there is none yet.
     */
    static float[] rim(boolean second, float w, float h, double thick, double seconds, float unit) {
        double over = second ? (thick - 0.45) / 0.55 : thick;
        if (over <= 0) {
            return null;
        }
        double zoom = second ? Mth.lerp(over, 1.36, 1.08) : Mth.lerp(over, 1.44, 1.05), wide = w * zoom, high = h * zoom;
        double roomX = (wide - w) * (second ? 0.38 : 0.35), roomY = (high - h) * (second ? 0.38 : 0.35);
        double x = second ? -Math.cos(seconds * 5.2) * Math.min(8 * unit, roomX) : Math.sin(seconds * 7.5) * Math.min(3.5 * unit, roomX) * thick;
        double y = second ? Math.sin(seconds * 4.8) * Math.min(6 * unit, roomY) : Math.cos(seconds * 6.2) * Math.min(2.5 * unit, roomY) * thick;
        return new float[] {(float) ((w - wide) / 2 + x), (float) ((h - high) / 2 + y), (float) wide, (float) high};
    }

    /** How thick the rim's picture is drawn, 0 to 1. */
    static float rimThick(boolean second, double thick) {
        return (float) (second ? (thick - 0.45) / 0.55 * 0.52 : Math.min(Math.pow(thick, 0.78) * 0.94, 0.94));
    }

    // ---------------------------------------------------------------- a frame

    @SubscribeEvent
    public static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CAMERA_OVERLAYS, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "in_dust_devil"), DustScreen::draw);
    }

    private static void draw(GuiGraphics graphics, DeltaTracker delta) {
        double partial = delta.getGameTimeDeltaPartialTick(false), now = Mth.lerp(partial, oldThick, thick), time = seconds + partial * 0.05;
        if (now <= 0.005) {
            return;
        }
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        float unit = h / PAGE_HIGH;
        graphics.fill(0, 0, w, h, argb(now * 0.36, DustDevil.CROWN));
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        for (boolean second : new boolean[] {false, true}) {
            float[] at = rim(second, w, h, now, time, unit);
            if (at != null) {
                graphics.setColor(DustDevil.CORE[0], DustDevil.CORE[1], DustDevil.CORE[2], rimThick(second, now));
                graphics.pose().pushPose();
                graphics.pose().translate(at[0], at[1], 0);
                graphics.pose().scale(at[2] / 256, at[3] / 256, 1);
                graphics.blit(RIM, 0, 0, 0, 0, 256, 256);
                graphics.pose().popPose();
            }
        }
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        if (now > 0.14) {
            graphics.pose().pushPose();
            graphics.pose().scale(unit, unit, 1);
            streaks(w / unit, now, partial * 0.05, graphics::fill);
            graphics.pose().popPose();
        }
    }

    interface Fill {
        void fill(int left, int top, int right, int bottom, int argb);
    }

    /** Grit whipping across, near the window's edges at first and closer to its middle the thicker it is; in the page's dots. */
    static void streaks(float w, double now, double dt, Fill out) {
        double alpha = Mth.clamp((now - 0.14) / 0.86, 0, 1);
        int dark = argb(alpha * 0.52, DustDevil.CORE), bright = argb(alpha * 0.65, DustDevil.CROWN);
        for (int i = 0; i < STREAKS; i++) {
            float x = streakX(i, dt) % 1.2F - 0.1F, y = streakY(i, dt) % 1.2F - 0.1F;
            if (Math.hypot(x * 2 - 1, y * 2 - 1) < Mth.lerp(now, 0.95, 0.25) * (i % 3 == 0 ? 0.55 : 0.92)) {
                continue;
            }
            int left = Math.round(x * w), top = Math.round(y * PAGE_HIGH), wide = Math.round(LONG[i] * w * (float) (0.6 + now * 0.7));
            out.fill(left, top, left + wide, top + THICK[i], dark);
            int from = Math.round(left + wide * 0.3F);
            out.fill(from, top - 1, from + Math.max(3, Math.round(wide * 0.35F)), top - 1 + Math.max(2, THICK[i] - 1), bright);
        }
    }

    static int argb(double thick, float[] colour) {
        return Mth.clamp((int) (thick * 255), 0, 255) << 24 | DustDevil.rgb(colour);
    }
}
