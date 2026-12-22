package com.antcolonies.savanna.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.antcolonies.savanna.animal.Holds;
import com.antcolonies.savanna.animal.KingBaboonSpiderEntity;
import com.antcolonies.savanna.animal.SmallCreature;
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
    /** Its holds (the fang tips, each prey's turn and bite point; the ball of soil's place), read once ({@link Holds}). */
    private static Holds.Book holds() {
        return Holds.of("king_baboon_spider");
    }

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
        holds();
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void renderForBone(PoseStack poseStack, KingBaboonSpiderEntity spider, GeoBone b, RenderType renderType,
                    MultiBufferSource buffers, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
                if (b.getName().equals(holds().bone())) {
                    bonePose.set(poseStack.last().pose());
                    boneNormal.set(poseStack.last().normal());
                    boneSeen = true;
                }
            }
        });
    }

    /** The bolus in its jaws: its middle at the fang tips' middle, upright, turned the spider's way. */
    private void drawBolus(KingBaboonSpiderEntity spider, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        Holds.Hold hang = holds().get("armored_ground_cricket");       // (the fang tips are the same for every prey)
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
        Vector3f ballAt = holds().ball();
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
        Holds.Hold hang = prey == null ? null : holds().get(prey.model());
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
