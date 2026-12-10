package com.antcolonies.savanna.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.antcolonies.savanna.animal.GiantWaterBugEntity;
import com.antcolonies.savanna.animal.Holds;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Draws the giant water bug ({@code docs/plans/giant-water-bug-game.md} step 1): a small creature whose milky hind wings
 * are see-through between their veins and whose oars' golden fringes are cut-out hairs (Neon's card: drawn see-through,
 * as the dragonfly's wings are). Its two coats by {@link GiantWaterBugEntity#coat}.
 * <p>
 * Step 2: the prey in its claws, the very animal it caught, drawn by the prey's own renderer (its model, size, colours and
 * its own held clip) rigid in the frame of the bug's {@code prey_socket} bone, so it follows the claws through the strike,
 * the feed and every sway: lying across the claws, its head to the bug's left, its left flank on the beak, as worked out and
 * checked offline ({@code tools/water_bug_holds.py}, read through {@link Holds}). The prey draws none of its own turn while
 * held and is not drawn on its own ({@code client/BoneMeshRenderer}, the framework's {@code Placement.DrawsRider}).
 */
public class GiantWaterBugRenderer extends SmallCreatureRenderer<GiantWaterBugEntity> {
    /** The claws' bone's place as drawn this frame, and whether it was drawn. */
    private final Matrix4f bonePose = new Matrix4f();
    private final Matrix3f boneNormal = new Matrix3f();
    private boolean boneSeen;

    public GiantWaterBugRenderer(EntityRendererProvider.Context context) {
        super(context, new SmallCreatureModel<>("giant_water_bug", GiantWaterBugEntity.COATS), GiantWaterBugEntity.MODEL_SCALE, 0.16F);
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void renderForBone(PoseStack poseStack, GiantWaterBugEntity bug, GeoBone b, RenderType renderType,
                    MultiBufferSource buffers, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
                if (b.getName().equals(holds().bone())) {
                    bonePose.set(poseStack.last().pose());
                    boneNormal.set(poseStack.last().normal());
                    boneSeen = true;
                }
            }
        });
    }

    private static Holds.Book holds() {
        return Holds.of("giant_water_bug");
    }

    @Override
    public RenderType getRenderType(GiantWaterBugEntity bug, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    protected void draw(GiantWaterBugEntity bug, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
            int packedLight) {
        boneSeen = false;
        super.draw(bug, yaw, partialTick, poseStack, buffers, packedLight);
        LivingEntity prey = bug.holding();
        String kind = prey == null ? null : GiantWaterBugEntity.preyKind(prey);
        Holds.Hold hold = kind == null ? null : holds().get(kind);
        if (!boneSeen || hold == null || bug.isInvisible()) {
            return;
        }
        poseStack.pushPose();
        poseStack.last().pose().set(bonePose);
        poseStack.last().normal().set(boneNormal);
        poseStack.translate(hold.tips().x / 16.0F, hold.tips().y / 16.0F, hold.tips().z / 16.0F);
        poseStack.mulPose(hold.turn());
        // out of the bug's size (the prey keeps its own), its grip point onto the beak
        float undo = 1.0F / (GiantWaterBugEntity.MODEL_SCALE * bug.getScale());
        poseStack.scale(undo, undo, undo);
        float k = hold.bpx() * prey.getScale();
        poseStack.translate(-hold.grip().x * k, -hold.grip().y * k, -hold.grip().z * k);
        try {
            drawHeld(prey, partialTick, poseStack, buffers, packedLight);
        } finally {
            poseStack.popPose();
        }
    }
}
