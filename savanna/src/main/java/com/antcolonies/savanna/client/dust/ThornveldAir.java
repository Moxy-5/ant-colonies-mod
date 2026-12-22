package com.antcolonies.savanna.client.dust;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.antcolonies.savanna.client.MopaneLeafParticle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The red thornveld's air in the game ({@code docs/plans/red-thornveld.md}, step 5): {@link GroveAir} moved on each tick round this player with the hour, the rain and the Particles
 * setting, the leaves handed to Minecraft's particles; the rocky steppe's air ({@link KopjeAir}); and the voices of both ({@link GroveVoices}), which ask nothing of that setting. {@link DustClouds} calls it and draws what floats.
 */
final class ThornveldAir {
    private static final GroveAir AIR = new GroveAir(new Random());
    private static final LevelCanopy LAND = new LevelCanopy();
    private static final List<MopaneLeafParticle> LEAVES = new ArrayList<>();
    /** How long it has rained, and since it stopped ({@link GroveAir#STEAMS} and more: long ago). */
    private static int rained, sinceRain = GroveAir.STEAMS;

    private ThornveldAir() {
    }

    static void clear() {
        LAND.begin(null); // (or the world left stays in memory)
        LEAVES.clear();
        GroveVoices.clear();
        KopjeAir.clear();
        rained = 0;
        sinceRain = GroveAir.STEAMS;
    }

    /** Minecraft threw its particles away: see {@link KopjeAir#forget}. */
    static void forget() {
        LEAVES.clear();
        KopjeAir.forget();
    }

    static int leaves() {
        return LEAVES.size();
    }

    /** {@code wanted}: by the Particles setting, 1 for All, half for Decreased, 0 for Minimal. */
    static void tick(ClientLevel level, DustBits bits, Vec3 eye, double wx, double wz, double gust, double wanted) {
        double rain = level.getRainLevel(1), dry = 1 - rain;
        if (rain > 0.4) {
            rained++;
            sinceRain = rained >= GroveAir.SOAKS ? 0 : sinceRain;
        } else {
            rained = 0;
            sinceRain = Math.min(sinceRain + 1, GroveAir.STEAMS);
        }
        LEAVES.removeIf(leaf -> !leaf.isAlive());
        LAND.begin(level);
        double steam = sinceRain == 0 ? 0 : GroveAir.steam(sinceRain, level.getDayTime()) * (dry > 0.6 ? 1 : 0);
        AIR.tick(LAND, bits, (x, y, z, picture) -> let(level, x, y, z, picture), LEAVES.size(), eye.x, eye.y, eye.z, wx, wz, gust,
                MopaneLeafParticle.ready() ? wanted * dry : 0, wanted * dry * dry * GroveAir.specks(level.getDayTime()), wanted * steam);
        KopjeAir.tick(level, eye, wx, wz, gust, wanted);
        GroveVoices.tick(level, LAND, KopjeAir.land(), KopjeAir.open(level, eye), eye, gust, rain);
    }

    private static void let(ClientLevel level, double x, double y, double z, int picture) {
        MopaneLeafParticle leaf = new MopaneLeafParticle(level, x, y, z, picture);
        LEAVES.add(leaf);
        Minecraft.getInstance().particleEngine.add(leaf);
    }
}
