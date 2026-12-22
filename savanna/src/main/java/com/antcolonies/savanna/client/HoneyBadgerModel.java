package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.HoneyBadgerEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The honey badger's model (2026-12-12): Neon's one model in its two coats (one paint layout, so only the picture
 * changes), its clips as made. Standing calm, alert or snarling, his neck and head turn toward what catches his eye
 * ({@link HoneyBadgerEntity#attention}), shared between the two; in every other clip and on the move his clips carry his
 * head alone. On a block move he is drawn on the move's path, not his box (the impala's way).
 */
public class HoneyBadgerModel extends DefaultedEntityGeoModel<HoneyBadgerEntity> {
    /** Looking about only within this many blocks of the camera, how far forward of his middle his eyes are (model px), and his head's turn at most (degrees). */
    private static final double NEAR = 32.0, EYES_AHEAD = 11.5, HEAD_TURN = 50.0;
    private static final ResourceLocation SILVER = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/honey_badger.png"),
            SMOKY = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/honey_badger_smoky.png");

    public HoneyBadgerModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "honey_badger"));
    }

    @Override
    public ResourceLocation getTextureResource(HoneyBadgerEntity badger) {
        return badger.coat() == HoneyBadgerEntity.COAT_SMOKY ? SMOKY : SILVER;
    }

    @Override
    public void setCustomAnimations(HoneyBadgerEntity badger, long instanceId, AnimationState<HoneyBadgerEntity> state) {
        super.setCustomAnimations(badger, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, badger.xo, badger.getX()), y = Mth.lerp(pt, badger.yo, badger.getY()), z = Mth.lerp(pt, badger.zo, badger.getZ());
        boolean onMove = badger.rider().play() != null;
        if (!onMove && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            badger.rider().notDrawn();
            return;
        }
        float yaw = Mth.rotLerp(pt, badger.yBodyRotO, badger.yBodyRot);
        StandTilt.nudge(getAnimationProcessor().getBone("root"), badger.rider().drawnShift(x, y, z, yaw, pt));
        byte doing = badger.doing();
        boolean looks = !badger.isDeadOrDying() && !badger.walking() && !onMove
                && (doing == HoneyBadgerEntity.CALM || doing == HoneyBadgerEntity.ALERT || doing == HoneyBadgerEntity.SNARL)
                && !(badger.getCustomName() != null && badger.getCustomName().getString().startsWith("film:"));
        double ahead = EYES_AHEAD * HoneyBadgerEntity.MODEL_SCALE * badger.getScale() / 16.0;
        badger.attention.aim(badger, pt, x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead, yaw,
                looks ? HEAD_TURN : 0.0);
        if (Math.abs(badger.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            turnY(getAnimationProcessor().getBone("neck"), badger.attention.headAim * 0.4);
            turnY(getAnimationProcessor().getBone("head"), badger.attention.headAim * 0.6);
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
}
