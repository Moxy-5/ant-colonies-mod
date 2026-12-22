package com.antcolonies.savanna.client;

import java.util.Map;
import java.util.WeakHashMap;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.SteadyController;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.SpottedHyenaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Draws the spotted hyena (2026-12-21): Neon's model in its coat, a cub at its size. Its death clip lays it on its side, so Minecraft's tip-over is off.
 * <p>
 * The leg of meat two of them fight over ({@code animal/SpottedHyenaTug}) is drawn here, its own model with its own clip:
 * crosswise in the jaws of the one that carries it off, then, by the loser of the two, at the duet's middle on the duet's own
 * clock, so it can never drift from the two mouths. It is only ever drawn while one of the two holds it.
 */
public class SpottedHyenaRenderer extends BoneMeshRenderer<SpottedHyenaEntity> {
    /** The leg's clip is thinner than a hair from here on (its ticks): it is inside the winner. */
    private static final double LEG_GONE = 144.0;
    /** The leg's own bone at the start of its clip, in GeckoLib's frame (position 0, 14.608, -0.501 px; turned -90, 89.634, -90). */
    private static final Matrix4f LEG_START = new Matrix4f().translate(0.0F, 14.608F / 16.0F, -0.501F / 16.0F)
            .rotateZ(-90.0F * Mth.DEG_TO_RAD).rotateY(-89.634F * Mth.DEG_TO_RAD).rotateX(90.0F * Mth.DEG_TO_RAD);
    private static final Matrix4f LEG_START_BACK = new Matrix4f(LEG_START).invert();

    private final GeoObjectRenderer<Leg> legs = new GeoObjectRenderer<>(new LegModel());
    private final Map<SpottedHyenaEntity, Leg> legOf = new WeakHashMap<>();
    private GeoBone jaws;

    public SpottedHyenaRenderer(EntityRendererProvider.Context context) {
        super(context, new SpottedHyenaModel());
        withScale(SpottedHyenaEntity.MODEL_SCALE);
        shadowRadius = 0.5F;
    }

    @Override
    protected float getDeathMaxRotation(SpottedHyenaEntity hyena) {
        return 0;
    }

    /** The shadow follows its own size (a cub's is a cub's). */
    @Override
    protected float getShadowRadius(SpottedHyenaEntity hyena) {
        return super.getShadowRadius(hyena) * hyena.getScale();
    }

    @Override
    public void preRender(PoseStack poseStack, SpottedHyenaEntity hyena, BakedGeoModel model, MultiBufferSource buffers,
            VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, hyena, model, buffers, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        jaws = hyena.holdsLeg() ? model.getBone("carry").orElse(null) : null;
        if (jaws != null) {
            jaws.setTrackingMatrices(true);
        }
    }

    @Override
    protected void draw(SpottedHyenaEntity hyena, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        jaws = null;
        super.draw(hyena, yaw, partialTick, poseStack, buffers, packedLight);
        Duets.Show show = hyena.duet().show();
        if (hyena.isInvisible() || show == null && !hyena.holdsLeg()) {
            legOf.remove(hyena);
            return;
        }
        Matrix4f at;
        double ticks = 0.0;
        if (show == null) {
            at = inJaws();
        } else {
            Duets.Duet duet = hyena.duet().duet();
            double since = hyena.level().getGameTime() - show.start() + partialTick;
            if (duet == null) {
                return;
            }
            if (since < duet.lead()) {
                // the two ease onto their spots, the leg still in the jaws that brought it: it swings round between the two
                Matrix4f from = hyena.holdsLeg() ? inJaws() : null;
                at = from == null ? null : between(from, onStage(hyena, show.stage(), partialTick), (float) Mth.clamp(since / duet.lead(), 0.0, 1.0));
            } else {
                ticks = show.asB() ? LEG_GONE : hyena.duet().clock(duet.clip(false), partialTick);
                at = ticks < 0.0 || ticks >= LEG_GONE ? null : onStage(hyena, show.stage(), partialTick);
            }
        }
        if (at == null) {
            return;
        }
        Leg leg = legOf.computeIfAbsent(hyena, h -> new Leg());
        leg.ticks = ticks;
        poseStack.pushPose();
        poseStack.mulPose(at);
        poseStack.translate(-0.5F, -0.5F, -0.5F);            // (GeckoLib's drawer of single things puts them in a block's middle)
        legs.render(poseStack, leg, buffers, null, null, packedLight, partialTick);
        poseStack.popPose();
    }

    /** The leg clip's frame that puts the leg crosswise in its jaws as just drawn, from where the hyena is drawn; null: not drawn. */
    private Matrix4f inJaws() {
        if (jaws == null) {
            return null;
        }
        // (the bone's frame, its pivot the middle; GeckoLib's "local space" has the do-nothing matrix added to it: taken off)
        return new Matrix4f(jaws.getLocalSpaceMatrix()).sub(new Matrix4f()).mul(LEG_START_BACK);
    }

    /** The leg clip's frame at the duet's middle, turned as its stage is, from where the hyena is drawn. */
    private static Matrix4f onStage(SpottedHyenaEntity h, Duets.Stage stage, float pt) {
        PoseStack at = new PoseStack();
        at.translate(stage.x() - Mth.lerp(pt, h.xo, h.getX()), stage.y() - Mth.lerp(pt, h.yo, h.getY()), stage.z() - Mth.lerp(pt, h.zo, h.getZ()));
        at.mulPose(Axis.YP.rotationDegrees(180.0F - stage.yaw()));
        float size = (float) stage.size();
        at.scale(size, size, size);
        return at.last().pose();
    }

    /** Between two frames of the leg's clip: the leg itself goes straight from one to the other, turning as it goes. */
    private static Matrix4f between(Matrix4f from, Matrix4f to, float f) {
        Matrix4f a = new Matrix4f(from).mul(LEG_START), b = new Matrix4f(to).mul(LEG_START);
        Vector3f at = a.getTranslation(new Vector3f()).lerp(b.getTranslation(new Vector3f()), f);
        Quaternionf turn = a.getNormalizedRotation(new Quaternionf()).slerp(b.getNormalizedRotation(new Quaternionf()), f);
        float size = Mth.lerp(f, a.getScale(new Vector3f()).x, b.getScale(new Vector3f()).x);
        return new Matrix4f().translate(at).rotate(turn).scale(size).mul(LEG_START_BACK);
    }

    /** The leg of meat of one tug of war: a clip and the moment of it. */
    private static final class Leg implements GeoAnimatable {
        private static final RawAnimation CLIP = RawAnimation.begin().thenPlayAndHold("feed_tug");
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private double ticks;

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new SteadyController<>(this, "leg", 0, state -> state.setAndContinue(CLIP)).clock((leg, clip, tick) -> leg.ticks));
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public double getTick(Object of) {
            return RenderUtil.getCurrentTick();
        }
    }

    private static final class LegModel extends GeoModel<Leg> {
        private static final ResourceLocation MODEL = file("geo/entity/carcass_chunk_leg.geo.json"), PICTURE = file("textures/entity/carcass_chunk_leg.png"),
                CLIPS = file("animations/entity/spotted_hyena_tug_leg.animation.json");

        private static ResourceLocation file(String path) {
            return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, path);
        }

        @Override
        public ResourceLocation getModelResource(Leg leg) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(Leg leg) {
            return PICTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(Leg leg) {
            return CLIPS;
        }
    }
}
