package com.antcolonies.savanna.client.bench;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.joml.Matrix4f;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.client.bee.BeeBatch;
import com.antcolonies.savanna.client.bee.BeeFaces;
import com.antcolonies.savanna.client.bee.BeeWall;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;

import org.slf4j.Logger;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A measuring bench for Neon's honey bees (2026-12-07, the user: "calculate and measure how much it will cost in
 * game"), not a feature: it is off unless the game is started with {@code -Dantcolonies.beeBench=true}
 * ({@code ./gradlew runFilm -PbeeBench -PfilmScene=tools/film/bee_cost.film}), and then it draws Neon's real worker
 * model ({@code geo/entity/honey_bee.geo.json}, 26 boxes calm) the two ways its handoff card
 * ({@code docs/handoff/east_african_honey_bee.md} on {@code neon/studio}) says the hive's bees are to be drawn:
 *
 * <ul>
 * <li><b>The resting wall, in the chunk's own picture:</b> every {@code minecraft:bee_nest} gets the bees of a hanging
 * hive stamped on it at the card's slots ({@code beehive/curtain_slots.json}), as plain block faces. The nest's
 * {@code honey_level} picks how many: 0 the founding cluster (95), 1 stage 3 (155), 2 the mature hive (230), 3
 * swarming (265), 4 the mature hive after 120 flew off angry (110), 5 smoked (78).</li>
 * <li><b>The flying and shimmering bees, one batched pass a frame:</b> round every armor stand named
 * {@code bees <mode> <count>}: {@code fly} every face of every box (bodies cut-out, wings see-through, two ready wing
 * poses), {@code flycull} the same the game's own way ({@code client/bee/BeeBatch}: no faces turned away, no legs under
 * a pixel wide, no bees off the screen), {@code lod} the body boxes only (the card's far look), {@code wall} still bees
 * on a ball (the wall's shimmering part) with every face, {@code wallcull} the game's own way.</li>
 * </ul>
 *
 * Two more stands: {@code bees tess} times how long one nest's faces take to work out when its chunk part is drawn
 * again, {@code bees dirty} has the nests' chunk part drawn again twice a second (what a door, a crop or a torch
 * beside the hives does). The pass's own time goes to {@code run-film/screenshots/bee_bench.txt}; the frames' to the
 * film's {@code frames.txt}. The frame limit is taken off while the bench runs, so the whole-frame column holds the
 * graphics card's work too.
 *
 * <p>The bee's ready faces, the wall and the batch it measures are the game's own since 2026-12-07
 * ({@code client/bee/BeeFaces}, {@code BeeWall}, {@code BeeBatch}); the bench only places bees and times them.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class BeeBench {
    public static final boolean ON = Boolean.getBoolean("antcolonies.beeBench");
    private static final Logger LOG = LogUtils.getLogger();
    private BeeBench() {
    }

    // ---------------------------------------------------------------- the wall, in the chunk's picture

    /** The bees a nest of this honey level carries (see the class comment). */
    private static float[][] wallSlots(int honey) {
        float[][] mature = com.antcolonies.savanna.bee.HiveSlots.slots("hanging", "stage_6");
        return switch (honey) {
            case 0 -> com.antcolonies.savanna.bee.HiveSlots.slots("hanging", "stage_0");
            case 1 -> com.antcolonies.savanna.bee.HiveSlots.slots("hanging", "stage_3");
            case 3 -> com.antcolonies.savanna.bee.HiveSlots.slots("hanging", "stage_7");
            case 4 -> com.antcolonies.savanna.bee.HiveSlots.afterLaunch(mature, com.antcolonies.savanna.bee.HiveSlots.launched(mature.length));
            case 5 -> com.antcolonies.savanna.bee.HiveSlots.smoked(mature);
            default -> mature;
        };
    }

    private static final Map<Integer, List<BakedQuad>> WALLS = new LinkedHashMap<>();

    private static synchronized List<BakedQuad> wall(int honey, TextureAtlasSprite sprite) {
        List<BakedQuad> quads = WALLS.get(honey);
        if (quads != null) {
            return quads;
        }
        if (!BeeFaces.ready()) {
            return List.of();
        }
        quads = BeeWall.quads(wallSlots(honey), 0, sprite);
        LOG.info("BeeBench: the wall at honey level {} is {} bees, {} faces", honey, wallSlots(honey).length, quads.size());
        WALLS.put(honey, quads);
        return quads;
    }

    /** A bee nest's own model with a wall of bees on it. */
    private static final class WallModel extends BakedModelWrapper<BakedModel> {
        private final TextureAtlasSprite sprite;

        WallModel(BakedModel nest, TextureAtlasSprite sprite) {
            super(nest);
            this.sprite = sprite;
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType type) {
            if (type == RenderType.cutout()) {
                return side != null || state == null ? List.of() : wall(state.getValue(BeehiveBlock.HONEY_LEVEL), sprite);
            }
            return originalModel.getQuads(state, side, rand, data, type);
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
            return ChunkRenderTypeSet.of(RenderType.solid(), RenderType.cutout());
        }
    }

    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.ModifyBakingResult event) {
        if (!ON) {
            return;
        }
        TextureAtlasSprite sprite = event.getTextureGetter().apply(new Material(InventoryMenu.BLOCK_ATLAS, BeeFaces.SPRITE));
        ResourceLocation nest = ResourceLocation.withDefaultNamespace("bee_nest");
        for (Map.Entry<ModelResourceLocation, BakedModel> model : event.getModels().entrySet()) {
            if (model.getKey().id().equals(nest) && !model.getKey().variant().equals("inventory")) {
                model.setValue(new WallModel(model.getValue(), sprite));
            }
        }
        WALLS.clear();
    }

    // ---------------------------------------------------------------- the pass a frame

    /** The pass's time each frame (milliseconds), by what was drawn. */
    private static final Map<String, List<Float>> TIMES = new LinkedHashMap<>();
    private static final Map<String, long[]> FACES = new LinkedHashMap<>();
    private static final Map<String, String> NOTES = new LinkedHashMap<>();
    private static int frame;
    private static boolean tessDone;
    private static long lastDirty;

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (!ON || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !BeeFaces.ready()) {
            return;
        }
        mc.options.framerateLimit().set(260);          // no limit: the whole-frame time then holds the graphics card's work
        frame++;
        Vec3 eye = event.getCamera().getPosition();
        double time = (level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false)) / 20.0;
        Set<String> names = new TreeSet<>();
        List<ArmorStand> stands = new ArrayList<>();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof ArmorStand stand && stand.hasCustomName() && stand.getCustomName().getString().startsWith("bees ")) {
                stands.add(stand);
                names.add(stand.getCustomName().getString().substring(5));
            }
        }
        if (stands.isEmpty()) {
            tessDone = false;
            return;
        }
        // (the scene's name first: two scenes with the same stands are not the same measure)
        String key = com.antcolonies.client.FilmDirector.sceneName() + ":" + String.join("+", names).replace(' ', '_');
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        int height = mc.getWindow().getHeight();
        float reach = BeeBatch.reach(Math.abs(event.getProjectionMatrix().m11()), height);
        float[] widths = BeeFaces.rest().legWidth;
        NOTES.put("legs", String.format(Locale.ROOT, " the picture is %d pixels high; the thinnest leg box is under a pixel past"
                + " %.1f blocks, the thickest past %.1f", height, widths[widths.length - 1] * reach, widths[0] * reach));
        long written = 0;
        long start = System.nanoTime();
        boolean begun = false;
        for (ArmorStand stand : stands) {
            String[] w = stand.getCustomName().getString().split(" ");
            if (w[1].equals("tess")) {
                if (!tessDone) {                       // not before the scene's nests have reached the client
                    tessDone = tess(mc, level, stand.blockPosition());
                }
            } else if (w[1].equals("dirty")) {
                if (System.nanoTime() - lastDirty > 500_000_000L) {      // twice a second
                    lastDirty = System.nanoTime();
                    BlockPos at = stand.blockPosition();
                    mc.levelRenderer.setBlocksDirty(at.getX(), at.getY(), at.getZ(), at.getX(), at.getY(), at.getZ());
                }
            } else {
                if (!begun) {
                    begun = true;
                    ALL.begin(event.getCamera(), event.getProjectionMatrix(), height);
                    REAL.begin(event.getCamera(), event.getProjectionMatrix(), height);
                }
                swarm(w[1], Integer.parseInt(w[2]), stand.position(), eye, time, level);
            }
        }
        if (begun) {
            written = ALL.end(buffers) + REAL.end(buffers);
        }
        float ms = (System.nanoTime() - start) / 1_000_000.0F;
        TIMES.computeIfAbsent(key, k -> new ArrayList<>()).add(ms);
        long[] sum = FACES.computeIfAbsent(key, k -> new long[2]);
        sum[0] += written;
        sum[1]++;
        if (frame % 120 == 0) {
            write(mc);
        }
    }

    /** Every face of every bee, the card's plain version, and the game's own way ({@link BeeBatch}). */
    private static final BeeBatch ALL = new BeeBatch(), REAL = new BeeBatch();

    static {
        ALL.everyFace = true;
    }

    /** The bees round one stand, into the batch its mode names (a mode ending in {@code cull}: the game's own way). */
    private static void swarm(String mode, int count, Vec3 middle, Vec3 eye, double time, ClientLevel level) {
        boolean lod = mode.equals("lod"), still = mode.startsWith("wall");
        BeeBatch batch = mode.endsWith("cull") ? REAL : ALL;
        Matrix4f m = new Matrix4f();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            float h1 = Mth.frac(i * 0.61803F), h2 = Mth.frac(i * 0.38197F + 0.3F), h3 = Mth.frac(i * 0.7548F + 0.6F);
            double x, y, z;
            float yaw, pitch;
            if (still) {                                    // a ball of 0.6 blocks, the bees' backs out
                double lat = Math.acos(1 - 2 * h1), lon = Mth.TWO_PI * h2;
                x = 0.6 * Math.sin(lat) * Math.cos(lon);
                y = 0.6 * Math.cos(lat) - 0.5;
                z = 0.6 * Math.sin(lat) * Math.sin(lon);
                yaw = (float) lon;
                pitch = (float) lat;
            } else {                                        // the card's hollow eye: no bee within 0.68 blocks
                double r = 0.68 + 2.3 * h1, angle = Mth.TWO_PI * h2 + time * (1.5 + 2.5 * h3) / r;
                x = r * Math.cos(angle);
                z = r * Math.sin(angle);
                y = 0.9 * Math.sin(time * (1 + h3) + Mth.TWO_PI * h1);
                yaw = (float) -angle;
                pitch = 0.3F;
            }
            double wx = middle.x + x, wy = middle.y + 1 + y, wz = middle.z + z;
            int light = LevelRenderer.getLightColor(level, at.set(Mth.floor(wx), Mth.floor(wy), Mth.floor(wz)));
            m.translation((float) (wx - eye.x), (float) (wy - eye.y), (float) (wz - eye.z)).rotateY(yaw).rotateX(pitch);
            BeeFaces faces = lod ? BeeFaces.farLook() : still ? BeeFaces.rest() : (frame + i) % 2 == 0 ? BeeFaces.wingsUp() : BeeFaces.wingsDown();
            batch.add(m, faces, light, still ? 0xFFFFFFFF : 0xB8FFFFFF);
        }
    }

    /** How long each bee nest near the stand takes to work out when its chunk part is drawn again (40 goes each). */
    private static boolean tess(Minecraft mc, ClientLevel level, BlockPos near) {
        var blocks = mc.getBlockRenderer();
        RandomSource random = RandomSource.create();
        StringBuilder note = new StringBuilder();
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 24)) {
            for (BlockPos pos : BlockPos.betweenClosed(near.offset(-12, -6, -12), near.offset(12, 6, 12))) {
                BlockState state = level.getBlockState(pos);
                if (!state.is(Blocks.BEE_NEST)) {
                    continue;
                }
                BakedModel model = blocks.getBlockModel(state);
                float[] ms = new float[40];
                int faces = 0;
                long size = 0;
                for (int go = 0; go < ms.length; go++) {
                    long start = System.nanoTime();
                    BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
                    for (RenderType type : model.getRenderTypes(state, random, ModelData.EMPTY)) {
                        blocks.getModelRenderer().tesselateBlock(level, model, state, pos.immutable(), new PoseStack(), builder, true,
                                random, state.getSeed(pos), OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
                    }
                    MeshData made = builder.build();
                    ms[go] = (System.nanoTime() - start) / 1_000_000.0F;
                    if (made != null) {
                        faces = made.drawState().vertexCount() / 4;
                        size = (long) made.drawState().vertexCount() * DefaultVertexFormat.BLOCK.getVertexSize();
                        made.close();
                    }
                }
                Arrays.sort(ms);
                note.append(String.format(Locale.ROOT, " [honey %d: %d faces, %.2f MB, middle %.2f ms, quickest %.2f ms]",
                        state.getValue(BeehiveBlock.HONEY_LEVEL), faces, size / 1048576.0, ms[ms.length / 2], ms[0]));
            }
        }
        if (note.isEmpty()) {
            return false;
        }
        NOTES.put("tess", note.toString());
        LOG.info("BeeBench: working a nest's faces out:{}", note);
        return true;
    }

    private static void write(Minecraft mc) {
        List<String> lines = new ArrayList<>();
        lines.add("# what_was_drawn frames faces_a_frame middle_ms slow_1_in_20_ms slowest_ms average_ms (the bees' pass alone: writing"
                + " the corners and sending them to the graphics card)");
        TIMES.forEach((key, list) -> {
            float[] sorted = new float[list.size()];
            double total = 0;
            for (int i = 0; i < sorted.length; i++) {
                sorted[i] = list.get(i);
                total += sorted[i];
            }
            Arrays.sort(sorted);
            long[] sum = FACES.get(key);
            lines.add(String.format(Locale.ROOT, "%s %d %d %.3f %.3f %.3f %.3f", key, sorted.length, sum[0] / Math.max(1, sum[1]),
                    sorted[sorted.length / 2], sorted[Math.min(sorted.length - 1, (int) (sorted.length * 0.95))],
                    sorted[sorted.length - 1], total / sorted.length));
        });
        NOTES.forEach((key, note) -> lines.add("# " + key + ":" + note));
        Path file = mc.gameDirectory.toPath().resolve("screenshots").resolve("bee_bench.txt");
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("BeeBench: cannot write {}", file, e);
        }
    }
}
