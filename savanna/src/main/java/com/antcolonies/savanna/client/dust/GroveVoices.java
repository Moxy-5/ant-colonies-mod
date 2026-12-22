package com.antcolonies.savanna.client.dust;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.antcolonies.savanna.registry.SavannaSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The wind in the red thornveld's and the rocky steppe's trees ({@code docs/plans/red-thornveld.md}, step 5; {@code docs/plans/rocky-steppe.md}, step 6): round both ears and from the
 * nearest tree ({@link GroveAir.Wind}). Where there are no such trees there is none of it, and nothing is heard past {@link #FAR} blocks. Minecraft's Ambient/Environment slider turns it
 * down. How loud is my pick. (Its first cicadas and crickets, sounds at places made up round the player, went 2026-12-15: every voice now comes from an insect one can walk up to,
 * {@code client/InsectVoices}.)
 */
final class GroveVoices {
    private static final double FAR = 27;
    /** Every so many ticks the places round the player are looked for, so many columns at once, and each is remembered this long. */
    private static final int LOOKS = 5, COLUMNS = 12, REMEMBERED = 200;

    private static final Random RANDOM = new Random();
    private static final List<Place> CROWNS = new ArrayList<>();
    private static final GroveAir.Wind WIND = new GroveAir.Wind();
    private static Rustle rustle;
    private static Around air, leaves;
    private static int nextLook;

    private GroveVoices() {
    }

    /** The underside of a crown. */
    record Place(double x, double y, double z, long seen) {
        double far(Vec3 from) {
            return Math.sqrt(from.distanceToSqr(x, y, z));
        }
    }

    static void clear() { // (their sounds end by themselves with the world)
        CROWNS.clear();
        rustle = null;
        air = leaves = null;
        nextLook = 0;
        WIND.set(0, FAR);
    }

    /**
     * {@code steppe}: the rocky steppe's land as well ({@code docs/plans/rocky-steppe.md}, step 6): its trees (corkwoods, rock figs, baobabs) are crowns
     * like the mopanes'; {@code open}, 0 to 1: how much of it is round the player (its wind in the open).
     */
    static void tick(ClientLevel level, LevelCanopy land, LevelSteppe steppe, double open, Vec3 eye, double gust, double rain) {
        long now = level.getGameTime();
        if (--nextLook <= 0) {
            nextLook = LOOKS;
            look(land, steppe, open > 0, eye, now);
            Place crown = nearest(eye);
            WIND.set(gust * (1 - 0.5 * rain), crown == null ? FAR : crown.far(eye)).open(gust * (1 - 0.5 * rain), open);
            if (muted()) {
                return;
            }
            if (crown != null && (rustle == null || rustle.isStopped() || lost(rustle, rustle.born))) {
                rustle = start(new Rustle(crown, GroveVoices::nearest, () -> WIND.tree));
            }
            if (WIND.air > 0 && (air == null || air.isStopped() || lost(air, air.born))) {
                air = start(new Around(SavannaSounds.WIND_AIR.get(), () -> WIND.air));
            }
            if (WIND.leaves > 0 && (leaves == null || leaves.isStopped() || lost(leaves, leaves.born))) {
                leaves = start(new Around(SavannaSounds.WIND_LEAVES.get(), () -> WIND.leaves));
            }
        }
        if (rustle != null) {
            rustle.eye = eye;
        }
    }

    static <T extends AbstractTickableSoundInstance> T start(T sound) {
        Minecraft.getInstance().getSoundManager().queueTickingSound(sound);
        return sound;
    }

    /** A few columns round the player, for crowns. */
    private static void look(LevelCanopy land, LevelSteppe steppe, boolean onSteppe, Vec3 eye, long now) {
        CROWNS.removeIf(p -> now - p.seen > REMEMBERED || p.far(eye) > FAR);
        for (int n = 0; n < COLUMNS; n++) {
            double r = (FAR - 3) * Math.sqrt(RANDOM.nextDouble()), a = RANDOM.nextDouble() * Math.PI * 2;
            LevelCanopy.Found c = land.at(Mth.floor(eye.x + r * Math.cos(a)), Mth.floor(eye.z + r * Math.sin(a)));
            if (c.ground == c.ground && c.crown != null) { // (NaN: no ground found)
                CROWNS.add(new Place(c.x + 0.5, c.under + 0.8, c.z + 0.5, now));
            }
        }
        for (int n = 0; n < COLUMNS && onSteppe; n++) { // (only while the steppe is near: its reader takes any tree's leaves for a crown)
            double r = (FAR - 3) * Math.sqrt(RANDOM.nextDouble()), a = RANDOM.nextDouble() * Math.PI * 2;
            LevelSteppe.Found c = steppe.at(Mth.floor(eye.x + r * Math.cos(a)), Mth.floor(eye.z + r * Math.sin(a)));
            if (c.ground == c.ground && !c.pool && c.crown == c.crown) {
                CROWNS.add(new Place(c.x + 0.5, c.crown + 0.8, c.z + 0.5, now));
            }
        }
    }

    /** Whether Minecraft plays it no longer, or never did (all sound turned off, the resources loaded anew): another takes its place. */
    static boolean lost(SoundInstance voice, long born) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getGameTime() - born > 40 && !mc.getSoundManager().isActive(voice);
    }

    /**
     * Whether the Ambient/Environment slider is all the way down. Minecraft drops a voice's channel then and still calls it active
     * ({@link #lost} never sees it), so it would stay silent once the slider is up again: every voice here ends itself instead
     * and a new one starts later (review R19-4).
     */
    static boolean muted() {
        return Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.AMBIENT) <= 0;
    }

    private static Place nearest(Vec3 eye) {
        Place best = null;
        for (Place p : CROWNS) {
            best = (best == null || p.far(eye) < best.far(eye)) ? p : best;
        }
        return best;
    }

    /** The nearest tree in the wind, from its crown: on the side it stands, louder in the ear turned to it. */
    static final class Rustle extends AbstractTickableSoundInstance {
        final long born;
        private Place crown;
        Vec3 eye = Vec3.ZERO;
        private final java.util.function.Function<Vec3, Place> nearest;
        private final java.util.function.DoubleSupplier loud;

        /** From the crown {@code nearest} finds (the nearest to the eye), as loud as {@code loud} says. */
        Rustle(Place crown, java.util.function.Function<Vec3, Place> nearest, java.util.function.DoubleSupplier loud) {
            super(SavannaSounds.CANOPY_RUSTLE.get(), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.nearest = nearest;
            this.loud = loud;
            this.crown = crown;
            born = Minecraft.getInstance().level.getGameTime();
            x = crown.x;
            y = crown.y;
            z = crown.z;
            looping = true;
            delay = 0;
            volume = 0;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (eye != Vec3.ZERO) {
                crown = nearest.apply(eye);
            }
            if (muted() || crown == null && volume <= 0.001F) {
                stop();
                return;
            }
            if (crown != null) { // (it goes over to the next crown, never jumps)
                x += (crown.x - x) * 0.08;
                y += (crown.y - y) * 0.08;
                z += (crown.z - z) * 0.08;
            }
            volume += Mth.clamp((crown == null ? 0 : (float) loud.getAsDouble()) - volume, -0.02F, 0.02F);
        }
    }

    /** The air or the leaves all round, the same in neither ear: a sound of two channels, as two microphones heard it, played at the listener. */
    static final class Around extends AbstractTickableSoundInstance {
        final long born;
        private final java.util.function.DoubleSupplier loud;

        /** As loud as {@code loud} says. */
        Around(SoundEvent sound, java.util.function.DoubleSupplier loud) {
            super(sound, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.loud = loud;
            born = Minecraft.getInstance().level.getGameTime();
            relative = true;
            attenuation = Attenuation.NONE;
            looping = true;
            delay = 0;
            volume = 0;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float wanted = (float) loud.getAsDouble();
            if (muted() || wanted <= 0 && volume <= 0.001F) {
                stop();
                return;
            }
            volume += Mth.clamp(wanted - volume, -0.02F, 0.02F);
        }
    }
}
