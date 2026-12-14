package com.antcolonies.savanna.client.dust;

import java.util.Random;

import net.minecraft.util.Mth;

/**
 * How one mopane leaf comes down, as plain numbers (Neon's page's own): it rocks from side to side, held up a little at the end of each swing, turns slowly as it goes and drifts off
 * with the wind; down, it lies flat. {@code client/MopaneLeafParticle} is moved by it.
 */
public final class LeafFall {
    /** How many pictures there are: two copper, two golden, one olive. */
    public static final int PICTURES = 5;
    /** How long it lies before it is gone, and how long it may be in the air (ticks). */
    public static final int LIES = 44, FALLS = 480;

    private final float fast, wide, starts, down, aside, spin, tilt;
    /** Half its width in blocks, its turn and its tilt now and a tick ago (a half turn back is flat on the ground). */
    public final float half;
    public float yaw, yawWas, pitch, pitchWas;
    /** Where it wants to go this tick, in blocks. */
    public double dx, dy, dz;

    public LeafFall(Random random) {
        fast = 2.2F + random.nextFloat() * 1.4F;
        wide = 0.35F + random.nextFloat() * 0.35F;
        starts = random.nextFloat() * Mth.TWO_PI;
        down = 0.42F + random.nextFloat() * 0.34F;
        aside = (random.nextFloat() - 0.5F) * 0.28F;
        spin = (random.nextFloat() - 0.5F) * 2.4F;
        tilt = (random.nextFloat() - 0.5F) * 0.12F;
        half = (0.24F + random.nextFloat() * 0.11F) / 2;
        yaw = yawWas = random.nextFloat() * Mth.TWO_PI;
        pitch = pitchWas = 0.55F;
    }

    /** A tick in the air, {@code age} ticks on its way, in a wind that blows that way ({@code wx}, {@code wz}, of length 1) so strongly (0 to 1). */
    public void tick(int age, double wx, double wz, double gust) {
        yawWas = yaw;
        pitchWas = pitch;
        float swing = age / 20F * fast + starts;
        double push = 0.22 + 1.45 * gust;
        dx = (wx * push + Math.cos(swing) * wide) / 20;
        dy = (Math.abs(Math.sin(swing)) * 0.22 - down) / 20;
        dz = (wz * push + aside + Math.sin(swing * 0.85) * wide) / 20;
        yaw += spin / 20;
        pitch = 0.55F + Mth.sin(swing) * 0.65F;
    }

    /** It is down: flat, or nearly. */
    public void lands() {
        pitch = Mth.HALF_PI + tilt;
    }

    /** A tick on the ground. */
    public void lies() {
        yawWas = yaw;
        pitchWas = pitch;
    }
}
