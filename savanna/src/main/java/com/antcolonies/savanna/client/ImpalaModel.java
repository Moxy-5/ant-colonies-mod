package com.antcolonies.savanna.client;

import java.util.EnumMap;
import java.util.Map;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ImpalaEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The impala's model (2026-12-04): Neon's three models on one 34-bone rig, picked by its look ({@link ImpalaEntity#look}:
 * the fawn's, the ewe's or the ram's), each in its coat (A the natural tan, B the golden: the same paint layout, so only
 * the picture changes), all playing the one clip file ({@code impala}). A young ram wears the ram's model with his horns
 * drawn small, growing through his teen days ({@link ImpalaEntity#horns}). Standing still, alert or lying, its neck and head turn toward what it
 * watches ({@link ImpalaEntity#attention}), shared between the two (the warthog's way); grazing, drinking or on the move
 * its clips carry its head alone. On a block move it is drawn on the move's path, not its box (the buffalo's way).
 */
public class ImpalaModel extends DefaultedEntityGeoModel<ImpalaEntity> {
    /** Looking about only within this many blocks of the camera, how far forward of its middle its eyes are (model px), its head's turn at most (degrees). */
    private static final double NEAR = 32.0, EYES_AHEAD = 13.0, HEAD_TURN = 60.0;
    private static final Map<ImpalaEntity.Look, ResourceLocation> GEOS = new EnumMap<>(ImpalaEntity.Look.class),
            COATS_A = new EnumMap<>(ImpalaEntity.Look.class), COATS_B = new EnumMap<>(ImpalaEntity.Look.class);

    static {
        for (ImpalaEntity.Look l : ImpalaEntity.Look.values()) {
            GEOS.put(l, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/" + l.model + ".geo.json"));
            COATS_A.put(l, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + l.model + ".png"));
            COATS_B.put(l, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + l.model + "_golden.png"));
        }
    }

    public ImpalaModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "impala"));
    }

    @Override
    public ResourceLocation getModelResource(ImpalaEntity impala) {
        return GEOS.get(impala.look());
    }

    @Override
    public ResourceLocation getTextureResource(ImpalaEntity impala) {
        return (impala.coat() == ImpalaEntity.COAT_B ? COATS_B : COATS_A).get(impala.look());
    }

    @Override
    public void setCustomAnimations(ImpalaEntity impala, long instanceId, AnimationState<ImpalaEntity> state) {
        super.setCustomAnimations(impala, instanceId, state);
        if (impala.look() == ImpalaEntity.Look.RAM) {
            scale(getAnimationProcessor().getBone("horns"), impala.horns());
        }
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, impala.xo, impala.getX()), y = Mth.lerp(pt, impala.yo, impala.getY()), z = Mth.lerp(pt, impala.zo, impala.getZ());
        boolean onMove = impala.rider().play() != null;
        if (!onMove && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            impala.rider().notDrawn();
            return;
        }
        float yaw = Mth.rotLerp(pt, impala.yBodyRotO, impala.yBodyRot);
        StandTilt.nudge(getAnimationProcessor().getBone("root"), impala.rider().drawnShift(x, y, z, yaw, pt));
        byte doing = impala.doing();
        boolean looks = !impala.isDeadOrDying() && !impala.walking() && !onMove
                && (doing == ImpalaEntity.CALM || doing == ImpalaEntity.MOOD_ALERT || doing == ImpalaEntity.REST)
                && !(impala.getCustomName() != null && impala.getCustomName().getString().startsWith("film:"));
        ImpalaEntity.Look look = impala.look();
        double ahead = EYES_AHEAD * ImpalaEntity.MODEL_SCALE * impala.getScale() / look.share / 16.0;
        impala.attention.aim(impala, pt, x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead, yaw,
                looks ? HEAD_TURN : 0.0);
        if (Math.abs(impala.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            turnY(getAnimationProcessor().getBone("neck_mid"), impala.attention.headAim * 0.4);
            turnY(getAnimationProcessor().getBone("head"), impala.attention.headAim * 0.6);
        }
    }

    /** Turns a bone this many degrees more about its up axis (toward its right for positive), leaving the marks. */
    private static void turnY(GeoBone bone, double degrees) {
        if (bone == null) {
            return;
        }
        boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
        bone.setRotY(bone.getRotY() - (float) Math.toRadians(degrees));
        if (!marked) {
            bone.resetStateChanges();
        }
    }

    /** Draws a bone (and what hangs on it) this big, leaving the marks. */
    private static void scale(GeoBone bone, float s) {
        if (bone == null) {
            return;
        }
        boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
        bone.setScaleX(s);
        bone.setScaleY(s);
        bone.setScaleZ(s);
        if (!marked) {
            bone.resetStateChanges();
        }
    }
}
