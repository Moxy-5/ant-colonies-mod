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
import software.bernie.geckolib.animation.AnimationController;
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
 * clock, so it can never drift from the two mouths. It is only ever drawn while one of the two holds it. So is the stick a cub
 * plays with ({@code animal/SpottedHyenaMoments}): crosswise in its mouth, and while it is tossed or pulled at on its own clip.
 */
public class SpottedHyenaRenderer extends BoneMeshRenderer<SpottedHyenaEntity> {
    /** The leg's clip is thinner than a hair from here on (its ticks): it is inside the winner. */
    private static final double LEG_GONE = 144.0;
    /** The leg's own bone at the start of its clip, in GeckoLib's frame (position 0, 14.608, -0.501 px; turned -90, 89.634, -90). */
    private static final Matrix4f LEG_START = new Matrix4f().translate(0.0F, 14.608F / 16.0F, -0.501F / 16.0F)
            .rotateZ(-90.0F * Mth.DEG_TO_RAD).rotateY(-89.634F * Mth.DEG_TO_RAD).rotateX(90.0F * Mth.DEG_TO_RAD);
    private static final Matrix4f LEG_START_BACK = new Matrix4f(LEG_START).invert();

    /** The stick in its jaws: a little under their own bone (px). And its bone at the start of the two cubs' clip, on the stage, as {@link #LEG_START}. */
    private static final Matrix4f STICK_IN_JAWS = new Matrix4f().translate(0.0F, -0.975F / 16.0F, -0.475F / 16.0F),
            STICK_START = new Matrix4f().translate(-2.671F / 16.0F, 8.031F / 16.0F, 3.28F / 16.0F)
                    .rotateZ(-1.063F * Mth.DEG_TO_RAD).rotateY(-27.981F * Mth.DEG_TO_RAD).rotateX(0.499F * Mth.DEG_TO_RAD).scale(0.55F);

    private final GeoObjectRenderer<Prop> legs = new GeoObjectRenderer<>(new PropModel("carcass_chunk_leg", "spotted_hyena_tug_leg")),
            sticks = new GeoObjectRenderer<>(new PropModel("spotted_hyena_stick", "spotted_hyena_stick"));
    private final Map<SpottedHyenaEntity, Prop> propOf = new WeakHashMap<>();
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
        jaws = hyena.holdsLeg() || hyena.stick() != SpottedHyenaEntity.NO_STICK ? model.getBone("carry").orElse(null) : null;
        if (jaws != null) {
            jaws.setTrackingMatrices(true);
        }
    }

    @Override
    protected void draw(SpottedHyenaEntity hyena, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        jaws = null;
        withScale(SpottedHyenaEntity.MODEL_SCALE * hyena.duet().fit(partialTick));
        super.draw(hyena, yaw, partialTick, poseStack, buffers, packedLight);
        Duets.Show show = hyena.duet().show();
        if (hyena.isInvisible()) {
            propOf.remove(hyena);
        } else if (hyena.stick() != SpottedHyenaEntity.NO_STICK) {
            stick(hyena, show, partialTick, poseStack, buffers, packedLight);
        } else if (hyena.holdsLeg() || show != null && hyena.duet().duet() != null && hyena.duet().duet().name().equals("feed_tug")) {
            leg(hyena, show, partialTick, poseStack, buffers, packedLight);
        } else {
            propOf.remove(hyena);
        }
    }

    private void leg(SpottedHyenaEntity hyena, Duets.Show show, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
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
                at = from == null ? null : between(from.mul(LEG_START), onStage(hyena, show.stage(), partialTick).mul(LEG_START), eased(since, duet)).mul(LEG_START_BACK);
            } else {
                ticks = show.asB() ? LEG_GONE : hyena.duet().clock(duet.clip(false), partialTick);
                at = ticks < 0.0 || ticks >= LEG_GONE ? null : onStage(hyena, show.stage(), partialTick);
            }
        }
        draw(legs, hyena, "feed_tug", ticks, at, partialTick, poseStack, buffers, packedLight);
    }

    /** The stick: on its own clip while the cub alone, or the two, play their part with it, else across the mouth of the one that has it. */
    private void stick(SpottedHyenaEntity hyena, Duets.Show show, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        String held = hyena.stick() == SpottedHyenaEntity.LONG_STICK ? "held_long" : "held", clip = held;
        Matrix4f at = jaws == null ? null : jawFrame().mul(STICK_IN_JAWS);
        double ticks = 0.0;
        Duets.Duet duet = hyena.duet().duet();
        if (show != null && duet != null) {
            double since = hyena.level().getGameTime() - show.start() + partialTick;
            Matrix4f stage = onStage(hyena, show.stage(), partialTick);
            if (since < duet.lead()) {
                at = at == null ? null : between(at, stage.mul(STICK_START), eased(since, duet));
            } else {
                clip = "cub_tug";                            // (drawn by whichever has it)
                ticks = hyena.duet().clock(hyena.duet().clip(), partialTick);
                at = ticks < 0.0 ? null : stage;
            }
        } else if (hyena.doing() == SpottedHyenaEntity.CUB_STICK) {
            var body = hyena.getAnimatableInstanceCache().getManagerForId(hyena.getId()).getAnimationControllers().get("body");
            if (body instanceof SteadyController<?> steady && body.getCurrentAnimation() != null && body.getAnimationState() != AnimationController.State.TRANSITIONING
                    && body.getCurrentAnimation().animation().name().equals("cub_stick")) {
                clip = "cub_stick";                          // (it is in the mouth at both its ends: easing in and out it stays there)
                ticks = steady.clipTicks();
                float size = hyena.getScale() * SpottedHyenaEntity.MODEL_SCALE;
                at = new Matrix4f().rotateY((180.0F - Mth.rotLerp(partialTick, hyena.yBodyRotO, hyena.yBodyRot)) * Mth.DEG_TO_RAD).scale(size);
            }
        }
        draw(sticks, hyena, clip, ticks, at, partialTick, poseStack, buffers, packedLight);
    }

    private static float eased(double since, Duets.Duet duet) {
        return (float) Mth.clamp(since / duet.lead(), 0.0, 1.0);
    }

    /** Draws the thing at this moment of its clip, in this frame (from where the hyena is drawn); null: not at all. */
    private void draw(GeoObjectRenderer<Prop> drawer, SpottedHyenaEntity hyena, String clip, double ticks, Matrix4f at, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int packedLight) {
        if (at == null) {
            return;
        }
        Prop prop = propOf.get(hyena);
        if (prop == null || !prop.clip.equals(clip)) {
            prop = new Prop(clip);
            propOf.put(hyena, prop);
        }
        prop.ticks = ticks;
        poseStack.pushPose();
        poseStack.mulPose(at);
        poseStack.translate(-0.5F, -0.5F, -0.5F);            // (GeckoLib's drawer of single things puts them in a block's middle)
        drawer.render(poseStack, prop, buffers, null, null, packedLight, partialTick);
        poseStack.popPose();
    }

    /** The leg clip's frame that puts the leg crosswise in its jaws as just drawn, from where the hyena is drawn; null: not drawn. */
    private Matrix4f inJaws() {
        return jaws == null ? null : jawFrame().mul(LEG_START_BACK);
    }

    /** The frame of its jaws' own bone, from where the hyena is drawn. */
    private Matrix4f jawFrame() {
        // (the bone's frame, its pivot the middle; GeckoLib's "local space" has the do-nothing matrix added to it: taken off)
        return new Matrix4f(jaws.getLocalSpaceMatrix()).sub(new Matrix4f());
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

    /** Between two places of a thing: it goes straight from one to the other, turning as it goes. */
    private static Matrix4f between(Matrix4f a, Matrix4f b, float f) {
        Vector3f at = a.getTranslation(new Vector3f()).lerp(b.getTranslation(new Vector3f()), f);
        Quaternionf turn = a.getNormalizedRotation(new Quaternionf()).slerp(b.getNormalizedRotation(new Quaternionf()), f);
        float size = Mth.lerp(f, a.getScale(new Vector3f()).x, b.getScale(new Vector3f()).x);
        return new Matrix4f().translate(at).rotate(turn).scale(size);
    }

    /** A thing one of them holds: a clip and the moment of it. */
    private static final class Prop implements GeoAnimatable {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final String clip;
        private double ticks;

        Prop(String clip) {
            this.clip = clip;
        }

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            RawAnimation play = RawAnimation.begin().thenPlayAndHold(clip);
            controllers.add(new SteadyController<>(this, "prop", 0, state -> state.setAndContinue(play)).clock((prop, name, tick) -> prop.ticks));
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

    private static final class PropModel extends GeoModel<Prop> {
        private final ResourceLocation model, picture, clips;

        PropModel(String thing, String clips) {
            model = file("geo/entity/" + thing + ".geo.json");
            picture = file("textures/entity/" + thing + ".png");
            this.clips = file("animations/entity/" + clips + ".animation.json");
        }

        private static ResourceLocation file(String path) {
            return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, path);
        }

        @Override
        public ResourceLocation getModelResource(Prop prop) {
            return model;
        }

        @Override
        public ResourceLocation getTextureResource(Prop prop) {
            return picture;
        }

        @Override
        public ResourceLocation getAnimationResource(Prop prop) {
            return clips;
        }
    }
}
