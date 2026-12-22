package com.antcolonies.savanna.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.MartialEagleEntity;
import com.antcolonies.savanna.animal.ScrubHareEntity;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Draws the martial eagle (2026-11-29): its one model and plumage, drawn at half its model's size. Its death clip lays it
 * down, so Minecraft's tip-over is off. What it carries home to its nest (2026-11-30 night) is drawn in its beak: the
 * ground stick it picked up or a dry grass tuft (Neon's block models), held across the beak at its gape, moving with its
 * head. A hare it carries home to its chick (2026-12-01) is drawn hanging dead in its talons: the hare itself, by its own
 * renderer, under the middle of its two feet, along its body.
 */
public class MartialEagleRenderer extends BoneMeshRenderer<MartialEagleEntity> {
    /** The props drawn in its beak, by its load ({@link MartialEagleEntity#LOAD_FORK} on): the four sticks and the tuft. */
    public static final ModelResourceLocation[] LOAD_MODELS = {null, prop("eagle_stick_fork"), prop("eagle_stick_thorn"),
            prop("eagle_stick_green"), prop("eagle_stick_scatter"), prop("eagle_grass_tuft"), null};
    /** Its gape in its head bone (model pixels): between the upper and lower beak near their base, where a load is held. */
    static final float GAPE_Y = 24.3F, GAPE_Z = -23.6F;
    /** A prop's middle in its block model (pixels): the sticks and the tuft lie along x, so they go across the beak. */
    static final float PROP_X = 8.0F, PROP_Y = 1.2F, PROP_Z = 7.8F;
    /**
     * The props are drawn at half the size they lie on the ground (my pick, filmed 2026-11-30 night): at ground size the
     * stick block is thicker than the eagle's head and hides it; at half it is about half the head's height (a real
     * martial eagle's 2 to 3 cm stick against its 8 cm head) and 0.44 blocks long. The eagle's model space is already
     * half size, so that is its own scale.
     */
    static final float CARRY_SIZE = 0.5F, PROP_SCALE = CARRY_SIZE / MartialEagleEntity.MODEL_SCALE;

    /**
     * The carried hare hangs this far under the feet's pivots (blocks at the hare's size 1, my pick, filmed): its dead pose
     * lies on its side, so this is about its body's depth, the talons gripping its upper side (0.40 at first left a gap).
     */
    static final float HARE_HANG = 0.32F;

    private GeoBone head, footLeft, footRight;

    public MartialEagleRenderer(EntityRendererProvider.Context context) {
        super(context, new MartialEagleModel());
        withScale(MartialEagleEntity.MODEL_SCALE);
        shadowRadius = 0.4F;
    }

    private static ModelResourceLocation prop(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "block/" + name));
    }

    @Override
    protected float getDeathMaxRotation(MartialEagleEntity eagle) {
        return 0;
    }

    /** The shadow follows its own size. */
    @Override
    protected float getShadowRadius(MartialEagleEntity eagle) {
        return super.getShadowRadius(eagle) * eagle.getScale();
    }

    @Override
    public void preRender(PoseStack poseStack, MartialEagleEntity eagle, BakedGeoModel model, MultiBufferSource buffers,
            VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, eagle, model, buffers, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        head = model.getBone("head").orElse(null);
        if (head != null) {
            head.setTrackingMatrices(true);
        }
        footLeft = model.getBone("leg_foot_left").orElse(null);
        footRight = model.getBone("leg_foot_right").orElse(null);
        if (footLeft != null && footRight != null) {
            footLeft.setTrackingMatrices(true);
            footRight.setTrackingMatrices(true);
        }
    }

    @Override
    protected void draw(MartialEagleEntity eagle, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        super.draw(eagle, yaw, partialTick, poseStack, buffers, packedLight);
        if (eagle.carriesHare() && !eagle.isInvisible()) {
            drawHare(eagle, partialTick, poseStack, buffers, packedLight);
            return;
        }
        byte load = eagle.load();
        if (load <= 0 || load >= LOAD_MODELS.length || LOAD_MODELS[load] == null || head == null || eagle.isInvisible()) {
            return;
        }
        // the head as GeckoLib just drew it, relative to where the eagle was drawn (its "local space" matrix has the
        // do-nothing matrix added to it: taken back off, as the film checks do)
        Matrix4f local = new Matrix4f(head.getLocalSpaceMatrix()).sub(new Matrix4f());
        poseStack.pushPose();
        poseStack.mulPose(local);
        RenderUtil.translateAwayFromPivotPoint(poseStack, head);
        poseStack.translate(0.0F, GAPE_Y / 16.0F, GAPE_Z / 16.0F);
        poseStack.scale(PROP_SCALE, PROP_SCALE, PROP_SCALE);
        poseStack.translate(-PROP_X / 16.0F, -PROP_Y / 16.0F, -PROP_Z / 16.0F);
        var model = Minecraft.getInstance().getModelManager().getModel(LOAD_MODELS[load]);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(poseStack.last(),
                buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model, 1.0F, 1.0F, 1.0F, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    /** The hare in its talons: under the middle of its feet as GeckoLib just drew them, along its body, dead on its side. */
    private void drawHare(MartialEagleEntity eagle, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        ScrubHareEntity hare = eagle.carriedHare();
        if (hare == null || footLeft == null || footRight == null) {
            return;
        }
        Vector3f a = footAt(footLeft), b = footAt(footRight);
        float x = (a.x + b.x) / 2, z = (a.z + b.z) / 2;
        float s = hare.getScale();
        float y = (a.y + b.y) / 2 - HARE_HANG * s;
        if (eagle.doing() == MartialEagleEntity.LAND_CARRY) {
            y = Math.max(y, 0.0F);                          // settling onto the nest: on its floor, under him, till he lets go
        }
        float bodyYaw = Mth.rotLerp(partialTick, eagle.yBodyRotO, eagle.yBodyRot);
        // taken up: from where it lay (the server keeps it there meanwhile) up into the talons over a few ticks
        float f = hare.liftDrawn(partialTick);
        if (f < 1.0F) {
            double ex = Mth.lerp(partialTick, eagle.xo, eagle.getX()), ey = Mth.lerp(partialTick, eagle.yo, eagle.getY()),
                    ez = Mth.lerp(partialTick, eagle.zo, eagle.getZ());
            float lx = (float) (Mth.lerp(partialTick, hare.xo, hare.getX()) - ex);
            float ly = (float) (Mth.lerp(partialTick, hare.yo, hare.getY()) - ey);
            float lz = (float) (Mth.lerp(partialTick, hare.zo, hare.getZ()) - ez);
            x = lx + (x - lx) * f;
            y = Math.max(ly + (y - ly) * f, ly);            // (never under the ground it lay on)
            z = lz + (z - lz) * f;
            bodyYaw = Mth.rotLerp(f, Mth.rotLerp(partialTick, hare.yBodyRotO, hare.yBodyRot), bodyYaw);
        }
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        // (dead, it lies on its right side, its body out to its model's +x of its feet: in the talons its body's middle under
        // them; filmed 2026-12-01, shifted the other way it hung 0.78 to the side)
        poseStack.translate(-ScrubHareEntity.LYING_SIDE * s * f, 0.0, 0.0);
        // (drawn by its own renderer facing its frame's front: its own body turn set to none for this draw, then put back)
        float rot = hare.yBodyRot, rotO = hare.yBodyRotO;
        hare.yBodyRot = 180.0F;
        hare.yBodyRotO = 180.0F;
        try {
            drawHeld(hare, partialTick, poseStack, buffers, packedLight);
        } finally {
            hare.yBodyRot = rot;
            hare.yBodyRotO = rotO;
            poseStack.popPose();
        }
    }

    /** A foot bone's pivot where GeckoLib just drew it, relative to where the eagle was drawn (blocks). */
    private static Vector3f footAt(GeoBone foot) {
        Matrix4f local = new Matrix4f(foot.getLocalSpaceMatrix()).sub(new Matrix4f());
        return local.transformPosition(new Vector3f(foot.getPivotX() / 16.0F, foot.getPivotY() / 16.0F, foot.getPivotZ() / 16.0F));
    }
}
