package com.antcolonies.entity.body;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The player's side of a body in a tunnel dug by cubes: how it lies, as the server's walk ({@code nav/TunnelWalk}) has it,
 * eased from tick to tick, from the usual pose when it goes in and back to the usual one when it comes out. Turns are the
 * model's: its head looks toward -Z, its back is +Y.
 */
public final class TunnelPose {
    /** The share of the way to the server's pose made each tick: about the lag Minecraft's own easing gives the place. */
    private static final float EASE = 0.4F;
    /** The bends fade out over so many ticks once it is outside. */
    private static final float FADE = 0.25F;

    private boolean active;
    private Quaternionf turn = new Quaternionf(), turnO = new Quaternionf();
    private Vec3 shift = Vec3.ZERO, shiftO = Vec3.ZERO;
    /** Neck left and up, rear left and up (degrees). */
    private final float[] bends = new float[4], bendsO = new float[4];
    private float weight, weightO;
    private float turned;

    // --- what is sent ------------------------------------------------------------------------------------------------------

    /** The model's turn for a body looking {@code forward} with its back {@code up}. */
    public static Quaternionf turn(Vector3d forward, Vector3d up) {
        Vector3f y = up.get(new Vector3f()), z = forward.get(new Vector3f()).negate();
        return new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(y).cross(z), y, z));
    }

    /** The four bends (radians) in one number, a degree fine; never 0, which stands for "in no tunnel". */
    public static int pack(float a, float b, float c, float d) {
        return one(a) | one(b) << 8 | one(c) << 16 | one(d) << 24;
    }

    private static int one(float radians) {
        return Mth.clamp(Math.round(radians * Mth.RAD_TO_DEG) + 128, 1, 255);
    }

    private static float bend(int packed, int i) {
        return (packed >>> 8 * i & 255) - 128;
    }

    // --- each tick ---------------------------------------------------------------------------------------------------------

    /** In a tunnel: eases toward the server's pose. {@code usual} and {@code usualShift}: how it lay until now, taken on the first tick. */
    public void tick(Quaternionf target, int packed, float height, Quaternionf usual, Vec3 usualShift, boolean atOnce) {
        if (!active) {
            active = true;
            turn = atOnce ? new Quaternionf(target) : new Quaternionf(usual);
            shift = usualShift;
        }
        turnO = new Quaternionf(turn);
        shiftO = shift;
        Vector3f before = turn.transform(new Vector3f(0, 0, -1));
        turn.slerp(target, EASE);
        Vector3f up = turn.transform(new Vector3f(0, 1, 0));
        Vector3f now = turn.transform(new Vector3f(0, 0, -1));
        turned = -Mth.RAD_TO_DEG * (float) Math.atan2(new Vector3f(before).cross(now).dot(up), before.dot(now));
        // The feet are half its height from the middle of the body, away from the back, whichever way that is.
        double half = height / 2.0;
        shift = new Vec3(-up.x * half, half - up.y * half, -up.z * half);
        weightO = weight;
        weight = Math.min(1.0F, weight + FADE);
        for (int i = 0; i < 4; i++) {
            bendsO[i] = bends[i];
            bends[i] += (bend(packed, i) - bends[i]) * EASE;
        }
    }

    /** In none: what is left of the bends goes. True on the tick it came out. */
    public boolean tickOutside() {
        boolean out = active;
        active = false;
        turned = 0;
        weightO = weight;
        weight = Math.max(0.0F, weight - FADE);
        for (int i = 0; i < 4; i++) {
            bendsO[i] = bends[i];
        }
        return out;
    }

    public boolean isActive() {
        return active;
    }

    /** How far it turned to its right this tick (degrees). */
    public float turned() {
        return turned;
    }

    /** Which way it looks. */
    public Vector3f forward() {
        return turn.transform(new Vector3f(0, 0, -1));
    }

    // --- drawing it --------------------------------------------------------------------------------------------------------

    public Quaternionf turn(float partialTick) {
        return new Quaternionf(turnO).slerp(turn, partialTick);
    }

    /** From the insect's place to the middle of its feet (blocks). */
    public Vec3 shift(float partialTick) {
        return shiftO.lerp(shift, partialTick);
    }

    /** How much the bends of the tunnel count now, against the usual ones, 0 to 1. */
    public float weight(float partialTick) {
        return Mth.lerp(partialTick, weightO, weight);
    }

    public float neckLeft(float partialTick) {
        return Mth.lerp(partialTick, bendsO[0], bends[0]);
    }

    public float neckUp(float partialTick) {
        return Mth.lerp(partialTick, bendsO[1], bends[1]);
    }

    public float rearLeft(float partialTick) {
        return Mth.lerp(partialTick, bendsO[2], bends[2]);
    }

    public float rearUp(float partialTick) {
        return Mth.lerp(partialTick, bendsO[3], bends[3]);
    }
}
