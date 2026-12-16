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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What is heard in the red thornveld ({@code docs/plans/red-thornveld.md}, step 5), each from a place of its own: cicadas up in the mopanes and the black thorns through the heat of the day,
 * crickets on the ground under them from dusk on, and the wind in the crowns: round both ears and from the nearest tree ({@link GroveAir.Wind}). (The nightjars were taken out
 * the same day: the user, "it just doesnt fit minecraft".) A singer keeps its place, sings
 * a while and rests a while, and falls silent when somebody comes close, as they do. Where there are no such trees there is none of it, and nothing is heard past {@link #FAR} blocks
 * ({@code sounds.json}: each fades out evenly to there). Minecraft's Ambient/Environment slider turns them down. How loud, how many and how long are my picks; nobody has heard them yet.
 */
final class GroveVoices {
    private static final double FAR = 27;
    /** Every so many ticks the places round the player are looked for, so many columns at once, and each is remembered this long. */
    private static final int LOOKS = 5, COLUMNS = 12, REMEMBERED = 200;
    /** How far apart two of a kind sing, and how many at most. */
    private static final double APART = 7;
    private static final int MOST = 3;

    private static final Random RANDOM = new Random();
    private static final List<Place> PERCHES = new ArrayList<>(), FLOORS = new ArrayList<>();
    private static final List<Singer> CICADAS = new ArrayList<>(), CRICKETS = new ArrayList<>();
    private static final GroveAir.Wind WIND = new GroveAir.Wind();
    private static Rustle rustle;
    private static Around air, leaves;
    private static int nextLook;

    private GroveVoices() {
    }

    /** A crown or a black thorn to sing from, or the ground under or beside one. */
    record Place(double x, double y, double z, boolean crown, long seen) {
        double far(Vec3 from) {
            return Math.sqrt(from.distanceToSqr(x, y, z));
        }
    }

    static void clear() { // (their sounds end by themselves with the world)
        PERCHES.clear();
        FLOORS.clear();
        CICADAS.clear();
        CRICKETS.clear();
        rustle = null;
        air = leaves = null;
        nextLook = 0;
        WIND.set(0, FAR);
    }

    /**
     * {@code steppe}: the rocky steppe's land as well ({@code docs/plans/rocky-steppe.md}, step 6): its trees (corkwoods, rock figs, baobabs) are crowns
     * like the mopanes', its ground and rock a floor for the crickets; {@code open}, 0 to 1: how much of it is round the player (its wind in the open).
     */
    static void tick(ClientLevel level, LevelCanopy land, LevelSteppe steppe, double open, Vec3 eye, double gust, double rain) {
        long now = level.getGameTime(), day = level.getDayTime();
        if (--nextLook <= 0) {
            nextLook = LOOKS;
            look(land, steppe, open > 0, eye, now);
            double dry = rain > 0.1 ? 0 : 1;
            choir(CICADAS, PERCHES, SavannaSounds.CICADA.get(), 0.50F, 2.5, GroveAir.cicadas(day) * dry, eye);
            choir(CRICKETS, FLOORS, SavannaSounds.CRICKET.get(), 0.55F, 4, GroveAir.crickets(day) * dry, eye);
            Place crown = nearest(eye);
            WIND.set(gust * (1 - 0.5 * rain), crown == null ? FAR : crown.far(eye)).open(gust * (1 - 0.5 * rain), open);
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

    /** A few columns round the player, for places to sing from. */
    private static void look(LevelCanopy land, LevelSteppe steppe, boolean onSteppe, Vec3 eye, long now) {
        PERCHES.removeIf(p -> now - p.seen > REMEMBERED || p.far(eye) > FAR);
        FLOORS.removeIf(p -> now - p.seen > REMEMBERED || p.far(eye) > FAR);
        for (int n = 0; n < COLUMNS; n++) {
            double r = (FAR - 3) * Math.sqrt(RANDOM.nextDouble()), a = RANDOM.nextDouble() * Math.PI * 2;
            LevelCanopy.Found c = land.at(Mth.floor(eye.x + r * Math.cos(a)), Mth.floor(eye.z + r * Math.sin(a)));
            boolean crown = c.crown != null;
            if (c.ground != c.ground || !crown && !c.thorn) {
                continue;
            }
            PERCHES.add(new Place(c.x + 0.5, crown ? c.under + 0.8 : c.ground + 1.2, c.z + 0.5, crown, now));
            FLOORS.add(new Place(c.x + 0.5, c.ground + 0.1, c.z + 0.5, false, now));
        }
        for (int n = 0; n < COLUMNS && onSteppe; n++) { // (only while the steppe is near: its reader takes any tree's leaves for a crown)
            double r = (FAR - 3) * Math.sqrt(RANDOM.nextDouble()), a = RANDOM.nextDouble() * Math.PI * 2;
            LevelSteppe.Found c = steppe.at(Mth.floor(eye.x + r * Math.cos(a)), Mth.floor(eye.z + r * Math.sin(a)));
            if (c.ground != c.ground || c.pool) {
                continue;
            }
            if (c.crown == c.crown) {
                PERCHES.add(new Place(c.x + 0.5, c.crown + 0.8, c.z + 0.5, true, now));
            }
            if (c.ours || c.hotRock || c.crown == c.crown) { // (crickets call from the cracks in the rock and the grit and grass at its foot)
                FLOORS.add(new Place(c.x + 0.5, c.ground + 0.1, c.z + 0.5, false, now));
            }
        }
    }

    /** Whether Minecraft plays it no longer, or never did (all sound turned off, the resources loaded anew): another takes its place. */
    static boolean lost(SoundInstance voice, long born) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getGameTime() - born > 40 && !mc.getSoundManager().isActive(voice);
    }

    private static Place nearest(Vec3 eye) {
        Place best = null;
        for (Place p : PERCHES) {
            best = p.crown && (best == null || p.far(eye) < best.far(eye)) ? p : best;
        }
        return best;
    }

    /** Keeps as many singing as the hour wants, each at a place of its own. */
    static void choir(List<Singer> singers, List<Place> places, SoundEvent song, float loud, double shy, double hour, Vec3 eye) {
        singers.removeIf(s -> s.isStopped() || lost(s, s.born));
        for (Singer s : singers) {
            s.hour = hour;
        }
        if (hour <= 0 || singers.size() >= MOST || places.isEmpty() || RANDOM.nextInt(6) != 0) { // (they strike up one after another)
            return;
        }
        Place at = places.get(RANDOM.nextInt(places.size()));
        if (at.far(eye) < shy + 1 || singers.stream().anyMatch(s -> Mth.square(s.getX() - at.x) + Mth.square(s.getZ() - at.z) < APART * APART)) {
            return;
        }
        Singer singer = new Singer(song, at, loud * (0.75F + 0.25F * RANDOM.nextFloat()), shy, hour);
        singers.add(singer);
        Minecraft.getInstance().getSoundManager().queueTickingSound(singer);
    }

    /** One insect singing on and on from one place: up and down with the hour, resting now and then, hushed by whoever comes near. */
    static final class Singer extends AbstractTickableSoundInstance {
        private final float loud;
        private final double shy;
        private double hour;
        final long born;
        /** Ticks left of this bout (under 0: of this rest), and of a hush. */
        private int bout, hushed;

        Singer(SoundEvent song, Place at, float loud, double shy, double hour) {
            super(song, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            x = at.x;
            y = at.y;
            z = at.z;
            this.loud = loud;
            born = Minecraft.getInstance().level.getGameTime();
            this.shy = shy;
            this.hour = hour;
            looping = true;
            delay = 0;
            volume = 0;
            pitch = 0.94F + random.nextFloat() * 0.12F;
            bout = 300 + random.nextInt(700);
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > (FAR + 4) * (FAR + 4) || hour <= 0 && volume <= 0.001F) {
                stop();
                return;
            }
            if (--hushed <= 0) {
                hushed = 0;
                for (Player p : mc.level.players()) {
                    if (!p.isSpectator() && p.distanceToSqr(x, p.getY(), z) < shy * shy && Math.abs(p.getY() - y) < 4) {
                        hushed = 80 + random.nextInt(100);
                        break;
                    }
                }
            }
            if (bout > 0 && --bout == 0) {
                bout = -60 - random.nextInt(240);
            } else if (bout < 0 && ++bout == 0) {
                bout = 300 + random.nextInt(700);
            }
            float wanted = bout < 0 || hushed > 0 ? 0 : loud * (float) hour;
            volume += Mth.clamp(wanted - volume, hushed > 0 ? -0.12F : -0.02F, 0.012F); // (it stops short, it strikes up slowly)
        }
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
            if (crown == null && volume <= 0.001F) {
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
            if (wanted <= 0 && volume <= 0.001F) {
                stop();
                return;
            }
            volume += Mth.clamp(wanted - volume, -0.02F, 0.02F);
        }
    }
}
