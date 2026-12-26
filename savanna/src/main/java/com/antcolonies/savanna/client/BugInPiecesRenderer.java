package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.driver.hunt.BugInPieces;
import com.antcolonies.savanna.driver.hunt.PreyBug;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * A bug coming apart: Neon's body with the parts that were carried off hidden and the held legs in the ants' jaws ({@link HeldLegs}); a part by
 * itself as {@link PartLook} draws it.
 */
public class BugInPiecesRenderer extends BoneMeshRenderer<BugInPieces> {
    /** How each model's leg bones lie before anybody pulls them: they are shared by every body of that model, so each draw starts from this. */
    private final Map<BakedGeoModel, Map<String, float[]>> rest = new IdentityHashMap<>();

    public BugInPiecesRenderer(EntityRendererProvider.Context context) {
        super(context, new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(BugInPieces bug) {
                return PartLook.model(bug.look());
            }

            @Override
            public ResourceLocation getTextureResource(BugInPieces bug) {
                return PartLook.coat(bug.preyBug(), bug.coat());
            }

            @Override
            public ResourceLocation getAnimationResource(BugInPieces bug) {
                return PartLook.file("animations/entity/remains.animation.json");
            }

            /** It is made lying: no clip moves it. */
            @Override
            public void handleAnimations(BugInPieces bug, long instanceId, AnimationState<BugInPieces> state, float partialTick) {
            }
        });
        shadowRadius = 0.0F;
    }

    @Override
    protected void draw(BugInPieces bug, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!bug.alone()) {
            super.draw(bug, entityYaw, partialTick, pose, buffers, light);
            return;
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - bug.drawnYaw(partialTick)));
        for (PreyBug.Part part : bug.preyBug().parts()) {
            if (bug.has(part)) {
                PartLook.draw(pose, buffers, bug.look(), bug.preyBug(), bug.coat(), bug.size(), part, true, light);
            }
        }
        pose.popPose();
    }

    /** What is gone is hidden and the legs lie where they lie: said for every bone each time. */
    @Override
    public void preRender(PoseStack pose, BugInPieces bug, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer, boolean isReRender,
            float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(pose, bug, model, buffers, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        if (isReRender) {
            return;
        }
        for (PreyBug.Part part : bug.preyBug().parts()) {
            boolean gone = !bug.has(part);
            part.bones().forEach(name -> model.getBone(name).ifPresent(bone -> bone.setHidden(gone)));
        }
        rest.computeIfAbsent(model, m -> legsOf(m, bug.preyBug())).forEach((name, turn) -> model.getBone(name).ifPresent(bone -> {
            bone.setRotX(turn[0]);
            bone.setRotY(turn[1]);
            bone.setRotZ(turn[2]);
        }));
        HeldLegs.draw(bug, name -> model.getBone(name).orElse(null), partialTick);
    }

    private static Map<String, float[]> legsOf(BakedGeoModel model, PreyBug bug) {
        Map<String, float[]> turns = new HashMap<>();
        for (PreyBug.Leg leg : bug.legs) {
            for (String part : new String[] {"_femur", "_tibia", "_tarsus"}) {
                GeoBone bone = model.getBone(leg.bones() + part).orElse(null);
                if (bone != null) {
                    turns.put(bone.getName(), new float[] {bone.getRotX(), bone.getRotY(), bone.getRotZ()});
                }
            }
        }
        return turns;
    }

    @Override
    protected void applyRotations(BugInPieces bug, PoseStack pose, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
        super.applyRotations(bug, pose, ageInTicks, rotationYaw, partialTick, nativeScale);
        pose.mulPose(Axis.YP.rotationDegrees(-bug.drawnYaw(partialTick))); // (no living thing: the shared code turns them all one way)
        float scale = (float) (bug.preyBug().modelScale * bug.drawnSize());
        pose.scale(scale, scale, scale);
    }
}
