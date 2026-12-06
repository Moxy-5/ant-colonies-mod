package com.antcolonies.savanna.client;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.savanna.animal.KingBaboonSpiderEntity;
import com.antcolonies.savanna.animal.SmallCreature;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Draws the king baboon spider (its model, as every small creature) and the prey it carries in its jaws (2026-12-04, the
 * hunt plan's part C): the very prey it caught, dead, drawn by the prey's own renderer in its held pose, rigid in the frame
 * of the spider's jaw-carrying bone as its carry clips hold it. Where it hangs is worked out offline from the approved
 * carry and read from {@code assets/antcolonies/holds/king_baboon_spider.json} ({@code tools/spider_cricket_duet.py game}):
 * the fang tips' middle in that bone's frame, the prey's turn there and its bite point, so the prey's bite point is at the
 * fang tips whatever the two's sizes. It follows the jaws through every clip: standing, walking, a block's step, down the
 * shaft. The prey is never drawn on its own while held ({@link SmallCreatureRenderer#shouldRender}).
 * <p>
 * Fed in its burrow, it holds the bolus of its meal's hard bits in its jaws till it pushes it out (the hunt plan's C3,
 * {@link com.antcolonies.savanna.animal.SpiderDen#holdsBolus}): drawn by the remains' own renderer, its middle at the
 * fang tips' middle, upright and turned the spider's way, as the bolus left on the ground is drawn (no jump as it is let go).
 * <p>
 * Digging its burrow (the dig plan's step 4 part B, 2026-12-05), it carries each ball of soil in its jaws from its haul's
 * take to its flick ({@link com.antcolonies.savanna.animal.SpiderDigging#holdsBall}): the ball's own model
 * ({@link #BALL}, one ball of the spoil's clod and lump, made by {@code tools/spider_burrow_blocks.py}) at the holds file's
 * {@code ball} point in the body bone's frame, its size the spider's; then in flight to its spoil block
 * ({@link com.antcolonies.savanna.animal.SpiderDigging#ballFlying}), tumbling once over (my pick), where the block takes it.
 */
public class KingBaboonSpiderRenderer extends SmallCreatureRenderer<KingBaboonSpiderEntity> {
    /** One prey's hang in the hold bone's frame, in GeckoLib's frame (x the geo file's the other way). */
    record Hang(Vector3f tips, Quaternionf turn, Vector3f grip) {
    }

    private static final String HOLDS = "/assets/antcolonies/holds/king_baboon_spider.json";
    private static String bone = "body";
    private static Map<String, Hang> hangs;
    /** The ball of soil's middle in the hold bone's frame (GeckoLib's: x the geo file's the other way); null: none. */
    private static Vector3f ballAt;
    /** The ball of soil's model (a block model drawn on its own, its middle at the block's middle). */
    public static final ModelResourceLocation BALL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(com.antcolonies.savanna.SavannaMod.MODID, "block/spider_soil_ball"));

    /** The hold bone's place as drawn this frame, and whether it was drawn. */
    private final Matrix4f bonePose = new Matrix4f();
    private final Matrix3f boneNormal = new Matrix3f();
    private boolean boneSeen;
    /** Where the spider was drawn from (its place, not turned) this frame: the held bolus is drawn upright from there. */
    private final Matrix4f basePose = new Matrix4f();
    private final Matrix3f baseNormal = new Matrix3f();
    /** The bolus drawn in its jaws (made once a world, never put in it). */
    private com.antcolonies.savanna.animal.RemainsEntity heldBolus;

    public KingBaboonSpiderRenderer(EntityRendererProvider.Context context) {
        super(context, new SmallCreatureModel<>("king_baboon_spider"), KingBaboonSpiderEntity.MODEL_SCALE, 0.3F);
        hangs();
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void renderForBone(PoseStack poseStack, KingBaboonSpiderEntity spider, GeoBone b, RenderType renderType,
                    MultiBufferSource buffers, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
                if (b.getName().equals(bone)) {
                    bonePose.set(poseStack.last().pose());
                    boneNormal.set(poseStack.last().normal());
                    boneSeen = true;
                }
            }
        });
    }

    /** The hangs, read once from the file the tools write. */
    static synchronized Map<String, Hang> hangs() {
        if (hangs != null) {
            return hangs;
        }
        Map<String, Hang> out = new HashMap<>();
        try (InputStream in = KingBaboonSpiderRenderer.class.getResourceAsStream(HOLDS)) {
            if (in != null) {
                JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                bone = json.get("bone").getAsString();
                JsonObject prey = json.getAsJsonObject("prey");
                for (String kind : prey.keySet()) {
                    JsonObject h = prey.getAsJsonObject(kind);
                    float[] tips = floats(h.getAsJsonArray("tips")), grip = floats(h.getAsJsonArray("grip"));
                    JsonArray rows = h.getAsJsonArray("turn");
                    float[][] t = new float[3][];
                    for (int r = 0; r < 3; r++) {
                        t[r] = floats(rows.get(r).getAsJsonArray());
                    }
                    // into GeckoLib's frame (x the other way): a point's x negated, a turn's x row and column negated
                    float[][] g = new float[3][3];
                    for (int r = 0; r < 3; r++) {
                        for (int c = 0; c < 3; c++) {
                            g[r][c] = (r == 0) != (c == 0) ? -t[r][c] : t[r][c];
                        }
                    }
                    Matrix3f m = new Matrix3f(g[0][0], g[1][0], g[2][0], g[0][1], g[1][1], g[2][1], g[0][2], g[1][2], g[2][2]);
                    out.put(kind, new Hang(new Vector3f(-tips[0], tips[1], tips[2]), new Quaternionf().setFromNormalized(m),
                            new Vector3f(-grip[0], grip[1], grip[2])));
                }
                if (json.has("ball")) {
                    float[] b = floats(json.getAsJsonObject("ball").getAsJsonArray("at"));
                    ballAt = new Vector3f(-b[0], b[1], b[2]);
                }
            } else {
                com.antcolonies.savanna.SavannaMod.LOGGER.warn("[spider] no holds file {}: its prey drawn nowhere", HOLDS);
            }
        } catch (Exception e) {
            com.antcolonies.savanna.SavannaMod.LOGGER.error("[spider] holds file {} unreadable", HOLDS, e);
        }
        hangs = out;
        return out;
    }

    private static float[] floats(JsonArray a) {
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsFloat();
        }
        return out;
    }

    /** The bolus in its jaws: its middle at the fang tips' middle, upright, turned the spider's way. */
    private void drawBolus(KingBaboonSpiderEntity spider, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        Hang hang = hangs().get("armored_ground_cricket");       // (the fang tips are the same for every prey)
        if (hang == null) {
            return;
        }
        if (heldBolus == null || heldBolus.level() != spider.level()) {
            heldBolus = com.antcolonies.savanna.animal.RemainsEntity.drawn(spider.level(), com.antcolonies.savanna.animal.RemainsEntity.Kind.BOLUS);
            if (heldBolus == null) {
                return;
            }
        }
        float size = spider.den().bolus();
        float turn = spider.pinnedRoot() != null ? spider.pinnedYaw() : spider.yBodyRot;
        heldBolus.drawnAt(size);
        heldBolus.setYRot(turn);
        heldBolus.yRotO = turn;
        heldBolus.setPos(spider.getX(), spider.getY(), spider.getZ());
        // the tips into the view, then back into the spider's place unturned
        Vector3f tips = bonePose.transformPosition(new Vector3f(hang.tips()).div(16.0F));
        new Matrix4f(basePose).invert().transformPosition(tips);
        float middle = com.antcolonies.savanna.animal.RemainsEntity.BOLUS_MIDDLE_PX
                * com.antcolonies.savanna.animal.ArmoredGroundCricketEntity.MODEL_SCALE * size / 16.0F;
        poseStack.pushPose();
        poseStack.last().pose().set(basePose);
        poseStack.last().normal().set(baseNormal);
        poseStack.translate(tips.x, tips.y - middle, tips.z);
        try {
            drawHeld(heldBolus, partialTick, poseStack, buffers, packedLight);
        } finally {
            poseStack.popPose();
        }
    }

    /** The ball of soil's model drawn where the pose stack stands, its middle there, at this size. */
    private static void drawBall(PoseStack poseStack, MultiBufferSource buffers, int packedLight, float size) {
        poseStack.scale(size, size, size);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        var model = Minecraft.getInstance().getModelManager().getModel(BALL);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(poseStack.last(),
                buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model, 1.0F, 1.0F, 1.0F, packedLight, OverlayTexture.NO_OVERLAY);
    }

    /** Its ball of soil: in its jaws (the hold bone as just drawn), or in flight from where it let it go. */
    private void drawDigBall(KingBaboonSpiderEntity spider, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
            int packedLight) {
        var dig = spider.den().dig();
        double time = spider.level().getGameTime() + partialTick;
        float size = spider.getScale();
        if (boneSeen && ballAt != null && dig.holdsBall(time)) {
            poseStack.pushPose();
            poseStack.last().pose().set(bonePose);
            poseStack.last().normal().set(boneNormal);
            poseStack.translate(ballAt.x / 16.0F, ballAt.y / 16.0F, ballAt.z / 16.0F);
            // out of the model's scale (the bone's frame is the model's, drawn at its scale and the spider's size)
            float undo = 1.0F / KingBaboonSpiderEntity.MODEL_SCALE;
            poseStack.scale(undo, undo, undo);
            drawBall(poseStack, buffers, packedLight, 1.0F);
            poseStack.popPose();
            return;
        }
        Vec3 fly = dig.ballFlying(time);
        if (fly == null) {
            return;
        }
        double x = Mth.lerp(partialTick, spider.xo, spider.getX()), y = Mth.lerp(partialTick, spider.yo, spider.getY()),
                z = Mth.lerp(partialTick, spider.zo, spider.getZ());
        poseStack.pushPose();
        poseStack.last().pose().set(basePose);
        poseStack.last().normal().set(baseNormal);
        poseStack.translate(fly.x - x, fly.y - y, fly.z - z);
        // tumbling once over in its flight, about an axis across its way (my pick)
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(spider.den().worldYaw()));
        poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(360.0F * dig.flightShare(time)));
        drawBall(poseStack, buffers, packedLight, size);
        poseStack.popPose();
    }

    @Override
    protected void draw(KingBaboonSpiderEntity spider, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
            int packedLight) {
        boneSeen = false;
        basePose.set(poseStack.last().pose());
        baseNormal.set(poseStack.last().normal());
        super.draw(spider, yaw, partialTick, poseStack, buffers, packedLight);
        if (boneSeen && !spider.isInvisible() && spider.den().holdsBolus(spider.level().getGameTime() + partialTick)) {
            drawBolus(spider, partialTick, poseStack, buffers, packedLight);
        }
        if (!spider.isInvisible() && spider.den().dig().digging()) {
            drawDigBall(spider, partialTick, poseStack, buffers, packedLight);
        }
        SmallCreature prey = spider.carried();
        Hang hang = prey == null ? null : hangs().get(prey.model());
        if (!boneSeen || hang == null || spider.isInvisible()) {
            return;
        }
        poseStack.pushPose();
        poseStack.last().pose().set(bonePose);
        poseStack.last().normal().set(boneNormal);
        poseStack.translate(hang.tips().x / 16.0F, hang.tips().y / 16.0F, hang.tips().z / 16.0F);
        poseStack.mulPose(hang.turn());
        // out of the spider's size (the prey keeps its own), its bite point onto the fang tips
        float undo = 1.0F / (KingBaboonSpiderEntity.MODEL_SCALE * spider.getScale());
        poseStack.scale(undo, undo, undo);
        float k = prey.modelScale() * prey.getScale() / 16.0F;
        poseStack.translate(-hang.grip().x * k, -hang.grip().y * k, -hang.grip().z * k);
        // (drawn by its own renderer facing its frame's front: its own body turn set to none for this draw, then put back)
        float rot = prey.yBodyRot, rotO = prey.yBodyRotO;
        prey.yBodyRot = 180.0F;
        prey.yBodyRotO = 180.0F;
        try {
            drawHeld(prey, partialTick, poseStack, buffers, packedLight);
        } finally {
            prey.yBodyRot = rot;
            prey.yBodyRotO = rotO;
            poseStack.popPose();
        }
    }
}
