package com.antcolonies.worldgen;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;

/**
 * Minecraft's stack of noise layers with the same sums in the same order, so the same number to the last bit (night of
 * 2026-12-22), on numbers laid side by side: a quarter of all the work on new land is this one sum. What it spares: the
 * height part of each layer where no height is asked (all the maps of climate and hills ask at height 0), a wrap at 33
 * million blocks for spots nearer than half of that, and a look through four objects for each of the eight corners.
 */
public final class QuickPerlin {
    /** A layer's own shuffled numbers ({@code mixin/ImprovedNoiseMixin}). */
    public interface Layer {
        byte[] antcolonies$shuffled();
    }

    /** Minecraft's sixteen ways a corner can lean ({@code SimplexNoise.GRADIENT}), x, y, z and a spare each. */
    private static final double[] WAYS = {1, 1, 0, 0, -1, 1, 0, 0, 1, -1, 0, 0, -1, -1, 0, 0, 1, 0, 1, 0, -1, 0, 1, 0, 1, 0, -1, 0, -1, 0, -1, 0,
            0, 1, 1, 0, 0, -1, 1, 0, 0, 1, -1, 0, 0, -1, -1, 0, 1, 1, 0, 0, 0, -1, 1, 0, -1, 1, 0, 0, 0, -1, -1, 0};
    /** Nearer than this no spot is wrapped (Minecraft wraps at 2 to the 24th). */
    private static final double NEAR = 1.6E7;

    private final int layers;
    private final byte[][] shuffled;
    /** For each layer: how the spot is stretched, the layer's weight and share, where it starts, and its height part at height 0. */
    private final double[] stretch, weight, share, xo, yo, zo, partAtZero, easedAtZero;
    private final int[] floorAtZero;

    private QuickPerlin(int layers) {
        this.layers = layers;
        shuffled = new byte[layers][];
        stretch = new double[layers];
        weight = new double[layers];
        share = new double[layers];
        xo = new double[layers];
        yo = new double[layers];
        zo = new double[layers];
        partAtZero = new double[layers];
        easedAtZero = new double[layers];
        floorAtZero = new int[layers];
    }

    /** The same stack laid out quick; null where a layer cannot be read. */
    public static @Nullable QuickPerlin of(ImprovedNoise[] layers, it.unimi.dsi.fastutil.doubles.DoubleList weights, double stretch, double share) {
        int n = 0;
        for (ImprovedNoise layer : layers) {
            n += layer == null ? 0 : 1;
        }
        QuickPerlin quick = new QuickPerlin(n);
        int at = 0;
        for (int i = 0; i < layers.length; i++) {
            ImprovedNoise layer = layers[i];
            if (layer != null) {
                if (!((Object) layer instanceof Layer open)) {
                    return null;
                }
                quick.shuffled[at] = open.antcolonies$shuffled();
                quick.stretch[at] = stretch;
                quick.weight[at] = weights.getDouble(i);
                quick.share[at] = share;
                quick.xo[at] = layer.xo;
                quick.yo[at] = layer.yo;
                quick.zo[at] = layer.zo;
                int floor = floor(layer.yo);
                quick.floorAtZero[at] = floor;
                quick.partAtZero[at] = layer.yo - floor;
                quick.easedAtZero[at] = eased(layer.yo - floor);
                at++;
            }
            stretch *= 2.0;
            share /= 2.0;
        }
        return quick;
    }

    /** {@code PerlinNoise.getValue}. */
    public double at(double x, double y, double z) {
        double sum = 0.0;
        for (int i = 0; i < layers; i++) {
            double f = stretch[i], px = wrap(x * f) + xo[i], pz = wrap(z * f) + zo[i];
            int gx = floor(px), gz = floor(pz), gy;
            double partY, easedY;
            if (y == 0) {
                gy = floorAtZero[i];
                partY = partAtZero[i];
                easedY = easedAtZero[i];
            } else {
                double py = wrap(y * f) + yo[i];
                gy = floor(py);
                partY = py - gy;
                easedY = eased(partY);
            }
            sum += weight[i] * layer(shuffled[i], gx, gy, gz, px - gx, partY, pz - gz, easedY) * share[i];
        }
        return sum;
    }

    /** One layer ({@code ImprovedNoise.sampleAndLerp}), the height's easing already worked out. */
    public static double layer(byte[] p, int gx, int gy, int gz, double x, double y, double z, double easedY) {
        double[] ways = WAYS;
        int west = p[gx & 255] + gy, east = p[gx + 1 & 255] + gy;
        int wl = p[west & 255] + gz, wh = p[west + 1 & 255] + gz, el = p[east & 255] + gz, eh = p[east + 1 & 255] + gz;
        int a = (p[wl & 255] & 15) << 2, b = (p[el & 255] & 15) << 2, c = (p[wh & 255] & 15) << 2, d = (p[eh & 255] & 15) << 2;
        int e = (p[wl + 1 & 255] & 15) << 2, f = (p[el + 1 & 255] & 15) << 2, g = (p[wh + 1 & 255] & 15) << 2, h = (p[eh + 1 & 255] & 15) << 2;
        double x1 = x - 1.0, y1 = y - 1.0, z1 = z - 1.0;
        double va = ways[a] * x + ways[a | 1] * y + ways[a | 2] * z, vb = ways[b] * x1 + ways[b | 1] * y + ways[b | 2] * z;
        double vc = ways[c] * x + ways[c | 1] * y1 + ways[c | 2] * z, vd = ways[d] * x1 + ways[d | 1] * y1 + ways[d | 2] * z;
        double ve = ways[e] * x + ways[e | 1] * y + ways[e | 2] * z1, vf = ways[f] * x1 + ways[f | 1] * y + ways[f | 2] * z1;
        double vg = ways[g] * x + ways[g | 1] * y1 + ways[g | 2] * z1, vh = ways[h] * x1 + ways[h | 1] * y1 + ways[h | 2] * z1;
        double easedX = eased(x), easedZ = eased(z);
        double low = va + easedX * (vb - va), high = vc + easedX * (vd - vc), near = low + easedY * (high - low);
        low = ve + easedX * (vf - ve);
        high = vg + easedX * (vh - vg);
        return near + easedZ * (low + easedY * (high - low) - near);
    }

    /** {@code Mth.smoothstep}. */
    public static double eased(double part) {
        return part * part * part * (part * (part * 6.0 - 15.0) + 10.0);
    }

    private static int floor(double value) {
        int down = (int) value;
        return value < down ? down - 1 : down;
    }

    private static double wrap(double value) {
        return value > -NEAR && value < NEAR ? value : PerlinNoise.wrap(value);
    }
}
