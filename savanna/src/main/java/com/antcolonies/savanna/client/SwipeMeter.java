package com.antcolonies.savanna.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import javax.imageio.ImageIO;

import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;

import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.driver.nest.SoilPile;
import com.antcolonies.savanna.driver.nest.SoilPileRenderer;
import com.antcolonies.savanna.driver.nest.SwipeBench;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import software.bernie.geckolib.event.GeoRenderEvent;

/**
 * Two meters for the driver ants' swipe, on the test wall of {@link SwipeBench}; off in every ordinary game. Both begin by
 * themselves once the bench stands (the film's command) and write into {@code run-film/screenshots/}.
 *
 * <p><b>Cost</b> ({@code ./gradlew runFilm -PswipeCost -PfilmSize=1920x1080 -PfilmScene=tools/film/swipe_cost.film}): 0, 1, 4 and
 * 8 digging ants by turns, five rounds, each round in another order: {@code swipe_cost.txt}.
 *
 * <p><b>Flicker</b> ({@code ./gradlew runFilm -PswipeFlicker -PfilmScene=tools/film/swipe_flicker.film}): every frame drawn round the moment
 * the cubes leave the wall, against the last one before it: {@code swipe_flicker/}.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class SwipeMeter {
    private static final boolean COST = Boolean.getBoolean("antcolonies.swipeCost"), FLICKER = Boolean.getBoolean("antcolonies.swipeFlicker");
    private static final Logger LOG = LogUtils.getLogger();
    private static boolean done;

    private SwipeMeter() {
    }

    /** The bench's hidden ants are not drawn at all. */
    @SubscribeEvent
    public static void onAnt(GeoRenderEvent.Entity.Pre event) {
        if (SwipeBench.ON && event.getEntity() instanceof DriverAntEntity ant && ant.getCustomName() != null && SwipeBench.HIDDEN.equals(ant.getCustomName().getString())) {
            event.setCanceled(true);
        }
    }

    private static double middle(List<Double> of, double part) {
        double[] v = of.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        return v.length == 0 ? Double.NaN : v[Math.min(v.length - 1, (int) (v.length * part))];
    }

    private static Path file(String name) throws IOException {
        Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots").resolve(name);
        Files.createDirectories(file.getParent());
        return file;
    }

    // ---------------------------------------------------------------- what they cost

    private static final int[] ANTS = {0, 1, 4, 8};
    private static final int ROUNDS = 5;
    /** A swipe takes 4.1 seconds: after one all of them are at it, and each look sees a whole one of every ant. */
    private static final long SETTLE = 4_300_000_000L, LOOK = 4_200_000_000L;
    private static final int FRAME = 0, SOIL = 1, CARD = 2, SERVER = 3, CLIENT = 4, SLOW = 5, SLOWEST = 6, SECTIONS = 7;
    private static final String[] WHAT = {"frame", "soil drawing", "card", "server tick", "client tick", "frame, 95 of 100", "slowest frame", "sections/s"};

    /** By ants, round and kind. */
    private static final double[][][] FOUND = new double[ANTS.length][ROUNDS][WHAT.length];
    private static final List<List<Double>> NOW = new ArrayList<>();
    private static final ArrayDeque<Integer> ASKED = new ArrayDeque<>(), FREE = new ArrayDeque<>();
    private static final AtomicInteger BUILT = new AtomicInteger();
    private static int step = -1;
    private static long stepAt, frameAt, clientAt, soilTook;
    private static volatile long serverAt, serverTook = -1;
    private static boolean asking, looking;

    /** The same drawing with a clock round it: writing the soil's faces, not the card's work on them. */
    @EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Clock {
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
            if (COST) {
                event.registerEntityRenderer(SavannaEntities.SOIL_PILE.get(), Timed::new);
            }
        }
    }

    private static final class Timed extends EntityRenderer<SoilPile> {
        private final SoilPileRenderer real;

        Timed(EntityRendererProvider.Context context) {
            super(context);
            real = new SoilPileRenderer(context);
        }

        @Override
        public ResourceLocation getTextureLocation(SoilPile pile) {
            return real.getTextureLocation(pile);
        }

        @Override
        public void render(SoilPile pile, float yaw, float part, PoseStack poses, MultiBufferSource buffers, int light) {
            long from = System.nanoTime();
            real.render(pile, yaw, part, poses, buffers, light);
            soilTook += System.nanoTime() - from;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void frameBegins(RenderFrameEvent.Pre event) {
        SwipeBench.Spot spot = SwipeBench.spot();
        if (!COST || done || step < 0 && spot == null) {
            return;
        }
        long now = System.nanoTime();
        note(FRAME, (now - frameAt) / 1.0E6);
        note(SOIL, soilTook / 1.0E6);
        frameAt = now;
        soilTook = 0;
        if (step < 0 || now - stepAt > SETTLE + LOOK) {
            next(spot, now);
        } else if (!looking && now - stepAt > SETTLE) {
            looking = true;
            BUILT.set(0);
        }
        while (!ASKED.isEmpty() && GL15C.glGetQueryObjecti(ASKED.peek(), GL15C.GL_QUERY_RESULT_AVAILABLE) != 0) {
            int query = ASKED.poll();
            note(CARD, GL33C.glGetQueryObjectui64(query, GL15C.GL_QUERY_RESULT) / 1.0E6);
            FREE.add(query);
        }
        if (!done) {
            int query = FREE.isEmpty() ? GL15C.glGenQueries() : FREE.poll();
            GL15C.glBeginQuery(GL33C.GL_TIME_ELAPSED, query);
            ASKED.add(query);
            asking = true;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void frameEnds(RenderFrameEvent.Post event) {
        if (asking) {
            asking = false;
            GL15C.glEndQuery(GL33C.GL_TIME_ELAPSED);
        }
    }

    /** Which number of ants a step has: each round begins with another one. */
    private static int ants(int step) {
        return (step + step / ANTS.length) % ANTS.length;
    }

    private static void next(SwipeBench.Spot spot, long now) {
        if (step >= 0) {
            double[] found = FOUND[ants(step)][step / ANTS.length];
            for (int k = FRAME; k <= CLIENT; k++) {
                found[k] = middle(NOW.get(k), 0.5);
            }
            found[SLOW] = middle(NOW.get(FRAME), 0.95);
            found[SLOWEST] = middle(NOW.get(FRAME), 1.0);
            found[SECTIONS] = BUILT.get() * 1.0E9 / (now - stepAt - SETTLE);
        }
        looking = false;
        if (++step == ANTS.length * ROUNDS || spot == null) {
            done = true;
            writeCost();
            return;
        }
        NOW.clear();
        for (int k = 0; k < WHAT.length; k++) {
            NOW.add(new ArrayList<>());
        }
        stepAt = now;
        Minecraft mc = Minecraft.getInstance();
        mc.options.framerateLimit().set(260);
        mc.options.enableVsync().set(false);
        int want = ANTS[ants(step)];
        mc.getSingleplayerServer().execute(() -> SwipeBench.build(spot, want));
    }

    private static void note(int kind, double ms) {
        if (looking) {
            NOW.get(kind).add(ms);
        }
    }

    /** (On the threads that build the chunks' pictures.) */
    @SubscribeEvent
    public static void sectionBuilt(AddSectionGeometryEvent event) {
        if (COST) {
            BUILT.incrementAndGet();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void clientBefore(ClientTickEvent.Pre event) {
        clientAt = System.nanoTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void clientAfter(ClientTickEvent.Post event) {
        clientTicks++;
        if (COST) {
            note(CLIENT, (System.nanoTime() - clientAt) / 1.0E6);
            long took = serverTook;
            if (took >= 0) {
                serverTook = -1;
                note(SERVER, took / 1.0E6);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void serverBefore(ServerTickEvent.Pre event) {
        serverAt = System.nanoTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void serverAfter(ServerTickEvent.Post event) {
        if (COST) {
            serverTook = System.nanoTime() - serverAt;
        }
    }

    private static void writeCost() {
        StringBuilder out = new StringBuilder("What digging driver ants cost: milliseconds, the middle of " + ROUNDS + " looks (lowest to highest)\n");
        for (int k = 0; k < WHAT.length; k++) {
            out.append(String.format(Locale.ROOT, "%-17s", WHAT[k]));
            for (int a = 0; a < ANTS.length; a++) {
                double[] v = new double[ROUNDS];
                for (int r = 0; r < ROUNDS; r++) {
                    v[r] = FOUND[a][r][k];
                }
                Arrays.sort(v);
                out.append(String.format(Locale.ROOT, " | %d ants %7.3f (%.3f to %.3f)", ANTS[a], v[ROUNDS / 2], v[0], v[ROUNDS - 1]));
            }
            out.append('\n');
        }
        Minecraft mc = Minecraft.getInstance();
        out.append(String.format(Locale.ROOT, "%d x %d pixels, %s%n", mc.getWindow().getWidth(), mc.getWindow().getHeight(), GL11C.glGetString(GL11C.GL_RENDERER)));
        LOG.info("Swipe bench, costs:\n{}", out);
        try {
            Files.writeString(file("swipe_cost.txt"), out);
        } catch (IOException e) {
            LOG.error("Swipe bench: the costs could not be written", e);
        }
    }

    // ---------------------------------------------------------------- does a frame flicker

    private static final int SEEN = 20, BEFORE = 6, AFTER = 12, WORST = 3, ENLARGED = 4;
    /** Room round the cubes (pixels). */
    private static final int ROUND = 6;

    /** One frame's picture: three bytes a pixel, the lowest row first. */
    private record Shot(byte[] pixels, long at, boolean ticked) {
    }

    /** One swipe: its frames, the first of them on which the cubes are gone, and where on the picture they were. */
    private static final class Swipe {
        final List<Shot> shots = new ArrayList<>();
        final int number, cubes;
        final int x0, y0, x1, y1;
        int first;
        /** The greatest change from one frame to the next, the mean of the pixels, and the frame it came with. */
        double jump;
        int jumpAt;

        Swipe(int number, int cubes, int[] box) {
            this.number = number;
            this.cubes = cubes;
            x0 = box[0];
            y0 = box[1];
            x1 = box[2];
            y1 = box[3];
        }
    }

    private static final ArrayDeque<Shot> LAST = new ArrayDeque<>();
    private static final List<Swipe> KEPT = new ArrayList<>();
    private static final StringBuilder FRAMES = new StringBuilder();
    private static long[] masks;
    @javax.annotation.Nullable
    private static Swipe now;
    private static int swipes, side, clientTicks, ticksSeen;

    @SubscribeEvent
    public static void worldDrawn(RenderLevelStageEvent event) {
        SwipeBench.Spot spot = SwipeBench.spot();
        if (!FLICKER || done || spot == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        List<BlockPos> digs = spot.digs();
        long[] was = masks;
        masks = digs.stream().mapToLong(block -> CutSoils.remaining(mc.level, block)).toArray();
        Shot shot = new Shot(read(mc.getMainRenderTarget()), System.nanoTime(), clientTicks != ticksSeen);
        ticksSeen = clientTicks;
        if (now == null && was != null) {
            List<Vec3> gone = new ArrayList<>();
            for (int i = 0; i < masks.length; i++) {
                for (long left = was[i] & ~masks[i]; left != 0; left &= left - 1) {
                    int c = Long.numberOfTrailingZeros(left);
                    gone.add(Vec3.atLowerCornerOf(digs.get(i)).add(CubeMask.x(c) / 4.0, CubeMask.y(c) / 4.0, CubeMask.z(c) / 4.0));
                }
            }
            int[] box = gone.isEmpty() || LAST.isEmpty() ? null : box(gone, event);
            if (box != null) {
                now = new Swipe(++swipes, gone.size(), box);
                now.shots.addAll(LAST);
                now.first = LAST.size();
            }
        }
        if (now != null) {
            now.shots.add(shot);
            if (now.shots.size() == now.first + AFTER) {
                finish(now);
                now = null;
            }
        }
        LAST.add(shot);
        if (LAST.size() > BEFORE) {
            LAST.poll();
        }
    }

    /** The picture's middle square, as high as the picture. */
    private static byte[] read(RenderTarget target) {
        side = Math.min(target.width, target.height);
        ByteBuffer into = MemoryUtil.memAlloc(side * side * 3);
        GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, target.frameBufferId);
        GL11C.glPixelStorei(GL11C.GL_PACK_ALIGNMENT, 1);
        GL11C.glReadPixels((target.width - side) / 2, (target.height - side) / 2, side, side, GL11C.GL_RGB, GL11C.GL_UNSIGNED_BYTE, into);
        byte[] pixels = new byte[side * side * 3];
        into.get(0, pixels);
        MemoryUtil.memFree(into);
        return pixels;
    }

    /** Where these cubes are on that square: x0, y0, x1, y1; null when half of them or more is out of it. */
    @javax.annotation.Nullable
    private static int[] box(List<Vec3> cubes, RenderLevelStageEvent event) {
        Vec3 eye = event.getCamera().getPosition();
        Matrix4f all = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        double x0 = 1.0E9, y0 = 1.0E9, x1 = -1.0E9, y1 = -1.0E9;
        for (Vec3 cube : cubes) {
            for (int c = 0; c < 8; c++) {
                Vector4f p = all.transform(new Vector4f((float) (cube.x + (c & 1) * 0.25 - eye.x), (float) (cube.y + (c >> 1 & 1) * 0.25 - eye.y), (float) (cube.z + (c >> 2) * 0.25 - eye.z), 1));
                if (p.w <= 0) {
                    return null;
                }
                double x = (p.x / p.w + 1) / 2 * target.width - (target.width - side) / 2, y = (p.y / p.w + 1) / 2 * target.height - (target.height - side) / 2;
                x0 = Math.min(x0, x);
                x1 = Math.max(x1, x);
                y0 = Math.min(y0, y);
                y1 = Math.max(y1, y);
            }
        }
        int[] box = {(int) Math.max(0, x0 - ROUND), (int) Math.max(0, y0 - ROUND), (int) Math.min(side, x1 + ROUND), (int) Math.min(side, y1 + ROUND)};
        return box[2] <= box[0] || box[3] <= box[1] || (box[2] - box[0]) * (double) (box[3] - box[1]) < 0.5 * (x1 - x0) * (y1 - y0) ? null : box;
    }

    /** The greatest and the mean difference (0 to 255, a pixel's most changed colour) of two pictures where the cubes were. */
    private static double[] differ(Swipe s, int a, int b) {
        byte[] p = s.shots.get(a).pixels(), q = s.shots.get(b).pixels();
        int most = 0;
        long sum = 0;
        for (int y = s.y0; y < s.y1; y++) {
            for (int x = s.x0; x < s.x1; x++) {
                int d = differ(p, q, (y * side + x) * 3);
                most = Math.max(most, d);
                sum += d;
            }
        }
        return new double[] {most, sum / (double) ((s.x1 - s.x0) * (s.y1 - s.y0))};
    }

    private static int differ(byte[] p, byte[] q, int at) {
        int d = 0;
        for (int k = at; k < at + 3; k++) {
            d = Math.max(d, Math.abs((p[k] & 255) - (q[k] & 255)));
        }
        return d;
    }

    private static void finish(Swipe s) {
        FRAMES.append(String.format(Locale.ROOT, "%nswipe %d: %d cubes, %d x %d pixels%n", s.number, s.cubes, s.x1 - s.x0, s.y1 - s.y0));
        for (int n = 0; n < s.shots.size(); n++) {
            double[] far = differ(s, s.first - 1, n), step = n == 0 ? new double[2] : differ(s, n - 1, n);
            if (step[1] > s.jump) {
                s.jump = step[1];
                s.jumpAt = n;
            }
            FRAMES.append(String.format(Locale.ROOT, "%4d  %7.1f ms %s | %3.0f %7.2f | %3.0f %7.2f%n", n - s.first, (s.shots.get(n).at() - s.shots.get(s.first).at()) / 1.0E6,
                    s.shots.get(n).ticked() ? "tick" : "    ", far[0], far[1], step[0], step[1]));
        }
        ALL.add(new double[] {s.number, s.jump, s.jumpAt - s.first, differ(s, s.first - 1, s.first)[1], differ(s, s.first - 1, s.shots.size() - 1)[1]});
        KEPT.add(s);
        KEPT.sort(Comparator.comparingDouble(k -> -k.jump));
        if (KEPT.size() > WORST) {
            KEPT.remove(WORST);
        }
        if (s.number == SEEN) {
            done = true;
            writeFlicker();
        }
    }

    /** By swipe: its number, the greatest jump, the frame of it, the first frame's and the last frame's difference. */
    private static final List<double[]> ALL = new ArrayList<>();

    private static void writeFlicker() {
        StringBuilder out = new StringBuilder("Frames round the moment the cubes are gone in the client's world (frame 0 is the first drawn after it). Differences where the cubes were, 0 to 255,\n"
                + "of each pixel's most changed colour. swipe | greatest mean change from one frame to the next, at frame | mean difference to the last frame before: frame 0, frame " + (AFTER - 1) + "\n");
        for (double[] s : ALL) {
            out.append(String.format(Locale.ROOT, "%3.0f | %7.2f at %3.0f | %7.2f %7.2f%n", s[0], s[1], s[2], s[3], s[4]));
        }
        out.append(String.format(Locale.ROOT, "middle of all | %.2f | %.2f %.2f%n", middle(ALL.stream().map(s -> s[1]).toList(), 0.5), middle(ALL.stream().map(s -> s[3]).toList(), 0.5),
                middle(ALL.stream().map(s -> s[4]).toList(), 0.5)));
        out.append("\nEvery frame: time, whether a game tick came before it | against the last frame before the break: greatest, mean | against the frame before it: greatest, mean\n").append(FRAMES);
        try {
            Files.writeString(file("swipe_flicker/frames.txt"), out);
            for (Swipe s : KEPT) {
                String name = String.format(Locale.ROOT, "swipe_flicker/swipe_%02d_", s.number);
                for (int n = 0; n < s.shots.size(); n++) {
                    int f = n - s.first;
                    ImageIO.write(picture(s.shots.get(n).pixels()), "png", file(name + (f < 0 ? "before_" + -f : String.format(Locale.ROOT, "after_%02d", f)) + ".png").toFile());
                }
                ImageIO.write(difference(s), "png", file(name + "difference.png").toFile());
            }
        } catch (IOException e) {
            LOG.error("Swipe bench: the frames could not be written", e);
        }
        LOG.info("Swipe bench: {} swipes looked at", ALL.size());
    }

    private static BufferedImage picture(byte[] pixels) {
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                int at = ((side - 1 - y) * side + x) * 3;
                image.setRGB(x, y, (pixels[at] & 255) << 16 | (pixels[at + 1] & 255) << 8 | pixels[at + 2] & 255);
            }
        }
        return image;
    }

    /** Where the cubes were, enlarged: the greatest jump from one frame to the next, three times as bright. */
    private static BufferedImage difference(Swipe s) {
        byte[] p = s.shots.get(s.jumpAt - 1).pixels(), q = s.shots.get(s.jumpAt).pixels();
        BufferedImage image = new BufferedImage((s.x1 - s.x0) * ENLARGED, (s.y1 - s.y0) * ENLARGED, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int d = Math.min(255, 3 * differ(p, q, ((s.y1 - 1 - y / ENLARGED) * side + s.x0 + x / ENLARGED) * 3));
                image.setRGB(x, y, d << 16 | d << 8 | d);
            }
        }
        return image;
    }
}
