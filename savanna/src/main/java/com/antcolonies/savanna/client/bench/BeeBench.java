package com.antcolonies.savanna.client.bench;

import java.io.IOException;
import java.io.InputStreamReader;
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

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.antcolonies.savanna.SavannaMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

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
 * poses), {@code flycull} the same with the faces turned away left out, {@code lod} the 7 body boxes only (the card's
 * far look), {@code wall} still bees on a ball (the wall's shimmering part).</li>
 * </ul>
 *
 * Two more stands: {@code bees tess} times how long one nest's faces take to work out when its chunk part is drawn
 * again, {@code bees dirty} has the nests' chunk part drawn again twice a second (what a door, a crop or a torch
 * beside the hives does). The pass's own time goes to {@code run-film/screenshots/bee_bench.txt}; the frames' to the
 * film's {@code frames.txt}. The frame limit is taken off while the bench runs, so the whole-frame column holds the
 * graphics card's work too.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class BeeBench {
    public static final boolean ON = Boolean.getBoolean("antcolonies.beeBench");
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation GEO = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/honey_bee.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/honey_bee.png");
    private static final ResourceLocation SPRITE = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "entity/honey_bee");
    /** The card's scale: a model pixel is 0.008875 blocks. */
    private static final float SCALE = 0.142F;
    private static final float SHINGLE = 0.16F;
    private static final Set<String> HIDDEN = Set.of("stinger", "pollen_l", "pollen_r");
    private static final Set<String> LOD = Set.of("body", "head", "abdomen_1", "abdomen_2", "abdomen_3");
    /** Numbers a face: its normal (3), whether its box is whole (1), four corners of x y z u v. */
    private static final int FACE = 24;

    private BeeBench() {
    }

    // ---------------------------------------------------------------- the bee's faces, ready-made

    /** The bee's faces in blocks, standing at 0 0 0: {@code part} 0 all but wings, 1 wings only, 2 the far look's boxes. */
    private static float[] bake(BakedGeoModel model, int part, float wingUp) {
        List<float[]> faces = new ArrayList<>();
        PoseStack stack = new PoseStack();
        stack.scale(SCALE, SCALE, SCALE);
        for (GeoBone bone : model.topLevelBones()) {
            walk(stack, bone, part, wingUp, faces);
        }
        float[] mesh = new float[faces.size() * FACE];
        for (int i = 0; i < faces.size(); i++) {
            System.arraycopy(faces.get(i), 0, mesh, i * FACE, FACE);
        }
        return mesh;
    }

    private static void walk(PoseStack stack, GeoBone bone, int part, float wingUp, List<float[]> faces) {
        String name = bone.getName();
        if (HIDDEN.contains(name)) {
            return;
        }
        boolean wing = name.startsWith("wing");
        stack.pushPose();
        RenderUtil.prepMatrixForBone(stack, bone);
        if (wing && !Float.isNaN(wingUp)) {       // a flying wing: swung out, then up or down (the fly cloud's way)
            int side = name.endsWith("_l") ? 1 : -1;
            RenderUtil.translateToPivotPoint(stack, bone);
            stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-side * 70));
            stack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side * wingUp));
            RenderUtil.translateAwayFromPivotPoint(stack, bone);
        }
        boolean wanted = part == 0 ? !wing : part == 1 ? wing : LOD.contains(name);
        if (wanted) {
            for (GeoCube cube : bone.getCubes()) {
                stack.pushPose();
                RenderUtil.translateToPivotPoint(stack, cube);
                RenderUtil.rotateMatrixAroundCube(stack, cube);
                RenderUtil.translateAwayFromPivotPoint(stack, cube);
                Matrix4f pose = stack.last().pose();
                Matrix3f normals = stack.last().normal();
                var size = cube.size();
                boolean whole = Math.min(Math.abs(size.x()), Math.min(Math.abs(size.y()), Math.abs(size.z()))) >= 0.25;
                for (GeoQuad quad : cube.quads()) {
                    if (quad == null) {
                        continue;
                    }
                    float[] face = new float[FACE];
                    Vector3f n = normals.transform(new Vector3f(quad.normal())).normalize();
                    face[0] = n.x();
                    face[1] = n.y();
                    face[2] = n.z();
                    face[3] = whole ? 1 : 0;
                    GeoVertex[] corners = quad.vertices();
                    for (int v = 0; v < 4; v++) {
                        Vector3f p = pose.transformPosition(new Vector3f(corners[v].position()));
                        face[4 + v * 5] = p.x();
                        face[5 + v * 5] = p.y();
                        face[6 + v * 5] = p.z();
                        face[7 + v * 5] = corners[v].texU();
                        face[8 + v * 5] = corners[v].texV();
                    }
                    faces.add(face);
                }
                stack.popPose();
            }
        }
        for (GeoBone child : bone.getChildBones()) {
            walk(stack, child, part, wingUp, faces);
        }
        stack.popPose();
    }

    private static float[] body, wingsRest, wingsUp, wingsDown, far;

    private static synchronized boolean ready() {
        if (body != null) {
            return true;
        }
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(GEO);
        if (model == null) {
            return false;
        }
        body = bake(model, 0, Float.NaN);
        wingsRest = bake(model, 1, Float.NaN);
        wingsUp = bake(model, 1, 40);
        wingsDown = bake(model, 1, -22);
        far = bake(model, 2, Float.NaN);
        LOG.info("BeeBench: a bee is {} faces without wings, {} wing faces, {} in the far look", body.length / FACE,
                wingsRest.length / FACE, far.length / FACE);
        return true;
    }

    // ---------------------------------------------------------------- the wall, in the chunk's picture

    private static JsonObject slotFile;

    /** The slots of a hanging stage: each x y z, normal x y z, yaw. */
    private static synchronized float[][] slots(String stage) {
        if (slotFile == null) {
            try (var in = BeeBench.class.getResourceAsStream("/assets/antcolonies/beehive/curtain_slots.json")) {
                slotFile = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException | RuntimeException e) {
                throw new IllegalStateException("BeeBench: no curtain_slots.json", e);
            }
        }
        JsonArray list = slotFile.getAsJsonObject("hanging").getAsJsonObject(stage).getAsJsonArray("slots");
        float[][] slots = new float[list.size()][7];
        for (int i = 0; i < slots.length; i++) {
            JsonObject slot = list.get(i).getAsJsonObject();
            JsonArray pos = slot.getAsJsonArray("pos"), norm = slot.getAsJsonArray("norm");
            for (int k = 0; k < 3; k++) {
                slots[i][k] = pos.get(k).getAsFloat();
                slots[i][3 + k] = norm.get(k).getAsFloat();
            }
            slots[i][6] = slot.get("yaw_j").getAsFloat();
        }
        return slots;
    }

    /** The bees a nest of this honey level carries (see the class comment). */
    private static float[][] wallSlots(int honey) {
        float[][] mature = slots("stage_6");
        return switch (honey) {
            case 0 -> slots("stage_0");
            case 1 -> slots("stage_3");
            case 3 -> slots("stage_7");
            case 4 -> Arrays.copyOfRange(mature, 120, mature.length);                     // the lowest launch ranks flew
            case 5 -> Arrays.copyOfRange(mature, mature.length - Math.round(mature.length * 0.34F), mature.length);
            default -> mature;
        };
    }

    /** A bee's place on the wall: head up along the comb, its feet on it, tipped like a roof tile (the card's basis). */
    private static Matrix4f cling(float[] slot) {
        Vector3f n = new Vector3f(slot[3], slot[4], slot[5]).normalize();
        Vector3f u = new Vector3f(0, 1, 0).sub(new Vector3f(n).mul(n.y()));
        if (u.lengthSquared() < 1.0E-4F) {
            u.set(0, 0, 1);
        }
        u.normalize().rotateAxis(slot[6], n.x(), n.y(), n.z());
        Vector3f x = new Vector3f(u).cross(n);
        Matrix4f m = new Matrix4f(x.x(), x.y(), x.z(), 0, n.x(), n.y(), n.z(), 0, -u.x(), -u.y(), -u.z(), 0,
                slot[0] + 0.5F, slot[1], slot[2] + 0.5F, 1);
        return m.rotateX(SHINGLE);
    }

    private static final Map<Integer, List<BakedQuad>> WALLS = new LinkedHashMap<>();

    private static synchronized List<BakedQuad> wall(int honey, TextureAtlasSprite sprite) {
        List<BakedQuad> quads = WALLS.get(honey);
        if (quads != null) {
            return quads;
        }
        if (!ready()) {
            return List.of();
        }
        quads = new ArrayList<>();
        Vector3f p = new Vector3f(), n = new Vector3f();
        for (float[] slot : wallSlots(honey)) {
            Matrix4f m = cling(slot);
            for (float[] mesh : new float[][] {body, wingsRest}) {
                for (int i = 0; i < mesh.length; i += FACE) {
                    m.transformDirection(mesh[i], mesh[i + 1], mesh[i + 2], n).normalize();
                    int normal = ((byte) Math.round(n.x() * 127) & 0xFF) | ((byte) Math.round(n.y() * 127) & 0xFF) << 8
                            | ((byte) Math.round(n.z() * 127) & 0xFF) << 16;
                    int[] data = new int[32];
                    for (int v = 0; v < 4; v++) {
                        int at = i + 4 + v * 5;
                        m.transformPosition(mesh[at], mesh[at + 1], mesh[at + 2], p);
                        data[v * 8] = Float.floatToRawIntBits(p.x());
                        data[v * 8 + 1] = Float.floatToRawIntBits(p.y());
                        data[v * 8 + 2] = Float.floatToRawIntBits(p.z());
                        data[v * 8 + 3] = -1;
                        data[v * 8 + 4] = Float.floatToRawIntBits(sprite.getU(mesh[at + 3]));
                        data[v * 8 + 5] = Float.floatToRawIntBits(sprite.getV(mesh[at + 4]));
                        data[v * 8 + 7] = normal;
                    }
                    // (lit flat, no corner shading: a bee's boxes are far smaller than a block)
                    quads.add(new BakedQuad(data, -1, Direction.getNearest(n.x(), n.y(), n.z()), sprite, true, false));
                }
            }
        }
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
        TextureAtlasSprite sprite = event.getTextureGetter().apply(new Material(InventoryMenu.BLOCK_ATLAS, SPRITE));
        ResourceLocation nest = ResourceLocation.withDefaultNamespace("bee_nest");
        for (Map.Entry<ModelResourceLocation, BakedModel> model : event.getModels().entrySet()) {
            if (model.getKey().id().equals(nest) && !model.getKey().variant().equals("inventory")) {
                model.setValue(new WallModel(model.getValue(), sprite));
            }
        }
        WALLS.clear();
        body = null;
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
        if (level == null || !ready()) {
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
        String key = String.join("+", names).replace(' ', '_');
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType bodies = RenderType.entityCutoutNoCull(TEXTURE), wings = RenderType.entityTranslucent(TEXTURE);
        long written = 0;
        long start = System.nanoTime();
        for (ArmorStand stand : stands) {
            String[] w = stand.getCustomName().getString().split(" ");
            if (w[1].equals("tess")) {
                if (!tessDone) {
                    tessDone = true;
                    tess(mc, level, stand.blockPosition());
                }
            } else if (w[1].equals("dirty")) {
                if (System.nanoTime() - lastDirty > 500_000_000L) {      // twice a second
                    lastDirty = System.nanoTime();
                    BlockPos at = stand.blockPosition();
                    mc.levelRenderer.setBlocksDirty(at.getX(), at.getY(), at.getZ(), at.getX(), at.getY(), at.getZ());
                }
            } else {
                written += swarm(w[1], Integer.parseInt(w[2]), stand.position(), eye, time, level, buffers, bodies, wings);
            }
        }
        buffers.endBatch(bodies);
        buffers.endBatch(wings);
        float ms = (System.nanoTime() - start) / 1_000_000.0F;
        TIMES.computeIfAbsent(key, k -> new ArrayList<>()).add(ms);
        long[] sum = FACES.computeIfAbsent(key, k -> new long[2]);
        sum[0] += written;
        sum[1]++;
        if (frame % 120 == 0) {
            write(mc);
        }
    }

    /** The bees round one stand; returns the faces written. */
    private static long swarm(String mode, int count, Vec3 middle, Vec3 eye, double time, ClientLevel level,
            MultiBufferSource buffers, RenderType bodies, RenderType wings) {
        boolean cull = mode.equals("flycull"), lod = mode.equals("lod"), still = mode.equals("wall");
        long written = 0;
        Matrix4f m = new Matrix4f();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int pass = 0; pass < (lod ? 1 : 2); pass++) {
            VertexConsumer buffer = buffers.getBuffer(pass == 0 ? bodies : wings);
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
                float[] mesh = lod ? far : pass == 0 ? body : still ? wingsRest : (frame + i) % 2 == 0 ? wingsUp : wingsDown;
                int colour = pass == 1 && !still ? 0xB8FFFFFF : 0xFFFFFFFF;
                written += draw(m, mesh, buffer, light, colour, cull);
            }
        }
        return written;
    }

    /** One bee's ready faces through its matrix (as the framework's {@code BoneMesh.draw}). */
    private static int draw(Matrix4f m, float[] mesh, VertexConsumer buffer, int light, int colour, boolean cull) {
        float m00 = m.m00(), m01 = m.m01(), m02 = m.m02(), m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
        float m20 = m.m20(), m21 = m.m21(), m22 = m.m22(), m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
        int written = 0;
        for (int i = 0; i < mesh.length; i += FACE) {
            float x = mesh[i], y = mesh[i + 1], z = mesh[i + 2];
            float nx = m00 * x + m10 * y + m20 * z, ny = m01 * x + m11 * y + m21 * z, nz = m02 * x + m12 * y + m22 * z;
            int v = i + 4;
            x = mesh[v];
            y = mesh[v + 1];
            z = mesh[v + 2];
            float px = m00 * x + m10 * y + m20 * z + m30, py = m01 * x + m11 * y + m21 * z + m31, pz = m02 * x + m12 * y + m22 * z + m32;
            if (cull && mesh[i + 3] != 0 && nx * px + ny * py + nz * pz > 0.02F) {
                continue;                       // the eye is behind this side of a whole box
            }
            buffer.addVertex(px, py, pz, colour, mesh[v + 3], mesh[v + 4], OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
            for (v += 5; v < i + FACE; v += 5) {
                x = mesh[v];
                y = mesh[v + 1];
                z = mesh[v + 2];
                buffer.addVertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31,
                        m02 * x + m12 * y + m22 * z + m32, colour, mesh[v + 3], mesh[v + 4], OverlayTexture.NO_OVERLAY, light,
                        nx, ny, nz);
            }
            written++;
        }
        return written;
    }

    /** How long each bee nest near the stand takes to work out when its chunk part is drawn again (40 goes each). */
    private static void tess(Minecraft mc, ClientLevel level, BlockPos near) {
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
        NOTES.put("tess", note.toString());
        LOG.info("BeeBench: working a nest's faces out:{}", note);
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
