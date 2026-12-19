package com.antcolonies.savanna.client.dust;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleSupplier;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaParticles;
import com.antcolonies.savanna.registry.SavannaSounds;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * The falls of the highland and the drylands in the game ({@code docs/plans/highland.md}, step 6), on each player's own computer: one chunk a tick is looked over for the feet of
 * falling water ({@link LevelFalls}), round and round within 6 chunks; {@link FallsAir} lets go the foam and spray and says how loud they are, {@link FallBow}
 * where a rainbow stands. A fall a player makes there counts as well (the tag {@code living_falls}: the lands where they do). {@link DustClouds} calls it.
 */
final class Falls {
    private static final int CHUNKS = 6;
    private static final int[][] ROUND = round();
    private static final TagKey<Biome> LANDS = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "living_falls"));

    private static final FallsAir AIR = new FallsAir(new Random());
    private static final FallBow BOW = new FallBow();
    private static final FallsAir.Heard HEARD = new FallsAir.Heard();
    private static final Long2ObjectOpenHashMap<List<FallsAir.Foot>> FOUND = new Long2ObjectOpenHashMap<>();
    private static final List<FallsAir.Foot> FEET = new ArrayList<>();
    private static final List<Particle> PUFFS = new ArrayList<>(), FROTH = new ArrayList<>();
    private static int turn;
    private static boolean bow;
    private static Voice rumble, roar;
    private static GroveVoices.Around about;

    private Falls() {
    }

    private static int[][] round() {
        List<int[]> all = new ArrayList<>();
        for (int x = -CHUNKS; x <= CHUNKS; x++) {
            for (int z = -CHUNKS; z <= CHUNKS; z++) {
                all.add(new int[] {x, z});
            }
        }
        all.sort(Comparator.comparingInt(c -> c[0] * c[0] + c[1] * c[1]));
        return all.toArray(int[][]::new);
    }

    static void clear() { // (their sounds end by themselves with the world)
        FOUND.clear();
        FEET.clear();
        PUFFS.clear();
        FROTH.clear();
        turn = 0;
        bow = false;
        Arrays.fill(BOW.bright, 0);
        rumble = roar = null;
        about = null;
        HEARD.rumble = HEARD.roar = HEARD.round = 0;
    }

    static void tick(ClientLevel level, Vec3 eye, double wanted) {
        look(level, Mth.floor(eye.x) >> 4, Mth.floor(eye.z) >> 4);
        PUFFS.removeIf(p -> !p.isAlive());
        FROTH.removeIf(p -> !p.isAlive());
        AIR.tick(FEET, OUT, PUFFS.size(), FROTH.size(), eye.x, eye.y, eye.z, wanted);
        bow = (bow || !FEET.isEmpty()) && BOW.tick(FEET, eye.x, eye.y, eye.z, level.getTimeOfDay(1), 1 - level.getRainLevel(1), level.getMoonBrightness(), wanted);
        FallsAir.heard(FEET, eye.x, eye.y, eye.z, HEARD);
        if (HEARD.rumble > 0.01 && gone(rumble)) {
            rumble = GroveVoices.start(new Voice(SavannaSounds.FALLS_RUMBLE.get(), () -> HEARD.rumble));
        }
        if (HEARD.roar > 0.01 && gone(roar)) {
            roar = GroveVoices.start(new Voice(SavannaSounds.FALLS_ROAR.get(), () -> HEARD.roar));
        }
        if (HEARD.round > 0.01 && (about == null || about.isStopped() || GroveVoices.lost(about, about.born))) {
            about = GroveVoices.start(new GroveVoices.Around(SavannaSounds.FALLS_NEAR.get(), () -> HEARD.round));
        }
    }

    private static boolean gone(Voice voice) {
        return voice == null || voice.isStopped() || GroveVoices.lost(voice, voice.born);
    }

    /** One chunk a tick, the nearest first; what lies too far now is forgotten. */
    private static void look(ClientLevel level, int cx, int cz) {
        int[] way = ROUND[turn];
        turn = (turn + 1) % ROUND.length;
        long key = ChunkPos.asLong(cx + way[0], cz + way[1]);
        LevelChunk chunk = level.getChunkSource().getChunk(cx + way[0], cz + way[1], false);
        List<FallsAir.Foot> feet = chunk == null ? List.of() : LevelFalls.read(level, chunk);
        if (!feet.isEmpty()) {
            FallsAir.Foot f = feet.get(0);
            feet = level.getBiome(BlockPos.containing(f.x(), f.low(), f.z())).is(LANDS) ? feet : List.of();
        }
        boolean changed = feet.isEmpty() ? FOUND.remove(key) != null : !feet.equals(FOUND.put(key, feet));
        if (turn == 0) {
            changed |= FOUND.keySet().removeIf((long k) -> Math.abs(ChunkPos.getX(k) - cx) > CHUNKS + 1 || Math.abs(ChunkPos.getZ(k) - cz) > CHUNKS + 1);
        }
        if (changed) {
            FEET.clear();
            FOUND.values().forEach(FEET::addAll);
        }
    }

    private static final FallsAir.Out OUT = new FallsAir.Out() {
        @Override
        public void foam(double x, double y, double z, double wayX, double wayZ, double big) {
            let(PUFFS, SavannaParticles.CASCADE_FOAM.get(), x, y, z, wayX, big, wayZ);
        }

        @Override
        public void spray(double x, double y, double z, double wayX, double wayZ, double big) {
            let(PUFFS, SavannaParticles.CASCADE_SPRAY.get(), x, y, z, wayX, big, wayZ);
        }

        @Override
        public void froth(double x, double y, double z, double wayX, double wayZ) {
            if (water(x, y, z)) {
                let(FROTH, SavannaParticles.CASCADE_SURFACE.get(), x, y + 0.02, z, wayX, 0, wayZ);
            }
        }

        @Override
        public void ring(double x, double y, double z) {
            if (water(x, y, z)) {
                let(FROTH, SavannaParticles.CASCADE_RING.get(), x, y + 0.03, z, 0, 0, 0);
            }
        }
    };

    /** Open water's top lies there. */
    private static boolean water(double x, double y, double z) {
        ClientLevel level = Minecraft.getInstance().level;
        BlockPos at = BlockPos.containing(x, y, z);
        return level != null && level.getFluidState(at).isSource() && level.getBlockState(at.above()).isAir();
    }

    private static void let(List<Particle> up, ParticleOptions type, double x, double y, double z, double vx, double vy, double vz) {
        Particle p = Minecraft.getInstance().particleEngine.createParticle(type, x, y, z, vx, vy, vz);
        if (p != null) {
            up.add(p);
        }
    }

    // ---------------------------------------------------------------- the rainbow

    private static final double[][] ONE = new double[FallBow.COLOURS.length][3], TWO = new double[FallBow.COLOURS.length][3];
    private static final float THICK = 0.42F;

    /** The bow, a strip to each colour, added to what lies behind it; rock before the mist hides it. */
    static void render(float partial) {
        if (!bow) {
            return;
        }
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int n = FallBow.COLOURS.length;
        for (int k = 0; k < FallBow.STEPS; k++) {
            int next = (k + 1) % FallBow.STEPS;
            float a = (float) Mth.lerp(partial, BOW.was[k], BOW.bright[k]) * THICK, b = (float) Mth.lerp(partial, BOW.was[next], BOW.bright[next]) * THICK;
            if (a < 0.002F && b < 0.002F) {
                continue;
            }
            double fa = a < 0.002F ? BOW.far[next] : BOW.far[k], fb = b < 0.002F ? BOW.far[k] : BOW.far[next];
            for (int c = 0; c < n; c++) {
                double angle = Mth.lerp(c / (n - 1.0), FallBow.INNER, FallBow.OUTER);
                BOW.way(k, angle, ONE[c]);
                BOW.way(next, angle, TWO[c]);
            }
            for (int c = 0; c < n - 1; c++) {
                corner(out, ONE[c], fa, c, a);
                corner(out, ONE[c + 1], fa, c + 1, a);
                corner(out, TWO[c + 1], fb, c + 1, b);
                corner(out, TWO[c], fb, c, b);
            }
        }
        MeshData mesh = out.build();
        if (mesh == null) {
            return;
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }

    private static void corner(BufferBuilder out, double[] way, double far, int colour, float bright) {
        float[] c = FallBow.COLOURS[colour];
        float pale = (float) BOW.pale, edge = colour == 0 || colour == FallBow.COLOURS.length - 1 ? 0 : 1; // (it melts away at both edges)
        out.addVertex((float) (way[0] * far), (float) (way[1] * far), (float) (way[2] * far))
                .setColor(Mth.lerp(pale, c[0], 0.85F), Mth.lerp(pale, c[1], 0.9F), Mth.lerp(pale, c[2], 1), bright * edge);
    }

    // ---------------------------------------------------------------- the sound

    /** The falls from where they are, all of them one voice: as loud as {@link FallsAir#heard} says, which knows how far they are. */
    private static final class Voice extends AbstractTickableSoundInstance {
        private final DoubleSupplier loud;
        final long born;

        Voice(SoundEvent sound, DoubleSupplier loud) {
            super(sound, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.loud = loud;
            born = Minecraft.getInstance().level.getGameTime();
            attenuation = Attenuation.NONE;
            looping = true;
            delay = 0;
            volume = 0;
            x = HEARD.x;
            y = HEARD.y;
            z = HEARD.z;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float wanted = Minecraft.getInstance().level == null ? 0 : (float) loud.getAsDouble();
            if (wanted <= 0.001F && volume <= 0.001F) {
                stop();
                return;
            }
            x += (HEARD.x - x) * 0.15;
            y += (HEARD.y - y) * 0.15;
            z += (HEARD.z - z) * 0.15;
            volume += Mth.clamp(wanted - volume, -0.03F, 0.03F);
        }
    }
}
