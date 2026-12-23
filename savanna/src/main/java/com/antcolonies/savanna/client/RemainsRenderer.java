package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.AfricanElephantEntity;
import com.antcolonies.savanna.animal.CarcassPieces;
import com.antcolonies.savanna.animal.GemsbokEntity;
import com.antcolonies.savanna.animal.ImpalaEntity;
import com.antcolonies.savanna.animal.RemainsEntity;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import com.antcolonies.client.BoneMeshRenderer;

/**
 * Draws a fish's remains (M9 river life, 2026-11-15): the model of its kind and stage, made by
 * {@code tools/remains_models.py game} already laid on its side with its lowest point at its feet, at the size of the
 * fish's own renderer times the fish's size (a spider's bolus at the cricket's it was chewed from).
 *
 * <p>A land animal's body lies whole as the animal that died, in its death's last frame, till the first bite; then it is
 * Neon's meaty body with the eaten pieces hidden, and with its meat gone the bare bones (2026-12-22,
 * {@code docs/handoff/prey_carcasses.md}; the elephant's stays as it died).
 */
public class RemainsRenderer extends BoneMeshRenderer<RemainsEntity> {
    private static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/remains.animation.json");
    private static final ResourceLocation CARCASS_POSE = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/buffalo_carcass.animation.json");
    /** The living buffalo's model, which a carcass is drawn on. */
    private static final ResourceLocation BUFFALO_GEO = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/buffalo.geo.json");
    /** A calf's carcass: the calf's own model and coat (Neon's batch 2, 2026-11-29; the same bones and carcass pose). */
    private static final ResourceLocation CALF_GEO = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/buffalo_calf.geo.json"),
            CALF_COAT = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/buffalo_calf.png");
    /** An impala's carcass: its own model (by its look) and coat, in its {@code dead} pose. */
    private static final ResourceLocation IMPALA_POSE = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/impala.animation.json");
    private static final ResourceLocation[] IMPALA_GEOS = impala("geo/entity/", ".geo.json"), IMPALA_COATS = impala("textures/entity/", ".png"),
            IMPALA_GOLDEN = impala("textures/entity/", "_golden.png");

    private static ResourceLocation[] impala(String folder, String end) {
        return java.util.Arrays.stream(ImpalaEntity.Look.values())
                .map(l -> ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, folder + l.model + end)).toArray(ResourceLocation[]::new);
    }

    private static ImpalaEntity.Look impalaLook(RemainsEntity remains) {
        return ImpalaEntity.Look.values()[Math.min(remains.look() & 7, ImpalaEntity.Look.values().length - 1)];
    }

    /** A gemsbok's body: its own model (bull, cow or calf) and coat. */
    private static final ResourceLocation GEMSBOK_POSE = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/gemsbok_carcass.animation.json");
    private static final ResourceLocation[] GEMSBOK_GEOS = gemsbok("geo/entity/", ".geo.json"), GEMSBOK_COATS = gemsbok("textures/entity/gemsbok/", ".png");

    private static ResourceLocation[] gemsbok(String folder, String end) {
        return java.util.Arrays.stream(GemsbokEntity.Look.values())
                .map(l -> ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, folder + l.model + end)).toArray(ResourceLocation[]::new);
    }

    /** A warthog's body: its own model (boar, sow or piglet), coat and pose. */
    private static final ResourceLocation WARTHOG_POSE = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/warthog_carcass.animation.json");
    private static final ResourceLocation[] WARTHOG_GEOS = warthog("geo/entity/", ".geo.json"), WARTHOG_COATS = warthog("textures/entity/", ".png");

    private static ResourceLocation[] warthog(String folder, String end) {
        return java.util.Arrays.stream(WarthogEntity.Look.values())
                .map(l -> ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, folder + l.model + end)).toArray(ResourceLocation[]::new);
    }

    /** Neon's bodies' files, by their names. */
    private static final java.util.Map<String, ResourceLocation> OPENED = new java.util.HashMap<>();

    /** Whether it is drawn as Neon's body now: opened, or bare bones. */
    private static boolean opened(RemainsEntity remains) {
        return remains.animal() != null && (remains.eaten() != 0 || remains.bitesLeft() <= 0);
    }

    /** The model of Neon's body it is drawn as now. */
    private static String openedModel(RemainsEntity remains) {
        return "remains_" + remains.animal() + (remains.bitesLeft() > 0 ? "_meaty" : "_bones");
    }

    private static ResourceLocation file(String folder, String name, String end) {
        return OPENED.computeIfAbsent(folder + name + end, path -> ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, path));
    }

    /** An elephant's body: its own model and coat, the calf's on the calf's own pose. */
    private static ResourceLocation elephant(RemainsEntity remains, String folder, String end) {
        return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, folder + elephantLook(remains).model + end);
    }

    private static AfricanElephantEntity.Look elephantLook(RemainsEntity remains) {
        return AfricanElephantEntity.Look.byIndex(remains.look());
    }

    private static ResourceLocation elephantGeo(AfricanElephantEntity.Look look) {
        return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/" + look.model + ".geo.json");
    }

    private static final ResourceLocation[][] MODELS = new ResourceLocation[RemainsEntity.Kind.values().length][4];
    private static final ResourceLocation[][] TEXTURES = new ResourceLocation[RemainsEntity.Kind.values().length][4];
    /** A tilapia's remains in the young fish's and the breeding male's colours (by kind, look word, stage); the everyday fish wears {@link #TEXTURES}. */
    private static final ResourceLocation[][][] LOOKS = new ResourceLocation[RemainsEntity.Kind.values().length][2][4];

    static {
        for (RemainsEntity.Kind kind : RemainsEntity.Kind.values()) {
            for (int stage = 1; stage <= 4; stage++) {
                if (kind == RemainsEntity.Kind.IMPALA || kind == RemainsEntity.Kind.GEMSBOK
                        || kind == RemainsEntity.Kind.WARTHOG || kind == RemainsEntity.Kind.ELEPHANT) {
                    continue;                                // (drawn as the animal it was)
                }
                if (kind == RemainsEntity.Kind.BUFFALO) {
                    // a carcass: the buffalo's own model and coat in its death pose (lion step 2; bones later, Neon)
                    MODELS[kind.ordinal()][stage - 1] = BUFFALO_GEO;
                    TEXTURES[kind.ordinal()][stage - 1] = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/buffalo.png");
                    continue;
                }
                String name = "remains_" + kind.name + "_" + stage;
                MODELS[kind.ordinal()][stage - 1] = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/" + name + ".geo.json");
                TEXTURES[kind.ordinal()][stage - 1] = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + name + ".png");
                LOOKS[kind.ordinal()][0][stage - 1] = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + name + "_young.png");
                LOOKS[kind.ordinal()][1][stage - 1] = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + name + "_breeding.png");
            }
        }
    }

    public RemainsRenderer(EntityRendererProvider.Context context) {
        super(context, new GeoModel<>() {
            /** The carcass draws on bones of its own, not the living buffalo's (BUGS 383: a still frame drew the bull as the carcass). */
            private final com.antcolonies.entity.body.OwnBones bones = new com.antcolonies.entity.body.OwnBones(BUFFALO_GEO, CALF_GEO,
                    IMPALA_GEOS[0], IMPALA_GEOS[1], IMPALA_GEOS[2], GEMSBOK_GEOS[0], GEMSBOK_GEOS[1], GEMSBOK_GEOS[2],
                    WARTHOG_GEOS[0], WARTHOG_GEOS[1], WARTHOG_GEOS[2],
                    elephantGeo(AfricanElephantEntity.Look.BULL), elephantGeo(AfricanElephantEntity.Look.COW), elephantGeo(AfricanElephantEntity.Look.TUSKER), elephantGeo(AfricanElephantEntity.Look.CALF));

            @Override
            public software.bernie.geckolib.cache.object.BakedGeoModel getBakedModel(ResourceLocation location) {
                var model = bones.model(location, getAnimationProcessor());
                return model != null ? model : super.getBakedModel(location);
            }

            @Override
            public ResourceLocation getModelResource(RemainsEntity remains) {
                if (opened(remains)) {
                    return file("geo/entity/", openedModel(remains), ".geo.json");
                }
                if (remains.kind() == RemainsEntity.Kind.WARTHOG) {
                    return WARTHOG_GEOS[remains.warthogLook().ordinal()];
                }
                if (remains.kind() == RemainsEntity.Kind.IMPALA) {
                    return IMPALA_GEOS[impalaLook(remains).ordinal()];
                }
                if (remains.kind() == RemainsEntity.Kind.GEMSBOK) {
                    return GEMSBOK_GEOS[GemsbokEntity.Look.byIndex(remains.look()).ordinal()];
                }
                if (remains.kind() == RemainsEntity.Kind.ELEPHANT) {
                    return elephantGeo(elephantLook(remains));
                }
                return calfCarcass(remains) ? CALF_GEO : MODELS[remains.kind().ordinal()][remains.stage() - 1];
            }

            @Override
            public ResourceLocation getTextureResource(RemainsEntity remains) {
                if (opened(remains)) {
                    boolean golden = remains.kind() == RemainsEntity.Kind.IMPALA && (remains.look() & RemainsEntity.GOLDEN) != 0 && remains.bitesLeft() > 0;
                    return file("textures/entity/", golden ? "remains_" + remains.animal() + "_golden_meaty" : openedModel(remains), ".png");
                }
                if (remains.kind() == RemainsEntity.Kind.WARTHOG) {
                    return WARTHOG_COATS[remains.warthogLook().ordinal()];
                }
                if (remains.kind() == RemainsEntity.Kind.IMPALA) {
                    return ((remains.look() & RemainsEntity.GOLDEN) != 0 ? IMPALA_GOLDEN : IMPALA_COATS)[impalaLook(remains).ordinal()];
                }
                if (remains.kind() == RemainsEntity.Kind.GEMSBOK) {
                    return GEMSBOK_COATS[GemsbokEntity.Look.byIndex(remains.look()).ordinal()];
                }
                if (remains.kind() == RemainsEntity.Kind.ELEPHANT) {
                    return elephant(remains, "textures/entity/", ".png");
                }
                boolean tilapia = remains.kind() == RemainsEntity.Kind.TILAPIA || remains.kind() == RemainsEntity.Kind.TILAPIA_HALF;
                int look = remains.look();
                if (tilapia && look != com.antcolonies.savanna.animal.TilapiaEntity.EVERYDAY) {
                    return LOOKS[remains.kind().ordinal()][look == com.antcolonies.savanna.animal.TilapiaEntity.YOUNG ? 0 : 1][remains.stage() - 1];
                }
                return calfCarcass(remains) ? CALF_COAT : TEXTURES[remains.kind().ordinal()][remains.stage() - 1];
            }

            @Override
            public ResourceLocation getAnimationResource(RemainsEntity remains) {
                if (remains.kind() == RemainsEntity.Kind.ELEPHANT) {
                    return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/" + elephantLook(remains).suite() + "_carcass.animation.json");
                }
                return remains.kind() == RemainsEntity.Kind.BUFFALO ? CARCASS_POSE
                        : remains.kind() == RemainsEntity.Kind.GEMSBOK ? GEMSBOK_POSE
                        : remains.kind() == RemainsEntity.Kind.WARTHOG ? WARTHOG_POSE
                        : remains.kind() == RemainsEntity.Kind.IMPALA ? IMPALA_POSE : ANIMATIONS;
            }

            /** Neon's bodies are made lying: no pose is laid on them (the death pose would turn them a second time). */
            @Override
            public void handleAnimations(RemainsEntity remains, long instanceId, software.bernie.geckolib.animation.AnimationState<RemainsEntity> state, float partialTick) {
                if (!opened(remains)) {
                    super.handleAnimations(remains, instanceId, state, partialTick);
                }
            }

            @Override
            public void setCustomAnimations(RemainsEntity remains, long instanceId, software.bernie.geckolib.animation.AnimationState<RemainsEntity> state) {
                super.setCustomAnimations(remains, instanceId, state);
                if (remains.kind() == RemainsEntity.Kind.BUFFALO) {
                    var root = getAnimationProcessor().getBone("root");
                    if (root != null) {
                        boolean marked = root.hasRotationChanged() || root.hasPositionChanged() || root.hasScaleChanged();
                        root.setPosZ((float) (root.getPosZ() - com.antcolonies.savanna.animal.BuffaloEntity.DRAW_AHEAD_PX));  // drawn as the living one
                        if (!marked) {
                            root.resetStateChanges();
                        }
                    }
                }
            }
        });
        shadowRadius = 0.0F;
        addRenderLayer(new com.antcolonies.client.MudCoatLayer<>(this));       // (only on a whole body: Neon's have no mud masks)
    }

    /** The eaten pieces hidden: set for every piece each time, the bones being shared by all bodies of one model. */
    @Override
    public void preRender(PoseStack poseStack, RemainsEntity remains, software.bernie.geckolib.cache.object.BakedGeoModel model,
            net.minecraft.client.renderer.MultiBufferSource buffers, com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender,
            float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, remains, model, buffers, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        if (!isReRender && opened(remains)) {
            int gone = remains.bitesLeft() > 0 ? remains.eaten() : remains.eaten() >>> RemainsEntity.BONES_BIT;
            for (CarcassPieces.Piece piece : CarcassPieces.of(openedModel(remains)).pieces()) {
                boolean hidden = (gone & 1 << piece.bit()) != 0;
                for (String bone : piece.bones()) {
                    model.getBone(bone).ifPresent(b -> b.setHidden(hidden));
                }
            }
        }
    }

    /** A buffalo's carcass of a calf's size: drawn with the calf's model (as the living calf: {@link BuffaloEntity#calfBody}). */
    private static boolean calfCarcass(RemainsEntity remains) {
        return remains.kind() == RemainsEntity.Kind.BUFFALO && com.antcolonies.savanna.animal.BuffaloEntity.calfBody(remains.size());
    }

    @Override
    protected void applyRotations(RemainsEntity remains, PoseStack poseStack, float ageInTicks, float rotationYaw,
            float partialTick, float nativeScale) {
        super.applyRotations(remains, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
        // lying along its own heading (2026-11-15: remains are no living thing, so the renderer turned them all to face
        // south whatever way they were left; a bitten-off half fell away turned across the fish it came from)
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-remains.getYRot()));
        float scale = (remains.kind() == RemainsEntity.Kind.BUFFALO ? com.antcolonies.savanna.animal.BuffaloEntity.MODEL_SCALE
                : remains.kind() == RemainsEntity.Kind.IMPALA ? (float) (ImpalaEntity.MODEL_SCALE / impalaLook(remains).share)
                : remains.kind() == RemainsEntity.Kind.GEMSBOK ? (float) (GemsbokEntity.MODEL_SCALE / GemsbokEntity.Look.byIndex(remains.look()).share)
                : remains.kind() == RemainsEntity.Kind.WARTHOG ? (float) (WarthogEntity.MODEL_SCALE / remains.warthogLook().share)
                : remains.kind() == RemainsEntity.Kind.ELEPHANT ? 1.0F / elephantLook(remains).share
                : remains.kind() == RemainsEntity.Kind.BOLUS ? com.antcolonies.savanna.animal.ArmoredGroundCricketEntity.MODEL_SCALE
                : remains.kind() == RemainsEntity.Kind.TILAPIA || remains.kind() == RemainsEntity.Kind.TILAPIA_HALF ? TilapiaRenderer.SCALE : CatfishRenderer.SCALE) * remains.size();
        poseStack.scale(remains.onOtherSide() ? -scale : scale, scale, scale);      // mirrored: lying on its other side
        if (opened(remains)) {
            if (remains.kind() == RemainsEntity.Kind.BUFFALO) {         // (drawn ahead of its middle, as the living one)
                poseStack.translate(0.0, 0.0, -com.antcolonies.savanna.animal.BuffaloEntity.DRAW_AHEAD_PX / 16.0);
            }
        } else if (remains.animal() != null && !remains.limp()) {      // (limp, it lies where the catch laid it: on the ground already)
            LyingBody.lie(poseStack, remains.animal());
        }
    }
}
