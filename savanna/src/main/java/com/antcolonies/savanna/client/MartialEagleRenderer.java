package com.antcolonies.savanna.client;

import org.joml.Matrix4f;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.MartialEagleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Draws the martial eagle (2026-11-29): its one model and plumage, drawn at half its model's size. Its death clip lays it
 * down, so Minecraft's tip-over is off. What it carries home to its nest (2026-11-30 night) is drawn in its beak: the
 * ground stick it picked up or a dry grass tuft (Neon's block models), held across the beak at its gape, moving with its
 * head.
 */
public class MartialEagleRenderer extends BoneMeshRenderer<MartialEagleEntity> {
    /** The props drawn in its beak, by its load ({@link MartialEagleEntity#LOAD_FORK} on): the four sticks and the tuft. */
    public static final ModelResourceLocation[] LOAD_MODELS = {null, prop("eagle_stick_fork"), prop("eagle_stick_thorn"),
            prop("eagle_stick_green"), prop("eagle_stick_scatter"), prop("eagle_grass_tuft")};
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

    private GeoBone head;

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
    }

    @Override
    protected void draw(MartialEagleEntity eagle, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        super.draw(eagle, yaw, partialTick, poseStack, buffers, packedLight);
        byte load = eagle.load();
        if (load <= 0 || load >= LOAD_MODELS.length || head == null || eagle.isInvisible()) {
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
}
